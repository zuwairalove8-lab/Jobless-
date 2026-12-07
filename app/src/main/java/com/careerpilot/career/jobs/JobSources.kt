package com.careerpilot.career.jobs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class JobDraft(
    val title: String,
    val company: String,
    val location: String,
    val remote: Boolean,
    val salary: String?,
    val url: String,
    val description: String,
    val source: String,
    val tags: String = ""
)

/**
 * Sources are pluggable. Only public, permitted feeds are used here; the app does
 * not bypass logins, CAPTCHAs or anti-bot protections on any website.
 */
interface JobSource {
    val name: String
    suspend fun search(query: String, limit: Int): List<JobDraft>
}

class RemoteOkSource(
    private val http: OkHttpClient,
    private val json: Json
) : JobSource {
    override val name = "remoteok"

    override suspend fun search(query: String, limit: Int): List<JobDraft> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://remoteok.com/api")
                .header("User-Agent", "CareerPilot/0.1 (Android job search)")
                .build()
            val client = http.newBuilder().callTimeout(25, TimeUnit.SECONDS).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val text = response.body?.string().orEmpty()
                val array = json.parseToJsonElement(text) as? JsonArray ?: return@use emptyList()
                array.filterIsInstance<JsonObject>().mapNotNull { item ->
                    val position = item.str("position") ?: return@mapNotNull null
                    val url = item.str("url") ?: item.str("apply_url") ?: return@mapNotNull null
                    JobDraft(
                        title = position,
                        company = item.str("company") ?: "Unknown",
                        location = item.str("location") ?: "Remote",
                        remote = true,
                        salary = item.str("salary_min")?.let { min ->
                            val max = item.str("salary_max")
                            if (max != null) "$min - $max" else min
                        },
                        url = url,
                        description = item.str("description")?.take(3500).orEmpty(),
                        source = name,
                        tags = (item["tags"] as? JsonArray)?.joinToString(", ") {
                            it.jsonPrimitive.contentOrNull.orEmpty()
                        }.orEmpty()
                    )
                }.filter { draft ->
                    query.isBlank() || "${draft.title} ${draft.tags} ${draft.description}"
                        .contains(query, ignoreCase = true)
                }.take(limit)
            }
        }.getOrDefault(emptyList())
    }
}

class RemotiveSource(
    private val http: OkHttpClient,
    private val json: Json
) : JobSource {
    override val name = "remotive"

    override suspend fun search(query: String, limit: Int): List<JobDraft> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = java.net.URLEncoder.encode(query, "UTF-8")
            val request = Request.Builder()
                .url("https://remotive.com/api/remote-jobs?limit=$limit" +
                    if (query.isBlank()) "" else "&search=$encoded")
                .header("User-Agent", "CareerPilot/0.1 (Android job search)")
                .build()
            val client = http.newBuilder().callTimeout(25, TimeUnit.SECONDS).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val root = json.parseToJsonElement(response.body?.string().orEmpty()) as? JsonObject
                val jobs = root?.get("jobs") as? JsonArray ?: return@use emptyList()
                jobs.filterIsInstance<JsonObject>().mapNotNull { item ->
                    val title = item.str("title") ?: return@mapNotNull null
                    val url = item.str("url") ?: return@mapNotNull null
                    JobDraft(
                        title = title,
                        company = item.str("company_name") ?: "Unknown",
                        location = item.str("candidate_required_location") ?: "Remote",
                        remote = true,
                        salary = item.str("salary")?.takeIf { it.isNotBlank() },
                        url = url,
                        description = item.str("description")?.take(3500).orEmpty(),
                        source = name,
                        tags = item.str("category").orEmpty()
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

class ArbeitnowSource(
    private val http: OkHttpClient,
    private val json: Json
) : JobSource {
    override val name = "arbeitnow"

    override suspend fun search(query: String, limit: Int): List<JobDraft> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://www.arbeitnow.com/api/job-board-api")
                .header("User-Agent", "CareerPilot/0.1 (Android job search)")
                .build()
            val client = http.newBuilder().callTimeout(25, TimeUnit.SECONDS).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val root = json.parseToJsonElement(response.body?.string().orEmpty()) as? JsonObject
                val jobs = root?.get("data") as? JsonArray ?: return@use emptyList()
                jobs.filterIsInstance<JsonObject>().mapNotNull { item ->
                    val title = item.str("title") ?: return@mapNotNull null
                    val url = item.str("url") ?: return@mapNotNull null
                    val tags = (item["tags"] as? JsonArray)?.joinToString(" ") {
                        it.jsonPrimitive.contentOrNull.orEmpty()
                    }.orEmpty()
                    JobDraft(
                        title = title,
                        company = item.str("company_name") ?: "Unknown",
                        location = item.str("location") ?: "Unknown",
                        remote = item.str("remote")?.toBooleanStrictOrNull() ?: false,
                        salary = null,
                        url = url,
                        description = item.str("description")?.take(3500).orEmpty(),
                        source = name,
                        tags = tags
                    )
                }.filter { draft ->
                    query.isBlank() || "${draft.title} ${draft.tags} ${draft.description}"
                        .contains(query, ignoreCase = true)
                }.take(limit)
            }
        }.getOrDefault(emptyList())
    }
}

private fun JsonObject.str(key: String): String? =
    this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

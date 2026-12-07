package com.careerpilot.career.jobs

import com.careerpilot.career.JobScoring
import com.careerpilot.core.database.JobDao
import com.careerpilot.core.database.JobEntity
import com.careerpilot.core.database.ProfileDao
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import javax.inject.Inject
import javax.inject.Singleton

data class SearchOutcome(val found: Int, val saved: List<JobEntity>)

@Singleton
class JobSearchService @Inject constructor(
    private val sources: Set<@JvmSuppressWildcards JobSource>,
    private val jobDao: JobDao,
    private val profileDao: ProfileDao
) {
    suspend fun search(query: String, limit: Int = 8): SearchOutcome = coroutineScope {
        val perSource = (limit + sources.size).coerceAtLeast(4)
        val results = sources.map { source ->
            async { runCatching { source.search(query, perSource) }.getOrDefault(emptyList()) }
        }.awaitAll().flatten()

        // Deduplicate by normalized URL, then by title+company fingerprint.
        val seenUrls = mutableSetOf<String>()
        val seenFingerprints = mutableSetOf<String>()
        val unique = results.filter { draft ->
            val urlKey = draft.url.trim().lowercase().substringBefore('?')
            val fingerprint = "${draft.title.lowercase().trim()}|${draft.company.lowercase().trim()}"
            if (urlKey.isBlank() || !seenUrls.add(urlKey)) false else seenFingerprints.add(fingerprint)
        }

        val profile = profileDao.get()
        val scored = unique
            .map { draft -> draft to JobScoring.score(profile, draft) }
            .sortedByDescending { it.second.total }
            .take(limit)

        val saved = scored.map { (draft, score) ->
            val id = draft.url.hashCode().toString()
            val existing = jobDao.byId(id)
            val entity = JobEntity(
                id = id,
                title = draft.title.take(160),
                company = draft.company.take(120),
                location = draft.location.take(120),
                remote = draft.remote,
                salary = draft.salary,
                url = draft.url,
                description = draft.description,
                source = draft.source,
                score = score.total,
                scoreBreakdown = JsonObject(
                    score.breakdown.mapValues { JsonPrimitive(it.value) }
                ).toString(),
                status = existing?.status ?: "new",
                discoveredAt = existing?.discoveredAt ?: System.currentTimeMillis(),
                appliedAt = existing?.appliedAt,
                notes = existing?.notes
            )
            jobDao.upsert(entity)
            entity
        }
        SearchOutcome(found = unique.size, saved = saved)
    }
}

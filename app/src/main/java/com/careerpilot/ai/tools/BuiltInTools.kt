package com.careerpilot.ai.tools

import com.careerpilot.browser.BrowserController
import com.careerpilot.career.JobScoring
import com.careerpilot.career.documents.DocumentWriter
import com.careerpilot.career.jobs.JobSearchService
import com.careerpilot.core.database.DocumentEntity
import com.careerpilot.core.database.DocumentDao
import com.careerpilot.core.database.JobDao
import com.careerpilot.core.database.JobEntity
import com.careerpilot.core.database.MemoryDao
import com.careerpilot.core.database.MemoryEntity
import com.careerpilot.core.database.ProfileDao
import com.careerpilot.core.database.ApplicationEntity
import com.careerpilot.core.database.ApplicationDao
import com.careerpilot.core.database.WorkflowDao
import com.careerpilot.core.database.WorkflowEntity
import com.careerpilot.core.preferences.SettingsStore
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

private fun JsonObject.string(key: String): String =
    this[key]?.jsonPrimitive?.contentOrNull.orEmpty()

private fun JsonObject.int(key: String, fallback: Int): Int =
    this[key]?.jsonPrimitive?.intOrNull ?: fallback

private fun JsonObject.bool(key: String, fallback: Boolean): Boolean =
    this[key]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: fallback

private fun schema(block: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit): JsonObject =
    buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { block() }
    }

private fun kotlinx.serialization.json.JsonObjectBuilder.prop(
    name: String,
    type: String,
    description: String,
    required: Boolean = true
) {
    putJsonObject(name) {
        put("type", type)
        put("description", description)
    }
    if (required) {
        // required arrays are assembled by callers where needed; keep flat for brevity
    }
}

// ---------------------------------------------------------------------------
// Browser tools
// ---------------------------------------------------------------------------

@Singleton
class BrowserOpenTool @Inject constructor(
    private val browser: BrowserController
) : AgentTool {
    override val name = "browser_open"
    override val description = "Open an http(s) URL in the app's built-in browser."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.BROWSER, AgentKind.RESEARCH)
    override val parameters = schema {
        prop("url", "string", "Absolute URL to open")
    }
    override suspend fun run(args: JsonObject) = browser.open(args.string("url"))
}

@Singleton
class BrowserExtractTool @Inject constructor(
    private val browser: BrowserController
) : AgentTool {
    override val name = "browser_extract"
    override val description = "Extract the visible text, headings, links and form fields of the current page as JSON."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.BROWSER, AgentKind.RESEARCH)
    override val parameters = schema { }
    override suspend fun run(args: JsonObject) = browser.extract()
}

@Singleton
class BrowserClickTool @Inject constructor(
    private val browser: BrowserController
) : AgentTool {
    override val name = "browser_click"
    override val description = "Click a page element by CSS selector, or by visible text when no selector is known."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.BROWSER)
    override val parameters = schema {
        prop("selector", "string", "CSS selector of the element", required = false)
        prop("text", "string", "Visible text of a button or link", required = false)
    }
    override suspend fun run(args: JsonObject): String {
        val selector = args.string("selector")
        return if (selector.isNotBlank()) browser.click(selector) else browser.clickByText(args.string("text"))
    }
}

@Singleton
class BrowserTypeTool @Inject constructor(
    private val browser: BrowserController
) : AgentTool {
    override val name = "browser_type"
    override val description = "Type text into an input or textarea identified by CSS selector."
    override val permission = ToolPermission.REQUIRES_APPROVAL
    override val agents = setOf(AgentKind.BROWSER)
    override val parameters = schema {
        prop("selector", "string", "CSS selector of the field")
        prop("value", "string", "Text to enter")
    }
    override suspend fun run(args: JsonObject) =
        browser.type(args.string("selector"), args.string("value"))
}

@Singleton
class BrowserScrollTool @Inject constructor(
    private val browser: BrowserController
) : AgentTool {
    override val name = "browser_scroll"
    override val description = "Scroll the current page up or down."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.BROWSER)
    override val parameters = schema { prop("direction", "string", "up or down") }
    override suspend fun run(args: JsonObject) =
        browser.scroll(args.string("direction").ifBlank { "down" })
}

@Singleton
class BrowserWaitTool @Inject constructor(
    private val browser: BrowserController
) : AgentTool {
    override val name = "browser_wait"
    override val description = "Wait until the current page finishes loading."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.BROWSER)
    override val parameters = schema { }
    override suspend fun run(args: JsonObject) = browser.waitForPage()
}

@Singleton
class BrowserScreenshotTool @Inject constructor(
    private val browser: BrowserController,
    @Named("cacheDir") private val cacheDir: File
) : AgentTool {
    override val name = "browser_screenshot"
    override val description = "Capture the current browser viewport to a local PNG file."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.BROWSER)
    override val parameters = schema { }
    override suspend fun run(args: JsonObject) = browser.screenshot(cacheDir)
}

@Singleton
class BrowserFindFormTool @Inject constructor(
    private val browser: BrowserController
) : AgentTool {
    override val name = "browser_find_form"
    override val description = "List form fields on the current page with selectors, names and labels."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.BROWSER)
    override val parameters = schema { }
    override suspend fun run(args: JsonObject): String {
        val raw = browser.extract()
        val start = raw.indexOf("\"inputs\":")
        if (start < 0) return "{\"ok\":false,\"error\":\"No form fields detected\"}"
        val end = raw.indexOf("],", start).let { if (it < 0) raw.length else it + 1 }
        return "{\"ok\":true,\"fields\":" + raw.substring(start + 9, end) + "}"
    }
}

// ---------------------------------------------------------------------------
// Job tools
// ---------------------------------------------------------------------------

@Singleton
class SearchJobsTool @Inject constructor(
    private val search: JobSearchService
) : AgentTool {
    override val name = "search_jobs"
    override val description =
        "Search public job feeds for listings matching a query, score them against the profile and save the best matches locally."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.RESEARCH, AgentKind.AUTOMATION)
    override val parameters = schema {
        prop("query", "string", "Role keywords, e.g. 'cybersecurity intern'")
        prop("limit", "integer", "Maximum saved jobs, default 8", required = false)
    }
    override suspend fun run(args: JsonObject): String {
        val query = args.string("query")
        if (query.isBlank()) return "{\"ok\":false,\"error\":\"query is required\"}"
        val result = search.search(query, args.int("limit", 8))
        return buildJsonObject {
            put("ok", true)
            put("found", result.found)
            put("saved", result.saved.size)
            putJsonArray("jobs") {
                result.saved.forEach { job ->
                    addJsonObject {
                        put("id", job.id)
                        put("title", job.title)
                        put("company", job.company)
                        put("location", job.location)
                        put("remote", job.remote)
                        put("salary", job.salary ?: "")
                        put("url", job.url)
                        put("score", job.score)
                        put("source", job.source)
                    }
                }
            }
        }.toString()
    }
}

@Singleton
class SaveJobTool @Inject constructor(
    private val jobDao: JobDao
) : AgentTool {
    override val name = "save_job"
    override val description = "Save a job the user pasted or that was found outside the feeds."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.RESEARCH, AgentKind.AUTOMATION)
    override val parameters = schema {
        prop("title", "string", "Job title")
        prop("company", "string", "Company name")
        prop("url", "string", "Job posting URL")
        prop("location", "string", "Location", required = false)
        prop("description", "string", "Short description", required = false)
    }
    override suspend fun run(args: JsonObject): String {
        val title = args.string("title")
        val company = args.string("company")
        val url = args.string("url")
        if (title.isBlank() || company.isBlank() || url.isBlank()) {
            return "{\"ok\":false,\"error\":\"title, company and url are required\"}"
        }
        val existing = jobDao.byId(url.hashCode().toString())
        if (existing != null) return "{\"ok\":true,\"duplicate\":true,\"id\":\"${existing.id}\"}"
        val id = url.hashCode().toString()
        jobDao.upsert(
            JobEntity(
                id = id,
                title = title,
                company = company,
                location = args.string("location"),
                remote = args.bool("remote", false),
                salary = null,
                url = url,
                description = args.string("description"),
                source = "manual",
                score = 0,
                scoreBreakdown = "{}",
                status = "saved",
                discoveredAt = System.currentTimeMillis()
            )
        )
        return "{\"ok\":true,\"id\":\"$id\"}"
    }
}

@Singleton
class ListJobsTool @Inject constructor(
    private val jobDao: JobDao
) : AgentTool {
    override val name = "list_saved_jobs"
    override val description = "List the jobs already saved on this device, best match first."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.RESEARCH, AgentKind.CAREER, AgentKind.AUTOMATION)
    override val parameters = schema { prop("limit", "integer", "Max jobs", required = false) }
    override suspend fun run(args: JsonObject): String {
        val jobs = jobDao.top(args.int("limit", 10))
        return buildJsonObject {
            put("ok", true)
            putJsonArray("jobs") {
                jobs.forEach { job ->
                    addJsonObject {
                        put("id", job.id)
                        put("title", job.title)
                        put("company", job.company)
                        put("score", job.score)
                        put("status", job.status)
                        put("url", job.url)
                    }
                }
            }
        }.toString()
    }
}

// ---------------------------------------------------------------------------
// Career document tools
// ---------------------------------------------------------------------------

@Singleton
class GenerateCvTool @Inject constructor(
    private val writer: DocumentWriter,
    private val profileDao: ProfileDao,
    private val documentDao: DocumentDao
) : AgentTool {
    override val name = "generate_cv"
    override val description = "Generate a tailored plain-text CV from the stored profile for a given job."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.CAREER, AgentKind.AUTOMATION)
    override val parameters = schema {
        prop("job", "string", "Target job title and description", required = false)
    }
    override suspend fun run(args: JsonObject): String {
        val profile = profileDao.get()
            ?: return "{\"ok\":false,\"error\":\"No career profile saved yet. Ask the user to fill it in under Memory.\"}"
        val body = writer.cv(profile, args.string("job"))
        val id = UUID.randomUUID().toString()
        documentDao.insert(
            DocumentEntity(
                id = id,
                kind = "cv",
                title = "CV — ${profile.fullName.ifBlank { "CareerPilot" }}",
                body = body,
                jobId = null,
                createdAt = System.currentTimeMillis()
            )
        )
        return buildJsonObject {
            put("ok", true)
            put("documentId", id)
            put("chars", body.length)
            put("preview", body.take(600))
        }.toString()
    }
}

@Singleton
class GenerateCoverLetterTool @Inject constructor(
    private val writer: DocumentWriter,
    private val profileDao: ProfileDao,
    private val documentDao: DocumentDao
) : AgentTool {
    override val name = "generate_cover_letter"
    override val description = "Generate a cover letter for a specific job from the stored profile."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.CAREER, AgentKind.AUTOMATION)
    override val parameters = schema {
        prop("job", "string", "Target job title, company and description")
    }
    override suspend fun run(args: JsonObject): String {
        val job = args.string("job")
        if (job.isBlank()) return "{\"ok\":false,\"error\":\"job is required\"}"
        val profile = profileDao.get()
            ?: return "{\"ok\":false,\"error\":\"No career profile saved yet.\"}"
        val body = writer.coverLetter(profile, job)
        val id = UUID.randomUUID().toString()
        documentDao.insert(
            DocumentEntity(
                id = id,
                kind = "cover_letter",
                title = "Cover letter — ${job.lines().first().take(60)}",
                body = body,
                jobId = null,
                createdAt = System.currentTimeMillis()
            )
        )
        return buildJsonObject {
            put("ok", true)
            put("documentId", id)
            put("preview", body.take(600))
        }.toString()
    }
}

// ---------------------------------------------------------------------------
// Memory tools
// ---------------------------------------------------------------------------

@Singleton
class SaveMemoryTool @Inject constructor(
    private val memoryDao: MemoryDao
) : AgentTool {
    override val name = "save_memory"
    override val description = "Store a durable fact about the user's career, preferences or past decisions."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.MEMORY, AgentKind.AUTOMATION, AgentKind.CAREER)
    override val parameters = schema {
        prop("title", "string", "Short label")
        prop("content", "string", "The fact to remember")
        prop("tags", "string", "Comma separated tags", required = false)
    }
    override suspend fun run(args: JsonObject): String {
        val title = args.string("title")
        val content = args.string("content")
        if (title.isBlank() || content.isBlank()) {
            return "{\"ok\":false,\"error\":\"title and content are required\"}"
        }
        val rowId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
        memoryDao.insert(
            MemoryEntity(
                rowId = rowId,
                title = title,
                content = content,
                tags = args.string("tags"),
                kind = "fact",
                createdAt = System.currentTimeMillis().toString()
            )
        )
        return "{\"ok\":true,\"rowId\":$rowId}"
    }
}

@Singleton
class SearchMemoryTool @Inject constructor(
    private val memoryDao: MemoryDao
) : AgentTool {
    override val name = "search_memory"
    override val description = "Search long-term memory for facts relevant to the request."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.MEMORY, AgentKind.CAREER, AgentKind.RESEARCH)
    override val parameters = schema { prop("query", "string", "Keywords to search for") }
    override suspend fun run(args: JsonObject): String {
        val query = args.string("query")
        if (query.isBlank()) return "{\"ok\":false,\"error\":\"query is required\"}"
        val sanitized = query.split(Regex("\\s+")).filter { it.isNotBlank() }
            .joinToString(" OR ") { "\"${it.replace("\"", "")}\"" }
        val hits = runCatching { memoryDao.search(sanitized) }.getOrDefault(emptyList())
        return buildJsonObject {
            put("ok", true)
            putJsonArray("memories") {
                hits.forEach { memory ->
                    addJsonObject {
                        put("title", memory.title)
                        put("content", memory.content)
                        put("tags", memory.tags)
                    }
                }
            }
        }.toString()
    }
}

// ---------------------------------------------------------------------------
// Application tracking + scheduler tools
// ---------------------------------------------------------------------------

@Singleton
class TrackApplicationTool @Inject constructor(
    private val applicationDao: ApplicationDao,
    private val jobDao: JobDao
) : AgentTool {
    override val name = "track_application"
    override val description = "Record that the user applied to a job and move it to the applied stage."
    override val permission = ToolPermission.REQUIRES_APPROVAL
    override val agents = setOf(AgentKind.CAREER, AgentKind.AUTOMATION)
    override val parameters = schema {
        prop("job_id", "string", "Saved job id")
        prop("stage", "string", "applied, interviewing, offer or rejected", required = false)
    }
    override suspend fun run(args: JsonObject): String {
        val jobId = args.string("job_id")
        val job = jobDao.byId(jobId)
            ?: return "{\"ok\":false,\"error\":\"No saved job with id $jobId\"}"
        val stage = args.string("stage").ifBlank { "applied" }
        val now = System.currentTimeMillis()
        applicationDao.upsert(
            ApplicationEntity(
                id = UUID.randomUUID().toString(),
                jobId = job.id,
                jobTitle = job.title,
                company = job.company,
                stage = stage,
                createdAt = now,
                updatedAt = now,
                nextFollowUpAt = now + 7L * 24 * 60 * 60 * 1000
            )
        )
        jobDao.upsert(job.copy(status = stage, appliedAt = now))
        return "{\"ok\":true,\"stage\":\"$stage\"}"
    }
}

@Singleton
class ScheduleWorkflowTool @Inject constructor(
    private val workflowDao: WorkflowDao
) : AgentTool {
    override val name = "schedule_workflow"
    override val description =
        "Create a recurring workflow. Android's minimum reliable interval is 15 minutes; daily work uses 24 hours."
    override val permission = ToolPermission.REQUIRES_APPROVAL
    override val agents = setOf(AgentKind.SCHEDULER, AgentKind.AUTOMATION)
    override val parameters = schema {
        prop("name", "string", "Workflow name")
        prop("instruction", "string", "What the workflow should do each run")
        prop("interval_hours", "integer", "Hours between runs, minimum 1 (15 min floor applies)", required = false)
    }
    override suspend fun run(args: JsonObject): String {
        val name = args.string("name")
        val instruction = args.string("instruction")
        if (name.isBlank() || instruction.isBlank()) {
            return "{\"ok\":false,\"error\":\"name and instruction are required\"}"
        }
        val hours = args.int("interval_hours", 24).coerceAtLeast(1)
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val steps = buildJsonArray { add(instruction) }.toString()
        workflowDao.upsert(
            WorkflowEntity(
                id = id,
                name = name,
                triggerType = "schedule",
                schedule = "PT${hours}H",
                status = "active",
                stepsJson = steps,
                nextExecution = now + hours * 60L * 60 * 1000,
                createdAt = now
            )
        )
        return "{\"ok\":true,\"workflowId\":\"$id\",\"everyHours\":$hours}"
    }
}

@Singleton
class GetProfileTool @Inject constructor(
    private val profileDao: ProfileDao
) : AgentTool {
    override val name = "get_profile"
    override val description = "Read the user's stored career profile."
    override val permission = ToolPermission.SAFE
    override val agents = setOf(AgentKind.CAREER, AgentKind.RESEARCH, AgentKind.MEMORY, AgentKind.AUTOMATION)
    override val parameters = schema { }
    override suspend fun run(args: JsonObject): String {
        val profile = profileDao.get() ?: return "{\"ok\":true,\"profile\":null}"
        return buildJsonObject {
            put("ok", true)
            putJsonObject("profile") {
                put("fullName", profile.fullName)
                put("email", profile.email)
                put("location", profile.location)
                put("headline", profile.headline)
                put("skills", profile.skills)
                put("education", profile.education)
                put("experience", profile.experience)
                put("projects", profile.projects)
                put("preferredRoles", profile.preferredRoles)
                put("preferredLocations", profile.preferredLocations)
                put("employmentType", profile.employmentType)
                put("remotePreference", profile.remotePreference)
                put("salaryExpectation", profile.salaryExpectation)
            }
        }.toString()
    }
}

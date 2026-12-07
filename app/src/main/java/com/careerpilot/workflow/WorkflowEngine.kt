package com.careerpilot.workflow

import com.careerpilot.ai.prompts.Prompts
import com.careerpilot.ai.providers.ProviderRouter
import com.careerpilot.career.jobs.JobSearchService
import com.careerpilot.core.database.WorkflowDao
import com.careerpilot.core.database.WorkflowEntity
import com.careerpilot.core.database.WorkflowRunEntity
import com.careerpilot.core.models.AIMessage
import com.careerpilot.core.models.AIRequest
import com.careerpilot.core.models.TaskClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class WorkflowRunResult(
    val workflowId: String,
    val ok: Boolean,
    val log: List<String>
)

/**
 * Workflows persist the index of the last successful step, so a run interrupted by
 * the OS being killed resumes instead of restarting from scratch.
 */
@Singleton
class WorkflowEngine @Inject constructor(
    private val workflowDao: WorkflowDao,
    private val jobSearch: JobSearchService,
    private val providerRouter: ProviderRouter,
    private val notifications: NotificationCenter,
    private val json: Json
) {
    fun observeRecentRuns(): Flow<List<WorkflowRunEntity>> = workflowDao.observeRecentRuns()

    suspend fun run(workflowId: String): WorkflowRunResult = withContext(Dispatchers.IO) {
        val workflow = workflowDao.byId(workflowId)
            ?: return@withContext WorkflowRunResult(workflowId, false, listOf("Workflow not found"))
        val runId = UUID.randomUUID().toString()
        val startedAt = System.currentTimeMillis()
        val log = mutableListOf<String>()
        var completed = workflow.lastCompletedStep
        var success = true

        val steps = parseSteps(workflow.stepsJson)
        workflowDao.insertRun(runId, workflow.id, "running", startedAt, null, "")

        for (index in completed until steps.size) {
            val step = steps[index]
            val outcome = runCatching { executeStep(step) }
            val line = "step ${index + 1}: ${step.take(80)} → " +
                outcome.getOrElse { "failed: ${it.message}" }
            log += line
            if (outcome.isSuccess) {
                completed = index + 1
                workflowDao.upsert(workflow.copy(lastCompletedStep = completed))
            } else {
                success = false
                break
            }
        }

        val finishedAt = System.currentTimeMillis()
        val status = if (success && completed >= steps.size) "success" else "failed"
        workflowDao.insertRun(runId, workflow.id, status, startedAt, finishedAt, log.joinToString("\n"))
        val interval = parseIntervalMillis(workflow.schedule)
        workflowDao.upsert(
            workflow.copy(
                lastExecution = finishedAt,
                nextExecution = finishedAt + interval,
                lastCompletedStep = if (success) 0 else completed,
                retryCount = if (success) 0 else workflow.retryCount + 1
            )
        )
        if (success) {
            notifications.notify(
                title = workflow.name,
                body = "Completed ${steps.size} step(s).",
                id = workflow.id.hashCode()
            )
        } else {
            notifications.notify(
                title = "${workflow.name} needs attention",
                body = log.lastOrNull() ?: "A step failed.",
                id = workflow.id.hashCode() + 1
            )
        }
        WorkflowRunResult(workflowId, success, log)
    }

    /** Creates the ready-made starter flows offered on the Automations screen. */
    suspend fun ensureStarterFlows() {
        val existing = workflowDao.active()
        if (existing.isNotEmpty()) return
        val now = System.currentTimeMillis()
        workflowDao.upsert(
            WorkflowEntity(
                id = "starter-daily-jobs",
                name = "Daily job sweep",
                triggerType = "schedule",
                schedule = "PT24H",
                status = "active",
                stepsJson = """["job:cybersecurity intern","job:junior software engineer","notify:New matches are ready"]""",
                nextExecution = now + 24L * 60 * 60 * 1000,
                createdAt = now
            )
        )
    }

    private suspend fun executeStep(raw: String): String {
        val type = raw.substringBefore(':')
        val argument = raw.substringAfter(':', "")
        return when (type) {
            "job" -> {
                val outcome = jobSearch.search(argument.ifBlank { "software" }, 8)
                "saved ${outcome.saved.size} of ${outcome.found} listings"
            }
            "notify" -> {
                notifications.notify(
                    title = "CareerPilot",
                    body = argument.ifBlank { "Workflow step finished" },
                    id = argument.hashCode()
                )
                "notified"
            }
            "ai" -> {
                val provider = providerRouter.build(
                    com.careerpilot.core.preferences.AppSettings(),
                    TaskClass.WRITING
                ) ?: return "no provider configured"
                val response = provider.complete(
                    AIRequest(
                        model = provider.model,
                        messages = listOf(
                            AIMessage.system(Prompts.ORCHESTRATOR),
                            AIMessage.user(argument)
                        ),
                        maxTokens = 500
                    )
                ).getOrNull() ?: return "model call failed"
                response.content.take(300)
            }
            "delay" -> "skipped in local run"
            else -> "unknown step type '$type'"
        }
    }

    private fun parseSteps(jsonText: String): List<String> = runCatching {
        (json.parseToJsonElement(jsonText) as JsonArray).mapNotNull {
            it.jsonPrimitive.contentOrNull?.takeIf { step -> step.isNotBlank() }
        }
    }.getOrDefault(emptyList())

    fun parseIntervalMillis(schedule: String?): Long {
        if (schedule.isNullOrBlank()) return DAY_MILLIS
        val match = Regex("PT(\\d+)H").find(schedule) ?: return DAY_MILLIS
        val hours = match.groupValues[1].toLongOrNull() ?: 24
        return (hours * 60 * 60 * 1000).coerceAtLeast(MIN_INTERVAL_MILLIS)
    }

    companion object {
        const val MIN_INTERVAL_MILLIS = 15L * 60 * 1000
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}

package com.careerpilot.ai.orchestrator

import com.careerpilot.ai.agents.Agents
import com.careerpilot.ai.prompts.Prompts
import com.careerpilot.ai.providers.AIProvider
import com.careerpilot.ai.providers.ProviderRouter
import com.careerpilot.ai.tools.AgentKind
import com.careerpilot.ai.tools.ApprovalGate
import com.careerpilot.ai.tools.ToolPermission
import com.careerpilot.ai.tools.ToolRegistry
import com.careerpilot.core.database.ConversationDao
import com.careerpilot.core.database.ConversationEntity
import com.careerpilot.core.database.MemoryDao
import com.careerpilot.core.database.MessageDao
import com.careerpilot.core.database.MessageEntity
import com.careerpilot.core.database.ProfileDao
import com.careerpilot.core.models.AIMessage
import com.careerpilot.core.models.AIRequest
import com.careerpilot.core.models.AIResponse
import com.careerpilot.core.models.AIStreamEvent
import com.careerpilot.core.models.TaskClass
import com.careerpilot.core.models.ToolCall
import com.careerpilot.core.preferences.SettingsStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Orchestrator @Inject constructor(
    private val providerRouter: ProviderRouter,
    private val planner: Planner,
    private val registry: ToolRegistry,
    private val approvalGate: ApprovalGate,
    private val settingsStore: SettingsStore,
    private val profileDao: ProfileDao,
    private val memoryDao: MemoryDao,
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
    private val json: Json
) {
    fun run(request: String, conversationId: String): Flow<AgentEvent> = flow {
        val settings = settingsStore.settings.first()
        val limits = OrchestratorLimits(
            maxIterations = settings.maxIterations.coerceIn(1, 30),
            maxParallel = settings.performanceMode.maxParallel,
            retryAttempts = settings.retryAttempts.coerceIn(0, 4),
            toolTimeoutSeconds = settings.toolTimeoutSeconds.coerceIn(10, 180)
        )

        val provider = providerRouter.build(settings, TaskClass.PLANNING)
        if (provider == null) {
            emit(
                AgentEvent.Failed(
                    "No AI provider is configured. Add a Groq or OpenRouter API key in Settings → Providers."
                )
            )
            return@flow
        }

        val now = System.currentTimeMillis()
        conversationDao.upsert(
            ConversationEntity(
                id = conversationId,
                title = request.take(52).ifBlank { "New task" },
                createdAt = now,
                updatedAt = now
            )
        )
        messageDao.insert(
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                role = "user",
                content = request,
                createdAt = now
            )
        )
        emit(AgentEvent.Step("Request understood", StepStatus.DONE, request.take(90)))

        val profile = runCatching { profileDao.get() }.getOrNull()
        val memoryContext = memoryContext(request)
        val context = Prompts.profileContext(profile) + memoryContext

        val plan = runCatching { planner.plan(request, provider, context) }
            .getOrElse { planner.heuristicPlan(request) }
        emit(AgentEvent.Step("Plan created", StepStatus.DONE, plan.intent))

        val answers = mutableListOf<String>()
        var anyFailure = false
        val steps = plan.steps.ifEmpty { planner.heuristicPlan(request).steps }

        for ((index, step) in steps.withIndex()) {
            val agent = Agents.of(step.agent)
            emit(AgentEvent.Step(step.goal, StepStatus.RUNNING, agent.displayName))
            val result = runAgent(
                step = step,
                request = request,
                context = context,
                provider = provider,
                limits = limits,
                streaming = settings.streaming,
                emitEvent = { event -> emit(event) }
            )
            if (result.ok) {
                emit(AgentEvent.Step(step.goal, StepStatus.DONE, null))
                if (result.text.isNotBlank()) answers += result.text
            } else {
                anyFailure = true
                emit(AgentEvent.Step(step.goal, StepStatus.FAILED, result.text.take(160)))
            }

            // Persist a resumable marker per completed step so a killed process can
            // tell the user exactly where it stopped.
            messageDao.insert(
                MessageEntity(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversationId,
                    role = "system",
                    content = "step:${index + 1}/${steps.size}:${step.agent.name}:${if (result.ok) "done" else "failed"}",
                    createdAt = System.currentTimeMillis()
                )
            )
        }

        val finalText = when {
            answers.isNotEmpty() -> answers.joinToString("\n\n")
            anyFailure -> "I could not complete this task. Check Settings → Providers, then ask me to continue."
            else -> "Task finished with no actions to report."
        }

        messageDao.insert(
            MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                role = "assistant",
                content = finalText,
                createdAt = System.currentTimeMillis()
            )
        )
        conversationDao.upsert(
            ConversationEntity(
                id = conversationId,
                title = request.take(52).ifBlank { "New task" },
                createdAt = now,
                updatedAt = System.currentTimeMillis()
            )
        )
        emit(AgentEvent.Final(finalText))
        emit(AgentEvent.Completed)
    }

    private suspend fun memoryContext(request: String): String {
        val keywords = request.split(Regex("\\s+"))
            .map { it.trim { ch -> !ch.isLetterOrDigit() }.lowercase() }
            .filter { it.length > 3 }
            .distinct()
            .take(4)
        if (keywords.isEmpty()) return ""
        val query = keywords.joinToString(" OR ") { "\"${it.replace("\"", "")}\"" }
        val hits = runCatching { memoryDao.search(query, 5) }.getOrDefault(emptyList())
        if (hits.isEmpty()) return ""
        return buildString {
            appendLine("RELEVANT MEMORY:")
            hits.forEach { appendLine("- ${it.title}: ${it.content.take(200)}") }
        }
    }

    private class AgentResult(val text: String, val ok: Boolean)

    private suspend fun runAgent(
        step: PlanStep,
        request: String,
        context: String,
        provider: AIProvider,
        limits: OrchestratorLimits,
        streaming: Boolean,
        emitEvent: suspend (AgentEvent) -> Unit
    ): AgentResult {
        val agent = Agents.of(step.agent)
        val tools = registry.specsFor(step.agent)
        val messages = mutableListOf<AIMessage>(
            AIMessage.system(agent.systemPrompt),
            AIMessage.user(
                buildString {
                    appendLine(context)
                    appendLine("TASK: ${step.goal}")
                    appendLine("ORIGINAL REQUEST: $request")
                    if (tools.isNotEmpty()) {
                        appendLine("Available tools: ${tools.joinToString { it.name }}")
                    }
                    appendLine("Do the task now. Use tools when needed, then write the final answer.")
                }
            )
        )

        var iterations = 0
        var lastText = ""
        while (iterations < limits.maxIterations) {
            iterations++
            val response = callModel(provider, messages, tools, streaming, limits, emitEvent)
                ?: return AgentResult("The model did not respond. Check your connection or provider key.", false)

            if (response.toolCalls.isEmpty()) {
                lastText = response.content.trim()
                return AgentResult(lastText, true)
            }

            messages += AIMessage(
                role = "assistant",
                content = response.content.ifBlank { null },
                toolCalls = response.toolCalls
            )

            for (call in response.toolCalls) {
                val label = "Running ${call.name}"
                emitEvent(AgentEvent.Step(label, StepStatus.RUNNING))
                val output = executeTool(call, limits, emitEvent)
                messages += AIMessage.tool(call.id, call.name, output.take(6000))
                emitEvent(AgentEvent.Step(label, StepStatus.DONE, output.take(140)))
            }
        }
        return AgentResult(
            lastText.ifBlank {
                "I reached the step limit (${limits.maxIterations} iterations) before finishing. " +
                    "Tell me to continue and I will resume from here."
            },
            true
        )
    }

    private suspend fun executeTool(
        call: ToolCall,
        limits: OrchestratorLimits,
        emitEvent: suspend (AgentEvent) -> Unit
    ): String {
        if (!registry.exists(call.name)) {
            return "{\"ok\":false,\"error\":\"Tool '${call.name}' is not available\"}"
        }
        val args: JsonObject = runCatching {
            json.parseToJsonElement(call.arguments.ifBlank { "{}" }).jsonObject
        }.getOrElse {
            return "{\"ok\":false,\"error\":\"Invalid tool arguments JSON\"}"
        }

        if (registry.permissionOf(call.name) == ToolPermission.REQUIRES_APPROVAL) {
            val approvalId = UUID.randomUUID().toString()
            emitEvent(AgentEvent.Approval(approvalId, call.name, summarize(call.name, args)))
            val approved = withTimeoutOrNull(THREE_MINUTES) {
                approvalGate.await(approvalId, call.name, call.arguments)
            } ?: false
            if (!approved) {
                return "{\"ok\":false,\"error\":\"The user declined this action. Do not retry it.\"}"
            }
        }

        val executor = registry.run(call.name, args)
        val output = withTimeoutOrNull(limits.toolTimeoutSeconds * 1000L) {
            runCatching { executor(args) }.getOrElse { error ->
                "{\"ok\":false,\"error\":\"${(error.message ?: "tool failure").replace("\"", "'")}\"}"
            }
        }
        return output ?: "{\"ok\":false,\"error\":\"Tool timed out after ${limits.toolTimeoutSeconds}s\"}"
    }

    private fun summarize(tool: String, args: JsonObject): String = when (tool) {
        "browser_type" -> "Type into a page field: ${args.toString().take(160)}"
        "track_application" -> "Mark a job as applied: ${args.toString().take(160)}"
        "schedule_workflow" -> "Create a recurring workflow: ${args.toString().take(160)}"
        else -> "CareerPilot wants to run $tool with ${args.toString().take(160)}"
    }

    private suspend fun callModel(
        provider: AIProvider,
        messages: MutableList<AIMessage>,
        tools: List<com.careerpilot.core.models.ToolSpec>,
        streaming: Boolean,
        limits: OrchestratorLimits,
        emitEvent: suspend (AgentEvent) -> Unit
    ): AIResponse? {
        if (!streaming) {
            return completeWithRetry(provider, messages, tools, limits)
        }

        val builder = StringBuilder()
        var calls: List<ToolCall> = emptyList()
        var failure: String? = null
        provider.stream(
            AIRequest(
                model = provider.model,
                messages = messages.toList(),
                tools = tools,
                temperature = 0.4
            )
        ).collect { event ->
            when (event) {
                is AIStreamEvent.Delta -> {
                    builder.append(event.text)
                    emitEvent(AgentEvent.Token(event.text))
                }
                is AIStreamEvent.ToolCalls -> calls = event.calls
                is AIStreamEvent.Failure -> failure = event.message
                else -> Unit
            }
        }
        if (failure != null && builder.isEmpty() && calls.isEmpty()) {
            // Streaming failed before any content: fall back to a non-streaming call.
            return completeWithRetry(provider, messages, tools, limits)
        }
        return AIResponse(content = builder.toString(), toolCalls = calls, model = provider.model)
    }

    private suspend fun completeWithRetry(
        provider: AIProvider,
        messages: MutableList<AIMessage>,
        tools: List<com.careerpilot.core.models.ToolSpec>,
        limits: OrchestratorLimits
    ): AIResponse? {
        var attempt = 0
        while (attempt <= limits.retryAttempts) {
            val result = provider.complete(
                AIRequest(
                    model = provider.model,
                    messages = messages.toList(),
                    tools = tools,
                    temperature = 0.4
                )
            )
            if (result.isSuccess) return result.getOrNull()
            attempt++
            if (attempt > limits.retryAttempts) return null
            kotlinx.coroutines.delay(600L * attempt)
        }
        return null
    }

    companion object {
        private const val THREE_MINUTES = 3 * 60 * 1000L
    }
}

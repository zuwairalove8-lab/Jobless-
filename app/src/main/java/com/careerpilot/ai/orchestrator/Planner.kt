package com.careerpilot.ai.orchestrator

import com.careerpilot.ai.prompts.Prompts
import com.careerpilot.ai.providers.AIProvider
import com.careerpilot.ai.tools.AgentKind
import com.careerpilot.core.models.AIMessage
import com.careerpilot.core.models.AIRequest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

data class PlanStep(val agent: AgentKind, val goal: String)

data class Plan(val intent: String, val steps: List<PlanStep>)

/**
 * The planner asks the model for a compact JSON plan, then falls back to a local
 * heuristic if the model returns prose, truncated JSON or nothing at all. Planning
 * never depends on a single provider behaving perfectly.
 */
@Singleton
class Planner @Inject constructor(
    private val json: Json
) {
    suspend fun plan(
        request: String,
        provider: AIProvider,
        context: String
    ): Plan {
        val prompt = """
${Prompts.PLANNER}

PROFILE CONTEXT:
$context

USER REQUEST:
$request
        """.trimIndent()

        val response = provider.complete(
            AIRequest(
                model = provider.model,
                messages = listOf(
                    AIMessage.system(Prompts.ORCHESTRATOR),
                    AIMessage.user(prompt)
                ),
                temperature = 0.1,
                maxTokens = 350,
                jsonMode = true
            )
        ).getOrNull()

        val parsed = response?.content?.let { parse(it) }
        return parsed ?: heuristicPlan(request)
    }

    private fun parse(raw: String): Plan? = runCatching {
        val cleaned = raw.substringAfter('{', "{").substringBeforeLast('}', "}") + "}"
        val root = json.parseToJsonElement(cleaned).jsonObject
        val intent = root["intent"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val stepsArray = root["steps"] as? JsonArray ?: return@runCatching null
        val steps = stepsArray.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val agentRaw = obj["agent"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: return@mapNotNull null
            val agent = when (agentRaw) {
                "research" -> AgentKind.RESEARCH
                "career" -> AgentKind.CAREER
                "browser" -> AgentKind.BROWSER
                "automation" -> AgentKind.AUTOMATION
                "memory" -> AgentKind.MEMORY
                "scheduler" -> AgentKind.SCHEDULER
                else -> null
            } ?: return@mapNotNull null
            val goal = obj["goal"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (goal.isBlank()) null else PlanStep(agent, goal)
        }.take(4)
        if (steps.isEmpty()) null else Plan(intent.ifBlank { "Handle the request" }, steps)
    }.getOrNull()

    /** Deterministic fallback used when planning fails or the provider is down. */
    fun heuristicPlan(request: String): Plan {
        val lower = request.lowercase()
        val agents = linkedSetOf<AgentKind>()
        if (lower.contains("job") || lower.contains("vacanc") || lower.contains("hiring")) agents += AgentKind.RESEARCH
        if (lower.contains("cv") || lower.contains("resume") || lower.contains("cover letter") || lower.contains("interview")) agents += AgentKind.CAREER
        if (lower.contains("browser") || lower.contains("open ") || lower.contains("website") || lower.contains("page")) agents += AgentKind.BROWSER
        if (lower.contains("every") || lower.contains("daily") || lower.contains("schedule") || lower.contains("remind")) agents += AgentKind.SCHEDULER
        if (lower.contains("remember") || lower.contains("my profile") || lower.contains("preference")) agents += AgentKind.MEMORY
        if (agents.isEmpty()) agents += AgentKind.MEMORY
        return Plan(
            intent = "Handle: ${request.take(80)}",
            steps = agents.map { PlanStep(it, "Handle the $request part relevant to this agent") }
        )
    }
}

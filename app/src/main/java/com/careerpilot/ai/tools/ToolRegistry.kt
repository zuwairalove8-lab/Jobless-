package com.careerpilot.ai.tools

import com.careerpilot.core.models.ToolSpec
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ToolRegistry @Inject constructor(
    tools: Set<@JvmSuppressWildcards AgentTool>
) {
    private val byName: Map<String, AgentTool> = tools.associateBy { it.name }

    fun get(name: String): AgentTool? = byName[name]

    fun forAgent(agent: AgentKind): List<AgentTool> =
        byName.values.filter { agent in it.agents }.sortedBy { it.name }

    fun specsFor(agent: AgentKind): List<ToolSpec> = forAgent(agent).map { it.spec() }

    fun allNames(): List<String> = byName.keys.sorted()

    /**
     * Parses model-supplied arguments defensively. Malformed JSON never throws into
     * the loop; the tool simply receives an empty object and reports its own error.
     */
    fun run(name: String, args: JsonObject): suspend (JsonObject) -> String {
        val tool = byName[name] ?: return { _ -> "{\"ok\":false,\"error\":\"Unknown tool: $name\"}" }
        return { input -> runCatching { tool.run(input) }.getOrElse { error ->
            "{\"ok\":false,\"error\":\"${(error.message ?: "tool failure").replace("\"", "'")}\"}"
        } }
    }

    fun permissionOf(name: String): ToolPermission =
        byName[name]?.permission ?: ToolPermission.REQUIRES_APPROVAL

    fun exists(name: String): Boolean = byName.containsKey(name)
}

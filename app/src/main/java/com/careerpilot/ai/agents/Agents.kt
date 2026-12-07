package com.careerpilot.ai.agents

import com.careerpilot.ai.prompts.Prompts
import com.careerpilot.ai.tools.AgentKind

data class AgentDefinition(
    val kind: AgentKind,
    val displayName: String,
    val systemPrompt: String
)

object Agents {
    val all: List<AgentDefinition> = listOf(
        AgentDefinition(AgentKind.RESEARCH, "Research", Prompts.RESEARCH),
        AgentDefinition(AgentKind.CAREER, "Career", Prompts.CAREER),
        AgentDefinition(AgentKind.BROWSER, "Browser", Prompts.BROWSER),
        AgentDefinition(AgentKind.AUTOMATION, "Automation", Prompts.AUTOMATION),
        AgentDefinition(AgentKind.MEMORY, "Memory", Prompts.MEMORY),
        AgentDefinition(AgentKind.SCHEDULER, "Scheduler", Prompts.SCHEDULER)
    )

    fun of(kind: AgentKind): AgentDefinition =
        all.firstOrNull { it.kind == kind }
            ?: AgentDefinition(kind, kind.name.lowercase().replaceFirstChar { it.uppercase() }, Prompts.ORCHESTRATOR)
}

package com.careerpilot.ai.routing

import com.careerpilot.core.models.ProviderType
import com.careerpilot.core.models.TaskClass
import com.careerpilot.core.preferences.AppSettings

/**
 * Routing is driven by the shape of the task, not by random switching.
 * Each provider keeps its own configured default; the router only picks a
 * cheaper/faster model where that is clearly appropriate.
 */
object ModelRouter {

    fun route(settings: AppSettings, task: TaskClass): String = when (settings.activeProvider) {
        ProviderType.GROQ -> when (task) {
            TaskClass.CONVERSATION,
            TaskClass.EXTRACTION -> FAST_GROQ
            else -> settings.groqModel
        }
        ProviderType.OPENROUTER -> settings.openRouterModel
        ProviderType.CUSTOM -> settings.customModel.ifBlank { settings.openRouterModel }
    }

    fun choose(settings: AppSettings, tasks: List<TaskClass>): String {
        // The strongest requirement wins: planning/writing/tool-calling need the
        // configured workhorse model even if part of the request is small talk.
        val priority = listOf(
            TaskClass.PLANNING,
            TaskClass.TOOL_CALLING,
            TaskClass.WRITING,
            TaskClass.VISION,
            TaskClass.EXTRACTION,
            TaskClass.CONVERSATION
        )
        val strongest = priority.firstOrNull { it in tasks } ?: TaskClass.CONVERSATION
        return route(settings, strongest)
    }

    fun classifyRequest(text: String): List<TaskClass> {
        val lower = text.lowercase()
        val classes = mutableListOf<TaskClass>()
        if (lower.length < 90 && !lower.contains("job") && !lower.contains("cv")) {
            classes += TaskClass.CONVERSATION
        }
        if (listOf("find", "search", "jobs", "vacanc", "opportunit").any { lower.contains(it) }) {
            classes += TaskClass.EXTRACTION
        }
        if (listOf("plan", "workflow", "every morning", "schedule", "automat", "each day").any {
                lower.contains(it)
            }
        ) {
            classes += TaskClass.PLANNING
        }
        if (listOf("cv", "resume", "cover letter", "write", "draft", "email").any {
                lower.contains(it)
            }
        ) {
            classes += TaskClass.WRITING
        }
        if (classes.isEmpty()) classes += TaskClass.TOOL_CALLING
        return classes.distinct()
    }

    const val FAST_GROQ = "llama-3.1-8b-instant"
}

package com.careerpilot.ai

import com.careerpilot.ai.routing.ModelRouter
import com.careerpilot.core.models.ProviderType
import com.careerpilot.core.models.TaskClass
import com.careerpilot.core.preferences.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelRouterTest {

    private val settings = AppSettings(
        activeProvider = ProviderType.GROQ,
        groqModel = "llama-3.3-70b-versatile",
        openRouterModel = "meta-llama/llama-3.3-70b-instruct"
    )

    @Test
    fun `simple conversation uses the fast model`() {
        assertEquals(
            ModelRouter.FAST_GROQ,
            ModelRouter.route(settings, TaskClass.CONVERSATION)
        )
    }

    @Test
    fun `planning uses the configured workhorse model`() {
        assertEquals(
            "llama-3.3-70b-versatile",
            ModelRouter.route(settings, TaskClass.PLANNING)
        )
    }

    @Test
    fun `strongest requirement wins when several apply`() {
        val model = ModelRouter.choose(
            settings,
            listOf(TaskClass.CONVERSATION, TaskClass.WRITING)
        )
        assertEquals("llama-3.3-70b-versatile", model)
    }

    @Test
    fun `openrouter keeps the configured model`() {
        val routed = ModelRouter.route(
            settings.copy(activeProvider = ProviderType.OPENROUTER),
            TaskClass.CONVERSATION
        )
        assertEquals("meta-llama/llama-3.3-70b-instruct", routed)
    }

    @Test
    fun `request classification detects job searches`() {
        val classes = ModelRouter.classifyRequest("find cybersecurity jobs for beginners")
        assertTrue(classes.contains(TaskClass.EXTRACTION))
    }
}

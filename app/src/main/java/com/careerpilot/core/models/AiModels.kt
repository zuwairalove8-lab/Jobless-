package com.careerpilot.core.models

/** Provider families supported by the provider router. */
enum class ProviderType { GROQ, OPENROUTER, CUSTOM }

/** Capabilities are detected per model, never assumed from the provider. */
data class ModelCapabilities(
    val tools: Boolean = false,
    val json: Boolean = false,
    val vision: Boolean = false,
    val streaming: Boolean = true
)

data class AIModel(
    val id: String,
    val provider: ProviderType,
    val label: String = id,
    val capabilities: ModelCapabilities = ModelCapabilities()
)

data class ProviderConfig(
    val type: ProviderType,
    val label: String,
    val baseUrl: String,
    val model: String,
    val enabled: Boolean = true,
    val hasKey: Boolean = false
)

/** Task classes used by the model router. */
enum class TaskClass {
    CONVERSATION,
    EXTRACTION,
    PLANNING,
    WRITING,
    VISION,
    TOOL_CALLING
}

data class TokenUsage(val prompt: Int = 0, val completion: Int = 0) {
    val total: Int get() = prompt + completion
}

data class AIRequest(
    val model: String,
    val messages: List<AIMessage>,
    val tools: List<ToolSpec> = emptyList(),
    val temperature: Double = 0.5,
    val maxTokens: Int = 1400,
    val jsonMode: Boolean = false
)

data class AIMessage(
    val role: String,
    val content: String? = null,
    val name: String? = null,
    val toolCallId: String? = null,
    val toolCalls: List<ToolCall> = emptyList()
) {
    companion object {
        fun system(text: String) = AIMessage(role = "system", content = text)
        fun user(text: String) = AIMessage(role = "user", content = text)
        fun assistant(text: String) = AIMessage(role = "assistant", content = text)
        fun tool(callId: String, name: String, text: String) =
            AIMessage(role = "tool", content = text, name = name, toolCallId = callId)
    }
}

data class ToolCall(val id: String, val name: String, val arguments: String)

data class ToolSpec(
    val name: String,
    val description: String,
    val parameters: String // JSON schema object, serialized
)

data class AIResponse(
    val content: String,
    val toolCalls: List<ToolCall> = emptyList(),
    val usage: TokenUsage = TokenUsage(),
    val model: String = ""
)

sealed interface AIStreamEvent {
    data class Delta(val text: String) : AIStreamEvent
    data class ToolCalls(val calls: List<ToolCall>) : AIStreamEvent
    data class Usage(val usage: TokenUsage) : AIStreamEvent
    data object Done : AIStreamEvent
    data class Failure(val message: String, val retryable: Boolean) : AIStreamEvent
}

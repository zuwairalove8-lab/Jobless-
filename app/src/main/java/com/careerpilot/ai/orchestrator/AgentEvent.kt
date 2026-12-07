package com.careerpilot.ai.orchestrator

enum class StepStatus { PENDING, RUNNING, DONE, FAILED, WAITING_APPROVAL }

data class ExecutionStep(
    val label: String,
    val status: StepStatus,
    val detail: String? = null
)

sealed interface AgentEvent {
    data class Step(val label: String, val status: StepStatus, val detail: String? = null) : AgentEvent
    data class Token(val text: String) : AgentEvent
    data class Final(val text: String) : AgentEvent
    data class Approval(val id: String, val tool: String, val summary: String) : AgentEvent
    data class Failed(val message: String) : AgentEvent
    data object Completed : AgentEvent
}

data class OrchestratorLimits(
    val maxIterations: Int = 12,
    val maxParallel: Int = 3,
    val retryAttempts: Int = 2,
    val toolTimeoutSeconds: Int = 45
)

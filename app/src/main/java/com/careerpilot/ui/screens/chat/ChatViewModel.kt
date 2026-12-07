package com.careerpilot.ui.screens.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careerpilot.ai.orchestrator.AgentEvent
import com.careerpilot.ai.orchestrator.ExecutionStep
import com.careerpilot.ai.orchestrator.Orchestrator
import com.careerpilot.ai.orchestrator.StepStatus
import com.careerpilot.ai.tools.ApprovalGate
import com.careerpilot.ai.providers.ProviderRouter
import com.careerpilot.core.preferences.SettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class ChatBubble(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val content: String
)

data class ApprovalPrompt(val id: String, val tool: String, val summary: String)

data class ChatUiState(
    val bubbles: List<ChatBubble> = emptyList(),
    val streaming: String = "",
    val steps: List<ExecutionStep> = emptyList(),
    val busy: Boolean = false,
    val approval: ApprovalPrompt? = null,
    val providerLabel: String = "",
    val error: String? = null,
    val iterations: Int = 0
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val orchestrator: Orchestrator,
    private val approvalGate: ApprovalGate,
    private val providerRouter: ProviderRouter,
    private val settingsStore: SettingsStore
) : ViewModel() {

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private val conversationId = UUID.randomUUID().toString()
    private var job: Job? = null

    init {
        viewModelScope.launch {
            val settings = settingsStore.settings.first()
            val type = settings.activeProvider
            val configured = providerRouter.hasCredentials(type)
            _state.update {
                it.copy(
                    providerLabel = if (configured) {
                        "${type.name.lowercase().replaceFirstChar { c -> c.uppercase() }} · ${settings.groqModel.take(24)}"
                    } else {
                        "No API key"
                    }
                )
            }
        }
    }

    fun send(text: String) {
        val prompt = text.trim()
        if (prompt.isEmpty() || _state.value.busy) return
        _state.update {
            it.copy(
                bubbles = it.bubbles + ChatBubble(role = "user", content = prompt),
                streaming = "",
                steps = emptyList(),
                busy = true,
                error = null,
                iterations = 0
            )
        }
        job = viewModelScope.launch {
            var iterations = 0
            orchestrator.run(prompt, conversationId).collect { event ->
                when (event) {
                    is AgentEvent.Step -> _state.update { state ->
                        iterations += 1
                        val updated = state.steps.toMutableList()
                        val index = updated.indexOfFirst { it.label == event.label }
                        val step = ExecutionStep(event.label, event.status, event.detail)
                        if (index >= 0) updated[index] = step else updated.add(step)
                        state.copy(steps = updated.takeLast(9), iterations = iterations)
                    }
                    is AgentEvent.Token -> _state.update { it.copy(streaming = it.streaming + event.text) }
                    is AgentEvent.Final -> _state.update {
                        it.copy(
                            bubbles = it.bubbles + ChatBubble(role = "assistant", content = event.text),
                            streaming = ""
                        )
                    }
                    is AgentEvent.Approval -> _state.update {
                        it.copy(
                            approval = ApprovalPrompt(event.id, event.tool, event.summary),
                            busy = false
                        )
                    }
                    is AgentEvent.Failed -> _state.update {
                        it.copy(error = event.message, busy = false, streaming = "")
                    }
                    AgentEvent.Completed -> _state.update { it.copy(busy = false, streaming = "") }
                }
            }
        }
    }

    fun resolveApproval(approved: Boolean) {
        val prompt = _state.value.approval ?: return
        approvalGate.resolve(prompt.id, approved)
        _state.update {
            it.copy(
                approval = null,
                busy = true,
                bubbles = it.bubbles + ChatBubble(
                    role = "system",
                    content = if (approved) "Approved: ${prompt.tool}" else "Declined: ${prompt.tool}"
                )
            )
        }
    }

    fun stop() {
        job?.cancel()
        approvalGate.hasPending()
        _state.update { it.copy(busy = false, streaming = "", approval = null) }
    }

    override fun onCleared() {
        job?.cancel()
        super.onCleared()
    }
}

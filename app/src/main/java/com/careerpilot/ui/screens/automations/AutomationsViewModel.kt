package com.careerpilot.ui.screens.automations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careerpilot.core.database.WorkflowDao
import com.careerpilot.core.database.WorkflowEntity
import com.careerpilot.core.database.WorkflowRunEntity
import com.careerpilot.workflow.TaskScheduler
import com.careerpilot.workflow.WorkflowEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import java.util.UUID
import javax.inject.Inject

data class AutomationsUiState(
    val name: String = "",
    val instruction: String = "",
    val intervalHours: Int = 24,
    val running: Boolean = false,
    val message: String? = null,
    val lastLog: List<String> = emptyList()
)

@HiltViewModel
class AutomationsViewModel @Inject constructor(
    private val workflowDao: WorkflowDao,
    private val engine: WorkflowEngine,
    private val scheduler: TaskScheduler
) : ViewModel() {

    val workflows: StateFlow<List<WorkflowEntity>> = workflowDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val runs: StateFlow<List<WorkflowRunEntity>> = engine.observeRecentRuns()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _ui = MutableStateFlow(AutomationsUiState())
    val ui: StateFlow<AutomationsUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch { runCatching { engine.ensureStarterFlows() } }
        scheduler.ensureScheduled()
    }

    fun setName(value: String) = _ui.update { it.copy(name = value) }
    fun setInstruction(value: String) = _ui.update { it.copy(instruction = value) }
    fun setInterval(hours: Int) = _ui.update { it.copy(intervalHours = hours.coerceIn(1, 168)) }

    fun create() {
        val state = _ui.value
        if (state.name.isBlank() || state.instruction.isBlank()) {
            _ui.update { it.copy(message = "Give the flow a name and an instruction.") }
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val steps = buildJsonArray {
                add("ai:${state.instruction}")
                add("notify:${state.name} finished")
            }.toString()
            workflowDao.upsert(
                WorkflowEntity(
                    id = UUID.randomUUID().toString(),
                    name = state.name.trim(),
                    triggerType = "schedule",
                    schedule = "PT${state.intervalHours}H",
                    status = "active",
                    stepsJson = steps,
                    nextExecution = now + state.intervalHours * 60L * 60 * 1000,
                    createdAt = now
                )
            )
            scheduler.ensureScheduled()
            _ui.update {
                it.copy(
                    name = "",
                    instruction = "",
                    message = "Flow created and scheduled every ${state.intervalHours}h."
                )
            }
        }
    }

    fun toggle(workflow: WorkflowEntity) {
        viewModelScope.launch {
            val next = if (workflow.status == "active") "paused" else "active"
            workflowDao.upsert(workflow.copy(status = next))
        }
    }

    fun runNow(workflow: WorkflowEntity) {
        _ui.update { it.copy(running = true, message = "Running ${workflow.name}…", lastLog = emptyList()) }
        viewModelScope.launch {
            val result = runCatching { engine.run(workflow.id) }
            _ui.update {
                it.copy(
                    running = false,
                    message = if (result.isSuccess) {
                        if (result.getOrNull()?.ok == true) "Completed." else "Finished with errors."
                    } else "Run failed: ${result.exceptionOrNull()?.message}",
                    lastLog = result.getOrNull()?.log ?: emptyList()
                )
            }
        }
    }

    fun delete(workflow: WorkflowEntity) {
        viewModelScope.launch { workflowDao.delete(workflow.id) }
    }

    fun dismissMessage() = _ui.update { it.copy(message = null) }
}

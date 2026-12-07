package com.careerpilot.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careerpilot.ai.providers.ProviderRouter
import com.careerpilot.core.models.ProviderType
import com.careerpilot.core.preferences.AppSettings
import com.careerpilot.core.preferences.PerformanceMode
import com.careerpilot.core.preferences.SettingsStore
import com.careerpilot.core.security.SecureCredentialStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ConnectionState {
    data object Idle : ConnectionState
    data object Checking : ConnectionState
    data class Ok(val latencyMs: Long) : ConnectionState
    data class Failed(val message: String) : ConnectionState
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsStore: SettingsStore,
    private val credentials: SecureCredentialStore,
    private val providerRouter: ProviderRouter
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _keys = MutableStateFlow(
        ProviderType.entries.associateWith { credentials.hasApiKey(it.name) }
    )
    val keys: StateFlow<Map<ProviderType, Boolean>> = _keys.asStateFlow()

    private val _connection = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val connection: StateFlow<ConnectionState> = _connection.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    fun saveKey(type: ProviderType, key: String) {
        if (key.isBlank()) {
            _toast.value = "Paste a key first."
            return
        }
        credentials.setApiKey(type.name, key)
        refreshKeys()
        _toast.value = "${type.name.lowercase().replaceFirstChar { it.uppercase() }} key saved in the Keystore."
    }

    fun clearKey(type: ProviderType) {
        credentials.clear(type.name)
        refreshKeys()
        _toast.value = "Key removed."
    }

    private fun refreshKeys() {
        _keys.value = ProviderType.entries.associateWith { credentials.hasApiKey(it.name) }
    }

    fun selectProvider(type: ProviderType) {
        viewModelScope.launch { settingsStore.setProvider(type) }
    }

    fun saveModels(groq: String, openRouter: String, customUrl: String, customModel: String) {
        viewModelScope.launch {
            if (groq.isNotBlank()) settingsStore.setGroqModel(groq.trim())
            if (openRouter.isNotBlank()) settingsStore.setOpenRouterModel(openRouter.trim())
            settingsStore.setCustom(customUrl.trim(), customModel.trim())
            _toast.value = "Models updated."
        }
    }

    fun setPerformance(mode: PerformanceMode) {
        viewModelScope.launch { settingsStore.setPerformanceMode(mode) }
    }

    fun setLimits(iterations: Int, timeout: Int, retries: Int) {
        viewModelScope.launch { settingsStore.setLimits(iterations, timeout, retries) }
    }

    fun setApprovedDomainsOnly(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setApprovedDomainsOnly(enabled) }
    }

    fun setBrowserSafeMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setBrowserSafeMode(enabled) }
    }

    fun setStreaming(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setStreaming(enabled) }
    }

    fun setConfirmSubmissions(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setConfirmSubmissions(enabled) }
    }

    fun test(type: ProviderType) {
        viewModelScope.launch {
            _connection.value = ConnectionState.Checking
            val started = System.currentTimeMillis()
            val healthy = runCatching { providerRouter.health(type) }.getOrDefault(false)
            _connection.value = if (healthy) {
                ConnectionState.Ok(System.currentTimeMillis() - started)
            } else {
                ConnectionState.Failed("Could not reach $type. Check the key and your connection.")
            }
        }
    }

    fun dismissToast() {
        _toast.value = null
    }

    fun resetConnection() {
        _connection.value = ConnectionState.Idle
    }
}

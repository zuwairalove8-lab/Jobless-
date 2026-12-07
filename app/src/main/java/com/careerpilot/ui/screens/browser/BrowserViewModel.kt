package com.careerpilot.ui.screens.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.careerpilot.browser.BrowserController
import com.careerpilot.core.preferences.SettingsStore
import com.careerpilot.core.security.SecureCredentialStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Named

data class BrowserUiState(
    val url: String = "https://remoteok.com",
    val title: String = "New tab",
    val busy: Boolean = false,
    val output: String = "",
    val highPerformance: Boolean = false
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    val controller: BrowserController,
    private val settingsStore: SettingsStore,
    private val credentials: SecureCredentialStore,
    @Named("cacheDir") private val cacheDir: File
) : ViewModel() {

    private val _ui = MutableStateFlow(BrowserUiState())
    val ui: StateFlow<BrowserUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = settingsStore.settings.first()
            _ui.update { it.copy(highPerformance = settings.performanceMode.name == "HIGH") }
        }
    }

    fun onUrlChanged(value: String) = _ui.update { it.copy(url = value) }

    fun onPageLoaded(url: String, title: String?) {
        _ui.update { it.copy(url = url, title = title ?: it.title) }
    }

    fun navigate() {
        val target = _ui.value.url
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = controller.open(target)
            _ui.update { it.copy(busy = false, output = result) }
        }
    }

    fun back() = run("Back") { controller.back() }
    fun forward() = run("Forward") { controller.forward() }
    fun extract() = run("Extracted page") { controller.extract() }
    fun screenshot() = run("Screenshot") { controller.screenshot(cacheDir) }
    fun scrollDown() = run("Scroll") { controller.scroll("down") }

    private fun run(label: String, block: suspend () -> String) {
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = runCatching { block() }
                .getOrElse { "{\"ok\":false,\"error\":\"${it.message ?: "failed"}\"}" }
            _ui.update { it.copy(busy = false, output = "$label: ${result.take(1200)}") }
        }
    }

    fun providerReady(): Boolean {
        return credentials.hasApiKey(
            runCatching { com.careerpilot.core.models.ProviderType.GROQ.name }.getOrDefault("GROQ")
        ) || credentials.hasApiKey(com.careerpilot.core.models.ProviderType.OPENROUTER.name)
    }
}

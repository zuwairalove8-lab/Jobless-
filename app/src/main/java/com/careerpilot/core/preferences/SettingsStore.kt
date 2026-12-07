package com.careerpilot.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.careerpilot.core.models.ProviderType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "careerpilot_settings")

enum class PerformanceMode(val label: String) {
    AUTO("Auto (recommended)"),
    LOW_RAM("Low RAM"),
    BALANCED("Balanced"),
    HIGH("High performance");

    /** How many concurrent specialist agents may run. */
    val maxParallel: Int
        get() = when (this) {
            LOW_RAM -> 1
            BALANCED -> 2
            HIGH -> 3
            AUTO -> 3
        }
}

data class AppSettings(
    val activeProvider: ProviderType = ProviderType.GROQ,
    val groqModel: String = "llama-3.3-70b-versatile",
    val openRouterModel: String = "meta-llama/llama-3.3-70b-instruct",
    val customBaseUrl: String = "",
    val customModel: String = "",
    val performanceMode: PerformanceMode = PerformanceMode.AUTO,
    val maxIterations: Int = 12,
    val toolTimeoutSeconds: Int = 45,
    val retryAttempts: Int = 2,
    val approvedDomainsOnly: Boolean = false,
    val browserSafeMode: Boolean = true,
    val streaming: Boolean = true,
    val confirmSubmissions: Boolean = true
)

@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val provider = stringPreferencesKey("provider")
        val groqModel = stringPreferencesKey("groq_model")
        val openRouterModel = stringPreferencesKey("openrouter_model")
        val customBaseUrl = stringPreferencesKey("custom_base_url")
        val customModel = stringPreferencesKey("custom_model")
        val performance = stringPreferencesKey("performance_mode")
        val maxIterations = intPreferencesKey("max_iterations")
        val toolTimeout = intPreferencesKey("tool_timeout")
        val retryAttempts = intPreferencesKey("retry_attempts")
        val approvedDomainsOnly = booleanPreferencesKey("approved_domains_only")
        val browserSafeMode = booleanPreferencesKey("browser_safe_mode")
        val streaming = booleanPreferencesKey("streaming")
        val confirmSubmissions = booleanPreferencesKey("confirm_submissions")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            activeProvider = runCatching {
                ProviderType.valueOf(p[Keys.provider] ?: ProviderType.GROQ.name)
            }.getOrDefault(ProviderType.GROQ),
            groqModel = p[Keys.groqModel] ?: "llama-3.3-70b-versatile",
            openRouterModel = p[Keys.openRouterModel] ?: "meta-llama/llama-3.3-70b-instruct",
            customBaseUrl = p[Keys.customBaseUrl] ?: "",
            customModel = p[Keys.customModel] ?: "",
            performanceMode = runCatching {
                PerformanceMode.valueOf(p[Keys.performance] ?: PerformanceMode.AUTO.name)
            }.getOrDefault(PerformanceMode.AUTO),
            maxIterations = p[Keys.maxIterations] ?: 12,
            toolTimeoutSeconds = p[Keys.toolTimeout] ?: 45,
            retryAttempts = p[Keys.retryAttempts] ?: 2,
            approvedDomainsOnly = p[Keys.approvedDomainsOnly] ?: false,
            browserSafeMode = p[Keys.browserSafeMode] ?: true,
            streaming = p[Keys.streaming] ?: true,
            confirmSubmissions = p[Keys.confirmSubmissions] ?: true
        )
    }

    suspend fun setProvider(type: ProviderType) = edit { it[Keys.provider] = type.name }
    suspend fun setGroqModel(model: String) = edit { it[Keys.groqModel] = model }
    suspend fun setOpenRouterModel(model: String) = edit { it[Keys.openRouterModel] = model }
    suspend fun setCustom(baseUrl: String, model: String) = edit {
        it[Keys.customBaseUrl] = baseUrl
        it[Keys.customModel] = model
    }
    suspend fun setPerformanceMode(mode: PerformanceMode) = edit { it[Keys.performance] = mode.name }
    suspend fun setLimits(iterations: Int, timeoutSeconds: Int, retries: Int) = edit {
        it[Keys.maxIterations] = iterations
        it[Keys.toolTimeout] = timeoutSeconds
        it[Keys.retryAttempts] = retries
    }
    suspend fun setApprovedDomainsOnly(enabled: Boolean) = edit { it[Keys.approvedDomainsOnly] = enabled }
    suspend fun setBrowserSafeMode(enabled: Boolean) = edit { it[Keys.browserSafeMode] = enabled }
    suspend fun setStreaming(enabled: Boolean) = edit { it[Keys.streaming] = enabled }
    suspend fun setConfirmSubmissions(enabled: Boolean) = edit { it[Keys.confirmSubmissions] = enabled }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}

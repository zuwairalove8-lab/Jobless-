package com.careerpilot.ai.providers

import com.careerpilot.core.models.ProviderType
import com.careerpilot.core.models.TaskClass
import com.careerpilot.core.preferences.AppSettings
import com.careerpilot.core.preferences.SettingsStore
import com.careerpilot.core.security.SecureCredentialStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProviderRouter @Inject constructor(
    private val baseHttp: OkHttpClient,
    private val json: Json,
    private val credentials: SecureCredentialStore,
    private val settingsStore: SettingsStore
) {
    private val http: OkHttpClient = baseHttp.newBuilder()
        .callTimeout(120, TimeUnit.SECONDS)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    /** Builds the configured provider, or null when no key is available. */
    suspend fun active(): AIProvider? = activeWithModel(null)

    suspend fun activeWithModel(task: TaskClass?): AIProvider? {
        val settings = settingsStore.settings.first()
        return build(settings, task)
    }

    fun build(settings: AppSettings, task: TaskClass?): AIProvider? {
        val type = settings.activeProvider
        val key = credentials.apiKey(type.name)
        val model = if (task == null) {
            com.careerpilot.ai.routing.ModelRouter.route(settings, TaskClass.CONVERSATION)
        } else {
            com.careerpilot.ai.routing.ModelRouter.route(settings, task)
        }
        return when (type) {
            ProviderType.GROQ -> key?.let { GroqProvider(http, json, it, model) }
            ProviderType.OPENROUTER -> key?.let { OpenRouterProvider(http, json, it, model) }
            ProviderType.CUSTOM -> {
                if (settings.customBaseUrl.isBlank() || settings.customModel.isBlank()) null
                else CustomOpenAIProvider(
                    http = http,
                    json = json,
                    apiKey = key.orEmpty(),
                    model = settings.customModel,
                    baseUrl = settings.customBaseUrl
                )
            }
        }
    }

    fun hasCredentials(type: ProviderType): Boolean = credentials.hasApiKey(type.name)

    suspend fun health(type: ProviderType): Boolean {
        val settings = settingsStore.settings.first()
        val provider = build(settings.copy(activeProvider = type), null) ?: return false
        return provider.healthCheck()
    }
}

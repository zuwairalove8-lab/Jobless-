package com.careerpilot.ai.providers

import com.careerpilot.core.models.AIModel
import com.careerpilot.core.models.AIRequest
import com.careerpilot.core.models.AIResponse
import com.careerpilot.core.models.AIStreamEvent
import com.careerpilot.core.models.ProviderType
import com.careerpilot.core.models.TokenUsage
import com.careerpilot.core.models.ToolCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Every supported provider (Groq, OpenRouter, custom OpenAI-compatible endpoint)
 * speaks the same chat-completions protocol, so the request/response shape lives
 * in one place and only base URL, headers and model differ.
 */
open class OpenAICompatibleProvider(
    private val http: OkHttpClient,
    private val json: Json,
    override val type: ProviderType,
    private val baseUrl: String,
    private val apiKey: String,
    override val model: String,
    private val extraHeaders: Map<String, String> = emptyMap(),
    private val referer: String? = null,
    private val title: String = "CareerPilot AI"
) : AIProvider {

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun complete(request: AIRequest): Result<AIResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = buildBody(request, stream = false)
                val response = execute("/chat/completions", body)
                parseCompletion(response)
            }
        }

    override fun stream(request: AIRequest): Flow<AIStreamEvent> = flow {
        val result = withContext(Dispatchers.IO) {
            runCatching { executeStreaming("/chat/completions", buildBody(request, stream = true)) }
        }
        result.onFailure { error ->
            val message = error.message ?: "Request failed"
            emit(
                AIStreamEvent.Failure(
                    message = message,
                    retryable = (error as? ProviderException)?.retryable ?: (error is IOException)
                )
            )
        }
        val body = result.getOrNull() ?: return@flow
        body.use { responseBody ->
            val source = responseBody.source()
            val accumulated = StringBuilder()
            val toolBuilders = linkedMapOf<Int, ToolCallBuilder>()
            var usage: TokenUsage? = null
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (line.isBlank()) continue
                if (!line.startsWith("data:")) continue
                val payload = line.removePrefix("data:").trim()
                if (payload == "[DONE]") break
                val chunk = runCatching { json.parseToJsonElement(payload).jsonObject }.getOrNull() ?: continue
                parseUsage(chunk)?.let { usage = it }
                val choice = chunk["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: continue
                val delta = choice["delta"]?.jsonObject
                val text = delta?.get("content")?.jsonPrimitive?.contentOrNull
                if (!text.isNullOrEmpty()) {
                    accumulated.append(text)
                    emit(AIStreamEvent.Delta(text))
                }
                delta?.get("tool_calls")?.jsonArray?.forEach { element ->
                    val call = element.jsonObject
                    val index = call["index"]?.jsonPrimitive?.int ?: 0
                    val builder = toolBuilders.getOrPut(index) { ToolCallBuilder() }
                    call["id"]?.jsonPrimitive?.contentOrNull?.let { builder.id = it }
                    val fn = call["function"]?.jsonObject
                    fn?.get("name")?.jsonPrimitive?.contentOrNull?.let { builder.name = it }
                    fn?.get("arguments")?.jsonPrimitive?.contentOrNull?.let { builder.arguments.append(it) }
                }
            }
            if (toolBuilders.isNotEmpty()) {
                val calls = toolBuilders.entries.sortedBy { it.key }.map { entry ->
                    ToolCall(
                        id = entry.value.id.ifBlank { "call_${entry.key}" },
                        name = entry.value.name,
                        arguments = entry.value.arguments.toString().ifBlank { "{}" }
                    )
                }
                emit(AIStreamEvent.ToolCalls(calls))
            }
            usage?.let { emit(AIStreamEvent.Usage(it)) }
            emit(AIStreamEvent.Done)
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun getModels(): List<AIModel> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(baseUrl.trimEnd('/') + "/models")
                .applyAuth()
                .get()
                .build()
            http.newBuilder().readTimeout(20, TimeUnit.SECONDS).build()
                .newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use emptyList()
                    val root = json.parseToJsonElement(response.body?.string().orEmpty()).jsonObject
                    root["data"]?.jsonArray?.mapNotNull { element ->
                        val id = element.jsonObject["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        AIModel(id = id, provider = type, label = id)
                    } ?: emptyList()
                }
        }.getOrDefault(emptyList())
    }

    override suspend fun healthCheck(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(baseUrl.trimEnd('/') + "/models")
                .applyAuth()
                .get()
                .build()
            http.newBuilder().callTimeout(12, TimeUnit.SECONDS).build()
                .newCall(request).execute().use { it.isSuccessful || it.code == 429 }
        }.getOrDefault(false)
    }

    private fun Request.Builder.applyAuth(): Request.Builder = apply {
        header("Authorization", "Bearer $apiKey")
        header("Content-Type", "application/json")
        extraHeaders.forEach { (key, value) -> header(key, value) }
        referer?.let { header("HTTP-Referer", it) }
        header("X-Title", title)
    }

    private fun buildBody(request: AIRequest, stream: Boolean): String {
        val payload = buildJsonObject {
            put("model", request.model)
            put("temperature", request.temperature)
            put("max_tokens", request.maxTokens)
            put("stream", stream)
            if (request.jsonMode) {
                putJsonObject("response_format") { put("type", "json_object") }
            }
            putJsonArray("messages") {
                request.messages.forEach { message ->
                    addJsonObject {
                        put("role", message.role)
                        message.content?.let { put("content", it) }
                        message.name?.let { put("name", it) }
                        message.toolCallId?.let { put("tool_call_id", it) }
                        if (message.toolCalls.isNotEmpty()) {
                            putJsonArray("tool_calls") {
                                message.toolCalls.forEach { call ->
                                    addJsonObject {
                                        put("id", call.id)
                                        put("type", "function")
                                        putJsonObject("function") {
                                            put("name", call.name)
                                            put("arguments", call.arguments)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (request.tools.isNotEmpty()) {
                putJsonArray("tools") {
                    request.tools.forEach { tool ->
                        addJsonObject {
                            put("type", "function")
                            putJsonObject("function") {
                                put("name", tool.name)
                                put("description", tool.description)
                                put("parameters", json.parseToJsonElement(tool.parameters))
                            }
                        }
                    }
                }
                put("tool_choice", "auto")
            }
        }
        return payload.toString()
    }

    private fun execute(path: String, body: String): JsonObject {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .applyAuth()
            .post(body.toRequestBody(mediaType))
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw toProviderException(response.code, text)
            return json.parseToJsonElement(text).jsonObject
        }
    }

    private fun executeStreaming(path: String, body: String): okhttp3.ResponseBody {
        val request = Request.Builder()
            .url(baseUrl.trimEnd('/') + path)
            .applyAuth()
            .post(body.toRequestBody(mediaType))
            .build()
        val response = http.newCall(request).execute()
        if (!response.isSuccessful) {
            val text = response.body?.string().orEmpty()
            response.close()
            throw toProviderException(response.code, text)
        }
        return response.body ?: throw ProviderException("Empty response stream", retryable = true)
    }

    private fun toProviderException(code: Int, body: String): ProviderException {
        val detail = runCatching {
            json.parseToJsonElement(body).jsonObject["error"]?.jsonObject
                ?.get("message")?.jsonPrimitive?.contentOrNull
        }.getOrNull() ?: body.take(240)
        val message = when (code) {
            401, 403 -> "Provider rejected the API key ($code). Check Settings → Providers."
            429 -> "Provider rate limit reached ($code). Try again shortly or switch models."
            in 500..599 -> "Provider error $code: $detail"
            else -> "Provider error $code: $detail"
        }
        return ProviderException(
            message = message,
            retryable = code == 429 || code in 500..599,
            rateLimited = code == 429
        )
    }

    private fun parseCompletion(root: JsonObject): AIResponse {
        val choice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw ProviderException("Provider returned no choices", retryable = true)
        val message = choice["message"]?.jsonObject
        val content = message?.get("content")?.jsonPrimitive?.contentOrNull.orEmpty()
        val calls = message?.get("tool_calls")?.jsonArray?.mapIndexedNotNull { index, element ->
            val call = element.jsonObject
            val fn = call["function"]?.jsonObject ?: return@mapIndexedNotNull null
            ToolCall(
                id = call["id"]?.jsonPrimitive?.contentOrNull ?: "call_$index",
                name = fn["name"]?.jsonPrimitive?.contentOrNull ?: return@mapIndexedNotNull null,
                arguments = fn["arguments"]?.jsonPrimitive?.contentOrNull ?: "{}"
            )
        }.orEmpty()
        return AIResponse(
            content = content,
            toolCalls = calls,
            usage = parseUsage(root) ?: TokenUsage(),
            model = root["model"]?.jsonPrimitive?.contentOrNull ?: model
        )
    }

    private fun parseUsage(root: JsonObject): TokenUsage? {
        val usage = root["usage"]?.jsonObject ?: return null
        val prompt = usage["prompt_tokens"]?.jsonPrimitive?.doubleOrNull?.toInt()
            ?: usage["input_tokens"]?.jsonPrimitive?.doubleOrNull?.toInt()
            ?: 0
        val completion = usage["completion_tokens"]?.jsonPrimitive?.doubleOrNull?.toInt()
            ?: usage["output_tokens"]?.jsonPrimitive?.doubleOrNull?.toInt()
            ?: 0
        if (prompt == 0 && completion == 0) return null
        return TokenUsage(prompt, completion)
    }

    private class ToolCallBuilder {
        var id: String = ""
        var name: String = ""
        val arguments = StringBuilder()
    }

    protected fun emptyArray(): JsonArray = JsonArray(emptyList())
}

/** Groq: fast inference, OpenAI-compatible endpoint. */
class GroqProvider(
    http: OkHttpClient,
    json: Json,
    apiKey: String,
    model: String
) : OpenAICompatibleProvider(
    http = http,
    json = json,
    type = ProviderType.GROQ,
    baseUrl = "https://api.groq.com/openai/v1",
    apiKey = apiKey,
    model = model
)

/** OpenRouter: one key, many upstream models. */
class OpenRouterProvider(
    http: OkHttpClient,
    json: Json,
    apiKey: String,
    model: String
) : OpenAICompatibleProvider(
    http = http,
    json = json,
    type = ProviderType.OPENROUTER,
    baseUrl = "https://openrouter.ai/api/v1",
    apiKey = apiKey,
    model = model,
    referer = "https://github.com/zuwairalove8-lab/Jobless-"
)

/** Any self-hosted or third-party OpenAI-compatible endpoint. */
class CustomOpenAIProvider(
    http: OkHttpClient,
    json: Json,
    apiKey: String,
    model: String,
    baseUrl: String
) : OpenAICompatibleProvider(
    http = http,
    json = json,
    type = ProviderType.CUSTOM,
    baseUrl = baseUrl,
    apiKey = apiKey,
    model = model
)

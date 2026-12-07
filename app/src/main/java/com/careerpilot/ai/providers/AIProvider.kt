package com.careerpilot.ai.providers

import com.careerpilot.core.models.AIModel
import com.careerpilot.core.models.AIRequest
import com.careerpilot.core.models.AIResponse
import com.careerpilot.core.models.AIStreamEvent
import com.careerpilot.core.models.ProviderType
import kotlinx.coroutines.flow.Flow

/**
 * Common contract for every OpenAI-compatible backend. Agents never talk to a
 * concrete provider, only to this interface.
 */
interface AIProvider {
    val type: ProviderType
    val model: String

    suspend fun complete(request: AIRequest): Result<AIResponse>

    fun stream(request: AIRequest): Flow<AIStreamEvent>

    suspend fun getModels(): List<AIModel>

    suspend fun healthCheck(): Boolean
}

class ProviderException(
    message: String,
    val retryable: Boolean = false,
    val rateLimited: Boolean = false
) : Exception(message)

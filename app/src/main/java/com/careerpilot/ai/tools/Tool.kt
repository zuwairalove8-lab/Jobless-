package com.careerpilot.ai.tools

import com.careerpilot.core.models.ToolSpec
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.JsonObject
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

enum class ToolPermission {
    /** Read-only or fully reversible local action. */
    SAFE,

    /** Consequential action: requires explicit user approval before execution. */
    REQUIRES_APPROVAL
}

enum class AgentKind {
    RESEARCH, CAREER, BROWSER, AUTOMATION, MEMORY, SCHEDULER
}

interface AgentTool {
    val name: String
    val description: String
    val parameters: JsonObject
    val permission: ToolPermission
    val agents: Set<AgentKind>
    suspend fun run(args: JsonObject): String

    fun spec(): ToolSpec = ToolSpec(
        name = name,
        description = description,
        parameters = parameters.toString()
    )
}

/**
 * A non-trusted model can propose any tool call. The orchestrator resolves the
 * name against the registry and consults this gate before anything consequential
 * runs. Denied calls are reported back to the model as data.
 */
@Singleton
class ApprovalGate @Inject constructor() {
    private val pending = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    suspend fun await(id: String, tool: String, summary: String, alreadyApproved: Boolean = false): Boolean {
        if (alreadyApproved) return true
        val deferred = CompletableDeferred<Boolean>()
        pending[id] = deferred
        return try {
            deferred.await()
        } finally {
            pending.remove(id)
        }
    }

    fun resolve(id: String, approved: Boolean) {
        pending[id]?.complete(approved)
    }

    fun hasPending(): Boolean = pending.isNotEmpty()
}

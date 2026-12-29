package com.vijay.aiphone.testing

import com.vijay.aiphone.core.model.AppLanguage
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.domain.contract.ActionDispatcher
import com.vijay.aiphone.domain.contract.AiIntentProvider
import com.vijay.aiphone.domain.contract.AuditLogger
import com.vijay.aiphone.domain.contract.ContactMatch
import com.vijay.aiphone.domain.contract.ContactsFinder
import com.vijay.aiphone.domain.contract.MemoryRepository
import com.vijay.aiphone.domain.contract.PermissionChecker
import com.vijay.aiphone.domain.model.ActionPlan
import com.vijay.aiphone.domain.model.ActionType
import com.vijay.aiphone.domain.model.AuditEvent
import com.vijay.aiphone.domain.model.ExecutionResult
import com.vijay.aiphone.domain.model.MemoryEntry
import com.vijay.aiphone.domain.model.PermissionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeAiIntentProvider(
    private val responder: (String, String) -> AppResult<ActionPlan>,
) : AiIntentProvider {
    override val providerName: String = "fake_ai"
    override suspend fun interpret(
        userText: String,
        language: AppLanguage,
        requestId: String,
        memoryContext: List<String>,
    ): AppResult<ActionPlan> = responder(userText, requestId)
}

class FakePermissionChecker(
    var grantAll: Boolean = true,
    var deniedActions: MutableSet<ActionType> = mutableSetOf(),
) : PermissionChecker {
    override fun isPermissionGrantedFor(action: ActionType): Boolean =
        grantAll && action !in deniedActions

    override fun missingPermissionExplanation(action: ActionType): String? =
        if (!isPermissionGrantedFor(action)) "Test permission missing for ${action.name}" else null

    override fun getAllPermissionStatuses(): List<PermissionStatus> = emptyList()
}

class FakeActionDispatcher(
    var nextSuccess: Boolean = true,
) : ActionDispatcher {
    val dispatchedPlans = mutableListOf<ActionPlan>()
    override suspend fun dispatch(plan: ActionPlan): ExecutionResult {
        dispatchedPlans.add(plan)
        return ExecutionResult(
            requestId = plan.requestId,
            action = plan.action,
            success = nextSuccess,
            message = if (nextSuccess) "Dispatched ${plan.action.name}" else "Failed ${plan.action.name}",
        )
    }
}

class FakeAuditLogger : AuditLogger {
    private val events = MutableStateFlow<List<AuditEvent>>(emptyList())
    val recorded: List<AuditEvent> get() = events.value

    override suspend fun log(event: AuditEvent) {
        events.value = events.value + event
    }

    override fun observeRecent(limit: Int): Flow<List<AuditEvent>> =
        events.map { it.takeLast(limit).reversed() }

    override suspend fun clearAll() {
        events.value = emptyList()
    }
}

class FakeMemoryRepository : MemoryRepository {
    private val entries = MutableStateFlow<List<MemoryEntry>>(emptyList())
    override fun observeMemories(): Flow<List<MemoryEntry>> = entries
    override suspend fun saveIfAllowed(category: String, key: String, value: String): AppResult<Unit> =
        AppResult.Success(Unit)
    override suspend fun updateMemory(entry: MemoryEntry): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun deleteMemory(id: Long) = Unit
    override suspend fun deleteExpired(nowMs: Long) = Unit
    override suspend fun clearAll() {
        entries.value = emptyList()
    }
    override suspend fun getContextSummaries(limit: Int): List<String> = emptyList()
}

class FakeContactsFinder(
    var nextResult: AppResult<List<ContactMatch>> = AppResult.Success(emptyList()),
) : ContactsFinder {
    override fun findContactByName(query: String): AppResult<List<ContactMatch>> = nextResult
}

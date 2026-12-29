package com.vijay.aiphone.data.repository

import com.vijay.aiphone.core.model.AppError
import com.vijay.aiphone.core.model.AppResult
import com.vijay.aiphone.core.security.SensitiveDataRedactor
import com.vijay.aiphone.data.local.AuditEventDao
import com.vijay.aiphone.data.local.AuditEventEntity
import com.vijay.aiphone.data.local.MemoryDao
import com.vijay.aiphone.data.local.MemoryEntity
import com.vijay.aiphone.data.preferences.UserPreferencesStore
import com.vijay.aiphone.domain.contract.AuditLogger
import com.vijay.aiphone.domain.contract.MemoryRepository
import com.vijay.aiphone.domain.model.ActionType
import com.vijay.aiphone.domain.model.AuditEvent
import com.vijay.aiphone.domain.model.AuditStatus
import com.vijay.aiphone.domain.model.MemoryEntry
import com.vijay.aiphone.domain.model.RiskLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomAuditLogger @Inject constructor(
    private val dao: AuditEventDao,
) : AuditLogger {

    override suspend fun log(event: AuditEvent) {
        dao.insert(
            AuditEventEntity(
                requestId = event.requestId,
                rawInputSummary = SensitiveDataRedactor.redact(event.rawInputSummary).take(120),
                actionName = event.action.name,
                riskLevelCode = event.riskLevel.code,
                statusName = event.status.name,
                detail = SensitiveDataRedactor.redact(event.detail).take(400),
                providerSource = event.providerSource,
                timestampMs = event.timestampMs,
            ),
        )
    }

    override fun observeRecent(limit: Int): Flow<List<AuditEvent>> =
        dao.observeRecent(limit).map { list ->
            list.map { entity ->
                AuditEvent(
                    id = entity.id,
                    requestId = entity.requestId,
                    rawInputSummary = entity.rawInputSummary,
                    action = ActionType.entries.firstOrNull { it.name == entity.actionName } ?: ActionType.UNKNOWN,
                    riskLevel = RiskLevel.entries.firstOrNull { it.code == entity.riskLevelCode } ?: RiskLevel.L0,
                    status = AuditStatus.entries.firstOrNull { it.name == entity.statusName } ?: AuditStatus.FAILED,
                    detail = entity.detail,
                    providerSource = entity.providerSource,
                    timestampMs = entity.timestampMs,
                )
            }
        }

    override suspend fun clearAll() = dao.clearAll()
}

@Singleton
class RoomMemoryRepository @Inject constructor(
    private val dao: MemoryDao,
    private val preferencesStore: UserPreferencesStore,
) : MemoryRepository {

    override fun observeMemories(): Flow<List<MemoryEntry>> =
        dao.observeAllActive(System.currentTimeMillis()).map { entities ->
            entities.map {
                MemoryEntry(
                    id = it.id,
                    category = it.category,
                    key = it.key,
                    value = it.value,
                    createdAtMs = it.createdAtMs,
                    expiresAtMs = it.expiresAtMs,
                )
            }
        }

    override suspend fun saveIfAllowed(category: String, key: String, value: String): AppResult<Unit> {
        val prefs = preferencesStore.preferences.first()
        if (!prefs.memoryOptInEnabled) {
            return AppResult.Failure(
                AppError.ValidationFailed("Memory storage is disabled. Enable opt-in memory in Privacy Settings first."),
            )
        }
        if (containsSensitiveData(value) || containsSensitiveData(key)) {
            return AppResult.Failure(
                AppError.ValidationFailed("Blocked saving memory because it looks like sensitive data (OTP, PIN, password, ID, or card number)."),
            )
        }
        val now = System.currentTimeMillis()
        val expiresAt = now + prefs.memoryRetentionDays * 86_400_000L
        dao.insert(
            MemoryEntity(
                category = category.trim().take(40),
                key = key.trim().take(60),
                value = value.trim().take(240),
                createdAtMs = now,
                expiresAtMs = expiresAt,
            ),
        )
        return AppResult.Success(Unit)
    }

    override suspend fun updateMemory(entry: MemoryEntry): AppResult<Unit> {
        if (containsSensitiveData(entry.value) || containsSensitiveData(entry.key)) {
            return AppResult.Failure(
                AppError.ValidationFailed("Refused sensitive data pattern in memory entry."),
            )
        }
        dao.update(
            MemoryEntity(
                id = entry.id,
                category = entry.category.trim().take(40),
                key = entry.key.trim().take(60),
                value = entry.value.trim().take(240),
                createdAtMs = entry.createdAtMs,
                expiresAtMs = entry.expiresAtMs,
            ),
        )
        return AppResult.Success(Unit)
    }

    override suspend fun deleteMemory(id: Long) = dao.deleteById(id)

    override suspend fun deleteExpired(nowMs: Long) = dao.deleteExpired(nowMs)

    override suspend fun clearAll() = dao.clearAll()

    override suspend fun getContextSummaries(limit: Int): List<String> {
        val prefs = preferencesStore.preferences.first()
        if (!prefs.memoryOptInEnabled) return emptyList()
        return dao.getRecentActive(limit, System.currentTimeMillis()).map { "${it.key}: ${it.value}" }
    }

    private fun containsSensitiveData(text: String): Boolean =
        SensitiveDataRedactor.containsSensitiveData(text)
}

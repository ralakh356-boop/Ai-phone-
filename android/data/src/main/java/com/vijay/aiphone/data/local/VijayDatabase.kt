package com.vijay.aiphone.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "audit_events")
data class AuditEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val requestId: String,
    val rawInputSummary: String,
    val actionName: String,
    val riskLevelCode: String,
    val statusName: String,
    val detail: String,
    val providerSource: String,
    val timestampMs: Long,
)

@Entity(tableName = "memory_entries")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val key: String,
    val value: String,
    val createdAtMs: Long,
    val expiresAtMs: Long?,
)

@Dao
interface AuditEventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AuditEventEntity)

    @Query("SELECT * FROM audit_events ORDER BY timestampMs DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<AuditEventEntity>>

    @Query("DELETE FROM audit_events")
    suspend fun clearAll()
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_entries ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memory_entries WHERE expiresAtMs IS NULL OR expiresAtMs > :nowMs ORDER BY createdAtMs DESC")
    fun observeAllActive(nowMs: Long): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memory_entries WHERE expiresAtMs IS NULL OR expiresAtMs > :nowMs ORDER BY createdAtMs DESC LIMIT :limit")
    suspend fun getRecentActive(limit: Int, nowMs: Long): List<MemoryEntity>

    @Query("SELECT * FROM memory_entries ORDER BY createdAtMs DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: MemoryEntity)

    @Update
    suspend fun update(entity: MemoryEntity)

    @Query("DELETE FROM memory_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM memory_entries WHERE expiresAtMs IS NOT NULL AND expiresAtMs <= :nowMs")
    suspend fun deleteExpired(nowMs: Long)

    @Query("DELETE FROM memory_entries")
    suspend fun clearAll()
}

@Database(
    entities = [AuditEventEntity::class, MemoryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class VijayDatabase : RoomDatabase() {
    abstract fun auditEventDao(): AuditEventDao
    abstract fun memoryDao(): MemoryDao
}

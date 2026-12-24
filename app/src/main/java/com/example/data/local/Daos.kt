package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TapSessionDao {
    @Query("SELECT * FROM tap_sessions ORDER BY endedAtMs DESC LIMIT 100")
    fun observeRecentSessions(): Flow<List<TapSessionEntity>>

    @Query("SELECT COALESCE(SUM(tapCount), 0) FROM tap_sessions")
    fun observeTotalTaps(): Flow<Long>

    @Query("SELECT COALESCE(SUM(tapCount), 0) FROM tap_sessions WHERE endedAtMs >= :sinceMs")
    fun observeTapsSince(sinceMs: Long): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: TapSessionEntity)

    @Query("DELETE FROM tap_sessions")
    suspend fun clearAll()
}

@Dao
interface DeveloperNoticeDao {
    @Query("SELECT * FROM developer_notices ORDER BY createdAtIso DESC")
    fun observeAll(): Flow<List<DeveloperNoticeEntity>>

    @Query("SELECT COUNT(*) FROM developer_notices WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notices: List<DeveloperNoticeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotice(notice: DeveloperNoticeEntity)

    @Query("UPDATE developer_notices SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("DELETE FROM developer_notices WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM developer_notices")
    suspend fun clearAll()
}

@Dao
interface LocalUserDao {
    @Query("SELECT * FROM local_users WHERE id = :userId LIMIT 1")
    fun observeUser(userId: String = LocalUserEntity.PRIMARY_USER_ID): Flow<LocalUserEntity?>

    @Query("SELECT * FROM local_users WHERE id = :userId LIMIT 1")
    suspend fun getUser(userId: String = LocalUserEntity.PRIMARY_USER_ID): LocalUserEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(user: LocalUserEntity): Long

    @Update
    suspend fun updateUser(user: LocalUserEntity)
}

@Dao
interface WalletLedgerDao {
    @Query("SELECT * FROM wallet_ledger ORDER BY createdAtMs DESC LIMIT 100")
    fun observeRecent(): Flow<List<WalletLedgerEntity>>

    @Query("SELECT * FROM wallet_ledger WHERE idempotencyKey = :key LIMIT 1")
    suspend fun findByIdempotencyKey(key: String): WalletLedgerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEntry(entry: WalletLedgerEntity)
}

@Dao
interface SubscriptionRequestDao {
    @Query("SELECT * FROM subscription_requests ORDER BY createdAtMs DESC LIMIT 50")
    fun observeAll(): Flow<List<SubscriptionRequestEntity>>

    @Query("SELECT * FROM subscription_requests WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SubscriptionRequestEntity?

    @Query("SELECT * FROM subscription_requests WHERE status = 'pending' ORDER BY createdAtMs DESC LIMIT 1")
    suspend fun getLatestPending(): SubscriptionRequestEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(request: SubscriptionRequestEntity)

    @Update
    suspend fun update(request: SubscriptionRequestEntity)
}

@Dao
interface LocalAppConfigDao {
    @Query("SELECT * FROM local_app_config WHERE id = 1 LIMIT 1")
    fun observeConfig(): Flow<LocalAppConfigEntity?>

    @Query("SELECT * FROM local_app_config WHERE id = 1 LIMIT 1")
    suspend fun getConfig(): LocalAppConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: LocalAppConfigEntity)
}

@Dao
interface AdminAuditLogDao {
    @Query("SELECT * FROM admin_audit_logs ORDER BY createdAtMs DESC LIMIT 50")
    fun observeRecent(): Flow<List<AdminAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AdminAuditLogEntity)
}

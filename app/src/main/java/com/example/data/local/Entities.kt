package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tap_sessions")
data class TapSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val tapCount: Int,
    val intervalMs: Long,
    val speedPresetId: String
)

@Entity(tableName = "developer_notices")
data class DeveloperNoticeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val externalUrl: String?,
    val createdAtIso: String,
    val isRead: Boolean = false
)

@Entity(tableName = "local_users")
data class LocalUserEntity(
    @PrimaryKey val id: String = PRIMARY_USER_ID,
    val displayName: String = "مستخدم MIND TAP",
    val phone: String = "",
    val email: String = "",
    val tapBalance: Long = 0L,
    val welcomeBonusGranted: Boolean = false,
    val welcomeBonusAmount: Long = 0L,
    val totalTapsUsed: Long = 0L,
    val subscriptionTier: String = TIER_FREE,
    val subscriptionStatus: String = SUB_STATUS_NONE,
    val subscriptionExpiresAtMs: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastActiveAtMs: Long = System.currentTimeMillis()
) {
    fun hasActivePremium(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!subscriptionTier.equals(TIER_PREMIUM, ignoreCase = true)) return false
        if (!subscriptionStatus.equals(SUB_STATUS_ACTIVE, ignoreCase = true)) return false
        val expiresMs = subscriptionExpiresAtMs ?: return false
        return expiresMs > nowMs
    }

    companion object {
        const val PRIMARY_USER_ID = "local_primary"
        const val TIER_FREE = "free"
        const val TIER_PREMIUM = "premium"
        const val SUB_STATUS_NONE = "none"
        const val SUB_STATUS_ACTIVE = "active"
        const val SUB_STATUS_EXPIRED = "expired"
        const val SUB_STATUS_REVOKED = "revoked"
    }
}

@Entity(
    tableName = "wallet_ledger",
    indices = [Index(value = ["idempotencyKey"], unique = true), Index(value = ["createdAtMs"])]
)
data class WalletLedgerEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val type: String,
    val amount: Long,
    val balanceBefore: Long,
    val balanceAfter: Long,
    val reason: String,
    val idempotencyKey: String,
    val createdAtMs: Long
)

@Entity(
    tableName = "subscription_requests",
    indices = [Index(value = ["createdAtMs"])]
)
data class SubscriptionRequestEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val planLabel: String,
    val requestedPriceEgp: Long,
    val requestedDurationDays: Long,
    val status: String,
    val adminNote: String? = null,
    val createdAtMs: Long,
    val reviewedAtMs: Long? = null
)

@Entity(tableName = "local_app_config")
data class LocalAppConfigEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val welcomeFreeTaps: Long = 1000L,
    val monthlyPriceEgp: Long = 200L,
    val monthlyDurationDays: Long = 30L,
    val whatsappNumber: String = "",
    val whatsappMessageTemplate: String = DEFAULT_WHATSAPP_TEMPLATE,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val SINGLETON_ID = 1
        const val DEFAULT_WHATSAPP_TEMPLATE =
            "مرحباً، أرغب في طلب اشتراك Premium في تطبيق MIND TAP. الاسم: {name} - معرّف الجهاز: {id}"
    }
}

@Entity(tableName = "admin_audit_logs")
data class AdminAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val action: String,
    val details: String,
    val createdAtMs: Long
)

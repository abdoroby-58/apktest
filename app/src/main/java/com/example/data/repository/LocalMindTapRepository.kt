package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.security.SecureSessionStore
import com.example.core.security.UrlValidator
import com.example.data.local.AdminAuditLogEntity
import com.example.data.local.DeveloperNoticeEntity
import com.example.data.local.LocalAppConfigEntity
import com.example.data.local.LocalUserEntity
import com.example.data.local.MindTapDatabase
import com.example.data.local.SubscriptionRequestEntity
import com.example.data.local.WalletLedgerEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed class LocalTapDeductionResult {
    data class Success(
        val newBalance: Long,
        val totalTapsUsed: Long,
        val isPremiumUnlimited: Boolean,
        val replayed: Boolean = false
    ) : LocalTapDeductionResult()

    data class InsufficientBalance(
        val currentBalance: Long,
        val messageAr: String
    ) : LocalTapDeductionResult()

    data class Error(val messageAr: String) : LocalTapDeductionResult()
}

data class LocalSubscriptionRequestResult(
    val requestId: String,
    val whatsappUrl: String?,
    val whatsappConfigured: Boolean,
    val messageAr: String
)

class LocalMindTapRepository(
    private val db: MindTapDatabase,
    private val sessionStore: SecureSessionStore
) {
    private val txMutex = Mutex()

    private val userDao = db.localUserDao()
    private val ledgerDao = db.walletLedgerDao()
    private val requestDao = db.subscriptionRequestDao()
    private val configDao = db.localAppConfigDao()
    private val noticeDao = db.developerNoticeDao()
    private val auditDao = db.adminAuditLogDao()

    val currentInstallId: String
        get() = sessionStore.getOrCreateAppInstallId()

    val userProfile: Flow<LocalUserEntity?> = userDao.observeUser()
    val appConfig: Flow<LocalAppConfigEntity> = configDao.observeConfig().map { it ?: LocalAppConfigEntity() }
    val walletLedger: Flow<List<WalletLedgerEntity>> = ledgerDao.observeRecent()
    val subscriptionRequests: Flow<List<SubscriptionRequestEntity>> = requestDao.observeAll()
    val notices: Flow<List<DeveloperNoticeEntity>> = noticeDao.observeAll()
    val unreadNoticesCount: Flow<Int> = noticeDao.observeUnreadCount()
    val auditLogs: Flow<List<AdminAuditLogEntity>> = auditDao.observeRecent()

    /**
     * Ensures the singleton local config and primary local user profile exist.
     * Grants welcomeFreeTaps (1000 by default) ONCE per local profile inside an atomic transaction.
     * Never re-grants the welcome bonus on subsequent app launches or after subscription expiry.
     */
    suspend fun ensureLocalProfileProvisioned(nowMs: Long = System.currentTimeMillis()): LocalUserEntity =
        txMutex.withLock {
            db.withTransaction {
                val config = configDao.getConfig() ?: LocalAppConfigEntity(updatedAtMs = nowMs).also {
                    configDao.upsert(it)
                }
                val welcomeIdempotencyKey = "welcome_${LocalUserEntity.PRIMARY_USER_ID}"
                val existingUser = userDao.getUser()

                if (existingUser == null) {
                    val welcomeAmount = config.welcomeFreeTaps.coerceAtLeast(0L)
                    val newUser = LocalUserEntity(
                        id = LocalUserEntity.PRIMARY_USER_ID,
                        tapBalance = welcomeAmount,
                        welcomeBonusGranted = true,
                        welcomeBonusAmount = welcomeAmount,
                        createdAtMs = nowMs,
                        lastActiveAtMs = nowMs
                    )
                    userDao.insertIfAbsent(newUser)

                    if (welcomeAmount > 0L && ledgerDao.findByIdempotencyKey(welcomeIdempotencyKey) == null) {
                        ledgerDao.insertEntry(
                            WalletLedgerEntity(
                                id = welcomeIdempotencyKey,
                                userId = newUser.id,
                                type = "welcome_grant",
                                amount = welcomeAmount,
                                balanceBefore = 0L,
                                balanceAfter = welcomeAmount,
                                reason = "منحة ترحيبية مرة واحدة عند إنشاء الملف المحلي",
                                idempotencyKey = welcomeIdempotencyKey,
                                createdAtMs = nowMs
                            )
                        )
                    }
                    return@withTransaction userDao.getUser() ?: newUser
                }

                // Auto-revert expired Premium without deleting data or re-granting free bonus
                val reverted = applyAutoExpiryIfNeeded(existingUser, nowMs)
                val updated = reverted.copy(lastActiveAtMs = nowMs)
                userDao.updateUser(updated)
                updated
            }
        }

    /**
     * Atomically deducts taps with mutex + Room transaction + unique idempotencyKey.
     * Guarantees:
     * - No double-charging on duplicate idempotencyKey or concurrent taps.
     * - Balance never goes below zero.
     * - Active Premium accounts use unlimited taps (within safe speed bounds) without consuming balance.
     */
    suspend fun deductTapsAtomic(
        amount: Int,
        idempotencyKey: String = UUID.randomUUID().toString(),
        reason: String = "استخدام اللمس المساعد",
        nowMs: Long = System.currentTimeMillis()
    ): LocalTapDeductionResult {
        if (amount <= 0) {
            return LocalTapDeductionResult.Error("كمية الخصم يجب أن تكون أكبر من صفر.")
        }
        val cleanKey = idempotencyKey.trim().ifBlank { UUID.randomUUID().toString() }

        return txMutex.withLock {
            db.withTransaction {
                val user = userDao.getUser() ?: return@withTransaction LocalTapDeductionResult.Error(
                    "الملف المحلي غير مهيأ بعد."
                )

                // Idempotent replay protection
                if (ledgerDao.findByIdempotencyKey(cleanKey) != null) {
                    return@withTransaction LocalTapDeductionResult.Success(
                        newBalance = user.tapBalance,
                        totalTapsUsed = user.totalTapsUsed,
                        isPremiumUnlimited = user.hasActivePremium(nowMs),
                        replayed = true
                    )
                }

                val current = applyAutoExpiryIfNeeded(user, nowMs)

                if (current.hasActivePremium(nowMs)) {
                    val updated = current.copy(
                        totalTapsUsed = current.totalTapsUsed + amount,
                        lastActiveAtMs = nowMs
                    )
                    userDao.updateUser(updated)
                    ledgerDao.insertEntry(
                        WalletLedgerEntity(
                            id = UUID.randomUUID().toString(),
                            userId = updated.id,
                            type = "tap_deduction",
                            amount = 0L,
                            balanceBefore = current.tapBalance,
                            balanceAfter = current.tapBalance,
                            reason = "$reason (Premium — $amount ضغطة)",
                            idempotencyKey = cleanKey,
                            createdAtMs = nowMs
                        )
                    )
                    return@withTransaction LocalTapDeductionResult.Success(
                        newBalance = updated.tapBalance,
                        totalTapsUsed = updated.totalTapsUsed,
                        isPremiumUnlimited = true
                    )
                }

                if (current.tapBalance < amount) {
                    if (current !== user) userDao.updateUser(current)
                    return@withTransaction LocalTapDeductionResult.InsufficientBalance(
                        currentBalance = current.tapBalance,
                        messageAr = "نفد رصيد التكبيسات المجاني (${current.tapBalance}). اطلب اشتراك Premium للمتابعة."
                    )
                }

                val before = current.tapBalance
                val after = before - amount
                val updated = current.copy(
                    tapBalance = after,
                    totalTapsUsed = current.totalTapsUsed + amount,
                    lastActiveAtMs = nowMs
                )
                userDao.updateUser(updated)

                ledgerDao.insertEntry(
                    WalletLedgerEntity(
                        id = UUID.randomUUID().toString(),
                        userId = updated.id,
                        type = "tap_deduction",
                        amount = -amount.toLong(),
                        balanceBefore = before,
                        balanceAfter = after,
                        reason = reason,
                        idempotencyKey = cleanKey,
                        createdAtMs = nowMs
                    )
                )

                LocalTapDeductionResult.Success(
                    newBalance = after,
                    totalTapsUsed = updated.totalTapsUsed,
                    isPremiumUnlimited = false
                )
            }
        }
    }

    suspend fun updateProfile(displayName: String, phone: String, email: String): Result<Unit> {
        val cleanName = displayName.trim().take(80)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال الاسم."))
        }
        return txMutex.withLock {
            db.withTransaction {
                val user = userDao.getUser() ?: return@withTransaction Result.failure(
                    IllegalStateException("الملف المحلي غير موجود.")
                )
                userDao.updateUser(
                    user.copy(
                        displayName = cleanName,
                        phone = phone.trim().take(32),
                        email = email.trim().take(120),
                        lastActiveAtMs = System.currentTimeMillis()
                    )
                )
                Result.success(Unit)
            }
        }
    }

    /**
     * Saves a local pending subscription request and prepares a validated WhatsApp handoff URL
     * ONLY if the device owner has configured a real whatsappNumber in Local Admin settings.
     * Never activates Premium automatically!
     */
    suspend fun submitSubscriptionRequest(nowMs: Long = System.currentTimeMillis()): LocalSubscriptionRequestResult =
        txMutex.withLock {
            db.withTransaction {
                val user = userDao.getUser() ?: LocalUserEntity(createdAtMs = nowMs, lastActiveAtMs = nowMs)
                val config = configDao.getConfig() ?: LocalAppConfigEntity(updatedAtMs = nowMs)

                val whatsappUrl = buildWhatsappUrl(config, user)
                val whatsappConfigured = whatsappUrl != null

                val existingPending = requestDao.getLatestPending()
                if (existingPending != null) {
                    return@withTransaction LocalSubscriptionRequestResult(
                        requestId = existingPending.id,
                        whatsappUrl = whatsappUrl,
                        whatsappConfigured = whatsappConfigured,
                        messageAr = "لديك بالفعل طلب اشتراك قيد المراجعة محلياً."
                    )
                }

                val request = SubscriptionRequestEntity(
                    id = UUID.randomUUID().toString(),
                    userId = user.id,
                    planLabel = "Premium (${config.monthlyDurationDays} يوماً)",
                    requestedPriceEgp = config.monthlyPriceEgp,
                    requestedDurationDays = config.monthlyDurationDays,
                    status = "pending",
                    createdAtMs = nowMs
                )
                requestDao.insert(request)

                LocalSubscriptionRequestResult(
                    requestId = request.id,
                    whatsappUrl = whatsappUrl,
                    whatsappConfigured = whatsappConfigured,
                    messageAr = if (whatsappConfigured) {
                        "تم حفظ طلب الاشتراك محلياً بحالة قيد المراجعة، ويمكنك إرساله الآن عبر واتساب. لن يُفعَّل الاشتراك تلقائياً قبل التأكيد الفعلي."
                    } else {
                        "تم حفظ طلب الاشتراك محلياً بحالة قيد المراجعة. لم يُضبط رقم واتساب بعد من لوحة الإدارة المحلية."
                    }
                )
            }
        }

    // ---- Local Notice Helpers ----

    suspend fun markNoticeRead(id: String) {
        noticeDao.markRead(id)
    }

    // ---- Local Admin Panel Operations (Device-Local Only) ----

    suspend fun adminAdjustTapBalance(
        delta: Long,
        reason: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Long> {
        val cleanReason = reason.trim().take(200)
        if (delta == 0L) return Result.failure(IllegalArgumentException("أدخل قيمة موجبة أو سالبة."))
        if (cleanReason.isBlank()) return Result.failure(IllegalArgumentException("السبب مطلوب لتوثيق الحركة."))

        return txMutex.withLock {
            db.withTransaction {
                val user = userDao.getUser() ?: return@withTransaction Result.failure(
                    IllegalStateException("الملف المحلي غير موجود.")
                )
                val before = user.tapBalance
                val after = before + delta
                if (after < 0L) {
                    return@withTransaction Result.failure(
                        IllegalStateException("لا يمكن أن يصبح الرصيد سالباً (الرصيد الحالي: $before).")
                    )
                }
                userDao.updateUser(user.copy(tapBalance = after, lastActiveAtMs = nowMs))
                ledgerDao.insertEntry(
                    WalletLedgerEntity(
                        id = UUID.randomUUID().toString(),
                        userId = user.id,
                        type = if (delta > 0) "admin_grant" else "admin_deduction",
                        amount = delta,
                        balanceBefore = before,
                        balanceAfter = after,
                        reason = cleanReason,
                        idempotencyKey = "admin_${UUID.randomUUID()}",
                        createdAtMs = nowMs
                    )
                )
                auditDao.insert(
                    AdminAuditLogEntity(
                        action = if (delta > 0) "إضافة رصيد" else "خصم رصيد",
                        details = "القيمة: $delta | قبل: $before | بعد: $after | السبب: $cleanReason",
                        createdAtMs = nowMs
                    )
                )
                Result.success(after)
            }
        }
    }

    suspend fun adminReviewSubscriptionRequest(
        requestId: String,
        approve: Boolean,
        adminNote: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> = txMutex.withLock {
        db.withTransaction {
            val req = requestDao.getById(requestId)
                ?: return@withTransaction Result.failure(IllegalStateException("الطلب غير موجود."))
            if (req.status != "pending") {
                return@withTransaction Result.failure(IllegalStateException("تمت مراجعة هذا الطلب مسبقاً."))
            }
            val user = userDao.getUser()
                ?: return@withTransaction Result.failure(IllegalStateException("الملف المحلي غير موجود."))

            requestDao.update(
                req.copy(
                    status = if (approve) "approved" else "rejected",
                    adminNote = adminNote.trim().take(200).ifBlank { null },
                    reviewedAtMs = nowMs
                )
            )

            if (approve) {
                val baseMs = user.subscriptionExpiresAtMs?.takeIf { it > nowMs } ?: nowMs
                val newExpiry = baseMs + req.requestedDurationDays.coerceAtLeast(1L) * DAY_MS
                userDao.updateUser(
                    user.copy(
                        subscriptionTier = LocalUserEntity.TIER_PREMIUM,
                        subscriptionStatus = LocalUserEntity.SUB_STATUS_ACTIVE,
                        subscriptionExpiresAtMs = newExpiry,
                        lastActiveAtMs = nowMs
                    )
                )
            }

            auditDao.insert(
                AdminAuditLogEntity(
                    action = if (approve) "اعتماد طلب اشتراك" else "رفض طلب اشتراك",
                    details = "الباقة: ${req.planLabel} | الملاحظة: ${adminNote.ifBlank { "بدون" }}",
                    createdAtMs = nowMs
                )
            )
            Result.success(Unit)
        }
    }

    suspend fun adminManageSubscription(
        action: String,
        durationDays: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> = txMutex.withLock {
        db.withTransaction {
            val user = userDao.getUser()
                ?: return@withTransaction Result.failure(IllegalStateException("الملف المحلي غير موجود."))
            val safeDays = durationDays.coerceIn(1L, 3650L)

            when (action) {
                "revoke" -> {
                    userDao.updateUser(
                        user.copy(
                            subscriptionTier = LocalUserEntity.TIER_FREE,
                            subscriptionStatus = LocalUserEntity.SUB_STATUS_REVOKED,
                            subscriptionExpiresAtMs = null,
                            lastActiveAtMs = nowMs
                        )
                    )
                    auditDao.insert(
                        AdminAuditLogEntity(
                            action = "إلغاء اشتراك Premium",
                            details = "تم الرجوع إلى الباقة المجانية مع الحفاظ على الرصيد والسجل.",
                            createdAtMs = nowMs
                        )
                    )
                }
                "extend", "activate" -> {
                    val baseMs = if (action == "extend") {
                        user.subscriptionExpiresAtMs?.takeIf { it > nowMs } ?: nowMs
                    } else {
                        nowMs
                    }
                    val newExpiry = baseMs + safeDays * DAY_MS
                    userDao.updateUser(
                        user.copy(
                            subscriptionTier = LocalUserEntity.TIER_PREMIUM,
                            subscriptionStatus = LocalUserEntity.SUB_STATUS_ACTIVE,
                            subscriptionExpiresAtMs = newExpiry,
                            lastActiveAtMs = nowMs
                        )
                    )
                    auditDao.insert(
                        AdminAuditLogEntity(
                            action = if (action == "extend") "تمديد Premium" else "تفعيل Premium",
                            details = "المدة المضافة: $safeDays يوماً.",
                            createdAtMs = nowMs
                        )
                    )
                }
                else -> return@withTransaction Result.failure(IllegalArgumentException("إجراء غير معروف."))
            }
            Result.success(Unit)
        }
    }

    suspend fun adminUpdateConfig(
        welcomeFreeTaps: Long,
        monthlyPriceEgp: Long,
        monthlyDurationDays: Long,
        whatsappNumber: String,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val cleanWhatsapp = whatsappNumber.filter { it.isDigit() }
        if (cleanWhatsapp.isNotEmpty() && cleanWhatsapp.length !in 8..15) {
            return Result.failure(
                IllegalArgumentException("رقم واتساب يجب أن يكون بصيغة دولية بدون + (من 8 إلى 15 رقماً).")
            )
        }
        return txMutex.withLock {
            db.withTransaction {
                val current = configDao.getConfig() ?: LocalAppConfigEntity()
                val next = current.copy(
                    welcomeFreeTaps = welcomeFreeTaps.coerceIn(0L, 1_000_000L),
                    monthlyPriceEgp = monthlyPriceEgp.coerceIn(1L, 100_000L),
                    monthlyDurationDays = monthlyDurationDays.coerceIn(1L, 3650L),
                    whatsappNumber = cleanWhatsapp,
                    updatedAtMs = nowMs
                )
                configDao.upsert(next)
                auditDao.insert(
                    AdminAuditLogEntity(
                        action = "تعديل الإعدادات المحلية",
                        details = "المنحة: ${next.welcomeFreeTaps} | السعر: ${next.monthlyPriceEgp} | المدة: ${next.monthlyDurationDays} يوم",
                        createdAtMs = nowMs
                    )
                )
                Result.success(Unit)
            }
        }
    }

    suspend fun adminAddNotice(
        title: String,
        body: String,
        externalUrl: String?
    ): Result<Unit> {
        val cleanTitle = title.trim().take(120)
        val cleanBody = body.trim().take(1000)
        val cleanUrl = externalUrl?.trim()?.takeIf { it.isNotBlank() }
        if (cleanTitle.isBlank() || cleanBody.isBlank()) {
            return Result.failure(IllegalArgumentException("العنوان والمحتوى مطلوبان."))
        }
        if (cleanUrl != null && !UrlValidator.isSafeHttpsUrl(cleanUrl)) {
            return Result.failure(IllegalArgumentException("الرابط الخارجي يجب أن يبدأ بـ https:// فقط."))
        }
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date())
        txMutex.withLock {
            db.withTransaction {
                noticeDao.insertNotice(
                    DeveloperNoticeEntity(
                        id = UUID.randomUUID().toString(),
                        title = cleanTitle,
                        body = cleanBody,
                        externalUrl = cleanUrl,
                        createdAtIso = iso,
                        isRead = false
                    )
                )
                auditDao.insert(
                    AdminAuditLogEntity(
                        action = "إضافة تنبيه محلي",
                        details = cleanTitle,
                        createdAtMs = System.currentTimeMillis()
                    )
                )
            }
        }
        return Result.success(Unit)
    }

    suspend fun adminDeleteNotice(id: String) {
        noticeDao.deleteById(id)
    }

    private fun applyAutoExpiryIfNeeded(user: LocalUserEntity, nowMs: Long): LocalUserEntity {
        val isTierPremium = user.subscriptionTier.equals(LocalUserEntity.TIER_PREMIUM, ignoreCase = true)
        val isActive = user.subscriptionStatus.equals(LocalUserEntity.SUB_STATUS_ACTIVE, ignoreCase = true)
        val expiresMs = user.subscriptionExpiresAtMs
        return if (isTierPremium && isActive && (expiresMs == null || expiresMs <= nowMs)) {
            user.copy(
                subscriptionTier = LocalUserEntity.TIER_FREE,
                subscriptionStatus = LocalUserEntity.SUB_STATUS_EXPIRED
            )
        } else {
            user
        }
    }

    private fun buildWhatsappUrl(config: LocalAppConfigEntity, user: LocalUserEntity): String? {
        val digits = config.whatsappNumber.filter { it.isDigit() }
        if (digits.length !in 8..15) return null
        val text = config.whatsappMessageTemplate
            .replace("{name}", user.displayName)
            .replace("{id}", currentInstallId.take(12))
        val encoded = URLEncoder.encode(text, Charsets.UTF_8.name())
        return "https://wa.me/$digits?text=$encoded"
    }

    companion object {
        private const val DAY_MS = 24L * 60L * 60L * 1000L
    }
}

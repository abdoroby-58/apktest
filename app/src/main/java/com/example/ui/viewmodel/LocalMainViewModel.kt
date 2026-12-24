package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MindTapApplication
import com.example.core.tap.SpeedPreset
import com.example.core.tap.TapSafetyLimits
import com.example.data.local.AdminAuditLogEntity
import com.example.data.local.AssistantSettings
import com.example.data.local.DeveloperNoticeEntity
import com.example.data.local.LocalAppConfigEntity
import com.example.data.local.LocalUserEntity
import com.example.data.local.SubscriptionRequestEntity
import com.example.data.local.TapSessionEntity
import com.example.data.local.WalletLedgerEntity
import com.example.data.repository.LocalTapDeductionResult
import com.example.service.AccessibilityHelper
import com.example.service.AssistantLiveState
import com.example.service.AssistantRunStatus
import com.example.service.AssistantStateHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class LocalBannerState(
    val isSubmittingRequest: Boolean = false,
    val isManualTapBusy: Boolean = false,
    val infoMessage: String? = null,
    val errorMessage: String? = null,
    val pendingWhatsappUrl: String? = null
)

class LocalMainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as MindTapApplication).container
    private val repo = container.localMindTapRepository
    private val prefs = container.userPreferences
    private val tapRepository = container.tapRepository
    private val adminAuthStore = container.adminAuthStore

    val currentInstallId: String = repo.currentInstallId

    val liveState: StateFlow<AssistantLiveState> = AssistantStateHolder.state

    val settings: StateFlow<AssistantSettings> = prefs.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssistantSettings())

    val recentSessions: StateFlow<List<TapSessionEntity>> = tapRepository.recentSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalTapsAllTime: StateFlow<Long> = tapRepository.totalTapsAllTime
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val todayTaps: StateFlow<Long> = tapRepository.observeTodayTaps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val userProfile: StateFlow<LocalUserEntity?> = repo.userProfile
        .onEach { profile ->
            if (profile != null) {
                AssistantStateHolder.syncEntitlement(
                    tapBalance = profile.tapBalance,
                    isPremiumActive = profile.hasActivePremium(),
                    loaded = true
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val appConfig: StateFlow<LocalAppConfigEntity> = repo.appConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalAppConfigEntity())

    val walletLedger: StateFlow<List<WalletLedgerEntity>> = repo.walletLedger
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptionRequests: StateFlow<List<SubscriptionRequestEntity>> = repo.subscriptionRequests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notices: StateFlow<List<DeveloperNoticeEntity>> = repo.notices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadNoticesCount: StateFlow<Int> = repo.unreadNoticesCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val auditLogs: StateFlow<List<AdminAuditLogEntity>> = repo.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _accessibilityEnabled = MutableStateFlow(AccessibilityHelper.isServiceEnabled(application))
    val accessibilityEnabled: StateFlow<Boolean> = _accessibilityEnabled.asStateFlow()

    private val _showDisclosureDialog = MutableStateFlow(false)
    val showDisclosureDialog: StateFlow<Boolean> = _showDisclosureDialog.asStateFlow()

    private val _banner = MutableStateFlow(LocalBannerState())
    val banner: StateFlow<LocalBannerState> = _banner.asStateFlow()

    private val _isAdminPinConfigured = MutableStateFlow(adminAuthStore.isPinConfigured())
    val isAdminPinConfigured: StateFlow<Boolean> = _isAdminPinConfigured.asStateFlow()

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _adminFeedback = MutableStateFlow<Pair<Boolean, String>?>(null)
    val adminFeedback: StateFlow<Pair<Boolean, String>?> = _adminFeedback.asStateFlow()

    init {
        viewModelScope.launch {
            val user = repo.ensureLocalProfileProvisioned()
            AssistantStateHolder.syncEntitlement(
                tapBalance = user.tapBalance,
                isPremiumActive = user.hasActivePremium(),
                loaded = true
            )
        }
    }

    fun refreshAccessibilityStatus() {
        val enabled = AccessibilityHelper.isServiceEnabled(getApplication())
        _accessibilityEnabled.value = enabled
        if (!enabled) {
            AssistantStateHolder.update {
                if (!it.serviceConnected) it.copy(status = AssistantRunStatus.PERMISSION_REQUIRED)
                else it
            }
        }
    }

    fun requestOpenDisclosure() {
        _showDisclosureDialog.value = true
    }

    fun dismissDisclosure() {
        _showDisclosureDialog.value = false
    }

    fun acceptDisclosure() {
        viewModelScope.launch {
            prefs.setDisclosureAccepted(true)
            _showDisclosureDialog.value = false
        }
    }

    fun selectPreset(preset: SpeedPreset) {
        viewModelScope.launch {
            prefs.setSpeedPreset(preset)
            val current = settings.value
            val targetInterval = if (preset == SpeedPreset.CUSTOM) {
                current.customIntervalMs
            } else {
                preset.defaultIntervalMs
            }
            AssistantStateHolder.requestConfigSync(
                intervalMs = targetInterval,
                preset = preset,
                targetX = current.targetXFraction,
                targetY = current.targetYFraction
            )
        }
    }

    fun updateCustomInterval(intervalMs: Long) {
        val clamped = TapSafetyLimits.clampInterval(intervalMs)
        viewModelScope.launch {
            prefs.setCustomInterval(clamped)
            val current = settings.value
            AssistantStateHolder.requestConfigSync(
                intervalMs = clamped,
                preset = SpeedPreset.CUSTOM,
                targetX = current.targetXFraction,
                targetY = current.targetYFraction
            )
        }
    }

    /**
     * Direct local tap action inside the app: atomically deducts 1 tap (or counts free under Premium),
     * records a session row & wallet ledger entry, prevents double-counting via Mutex + unique idempotencyKey.
     */
    fun performManualTap() {
        if (_banner.value.isManualTapBusy) return
        val idempotencyKey = "manual_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        _banner.update { it.copy(isManualTapBusy = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                when (
                    val res = repo.deductTapsAtomic(
                        amount = 1,
                        idempotencyKey = idempotencyKey,
                        reason = "تكبيسة يدوية داخل التطبيق",
                        nowMs = now
                    )
                ) {
                    is LocalTapDeductionResult.Success -> {
                        tapRepository.recordCompletedSession(
                            startedAtMs = now,
                            endedAtMs = now + 100L,
                            tapCount = 1,
                            intervalMs = settings.value.activeIntervalMs,
                            preset = settings.value.speedPreset
                        )
                        AssistantStateHolder.update {
                            it.copy(
                                sessionTapCount = it.sessionTapCount + 1,
                                knownTapBalance = res.newBalance,
                                isPremiumActive = res.isPremiumUnlimited,
                                balanceLoaded = true,
                                lastErrorMessage = null
                            )
                        }
                    }
                    is LocalTapDeductionResult.InsufficientBalance -> {
                        AssistantStateHolder.syncEntitlement(
                            tapBalance = res.currentBalance,
                            isPremiumActive = false,
                            loaded = true
                        )
                        _banner.update { it.copy(errorMessage = res.messageAr) }
                    }
                    is LocalTapDeductionResult.Error -> {
                        _banner.update { it.copy(errorMessage = res.messageAr) }
                    }
                }
            } finally {
                _banner.update { it.copy(isManualTapBusy = false) }
            }
        }
    }

    fun toggleFloatingOverlay() {
        if (!settings.value.disclosureAccepted) {
            _showDisclosureDialog.value = true
            return
        }
        if (!_accessibilityEnabled.value && !liveState.value.serviceConnected) {
            AccessibilityHelper.openAccessibilitySettings(getApplication())
            return
        }
        if (liveState.value.overlayVisible) {
            AssistantStateHolder.requestHideOverlay()
        } else {
            AssistantStateHolder.requestShowOverlay()
        }
    }

    fun startOrPauseTapping() {
        if (!settings.value.disclosureAccepted) {
            _showDisclosureDialog.value = true
            return
        }
        if (!_accessibilityEnabled.value && !liveState.value.serviceConnected) {
            AccessibilityHelper.openAccessibilitySettings(getApplication())
            return
        }
        if (liveState.value.status == AssistantRunStatus.RUNNING) {
            AssistantStateHolder.requestPause()
        } else {
            AssistantStateHolder.requestStart()
        }
    }

    fun emergencyStop() = AssistantStateHolder.requestEmergencyStop()

    fun resetCounter() = AssistantStateHolder.requestResetCounter()

    fun clearHistory() {
        viewModelScope.launch { tapRepository.clearHistory() }
    }

    fun markNoticeRead(id: String) {
        viewModelScope.launch { repo.markNoticeRead(id) }
    }

    fun updateLocalProfile(name: String, phone: String, email: String) {
        viewModelScope.launch {
            repo.updateProfile(name, phone, email)
                .onSuccess {
                    _banner.update { it.copy(infoMessage = "تم حفظ بيانات ملفك المحلي بنجاح.", errorMessage = null) }
                }
                .onFailure { err ->
                    _banner.update { it.copy(errorMessage = err.localizedMessage ?: "تعذّر حفظ البيانات.") }
                }
        }
    }

    fun submitSubscriptionRequest() {
        viewModelScope.launch {
            _banner.update {
                it.copy(
                    isSubmittingRequest = true,
                    errorMessage = null,
                    infoMessage = null,
                    pendingWhatsappUrl = null
                )
            }
            val result = repo.submitSubscriptionRequest()
            _banner.update {
                it.copy(
                    isSubmittingRequest = false,
                    infoMessage = result.messageAr,
                    pendingWhatsappUrl = if (result.whatsappConfigured) result.whatsappUrl else null
                )
            }
        }
    }

    fun consumePendingWhatsappUrl() {
        _banner.update { it.copy(pendingWhatsappUrl = null) }
    }

    fun clearBannerMessages() {
        _banner.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    // ---- Local Admin Panel Gate & Actions ----

    fun setupAdminPin(pin: String) {
        val ok = adminAuthStore.setPin(pin)
        if (ok) {
            _isAdminPinConfigured.value = true
            _isAdminUnlocked.value = true
            _adminFeedback.value = true to "تم تعيين رمز الإدارة المحلية بنجاح."
        } else {
            _adminFeedback.value = false to "أدخل رمز PIN مكوّناً من 4 إلى 8 أرقام."
        }
    }

    fun unlockAdmin(pin: String) {
        if (adminAuthStore.verifyPin(pin)) {
            _isAdminUnlocked.value = true
            _adminFeedback.value = null
        } else {
            _adminFeedback.value = false to "رمز الإدارة غير صحيح."
        }
    }

    fun lockAdmin() {
        _isAdminUnlocked.value = false
        _adminFeedback.value = null
    }

    fun clearAdminFeedback() {
        _adminFeedback.value = null
    }

    fun adminAdjustBalance(delta: Long, reason: String) {
        viewModelScope.launch {
            repo.adminAdjustTapBalance(delta, reason)
                .onSuccess { after ->
                    _adminFeedback.value = true to "تم تحديث الرصيد المحلي إلى $after تكبيسة."
                }
                .onFailure { err ->
                    _adminFeedback.value = false to (err.localizedMessage ?: "تعذّر تعديل الرصيد.")
                }
        }
    }

    fun adminReviewRequest(requestId: String, approve: Boolean, note: String) {
        viewModelScope.launch {
            repo.adminReviewSubscriptionRequest(requestId, approve, note)
                .onSuccess {
                    _adminFeedback.value = true to if (approve) {
                        "تم اعتماد الطلب وتفعيل اشتراك Premium محلياً."
                    } else {
                        "تم رفض طلب الاشتراك."
                    }
                }
                .onFailure { err ->
                    _adminFeedback.value = false to (err.localizedMessage ?: "تعذّرت مراجعة الطلب.")
                }
        }
    }

    fun adminManageSubscription(action: String, durationDays: Long) {
        viewModelScope.launch {
            repo.adminManageSubscription(action, durationDays)
                .onSuccess {
                    _adminFeedback.value = true to "تم تحديث حالة الاشتراك محلياً بنجاح."
                }
                .onFailure { err ->
                    _adminFeedback.value = false to (err.localizedMessage ?: "تعذّر تحديث الاشتراك.")
                }
        }
    }

    fun adminSaveConfig(
        welcomeFreeTaps: Long,
        monthlyPriceEgp: Long,
        monthlyDurationDays: Long,
        whatsappNumber: String
    ) {
        viewModelScope.launch {
            repo.adminUpdateConfig(welcomeFreeTaps, monthlyPriceEgp, monthlyDurationDays, whatsappNumber)
                .onSuccess {
                    _adminFeedback.value = true to "تم حفظ الإعدادات المحلية على هذا الجهاز."
                }
                .onFailure { err ->
                    _adminFeedback.value = false to (err.localizedMessage ?: "تعذّر حفظ الإعدادات.")
                }
        }
    }

    fun adminCreateNotice(title: String, body: String, externalUrl: String?) {
        viewModelScope.launch {
            repo.adminAddNotice(title, body, externalUrl)
                .onSuccess {
                    _adminFeedback.value = true to "تم نشر التنبيه محلياً في تبويب الإشعارات."
                }
                .onFailure { err ->
                    _adminFeedback.value = false to (err.localizedMessage ?: "تعذّر إضافة التنبيه.")
                }
        }
    }

    fun adminDeleteNotice(id: String) {
        viewModelScope.launch {
            repo.adminDeleteNotice(id)
            _adminFeedback.value = true to "تم حذف التنبيه المحلي."
        }
    }
}

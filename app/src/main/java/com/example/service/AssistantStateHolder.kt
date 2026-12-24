package com.example.service

import com.example.core.tap.SpeedPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AssistantRunStatus {
    PERMISSION_REQUIRED,
    IDLE,
    READY,
    RUNNING,
    PAUSED
}

data class AssistantLiveState(
    val serviceConnected: Boolean = false,
    val overlayVisible: Boolean = false,
    val status: AssistantRunStatus = AssistantRunStatus.PERMISSION_REQUIRED,
    val sessionTapCount: Int = 0,
    val sessionStartedAtMs: Long? = null,
    val activeIntervalMs: Long = SpeedPreset.MEDIUM.defaultIntervalMs,
    val speedPreset: SpeedPreset = SpeedPreset.MEDIUM,
    val targetXFraction: Float = 0.85f,
    val targetYFraction: Float = 0.65f,
    val knownTapBalance: Long = 0L,
    val isPremiumActive: Boolean = false,
    val balanceLoaded: Boolean = false,
    val lastErrorMessage: String? = null
)

object AssistantStateHolder {
    private val _state = MutableStateFlow(AssistantLiveState())
    val state: StateFlow<AssistantLiveState> = _state.asStateFlow()

    @Volatile
    var commandListener: AssistantCommandListener? = null

    fun update(transform: (AssistantLiveState) -> AssistantLiveState) {
        _state.update(transform)
    }

    fun syncEntitlement(tapBalance: Long, isPremiumActive: Boolean, loaded: Boolean) {
        _state.update {
            it.copy(
                knownTapBalance = tapBalance.coerceAtLeast(0L),
                isPremiumActive = isPremiumActive,
                balanceLoaded = loaded
            )
        }
    }

    fun requestShowOverlay() {
        commandListener?.onShowOverlay()
    }

    fun requestHideOverlay() {
        commandListener?.onHideOverlay()
    }

    fun requestStart() {
        commandListener?.onStartTapping()
    }

    fun requestPause() {
        commandListener?.onPauseTapping()
    }

    fun requestEmergencyStop() {
        commandListener?.onEmergencyStop()
    }

    fun requestResetCounter() {
        commandListener?.onResetCounter()
    }

    fun requestConfigSync(
        intervalMs: Long,
        preset: SpeedPreset,
        targetX: Float,
        targetY: Float
    ) {
        _state.update {
            it.copy(
                activeIntervalMs = intervalMs,
                speedPreset = preset,
                targetXFraction = targetX,
                targetYFraction = targetY
            )
        }
        commandListener?.onConfigUpdated()
    }
}

interface AssistantCommandListener {
    fun onShowOverlay()
    fun onHideOverlay()
    fun onStartTapping()
    fun onPauseTapping()
    fun onEmergencyStop()
    fun onResetCounter()
    fun onConfigUpdated()
}

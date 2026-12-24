package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.MindTapApplication
import com.example.R
import com.example.core.tap.SpeedPreset
import com.example.core.tap.TapSafetyLimits
import com.example.data.repository.LocalTapDeductionResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Official Android AccessibilityService for MIND TAP.
 * - Never reads screen text or passwords (canRetrieveWindowContent = false in XML).
 * - Displays visible floating control pill + target reticle via TYPE_ACCESSIBILITY_OVERLAY
 *   ONLY when explicitly requested by the user.
 * - Stops immediately on Emergency Stop, screen off, service unbind, or safety ceiling.
 */
class MindTapAccessibilityService : AccessibilityService(), AssistantCommandListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var windowManager: WindowManager? = null
    private var controlPillView: View? = null
    private var targetReticleView: View? = null
    private var pillParams: WindowManager.LayoutParams? = null
    private var targetParams: WindowManager.LayoutParams? = null

    private var pillCountText: TextView? = null
    private var pillToggleText: TextView? = null

    private var isRunning = false
    private var isPaused = false
    private var isOverlayVisible = false
    private var sessionTapCount = 0
    private var sessionStartedAtMs: Long? = null
    private var activeIntervalMs = SpeedPreset.MEDIUM.defaultIntervalMs
    private var activePreset = SpeedPreset.MEDIUM
    private var targetXFraction = 0.85f
    private var targetYFraction = 0.65f

    private var pendingDeductionCount = 0
    private var currentSessionId: String? = null
    private var deductionInFlight = false

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                if (isRunning) {
                    onPauseTapping()
                }
            }
        }
    }

    private val tapRunnable = object : Runnable {
        override fun run() {
            if (!isRunning || isPaused) return

            val pm = getSystemService(PowerManager::class.java)
            if (pm != null && !pm.isInteractive) {
                onPauseTapping()
                return
            }

            val live = AssistantStateHolder.state.value
            if (!live.isPremiumActive && live.balanceLoaded && (live.knownTapBalance - pendingDeductionCount) <= 0L) {
                flushPendingDeductions()
                onEmergencyStop()
                AssistantStateHolder.update {
                    it.copy(lastErrorMessage = "نفد رصيد التكبيسات المجاني. اطلب اشتراك Premium للمتابعة.")
                }
                return
            }

            if (sessionTapCount >= TapSafetyLimits.MAX_CONTINUOUS_TAPS_PER_SESSION) {
                onEmergencyStop()
                AssistantStateHolder.update {
                    it.copy(lastErrorMessage = "تم الإيقاف التلقائي بعد بلوغ الحد الأقصى الآمن للجلسة.")
                }
                return
            }

            dispatchSingleTap()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WindowManager::class.java)
        AssistantStateHolder.commandListener = this

        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        serviceScope.launch {
            val prefs = (application as MindTapApplication).container.userPreferences
            val settings = prefs.settings.first()
            activeIntervalMs = settings.activeIntervalMs
            activePreset = settings.speedPreset
            targetXFraction = settings.targetXFraction
            targetYFraction = settings.targetYFraction
            AssistantStateHolder.update {
                it.copy(
                    serviceConnected = true,
                    status = AssistantRunStatus.IDLE,
                    activeIntervalMs = activeIntervalMs,
                    speedPreset = activePreset,
                    targetXFraction = targetXFraction,
                    targetYFraction = targetYFraction,
                    lastErrorMessage = null
                )
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Deliberately unused: MIND TAP does not read screen content, events, or text.
    }

    override fun onInterrupt() {
        onEmergencyStop()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanup()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanup()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun cleanup() {
        stopTapLoopAndPersist()
        removeOverlays()
        cancelStatusNotification()
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: Exception) {
            // Already unregistered
        }
        if (AssistantStateHolder.commandListener === this) {
            AssistantStateHolder.commandListener = null
        }
        AssistantStateHolder.update {
            it.copy(
                serviceConnected = false,
                overlayVisible = false,
                status = AssistantRunStatus.PERMISSION_REQUIRED
            )
        }
    }

    override fun onShowOverlay() {
        mainHandler.post {
            if (isOverlayVisible) return@post
            createAndAttachOverlays()
        }
    }

    override fun onHideOverlay() {
        mainHandler.post {
            stopTapLoopAndPersist()
            removeOverlays()
            cancelStatusNotification()
            AssistantStateHolder.update {
                it.copy(
                    overlayVisible = false,
                    status = AssistantRunStatus.IDLE,
                    sessionTapCount = 0,
                    sessionStartedAtMs = null
                )
            }
        }
    }

    override fun onStartTapping() {
        mainHandler.post {
            val live = AssistantStateHolder.state.value
            if (!live.balanceLoaded) {
                serviceScope.launch {
                    val repo = (application as MindTapApplication).container.localMindTapRepository
                    val user = repo.ensureLocalProfileProvisioned()
                    AssistantStateHolder.syncEntitlement(
                        tapBalance = user.tapBalance,
                        isPremiumActive = user.hasActivePremium(),
                        loaded = true
                    )
                    mainHandler.post { onStartTapping() }
                }
                return@post
            }
            if (!live.isPremiumActive && live.knownTapBalance <= 0L) {
                AssistantStateHolder.update {
                    it.copy(lastErrorMessage = "نفد رصيد التكبيسات المجاني (0). اطلب اشتراك Premium للمتابعة.")
                }
                return@post
            }

            if (!isOverlayVisible) {
                createAndAttachOverlays()
            }
            if (isRunning && !isPaused) return@post

            activeIntervalMs = TapSafetyLimits.clampInterval(live.activeIntervalMs)
            activePreset = live.speedPreset

            if (sessionStartedAtMs == null) {
                sessionStartedAtMs = System.currentTimeMillis()
                currentSessionId = java.util.UUID.randomUUID().toString()
            }
            isRunning = true
            isPaused = false
            setTargetTouchable(false)
            updateOverlayTexts()
            updateStatusNotification()

            AssistantStateHolder.update {
                it.copy(
                    status = AssistantRunStatus.RUNNING,
                    sessionStartedAtMs = sessionStartedAtMs,
                    lastErrorMessage = null
                )
            }
            mainHandler.removeCallbacks(tapRunnable)
            mainHandler.post(tapRunnable)
        }
    }

    override fun onPauseTapping() {
        mainHandler.post {
            if (!isRunning && !isPaused) return@post
            isPaused = true
            mainHandler.removeCallbacks(tapRunnable)
            flushPendingDeductions()
            setTargetTouchable(true)
            updateOverlayTexts()
            updateStatusNotification()
            AssistantStateHolder.update {
                it.copy(status = AssistantRunStatus.PAUSED)
            }
        }
    }

    override fun onEmergencyStop() {
        mainHandler.post {
            stopTapLoopAndPersist()
            setTargetTouchable(true)
            updateOverlayTexts()
            cancelStatusNotification()
            AssistantStateHolder.update {
                it.copy(
                    status = if (isOverlayVisible) AssistantRunStatus.READY else AssistantRunStatus.IDLE,
                    sessionTapCount = sessionTapCount,
                    sessionStartedAtMs = null
                )
            }
        }
    }

    override fun onResetCounter() {
        mainHandler.post {
            flushPendingDeductions()
            sessionTapCount = 0
            sessionStartedAtMs = if (isRunning && !isPaused) System.currentTimeMillis() else null
            updateOverlayTexts()
            AssistantStateHolder.update {
                it.copy(sessionTapCount = 0, sessionStartedAtMs = sessionStartedAtMs)
            }
        }
    }

    override fun onConfigUpdated() {
        mainHandler.post {
            val live = AssistantStateHolder.state.value
            activeIntervalMs = TapSafetyLimits.clampInterval(live.activeIntervalMs)
            activePreset = live.speedPreset
            targetXFraction = live.targetXFraction.coerceIn(0.08f, 0.92f)
            targetYFraction = live.targetYFraction.coerceIn(0.12f, 0.90f)
            repositionTargetFromFractions()
        }
    }

    private fun flushPendingDeductions() {
        val toDeduct = pendingDeductionCount
        if (toDeduct <= 0 || deductionInFlight) return
        val sessionId = currentSessionId ?: "local"
        val idempotencyKey = "assist_${sessionId}_${java.util.UUID.randomUUID()}"
        pendingDeductionCount = 0
        deductionInFlight = true
        serviceScope.launch {
            val repo = (application as MindTapApplication).container.localMindTapRepository
            val res = repo.deductTapsAtomic(
                amount = toDeduct,
                idempotencyKey = idempotencyKey,
                reason = "اللمس المساعد ($toDeduct ضغطة)"
            )
            deductionInFlight = false
            when (res) {
                is LocalTapDeductionResult.Success -> {
                    AssistantStateHolder.syncEntitlement(
                        tapBalance = res.newBalance,
                        isPremiumActive = res.isPremiumUnlimited,
                        loaded = true
                    )
                    if (!res.isPremiumUnlimited && res.newBalance <= 0L) {
                        mainHandler.post {
                            onEmergencyStop()
                            AssistantStateHolder.update {
                                it.copy(lastErrorMessage = "نفد رصيد التكبيسات المجاني. اطلب اشتراك Premium للمتابعة.")
                            }
                        }
                    }
                }
                is LocalTapDeductionResult.InsufficientBalance -> {
                    AssistantStateHolder.syncEntitlement(
                        tapBalance = res.currentBalance,
                        isPremiumActive = false,
                        loaded = true
                    )
                    mainHandler.post {
                        onEmergencyStop()
                        AssistantStateHolder.update { it.copy(lastErrorMessage = res.messageAr) }
                    }
                }
                is LocalTapDeductionResult.Error -> {
                    mainHandler.post {
                        onEmergencyStop()
                        AssistantStateHolder.update { it.copy(lastErrorMessage = res.messageAr) }
                    }
                }
            }
            if (pendingDeductionCount > 0) {
                mainHandler.post { flushPendingDeductions() }
            }
        }
    }

    private fun stopTapLoopAndPersist() {
        mainHandler.removeCallbacks(tapRunnable)
        flushPendingDeductions()
        val countToSave = sessionTapCount
        val started = sessionStartedAtMs
        val interval = activeIntervalMs
        val preset = activePreset
        isRunning = false
        isPaused = false
        sessionStartedAtMs = null

        if (countToSave > 0 && started != null) {
            val ended = System.currentTimeMillis()
            serviceScope.launch {
                val repo = (application as MindTapApplication).container.tapRepository
                repo.recordCompletedSession(started, ended, countToSave, interval, preset)
            }
        }
    }

    private fun dispatchSingleTap() {
        val (screenW, screenH) = currentScreenSizePx()
        val x = (targetXFraction.coerceIn(0.05f, 0.95f) * screenW).coerceIn(1f, (screenW - 1).toFloat())
        val y = (targetYFraction.coerceIn(0.08f, 0.94f) * screenH).coerceIn(1f, (screenH - 1).toFloat())

        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(
            path,
            0L,
            TapSafetyLimits.GESTURE_DURATION_MS
        )
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    mainHandler.post {
                        if (!isRunning || isPaused) return@post
                        sessionTapCount += 1
                        val live = AssistantStateHolder.state.value
                        pendingDeductionCount += 1
                        if (pendingDeductionCount >= 5 || (!live.isPremiumActive && (live.knownTapBalance - pendingDeductionCount) <= 0L)) {
                            flushPendingDeductions()
                        }
                        updateOverlayTexts()
                        if (sessionTapCount % 10 == 0) {
                            updateStatusNotification()
                        }
                        AssistantStateHolder.update {
                            it.copy(sessionTapCount = sessionTapCount)
                        }
                        val nextDelay = (activeIntervalMs - TapSafetyLimits.GESTURE_DURATION_MS)
                            .coerceAtLeast(55L)
                        mainHandler.postDelayed(tapRunnable, nextDelay)
                    }
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    mainHandler.post {
                        if (!isRunning || isPaused) return@post
                        // Respect system cancellation cleanly instead of flooding gestures
                        mainHandler.postDelayed(tapRunnable, activeIntervalMs)
                    }
                }
            },
            mainHandler
        )

        if (!dispatched) {
            onPauseTapping()
            AssistantStateHolder.update {
                it.copy(lastErrorMessage = "تعذّر إرسال اللمسة من النظام. تأكد أن الشاشة نشطة وغير محمية.")
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAndAttachOverlays() {
        val wm = windowManager ?: return
        val (screenW, screenH) = currentScreenSizePx()

        // 1. Target reticle (draggable when stopped/paused, pass-through when running)
        val reticleSize = dpToPx(56)
        val reticle = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#33E50914"))
                setStroke(dpToPx(3), Color.parseColor("#FFFF2E43"))
            }
            contentDescription = getString(R.string.overlay_target_desc)
        }
        val tParams = WindowManager.LayoutParams(
            reticleSize,
            reticleSize,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (targetXFraction * screenW - reticleSize / 2).toInt()
            y = (targetYFraction * screenH - reticleSize / 2).toInt()
        }
        attachDragListener(reticle, tParams) { finalX, finalY ->
            val (w, h) = currentScreenSizePx()
            targetXFraction = ((finalX + reticleSize / 2f) / w).coerceIn(0.08f, 0.92f)
            targetYFraction = ((finalY + reticleSize / 2f) / h).coerceIn(0.12f, 0.90f)
            serviceScope.launch {
                (application as MindTapApplication).container.userPreferences
                    .setTargetPosition(targetXFraction, targetYFraction)
            }
            AssistantStateHolder.update {
                it.copy(targetXFraction = targetXFraction, targetYFraction = targetYFraction)
            }
        }

        // 2. Floating glass control pill (always accessible for Emergency Stop)
        val pill = buildControlPillView()
        val pParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dpToPx(16)
            y = (screenH * 0.28f).toInt()
        }
        attachDragListener(pill, pParams) { _, _ -> }

        try {
            wm.addView(reticle, tParams)
            wm.addView(pill, pParams)
            targetReticleView = reticle
            targetParams = tParams
            controlPillView = pill
            pillParams = pParams
            isOverlayVisible = true
            updateOverlayTexts()
            AssistantStateHolder.update {
                it.copy(overlayVisible = true, status = AssistantRunStatus.READY)
            }
        } catch (_: Exception) {
            removeOverlays()
            AssistantStateHolder.update {
                it.copy(lastErrorMessage = "تعذّر إظهار الزر العائم. أعد تفعيل خدمة إمكانية الوصول.")
            }
        }
    }

    private fun buildControlPillView(): View {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(10), dpToPx(6), dpToPx(10), dpToPx(6))
            background = GradientDrawable().apply {
                cornerRadius = dpToPx(28).toFloat()
                setColor(Color.parseColor("#E610131D"))
                setStroke(dpToPx(1), Color.parseColor("#88FF2E43"))
            }
            elevation = dpToPx(8).toFloat()
        }

        val countTv = TextView(this).apply {
            setTextColor(Color.parseColor("#FFF6F7FB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dpToPx(6), dpToPx(4), dpToPx(8), dpToPx(4))
            text = "0"
        }

        val toggleTv = makePillButton(getString(R.string.overlay_start), "#FFE50914") {
            if (isRunning && !isPaused) onPauseTapping() else onStartTapping()
        }

        val stopTv = makePillButton(getString(R.string.overlay_stop), "#FF2A2F42") {
            onEmergencyStop()
        }

        val closeTv = makePillButton("×", "#FF1C2030") {
            onHideOverlay()
        }

        pillCountText = countTv
        pillToggleText = toggleTv

        container.addView(countTv)
        container.addView(spacer(6))
        container.addView(toggleTv)
        container.addView(spacer(6))
        container.addView(stopTv)
        container.addView(spacer(6))
        container.addView(closeTv)
        return container
    }

    private fun makePillButton(label: String, bgHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            gravity = Gravity.CENTER
            minHeight = dpToPx(36)
            setPadding(dpToPx(12), dpToPx(6), dpToPx(12), dpToPx(6))
            background = GradientDrawable().apply {
                cornerRadius = dpToPx(18).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun spacer(dp: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(dpToPx(dp), 1)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(
        view: View,
        params: WindowManager.LayoutParams,
        onDragEnded: (Int, Int) -> Unit
    ) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    try {
                        windowManager?.updateViewLayout(v, params)
                    } catch (_: Exception) {
                        // View removed
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) onDragEnded(params.x, params.y) else v.performClick()
                    true
                }
                else -> false
            }
        }
    }

    private fun setTargetTouchable(touchable: Boolean) {
        val reticle = targetReticleView ?: return
        val params = targetParams ?: return
        params.flags = if (touchable) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        reticle.alpha = if (touchable) 1.0f else 0.42f
        try {
            windowManager?.updateViewLayout(reticle, params)
        } catch (_: Exception) {
            // Ignored if detached
        }
    }

    private fun repositionTargetFromFractions() {
        val reticle = targetReticleView ?: return
        val params = targetParams ?: return
        val (screenW, screenH) = currentScreenSizePx()
        val half = params.width / 2
        params.x = (targetXFraction * screenW - half).toInt()
        params.y = (targetYFraction * screenH - half).toInt()
        try {
            windowManager?.updateViewLayout(reticle, params)
        } catch (_: Exception) {
            // Ignored
        }
    }

    private fun updateOverlayTexts() {
        pillCountText?.text = getString(R.string.overlay_count_format, sessionTapCount)
        val runningNow = isRunning && !isPaused
        pillToggleText?.text = if (runningNow) {
            getString(R.string.overlay_pause)
        } else {
            getString(R.string.overlay_start)
        }
        pillToggleText?.background = GradientDrawable().apply {
            cornerRadius = dpToPx(18).toFloat()
            setColor(
                if (runningNow) Color.parseColor("#FFFFB020")
                else Color.parseColor("#FFE50914")
            )
        }
    }

    private fun removeOverlays() {
        val wm = windowManager
        targetReticleView?.let {
            try {
                wm?.removeView(it)
            } catch (_: Exception) {
            }
        }
        controlPillView?.let {
            try {
                wm?.removeView(it)
            } catch (_: Exception) {
            }
        }
        targetReticleView = null
        controlPillView = null
        targetParams = null
        pillParams = null
        pillCountText = null
        pillToggleText = null
        isOverlayVisible = false
    }

    private fun updateStatusNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getBroadcast(
            this,
            11,
            Intent(this, EmergencyStopReceiver::class.java).apply {
                action = EmergencyStopReceiver.ACTION_EMERGENCY_STOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleIntent = PendingIntent.getBroadcast(
            this,
            12,
            Intent(this, EmergencyStopReceiver::class.java).apply {
                action = EmergencyStopReceiver.ACTION_TOGGLE_PAUSE
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val runningNow = isRunning && !isPaused
        val notification = NotificationCompat.Builder(this, MindTapApplication.CHANNEL_ASSISTANT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(
                if (runningNow) getString(R.string.notif_running_title)
                else getString(R.string.notif_paused_title)
            )
            .setContentText(
                if (runningNow) getString(R.string.notif_running_body, sessionTapCount)
                else getString(R.string.notif_paused_body)
            )
            .setOngoing(runningNow)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(
                0,
                if (runningNow) getString(R.string.notif_action_pause)
                else getString(R.string.notif_action_resume),
                toggleIntent
            )
            .addAction(0, getString(R.string.notif_action_stop), stopIntent)
            .build()

        try {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }

    private fun cancelStatusNotification() {
        NotificationManagerCompat.from(this).cancel(NOTIFICATION_ID)
    }

    private fun currentScreenSizePx(): Pair<Int, Int> {
        val wm = windowManager ?: return 1080 to 2400
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            bounds.width().coerceAtLeast(1) to bounds.height().coerceAtLeast(1)
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay?.getRealMetrics(dm)
            dm.widthPixels.coerceAtLeast(1) to dm.heightPixels.coerceAtLeast(1)
        }
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val NOTIFICATION_ID = 4001
    }
}

package com.example.core.tap

enum class SpeedPreset(
    val id: String,
    val labelAr: String,
    val defaultIntervalMs: Long
) {
    SLOW("slow", "بطيء", 450L),
    MEDIUM("medium", "متوسط", 220L),
    FAST("fast", "سريع", 120L),
    CUSTOM("custom", "مخصص", 300L);

    companion object {
        fun fromId(id: String): SpeedPreset = entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

object TapSafetyLimits {
    /** Minimum safe interval between consecutive gestures (max 10 taps/sec). */
    const val MIN_INTERVAL_MS: Long = 100L

    /** Maximum interval between consecutive gestures (0.5 taps/sec). */
    const val MAX_INTERVAL_MS: Long = 2000L

    /** Safe tap stroke duration in ms so Android registers a clean tap. */
    const val GESTURE_DURATION_MS: Long = 45L

    /** Optional session safety ceiling so an unattended phone cannot tap indefinitely. */
    const val MAX_CONTINUOUS_TAPS_PER_SESSION: Int = 50_000

    fun clampInterval(intervalMs: Long): Long {
        return intervalMs.coerceIn(MIN_INTERVAL_MS, MAX_INTERVAL_MS)
    }

    fun tapsPerSecond(intervalMs: Long): Double {
        val safe = clampInterval(intervalMs)
        return 1000.0 / safe.toDouble()
    }

    fun formatTapsPerSecond(intervalMs: Long): String {
        val rate = tapsPerSecond(intervalMs)
        return String.format(java.util.Locale.US, "%.1f", rate)
    }
}

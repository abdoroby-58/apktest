package com.example.data.repository

import com.example.core.tap.SpeedPreset
import com.example.data.local.TapSessionDao
import com.example.data.local.TapSessionEntity
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class TapRepository(private val tapSessionDao: TapSessionDao) {
    val recentSessions: Flow<List<TapSessionEntity>> = tapSessionDao.observeRecentSessions()
    val totalTapsAllTime: Flow<Long> = tapSessionDao.observeTotalTaps()

    fun observeTodayTaps(): Flow<Long> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return tapSessionDao.observeTapsSince(cal.timeInMillis)
    }

    suspend fun recordCompletedSession(
        startedAtMs: Long,
        endedAtMs: Long,
        tapCount: Int,
        intervalMs: Long,
        preset: SpeedPreset
    ) {
        if (tapCount <= 0) return
        tapSessionDao.insertSession(
            TapSessionEntity(
                startedAtMs = startedAtMs,
                endedAtMs = endedAtMs.coerceAtLeast(startedAtMs),
                tapCount = tapCount,
                intervalMs = intervalMs,
                speedPresetId = preset.id
            )
        )
    }

    suspend fun clearHistory() {
        tapSessionDao.clearAll()
    }
}

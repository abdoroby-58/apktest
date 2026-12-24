package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.core.security.LocalAdminAuthStore
import com.example.core.security.SecureSessionStore
import com.example.data.local.MindTapDatabase
import com.example.data.local.UserPreferences
import com.example.data.repository.LocalMindTapRepository
import com.example.data.repository.TapRepository

class AppContainer(application: Application) {
    val sessionStore = SecureSessionStore(application)
    val adminAuthStore = LocalAdminAuthStore(application)
    val userPreferences = UserPreferences(application)
    val database = MindTapDatabase.getInstance(application)
    val tapRepository = TapRepository(database.tapSessionDao())
    val localMindTapRepository = LocalMindTapRepository(database, sessionStore)
}

class MindTapApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val assistantChannel = NotificationChannel(
                CHANNEL_ASSISTANT,
                getString(R.string.channel_assistant_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_assistant_desc)
                setShowBadge(false)
            }
            val noticesChannel = NotificationChannel(
                CHANNEL_NOTICES,
                getString(R.string.channel_notices_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.channel_notices_desc)
            }
            manager.createNotificationChannel(assistantChannel)
            manager.createNotificationChannel(noticesChannel)
        }
    }

    companion object {
        const val CHANNEL_ASSISTANT = "mindtap_assistant_status"
        const val CHANNEL_NOTICES = "mindtap_developer_notices"
    }
}

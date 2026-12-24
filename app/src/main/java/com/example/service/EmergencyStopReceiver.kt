package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class EmergencyStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_EMERGENCY_STOP -> AssistantStateHolder.requestEmergencyStop()
            ACTION_TOGGLE_PAUSE -> {
                val current = AssistantStateHolder.state.value.status
                if (current == AssistantRunStatus.RUNNING) {
                    AssistantStateHolder.requestPause()
                } else if (current == AssistantRunStatus.PAUSED || current == AssistantRunStatus.READY) {
                    AssistantStateHolder.requestStart()
                }
            }
        }
    }

    companion object {
        const val ACTION_EMERGENCY_STOP = "com.aistudio.mindtap.ACTION_EMERGENCY_STOP"
        const val ACTION_TOGGLE_PAUSE = "com.aistudio.mindtap.ACTION_TOGGLE_PAUSE"
    }
}

package com.example.idialer.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CallNotificationReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_HANG_UP = "com.example.idialer.ACTION_HANG_UP"
        const val ACTION_TOGGLE_MUTE = "com.example.idialer.ACTION_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.example.idialer.ACTION_TOGGLE_SPEAKER"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val service = IDialerInCallService.instance ?: return
        when (intent.action) {
            ACTION_HANG_UP -> service.hangUpActiveCall()
            ACTION_TOGGLE_MUTE -> service.toggleMute()
            ACTION_TOGGLE_SPEAKER -> service.toggleSpeaker()
        }
    }
}

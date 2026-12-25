package com.example.idialer.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import androidx.core.app.NotificationCompat
import com.example.idialer.MainActivity
import com.example.idialer.data.IDialerStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object ActiveCallHolder {
    var service: IDialerInCallService? = null
    var currentCall: Call? = null

    private val _callState = MutableStateFlow(Call.STATE_NEW)
    val callState: StateFlow<Int> = _callState

    private val _callerNumber = MutableStateFlow("")
    val callerNumber: StateFlow<String> = _callerNumber

    private val _callerName = MutableStateFlow("")
    val callerName: StateFlow<String> = _callerName

    private val _isIncoming = MutableStateFlow(false)
    val isIncoming: StateFlow<Boolean> = _isIncoming

    fun updateState(state: Int) {
        _callState.value = state
    }

    fun updateCallInfo(name: String, number: String, incoming: Boolean) {
        _callerName.value = name
        _callerNumber.value = number
        _isIncoming.value = incoming
    }

    fun setMuted(muted: Boolean) {
        service?.setMuted(muted)
    }

    fun setSpeaker(enabled: Boolean) {
        val route = if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
        service?.setAudioRoute(route)
    }
}

class IDialerInCallService : InCallService() {

    private var wasAnswered = false
    private var customRingtone: Ringtone? = null

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            if (state == Call.STATE_ACTIVE) {
                wasAnswered = true
                stopCustomRingtone()
            } else if (state == Call.STATE_DISCONNECTED) {
                stopCustomRingtone()
            }
            ActiveCallHolder.updateState(state)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ActiveCallHolder.service = this
        ensureNotificationChannel()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopCustomRingtone()
        if (ActiveCallHolder.service == this) ActiveCallHolder.service = null
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        wasAnswered = false
        val number = call.details?.handle?.schemeSpecificPart ?: "Unknown"
        val incoming = call.state == Call.STATE_RINGING
        val displayName = IDialerStore.lookupContactName(this, number) ?: number

        // Auto-reject blocked / blacklisted calls & post notification
        if (incoming && IDialerStore.isBlocked(this, number)) {
            call.reject(false, null)
            postNotification(
                id = (System.currentTimeMillis() and 0x7FFF).toInt(),
                title = "Blocked Call",
                body = "Rejected call from $displayName"
            )
            return
        }

        ActiveCallHolder.currentCall = call
        call.registerCallback(callCallback)
        ActiveCallHolder.updateCallInfo(displayName, number, incoming)
        ActiveCallHolder.updateState(call.state)

        if (incoming) {
            postNotification(
                id = 1001,
                title = "Incoming Call",
                body = displayName
            )
            // Play specific contact ringtone if configured
            val customUri = IDialerStore.getContactRingtone(this, number)
            if (customUri != null) {
                runCatching {
                    stopCustomRingtone()
                    customRingtone = RingtoneManager.getRingtone(this, Uri.parse(customUri))
                    customRingtone?.play()
                }
            }
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("show_call_screen", true)
            putExtra("caller_name", displayName)
            putExtra("caller_number", number)
            putExtra("is_incoming", incoming)
        }
        startActivity(intent)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        stopCustomRingtone()
        call.unregisterCallback(callCallback)

        val number = call.details?.handle?.schemeSpecificPart ?: "Unknown"
        val displayName = IDialerStore.lookupContactName(this, number) ?: number
        val wasIncoming = ActiveCallHolder.isIncoming.value

        if (wasIncoming && !wasAnswered) {
            postNotification(
                id = (System.currentTimeMillis() and 0x7FFF).toInt(),
                title = "Missed Call",
                body = "Missed call from $displayName"
            )
        }

        if (ActiveCallHolder.currentCall == call) {
            ActiveCallHolder.currentCall = null
            ActiveCallHolder.updateState(Call.STATE_DISCONNECTED)
        }
    }

    private fun stopCustomRingtone() {
        runCatching { customRingtone?.stop() }
        customRingtone = null
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                "idialer_calls",
                "iDialer Call Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }
    }

    private fun postNotification(id: Int, title: String, body: String) {
        ensureNotificationChannel()
        val intent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            this,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, "idialer_calls")
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, notif)
    }
}

package com.example.idialer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.example.idialer.MainActivity
import com.example.idialer.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ActiveCallHolder {
    private val _callState = MutableStateFlow(Call.STATE_NEW)
    val callState: StateFlow<Int> = _callState.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isSpeaker = MutableStateFlow(false)
    val isSpeaker: StateFlow<Boolean> = _isSpeaker.asStateFlow()

    private val _isOnHold = MutableStateFlow(false)
    val isOnHold: StateFlow<Boolean> = _isOnHold.asStateFlow()

    var currentCall: Call? = null
        private set

    fun setCall(call: Call?) {
        currentCall = call
        _callState.value = call?.state ?: Call.STATE_DISCONNECTED
        _isOnHold.value = (call?.state == Call.STATE_HOLDING)
    }

    fun updateState(state: Int) {
        _callState.value = state
        _isOnHold.value = (state == Call.STATE_HOLDING)
    }

    fun updateAudioState(muted: Boolean, speaker: Boolean) {
        _isMuted.value = muted
        _isSpeaker.value = speaker
    }

    fun answer() {
        currentCall?.answer(0)
    }

    fun disconnect() {
        currentCall?.disconnect()
    }

    fun setMuted(muted: Boolean) {
        _isMuted.value = muted
        IDialerInCallService.instance?.setCallMuted(muted)
    }

    fun setSpeaker(enabled: Boolean) {
        _isSpeaker.value = enabled
        IDialerInCallService.instance?.setCallSpeaker(enabled)
    }

    fun toggleMute() {
        IDialerInCallService.instance?.toggleMute()
    }

    fun toggleSpeaker() {
        IDialerInCallService.instance?.toggleSpeaker()
    }

    fun toggleHold() {
        val call = currentCall ?: return
        if (call.state == Call.STATE_HOLDING) {
            call.unhold()
        } else {
            call.hold()
        }
    }
}

class IDialerInCallService : InCallService() {

    companion object {
        var instance: IDialerInCallService? = null
        private const val CALL_CHANNEL_ID = "idialer_active_calls"
        private const val CALL_NOTIFICATION_ID = 1001
    }

    private var activeCall: Call? = null
    private var isMuted = false
    private var isSpeakerOn = false

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            super.onStateChanged(call, state)
            ActiveCallHolder.updateState(state)
            when (state) {
                Call.STATE_DIALING,
                Call.STATE_CONNECTING,
                Call.STATE_ACTIVE,
                Call.STATE_HOLDING -> {
                    showOrUpdateCallNotification(
                        callerName = call.details?.callerDisplayName.orEmpty(),
                        callerNumber = call.details?.handle?.schemeSpecificPart.orEmpty(),
                        callStartMillis = call.details?.connectTimeMillis?.takeIf { it > 0 }
                            ?: System.currentTimeMillis()
                    )
                }
                Call.STATE_DISCONNECTED -> {
                    dismissCallNotification()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        createCallNotificationChannel()
    }

    override fun onDestroy() {
        super.onDestroy()
        dismissCallNotification()
        ActiveCallHolder.setCall(null)
        if (instance == this) instance = null
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        activeCall = call
        ActiveCallHolder.setCall(call)
        call.registerCallback(callCallback)

        val callerName = call.details?.callerDisplayName.orEmpty()
        val callerNumber = call.details?.handle?.schemeSpecificPart.orEmpty()
        val startMillis = call.details?.connectTimeMillis?.takeIf { it > 0 }
            ?: System.currentTimeMillis()

        // Show ongoing notification immediately for active/dialing calls
        if (call.state != Call.STATE_DISCONNECTED) {
            showOrUpdateCallNotification(callerName, callerNumber, startMillis)
        }

        // Bring MainActivity / InCallScreen to the front
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra("open_in_call", true)
        }
        startActivity(intent)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        if (activeCall == call) {
            activeCall = calls.firstOrNull()
            ActiveCallHolder.setCall(activeCall)
        }
        if (activeCall == null) {
            dismissCallNotification()
        }
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        audioState ?: return
        isMuted = audioState.isMuted
        isSpeakerOn = (audioState.route == CallAudioState.ROUTE_SPEAKER)
        ActiveCallHolder.updateAudioState(isMuted, isSpeakerOn)

        activeCall?.let { call ->
            showOrUpdateCallNotification(
                callerName = call.details?.callerDisplayName.orEmpty(),
                callerNumber = call.details?.handle?.schemeSpecificPart.orEmpty(),
                callStartMillis = call.details?.connectTimeMillis?.takeIf { it > 0 }
                    ?: System.currentTimeMillis()
            )
        }
    }

    private fun createCallNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CALL_CHANNEL_ID,
            "Active Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Shows ongoing and incoming call alerts"
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun showOrUpdateCallNotification(
        callerName: String,
        callerNumber: String,
        callStartMillis: Long
    ) {
        val openCallIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra("open_in_call", true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openCallIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hangUpPendingIntent = PendingIntent.getBroadcast(
            this,
            1,
            Intent(this, CallNotificationReceiver::class.java).apply {
                action = CallNotificationReceiver.ACTION_HANG_UP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mutePendingIntent = PendingIntent.getBroadcast(
            this,
            2,
            Intent(this, CallNotificationReceiver::class.java).apply {
                action = CallNotificationReceiver.ACTION_TOGGLE_MUTE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val speakerPendingIntent = PendingIntent.getBroadcast(
            this,
            3,
            Intent(this, CallNotificationReceiver::class.java).apply {
                action = CallNotificationReceiver.ACTION_TOGGLE_SPEAKER
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val displayName = callerName.ifBlank { callerNumber.ifBlank { "Unknown" } }
        val callerPerson = Person.Builder()
            .setName(displayName)
            .setImportant(true)
            .build()

        val notification = Notification.Builder(this, CALL_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_CALL)
            .setUsesChronometer(true)
            .setWhen(callStartMillis)
            .setShowWhen(true)
            .setStyle(Notification.CallStyle.forOngoingCall(callerPerson, hangUpPendingIntent))
            .addPerson(callerPerson)
            .addAction(
                Notification.Action.Builder(
                    null,
                    if (isMuted) "Unmute" else "Mute",
                    mutePendingIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null,
                    if (isSpeakerOn) "Earpiece" else "Speaker",
                    speakerPendingIntent
                ).build()
            )
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                CALL_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            )
        } else {
            startForeground(CALL_NOTIFICATION_ID, notification)
        }
    }

    fun dismissCallNotification() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        val manager = getSystemService(NotificationManager::class.java)
        manager?.cancel(CALL_NOTIFICATION_ID)
    }

    fun hangUpActiveCall() {
        (activeCall ?: calls.firstOrNull())?.disconnect()
        dismissCallNotification()
    }

    fun setCallMuted(muted: Boolean) {
        isMuted = muted
        setMuted(muted)
    }

    fun setCallSpeaker(enabled: Boolean) {
        isSpeakerOn = enabled
        setAudioRoute(
            if (enabled) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
        )
    }

    fun toggleMute() {
        setCallMuted(!isMuted)
    }

    fun toggleSpeaker() {
        setCallSpeaker(!isSpeakerOn)
    }
}

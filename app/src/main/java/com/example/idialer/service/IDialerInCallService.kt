package com.example.idialer.service

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.example.idialer.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object ActiveCallHolder {
    var service: IDialerInCallService? = null
    var currentCall: Call? = null

    private val _callState = MutableStateFlow(Call.STATE_NEW)
    val callState: StateFlow<Int> = _callState

    private val _callerNumber = MutableStateFlow("")
    val callerNumber: StateFlow<String> = _callerNumber

    private val _isIncoming = MutableStateFlow(false)
    val isIncoming: StateFlow<Boolean> = _isIncoming

    fun updateState(state: Int) {
        _callState.value = state
    }

    fun updateCallInfo(number: String, incoming: Boolean) {
        _callerNumber.value = number
        _isIncoming.value = incoming
    }

    fun setMuted(muted: Boolean) {
        service?.setMuted(muted)
    }

    fun setSpeaker(enabled: Boolean) {
        val route = if (enabled) {
            CallAudioState.ROUTE_SPEAKER
        } else {
            CallAudioState.ROUTE_EARPIECE
        }
        service?.setAudioRoute(route)
    }
}

class IDialerInCallService : InCallService() {

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            ActiveCallHolder.updateState(state)
        }
    }

    override fun onCreate() {
        super.onCreate()
        ActiveCallHolder.service = this
    }

    override fun onDestroy() {
        super.onDestroy()
        if (ActiveCallHolder.service == this) {
            ActiveCallHolder.service = null
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        ActiveCallHolder.currentCall = call
        call.registerCallback(callCallback)

        val number = call.details?.handle?.schemeSpecificPart ?: "Unknown"
        val incoming = call.state == Call.STATE_RINGING
        ActiveCallHolder.updateCallInfo(number, incoming)
        ActiveCallHolder.updateState(call.state)

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("show_call_screen", true)
            putExtra("caller_number", number)
            putExtra("is_incoming", incoming)
        }
        startActivity(intent)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        if (ActiveCallHolder.currentCall == call) {
            ActiveCallHolder.currentCall = null
            ActiveCallHolder.updateState(Call.STATE_DISCONNECTED)
        }
    }
}

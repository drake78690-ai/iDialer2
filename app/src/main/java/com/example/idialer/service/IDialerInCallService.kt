package com.example.idialer.service

import android.content.Intent
import android.telecom.Call
import android.telecom.InCallService
import com.example.idialer.MainActivity

object ActiveCallHolder {
    var currentCall: Call? = null
    var callerNumber: String = ""
    var isIncoming: Boolean = false
}

class IDialerInCallService : InCallService() {

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        ActiveCallHolder.currentCall = call
        ActiveCallHolder.callerNumber = call.details?.handle?.schemeSpecificPart ?: "Unknown"
        ActiveCallHolder.isIncoming = call.state == Call.STATE_RINGING

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("show_call_screen", true)
            putExtra("caller_number", ActiveCallHolder.callerNumber)
            putExtra("is_incoming", ActiveCallHolder.isIncoming)
        }
        startActivity(intent)
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        if (ActiveCallHolder.currentCall == call) {
            ActiveCallHolder.currentCall = null
        }
    }
}

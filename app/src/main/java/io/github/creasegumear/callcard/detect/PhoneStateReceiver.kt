package io.github.creasegumear.callcard.detect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import io.github.creasegumear.callcard.model.CallSource
import io.github.creasegumear.callcard.model.IncomingCall
import io.github.creasegumear.callcard.ui.AttentionNotifier

/**
 * Carrier calls: Android sends RINGING twice; the second copy carries the number
 * (needs READ_CALL_LOG). Google Voice VoIP calls also trigger this broadcast, with a
 * null number, so they're ignored here and handled by [GvNotificationListener].
 * OFFHOOK / IDLE hide the card for both call types.
 */
class PhoneStateReceiver : BroadcastReceiver() {

    @Suppress("DEPRECATION") // EXTRA_INCOMING_NUMBER: deprecated but verified working on Pixel 8
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        when (intent.getStringExtra(TelephonyManager.EXTRA_STATE)) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                if (!number.isNullOrBlank()) {
                    CallDetector.onIncoming(context, IncomingCall(number, CallSource.CARRIER))
                }
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> CallDetector.onCallEnded(context, "answered")
            TelephonyManager.EXTRA_STATE_IDLE -> {
                CallDetector.onCallEnded(context, "ended")
                AttentionNotifier.check(context) // cheap; catches revoked permissions
            }
        }
    }
}

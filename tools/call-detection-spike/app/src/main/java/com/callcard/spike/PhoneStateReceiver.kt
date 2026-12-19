package com.callcard.spike

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager

/**
 * Spike 1a. Manifest-registered PHONE_STATE receiver.
 * Expectation: with READ_CALL_LOG granted, the system sends this broadcast twice per
 * state change — once without the number, once with EXTRA_INCOMING_NUMBER filled in.
 * The log will show whether that still holds.
 */
class PhoneStateReceiver : BroadcastReceiver() {

    @Suppress("DEPRECATION") // EXTRA_INCOMING_NUMBER is deprecated but is the thing we're testing
    override fun onReceive(context: Context, intent: Intent) {
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        val hasKey = intent.hasExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        val number = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        val extras = intent.extras?.keySet()?.sorted()

        SpikeLog.log(
            context, "phone",
            "PHONE_STATE state=$state numberKey=$hasKey number=${number ?: "null"} extras=$extras\n" +
                CallStateProbe.snapshot(context),
        )

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> if (!number.isNullOrEmpty()) {
                val name = ContactProbe.byNumber(context, "phone", number)
                OverlayProbe.show(context, "carrier", name ?: "(not in contacts)", number)
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> OverlayProbe.hide(context, "answered/offhook")
            TelephonyManager.EXTRA_STATE_IDLE -> OverlayProbe.hide(context, "idle")
        }
    }
}

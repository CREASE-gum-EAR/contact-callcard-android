package com.callcard.spike

import android.content.Context
import android.media.AudioManager
import android.telecom.TelecomManager
import android.telephony.TelephonyManager

/**
 * One-line snapshot of what the system reports about calls right now.
 * Spike 3: if a Google Voice VoIP call rings and telecom.inCall=true but
 * telecom.managed=false, GV is using a self-managed ConnectionService (visible to Telecom).
 */
object CallStateProbe {
    fun snapshot(ctx: Context): String {
        val tel = try {
            when (ctx.getSystemService(TelephonyManager::class.java).callStateForSubscription) {
                TelephonyManager.CALL_STATE_IDLE -> "IDLE"
                TelephonyManager.CALL_STATE_RINGING -> "RINGING"
                TelephonyManager.CALL_STATE_OFFHOOK -> "OFFHOOK"
                else -> "?"
            }
        } catch (e: SecurityException) {
            "no-permission"
        }

        val telecom = ctx.getSystemService(TelecomManager::class.java)
        val inCall = try { telecom.isInCall.toString() } catch (e: SecurityException) { "no-permission" }
        val managed = try { telecom.isInManagedCall.toString() } catch (e: SecurityException) { "no-permission" }

        val audio = when (ctx.getSystemService(AudioManager::class.java).mode) {
            AudioManager.MODE_NORMAL -> "NORMAL"
            AudioManager.MODE_RINGTONE -> "RINGTONE"
            AudioManager.MODE_IN_CALL -> "IN_CALL"
            AudioManager.MODE_IN_COMMUNICATION -> "IN_COMMUNICATION"
            AudioManager.MODE_CALL_SCREENING -> "CALL_SCREENING"
            AudioManager.MODE_CALL_REDIRECT -> "CALL_REDIRECT"
            AudioManager.MODE_COMMUNICATION_REDIRECT -> "COMMUNICATION_REDIRECT"
            else -> "other"
        }

        return "state: tel=$tel telecom.inCall=$inCall telecom.managed=$managed audio=$audio"
    }
}

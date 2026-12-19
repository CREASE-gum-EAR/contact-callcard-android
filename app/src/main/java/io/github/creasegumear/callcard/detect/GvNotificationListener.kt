package io.github.creasegumear.callcard.detect

import android.app.Notification
import android.app.Person
import android.content.ComponentName
import android.net.Uri
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import io.github.creasegumear.callcard.model.CallSource
import io.github.creasegumear.callcard.model.IncomingCall

/**
 * Google Voice VoIP calls. GV posts a CallStyle notification for the incoming call:
 * category=call, android.callType=1, android.callPerson.uri = "tel:%2B1…" (URL-encoded E.164).
 * After answer it posts a separate callType=2 "Ongoing call" notification, which is ignored.
 */
class GvNotificationListener : NotificationListenerService() {

    companion object {
        const val GOOGLE_VOICE = "com.google.android.apps.googlevoice"
    }

    private var ringingKey: String? = null

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != GOOGLE_VOICE) return
        val n = sbn.notification
        if (n.category != Notification.CATEGORY_CALL) return
        if (n.extras.getInt(Notification.EXTRA_CALL_TYPE, -1) != Notification.CallStyle.CALL_TYPE_INCOMING) return

        val number = numberFrom(n)
        if (number == null) {
            Log.w(CallDetector.TAG, "GV incoming call without a number; no card")
            return
        }
        ringingKey = sbn.key
        CallDetector.onIncoming(this, IncomingCall(number, CallSource.GOOGLE_VOICE))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        if (sbn.key == ringingKey) {
            ringingKey = null
            CallDetector.onCallEnded(this, "GV ringing notification removed")
        }
    }

    override fun onListenerDisconnected() {
        // Ask Android to reconnect us rather than silently stopping GV detection.
        requestRebind(ComponentName(this, GvNotificationListener::class.java))
    }

    private fun numberFrom(n: Notification): String? {
        val e = n.extras
        val people = buildList {
            e.getParcelable(Notification.EXTRA_CALL_PERSON, Person::class.java)?.let { add(it) }
            e.getParcelableArrayList(Notification.EXTRA_PEOPLE_LIST, Person::class.java)?.let { addAll(it) }
        }
        return people.firstNotNullOfOrNull { p ->
            p.uri?.let(Uri::parse)?.takeIf { it.scheme == "tel" }?.schemeSpecificPart?.takeIf { it.isNotBlank() }
        }
    }
}

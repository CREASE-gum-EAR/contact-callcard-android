package com.callcard.spike

import android.app.Notification
import android.app.Person
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Spikes 2 + 3. Dumps every notification from Google Voice and the Pixel Phone app,
 * plus any notification from any app with category=call, along with a call-state snapshot.
 * For a GV incoming call it also tries to parse a number or name and shows the test overlay.
 */
class NotifListener : NotificationListenerService() {

    companion object {
        const val GOOGLE_VOICE = "com.google.android.apps.googlevoice"
        const val PIXEL_DIALER = "com.google.android.dialer"
        private val WATCHED = setOf(GOOGLE_VOICE, PIXEL_DIALER)
        private const val MAX_VALUE = 300
    }

    private var gvOverlayKey: String? = null

    override fun onListenerConnected() {
        SpikeLog.log(this, "notif", "listener connected")
    }

    override fun onListenerDisconnected() {
        SpikeLog.log(this, "notif", "listener DISCONNECTED")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val n = sbn.notification
        val isCall = n.category == Notification.CATEGORY_CALL
        if (sbn.packageName !in WATCHED && !isCall) return

        SpikeLog.log(this, "notif", "POSTED ${describe(sbn)}\n${CallStateProbe.snapshot(this)}")

        // Only the ringing notification (callType=INCOMING). GV re-posts an "Ongoing call"
        // CallStyle notification after answer (callType=2), which must not re-show the card.
        val callType = n.extras.getInt(Notification.EXTRA_CALL_TYPE, -1)
        if (sbn.packageName == GOOGLE_VOICE && isCall && callType == Notification.CallStyle.CALL_TYPE_INCOMING) {
            handleGvCall(sbn)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val n = sbn.notification
        if (sbn.packageName !in WATCHED && n.category != Notification.CATEGORY_CALL) return
        SpikeLog.log(this, "notif", "REMOVED pkg=${sbn.packageName} key=${sbn.key}\n${CallStateProbe.snapshot(this)}")
        if (sbn.key == gvOverlayKey) {
            gvOverlayKey = null
            OverlayProbe.hide(this, "GV notification removed")
        }
    }

    private fun handleGvCall(sbn: StatusBarNotification) {
        val e = sbn.notification.extras
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val person = e.getParcelable(Notification.EXTRA_CALL_PERSON, Person::class.java)

        // Person URI is "tel:%2B1..." (URL-encoded), so decode it rather than stripping
        // to digits (which turned "%2B" into a stray "2"). Fall back to title/text.
        val fromUri = person?.uri
            ?.let { android.net.Uri.parse(it) }
            ?.takeIf { it.scheme == "tel" }
            ?.schemeSpecificPart
        val number = fromUri ?: listOf(title, text).firstNotNullOfOrNull { s ->
            val digits = s.filter { it.isDigit() || it == '+' }
            digits.takeIf { it.count(Char::isDigit) >= 7 }
        }
        SpikeLog.log(
            this, "gv",
            "parsed: title='$title' text='$text' person=${person?.let(::describePerson)} number=$number",
        )

        val name = number?.let { ContactProbe.byNumber(this, "gv", it) }
        val displayName = person?.name?.toString()?.takeIf { it.isNotBlank() } ?: title
        if (name == null && displayName.isNotBlank()) ContactProbe.byName(this, "gv", displayName)

        gvOverlayKey = sbn.key
        OverlayProbe.show(this, "google-voice", name ?: displayName.ifBlank { "(no name)" }, number ?: text)
    }

    private fun describe(sbn: StatusBarNotification): String {
        val n = sbn.notification
        val sb = StringBuilder()
        sb.append("pkg=${sbn.packageName} id=${sbn.id} tag=${sbn.tag} key=${sbn.key}\n")
        sb.append("  postTime=${sbn.postTime} channel=${n.channelId} category=${n.category} ")
        sb.append("ongoing=${sbn.isOngoing} flags=0x${Integer.toHexString(n.flags)} ")
        sb.append("fullScreenIntent=${n.fullScreenIntent != null} style=${n.extras.getString(Notification.EXTRA_TEMPLATE)}\n")
        n.actions?.forEachIndexed { i, a -> sb.append("  action[$i]='${a.title}'\n") }
        sb.append(dumpBundle(n.extras, "  "))
        return sb.toString().trimEnd()
    }

    @Suppress("DEPRECATION") // Bundle.get(key) is the simplest way to dump unknown extras
    private fun dumpBundle(b: Bundle, indent: String): String {
        val sb = StringBuilder()
        for (key in b.keySet().sorted()) {
            val v = try { b.get(key) } catch (e: Exception) { "<unreadable: ${e.javaClass.simpleName}>" }
            sb.append("${indent}extra $key = ${describeValue(v).take(MAX_VALUE)}\n")
        }
        return sb.toString()
    }

    private fun describeValue(v: Any?): String = when (v) {
        null -> "null"
        is CharSequence -> "'$v'"
        is Person -> describePerson(v)
        is Array<*> -> v.joinToString(prefix = "[", postfix = "]") { describeValue(it) }
        is Collection<*> -> v.joinToString(prefix = "[", postfix = "]") { describeValue(it) }
        is Bundle -> "Bundle{" + v.keySet().joinToString() + "}"
        is IntArray -> v.contentToString()
        is LongArray -> v.contentToString()
        else -> "${v.javaClass.simpleName}($v)"
    }

    private fun describePerson(p: Person) =
        "Person(name='${p.name}', uri=${p.uri}, key=${p.key}, important=${p.isImportant})"
}

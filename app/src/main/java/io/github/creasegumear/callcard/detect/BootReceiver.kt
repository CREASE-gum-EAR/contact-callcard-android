package io.github.creasegumear.callcard.detect

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.creasegumear.callcard.ui.AttentionNotifier

/** Call detection needs nothing started at boot; this only re-checks permissions. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) AttentionNotifier.check(context)
    }
}

package io.github.creasegumear.callcard.detect

import android.content.Context
import android.os.SystemClock
import android.util.Log
import io.github.creasegumear.callcard.data.ContactResolver
import io.github.creasegumear.callcard.data.SettingsRepository
import io.github.creasegumear.callcard.model.IncomingCall
import io.github.creasegumear.callcard.overlay.OverlayController

/**
 * Single entry point for both call sources. Runs on the main thread (receiver and
 * listener callbacks); the whole path measured under ~50 ms in Phase 0.
 */
object CallDetector {
    const val TAG = "CallCard"
    private const val DEDUP_MS = 3_000L

    private var lastKey: String? = null
    private var lastAt = 0L

    fun onIncoming(ctx: Context, call: IncomingCall) {
        val key = call.number.filter(Char::isDigit).takeLast(10)
        val now = SystemClock.elapsedRealtime()
        if (key == lastKey && now - lastAt < DEDUP_MS) {
            Log.i(TAG, "duplicate ${call.source} event for same call; ignored")
            return
        }
        lastKey = key
        lastAt = now

        val info = ContactResolver.lookupNumber(ctx, call.number)
        if (info == null) {
            Log.i(TAG, "${call.source}: number not in contacts; no card")
            return
        }
        val settings = SettingsRepository.loadBlocking(ctx)
        OverlayController.show(ctx, info, call.source, settings)
        Log.i(TAG, "${call.source}: card shown for contact ${info.contactId}")
    }

    fun onCallEnded(ctx: Context, reason: String) {
        OverlayController.hide(ctx, reason)
    }
}

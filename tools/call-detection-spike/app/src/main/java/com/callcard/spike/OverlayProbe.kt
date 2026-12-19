package com.callcard.spike

import android.app.KeyguardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/**
 * Shows a plain test card on ring. Two lock-screen strategies, chosen in the app:
 *
 *  - FLAG (default): an overlay window with FLAG_SHOW_WHEN_LOCKED. Round 2 showed a plain
 *    overlay is attached but invisible on the lock screen: the system hides overlay windows
 *    behind the keyguard unless the keyguard is occluded (by the ring screen) AND the window
 *    has FLAG_SHOW_WHEN_LOCKED.
 *  - ACTIVITY: when the phone is locked, launch [LockCardActivity], a small translucent
 *    activity with showWhenLocked. Unlocked calls still use the overlay.
 *
 * Tap the card to dismiss. It also hides on answer/hang-up and after 45 s.
 */
object OverlayProbe {
    const val MODE_FLAG = "flag"
    const val MODE_ACTIVITY = "activity"
    private const val PREFS = "spike"
    private const val KEY_MODE = "lockMode"
    private const val TIMEOUT_MS = 45_000L

    private val handler = Handler(Looper.getMainLooper())
    private var view: View? = null

    fun mode(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MODE, MODE_FLAG) ?: MODE_FLAG

    fun setMode(ctx: Context, mode: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_MODE, mode).apply()
        SpikeLog.log(ctx, "ui", "lock-screen method set to $mode")
    }

    fun show(ctx: Context, source: String, title: String, subtitle: String) {
        val app = ctx.applicationContext
        hide(app, "replaced")

        val km = app.getSystemService(KeyguardManager::class.java)
        val locked = km.isKeyguardLocked
        val mode = mode(app)
        val text = "$title\n$subtitle\n[$source · $mode · tap to dismiss]"
        SpikeLog.log(app, "overlay", "show: mode=$mode keyguardLocked=$locked deviceLocked=${km.isDeviceLocked}")

        if (mode == MODE_ACTIVITY && locked) {
            LockCardActivity.launch(app, text)
        } else {
            addOverlay(app, source, text)
        }
        handler.postDelayed({ hide(app, "timeout") }, TIMEOUT_MS)
    }

    @Suppress("DEPRECATION") // FLAG_SHOW_WHEN_LOCKED is deprecated for activities, still honored for overlay windows
    private fun addOverlay(app: Context, source: String, text: String) {
        if (!Settings.canDrawOverlays(app)) {
            SpikeLog.log(app, "overlay", "skipped: 'Display over other apps' not granted")
            return
        }
        val wm = app.getSystemService(WindowManager::class.java)
        val km = app.getSystemService(KeyguardManager::class.java)
        val tv = object : TextView(app) {
            // Logs when the system hides/shows our window (e.g. behind the keyguard).
            override fun onWindowVisibilityChanged(visibility: Int) {
                super.onWindowVisibilityChanged(visibility)
                SpikeLog.log(
                    app, "overlay",
                    "window visibility -> ${visName(visibility)} (keyguardLocked=${km.isKeyguardLocked})",
                )
            }
        }.apply {
            this.text = text
            textSize = 20f
            setTextColor(Color.WHITE)
            setBackgroundColor(0xE0203050.toInt())
            setPadding(48, 36, 48, 36)
            setOnClickListener { hide(app, "tapped") }
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP
            y = 220
        }

        val t0 = SystemClock.elapsedRealtime()
        try {
            wm.addView(tv, lp)
            view = tv
            tv.post {
                SpikeLog.log(
                    app, "overlay",
                    "shown for $source in ${SystemClock.elapsedRealtime() - t0} ms " +
                        "(attached=${tv.isAttachedToWindow}, shown=${tv.isShown}, " +
                        "windowVisibility=${visName(tv.windowVisibility)})",
                )
            }
        } catch (e: Exception) {
            SpikeLog.log(app, "overlay", "addView FAILED: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    fun hide(ctx: Context, reason: String) {
        handler.removeCallbacksAndMessages(null)
        LockCardActivity.close(ctx, reason)
        val v = view ?: return
        view = null
        try {
            ctx.applicationContext.getSystemService(WindowManager::class.java).removeView(v)
            SpikeLog.log(ctx, "overlay", "hidden ($reason)")
        } catch (e: Exception) {
            SpikeLog.log(ctx, "overlay", "removeView failed: ${e.message}")
        }
    }

    private fun visName(v: Int) = when (v) {
        View.VISIBLE -> "VISIBLE"
        View.INVISIBLE -> "INVISIBLE"
        View.GONE -> "GONE"
        else -> v.toString()
    }
}

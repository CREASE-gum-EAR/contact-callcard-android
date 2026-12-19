package io.github.creasegumear.callcard.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import io.github.creasegumear.callcard.data.SettingsRepository
import io.github.creasegumear.callcard.detect.CallDetector
import io.github.creasegumear.callcard.model.CallSource
import io.github.creasegumear.callcard.model.CardSettings
import io.github.creasegumear.callcard.model.ContactInfo
import io.github.creasegumear.callcard.model.SavedOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Adds the card window directly from the receiver/listener (no foreground service; verified in
 * Phase 0). FLAG_SHOW_WHEN_LOCKED is required: without it Android hides the window behind the
 * lock screen.
 */
object OverlayController {
    private const val TIMEOUT_MS = 60_000L

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var card: CardView? = null

    fun isShowing() = card != null

    @Suppress("DEPRECATION") // FLAG_SHOW_WHEN_LOCKED: deprecated for activities, still honored for overlay windows
    fun show(ctx: Context, info: ContactInfo, source: CallSource, settings: CardSettings) {
        val app = ctx.applicationContext
        hide(app, "replaced")
        if (!Settings.canDrawOverlays(app)) {
            Log.w(CallDetector.TAG, "no 'Display over other apps' permission; card not shown")
            return
        }
        val wm = app.getSystemService(WindowManager::class.java)
        val bounds = wm.currentWindowMetrics.bounds
        val screenW = bounds.width()
        val screenH = bounds.height()

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, // card is only as wide as its contents
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or settings.hPosition.gravity
            // A dragged-to spot wins over the presets until a preset is picked again.
            val saved = settings.savedOffset
            x = saved?.x ?: 0
            y = (saved?.y ?: (screenH * settings.position.fraction).toInt()).coerceIn(0, (screenH * 0.85f).toInt())
            title = "CallCard"
        }

        val view = CardView(
            context = app,
            info = info,
            source = source,
            settings = settings,
            wm = wm,
            lp = lp,
            screenW = screenW,
            screenH = screenH,
            onMoved = { x, y -> saveOffset(app, x, y) },
            onDismiss = { hide(app, "dismissed") },
        )
        try {
            wm.addView(view, lp)
            card = view
        } catch (e: Exception) {
            Log.e(CallDetector.TAG, "addView failed", e)
            return
        }
        handler.postDelayed({ hide(app, "timeout") }, TIMEOUT_MS)
    }

    /** Remembers where the user dragged the card, for future calls. */
    private fun saveOffset(app: Context, x: Int, y: Int) {
        scope.launch {
            SettingsRepository.update(app) { it.copy(savedOffset = SavedOffset(x, y)) }
        }
    }

    fun hide(ctx: Context, reason: String) {
        handler.removeCallbacksAndMessages(null)
        val v = card ?: return
        card = null
        try {
            ctx.applicationContext.getSystemService(WindowManager::class.java).removeView(v)
            Log.i(CallDetector.TAG, "card hidden ($reason)")
        } catch (e: Exception) {
            Log.w(CallDetector.TAG, "removeView failed", e)
        }
    }
}

package com.callcard.spike

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

/**
 * Lock-screen fallback: a small translucent activity pinned to the top of the screen that
 * shows over the keyguard. Touches outside its window go to the ring screen behind it,
 * so the stock answer/decline controls should stay usable. Launched from the background,
 * which Android allows because the app holds "Display over other apps".
 */
class LockCardActivity : Activity() {

    companion object {
        private const val EXTRA_TEXT = "text"
        private var current: LockCardActivity? = null
        private var closeRequested = false

        fun launch(ctx: Context, text: String) {
            closeRequested = false
            val intent = Intent(ctx, LockCardActivity::class.java)
                .putExtra(EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            try {
                ctx.startActivity(intent)
                SpikeLog.log(ctx, "lockcard", "startActivity called (if no 'created' line follows, Android blocked it)")
            } catch (e: Exception) {
                SpikeLog.log(ctx, "lockcard", "startActivity FAILED: ${e.javaClass.simpleName}: ${e.message}")
            }
        }

        fun close(ctx: Context, reason: String) {
            val a = current
            if (a == null) {
                closeRequested = true // in case the activity is still starting
                return
            }
            current = null
            a.finish()
            SpikeLog.log(ctx, "lockcard", "closed ($reason)")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val km = getSystemService(KeyguardManager::class.java)
        SpikeLog.log(this, "lockcard", "created (keyguardLocked=${km.isKeyguardLocked})")
        if (closeRequested) {
            closeRequested = false
            SpikeLog.log(this, "lockcard", "call already ended; finishing")
            finish()
            return
        }
        setShowWhenLocked(true)
        setTurnScreenOn(false)

        window.apply {
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.TOP)
            attributes = attributes.apply { y = 220 }
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            addFlags(
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            )
        }

        setContentView(
            TextView(this).apply {
                text = intent.getStringExtra(EXTRA_TEXT) ?: "(no text)"
                textSize = 20f
                setTextColor(Color.WHITE)
                setBackgroundColor(0xE0503020.toInt())
                setPadding(48, 36, 48, 36)
                setOnClickListener { OverlayProbe.hide(this@LockCardActivity, "tapped") }
            },
        )
        current = this
    }

    override fun onResume() {
        super.onResume()
        SpikeLog.log(this, "lockcard", "resumed (visible)")
    }

    override fun onDestroy() {
        if (current === this) current = null
        super.onDestroy()
    }
}

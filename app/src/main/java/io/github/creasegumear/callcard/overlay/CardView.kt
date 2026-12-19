package io.github.creasegumear.callcard.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.creasegumear.callcard.model.CallSource
import io.github.creasegumear.callcard.model.CardLine
import io.github.creasegumear.callcard.model.CardSettings
import io.github.creasegumear.callcard.model.ContactInfo
import io.github.creasegumear.callcard.model.FieldCatalog
import io.github.creasegumear.callcard.model.HorizontalPosition
import io.github.creasegumear.callcard.model.ThemeMode
import io.github.creasegumear.callcard.model.buildCardLines
import kotlin.math.hypot

/**
 * The caller card, built with plain Views (no Compose) so it draws fast from a cold process.
 * Gestures: drag to move (the spot is remembered) · tap to collapse to a pill / expand · long-press to dismiss.
 */
@SuppressLint("ViewConstructor")
class CardView(
    context: Context,
    private val info: ContactInfo,
    private val source: CallSource,
    private val settings: CardSettings,
    private val wm: WindowManager,
    private val lp: WindowManager.LayoutParams,
    private val screenW: Int,
    private val screenH: Int,
    private val onMoved: (x: Int, y: Int) -> Unit,
    private val onDismiss: () -> Unit,
) : FrameLayout(context) {

    private val dark = when (settings.theme) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    private val bg = if (dark) 0xF2202124.toInt() else 0xF7FFFFFF.toInt()
    private val fg = if (dark) 0xFFE8EAED.toInt() else 0xFF202124.toInt()
    private val fgDim = if (dark) 0xFFBDC1C6.toInt() else 0xFF5F6368.toInt()
    private val badgeBg = 0xFF1A73E8.toInt()
    private val badgeMergedBg = 0xFF5F6368.toInt()

    private val lines: List<CardLine> = buildCardLines(info, settings)
    private var collapsed = false

    init {
        setPadding(dp(12), dp(6), dp(12), dp(6))
        render()
        setupGestures()
    }

    private fun render() {
        removeAllViews()
        addView(if (collapsed) buildPill() else buildCard())
    }

    private fun buildCard(): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(bg, dp(20).toFloat())
            elevation = dp(6).toFloat()
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }

        if (settings.showPhoto && info.photoUri != null) {
            val size = dp(56)
            card.addView(
                ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(fgDim) }
                    outlineProvider = ViewOutlineProvider.BACKGROUND
                    clipToOutline = true
                    try {
                        setImageURI(Uri.parse(info.photoUri))
                    } catch (e: Exception) {
                        // Photo unreadable: keep the plain circle.
                    }
                },
                LinearLayout.LayoutParams(size, size).apply { marginEnd = dp(14) },
            )
        }

        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val badges = buildList {
            if (source == CallSource.GOOGLE_VOICE && settings.gvBadge) add(badge("via Google Voice"))
            if (info.contactCount > 1) add(badge("${info.contactCount} contacts combined", badgeMergedBg))
        }
        if (badges.isNotEmpty()) {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            badges.forEachIndexed { i, b ->
                row.addView(b, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { if (i > 0) marginStart = dp(6) })
            }
            column.addView(
                row,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(4) },
            )
        }
        val shown = lines.ifEmpty {
            // Every chosen field is empty for this contact: fall back to the name.
            listOf(CardLine(FieldCatalog.NAME, null, info.displayName, settings.fields.first().size))
        }
        shown.forEachIndexed { i, line ->
            column.addView(TextView(context).apply {
                text = lineText(line)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, line.size.sp)
                setTextColor(if (i == 0 || line.fieldId == FieldCatalog.NAME) fg else fgDim)
                if (line.fieldId == FieldCatalog.NAME) setTypeface(typeface, Typeface.BOLD)
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
            })
        }
        // Wrap content: the card is as wide as its longest line, up to the screen width (then lines wrap).
        card.addView(
            column,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        return card
    }

    private fun buildPill(): View = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = rounded(bg, dp(100).toFloat())
        elevation = dp(6).toFloat()
        setPadding(dp(16), dp(8), dp(16), dp(8))
        if (source == CallSource.GOOGLE_VOICE && settings.gvBadge) {
            addView(badge("GV"), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { marginEnd = dp(8) })
        }
        addView(TextView(context).apply {
            text = if (info.contactCount > 1) "${info.displayName} +${info.contactCount - 1}" else info.displayName
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(fg)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
    }

    private fun badge(text: String, color: Int = badgeBg) = TextView(context).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        setTextColor(0xFFFFFFFF.toInt())
        background = rounded(color, dp(100).toFloat())
        setPadding(dp(8), dp(2), dp(8), dp(2))
    }

    private fun lineText(line: CardLine): CharSequence {
        if (line.label == null) return line.text
        val sb = SpannableStringBuilder("${line.label}: ")
        sb.setSpan(StyleSpan(Typeface.BOLD), 0, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sb.append(line.text)
    }

    private fun toggleCollapsed() {
        collapsed = !collapsed
        render() // window is WRAP_CONTENT, so it resizes to the pill / card by itself
    }

    /** Applies a drag of (dx, dy) px from the window position at touch-down. */
    private fun moveBy(startX: Int, startY: Int, dx: Float, dy: Float) {
        val free = (screenW - width).coerceAtLeast(0)
        // lp.x is measured from the anchor side: positive moves away from it (leftward for RIGHT).
        val (xMin, xMax, sign) = when (settings.hPosition) {
            HorizontalPosition.LEFT -> Triple(0, free, 1)
            HorizontalPosition.RIGHT -> Triple(0, free, -1)
            HorizontalPosition.CENTER -> Triple(-free / 2, free / 2, 1)
        }
        lp.x = (startX + sign * dx).toInt().coerceIn(xMin, xMax)
        lp.y = (startY + dy).toInt().coerceIn(0, (screenH - height).coerceAtLeast(0))
        wm.updateViewLayout(this, lp)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupGestures() {
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        val longPress = ViewConfiguration.getLongPressTimeout().toLong()
        val handler = Handler(Looper.getMainLooper())
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        var dismissed = false
        val dismissRunnable = Runnable { dismissed = true; onDismiss() }

        setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startX = lp.x
                    startY = lp.y
                    dragging = false
                    dismissed = false
                    handler.postDelayed(dismissRunnable, longPress)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (!dragging && hypot(dx, dy) > slop) {
                        dragging = true
                        handler.removeCallbacks(dismissRunnable)
                    }
                    if (dragging && isAttachedToWindow) moveBy(startX, startY, dx, dy)
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(dismissRunnable)
                    if (dragging) {
                        onMoved(lp.x, lp.y) // remember this spot for future calls
                    } else if (!dismissed) {
                        performClick()
                        toggleCollapsed()
                    }
                }
                MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(dismissRunnable)
            }
            true
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun rounded(color: Int, radius: Float) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics,
    ).toInt()
}

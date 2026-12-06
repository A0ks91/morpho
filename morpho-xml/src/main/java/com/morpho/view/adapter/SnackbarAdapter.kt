package com.morpho.view.adapter
import androidx.core.graphics.toColorInt

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

/** A static snackbar-style bar: dark rounded background, a message (`text`) and an optional `actionText`. */
@com.morpho.annot.MorphoInternalApi public class MorphoSnackbar(
    context: Context,
) : FrameLayout(context) {
    public val message: TextView =
        TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
        }
    public val action: TextView =
        TextView(context).apply {
            setTextColor("#BB86FC".toColorInt())
            textSize = 14f
            visibility = GONE
            setPadding(32, 0, 0, 0)
        }
    private val handler0 = android.os.Handler(android.os.Looper.getMainLooper())
    public var animated: Boolean = false
    public var durationMs: Long = 0L
    private val dismiss =
        Runnable {
            if (animated) {
                animate()
                    .alpha(0f)
                    .setDuration(150)
                    .withEndAction { visibility = GONE }
                    .start()
            } else {
                visibility =
                    GONE
            }
        }

    /** Slides up and fades in when [animated]; hides itself after [durationMs] (0 = stays). Safe to call repeatedly. */
    public fun show() {
        handler0.removeCallbacks(dismiss)
        visibility = VISIBLE
        if (animated) {
            alpha = 0f
            translationY = 48f
            animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(200)
                .start()
        } else {
            alpha = 1f
            translationY =
                0f
        }
        if (durationMs > 0) handler0.postDelayed(dismiss, durationMs)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (animated || durationMs > 0) show()
    }

    override fun onDetachedFromWindow() {
        handler0.removeCallbacks(dismiss)
        animate().cancel()
        super.onDetachedFromWindow()
    }

    init {
        val row =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(32, 24, 32, 24)
                addView(message, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
                addView(action, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
            }
        super.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        background =
            GradientDrawable().apply {
                setColor("#323232".toColorInt())
                cornerRadius = 12f
            }
    }
}

@com.morpho.annot.MorphoInternalApi public class SnackbarAdapter : ViewAdapter<MorphoSnackbar>, TableDrivenAdapter {
    override fun createView(context: Context): MorphoSnackbar = MorphoSnackbar(context)

    override fun applyAttributes(
        view: MorphoSnackbar,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        AttrTable.apply(table, view, frame)
        // The text row also clears: a reused snackbar whose new layout drops text or action shows neither.
        if (!frame.hasAttr(Attr.TEXT) && !frame.hasAttr(Attr.ACTION_TEXT)) setText(view, frame)
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table)

    /** Message and action travel together: the action's visibility follows whether there is one. */
    private fun setText(
        view: MorphoSnackbar,
        bp: ViewFrame,
    ) {
        view.message.text = bp.string(Attr.TEXT) ?: ""
        val a = bp.string(Attr.ACTION_TEXT)
        view.action.text = a ?: ""
        view.action.visibility = if (a.isNullOrEmpty()) android.view.View.GONE else android.view.View.VISIBLE
    }

    private val table: Array<AttrRow?> by lazy {
        AttrTable.build(
            Attr.TEXT to AttrRow { v, bp -> setText(v as MorphoSnackbar, bp) },
            Attr.ACTION_TEXT to AttrRow { v, bp -> setText(v as MorphoSnackbar, bp) },
            Attr.SNACK_ANIMATED to AttrRow { v, bp -> (v as MorphoSnackbar).animated = bp.flag(Attr.SNACK_ANIMATED) == true },
            Attr.SNACK_DURATION to AttrRow { v, bp ->
                (v as MorphoSnackbar).durationMs = (bp.floatOrNull(Attr.SNACK_DURATION)?.toLong() ?: 0L).coerceAtLeast(0L)
            },
        )
    }
}

package com.morpho.sample

import android.content.Context
import android.util.AttributeSet
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.Dimension
import com.morpho.annot.MorphoAttr
import com.morpho.annot.AttrType
import com.morpho.annot.MorphoView
import com.morpho.view.adapter.ViewAdapter

@MorphoView(type = "CardView", priority = 10)
class CardViewAdapter : ViewAdapter<CardView> {
    override fun createView(context: Context): CardView = CardView(context)

    override fun reset(view: CardView) {
        view.tag = null
        view.reset()
    }
}

class CardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val titleView: TextView
    private val subtitleView: TextView
    
    @ColorInt
    private var cardColor: Int = 0xFFFFFFFF.toInt()
    
    @Dimension
    private var elevationPx: Float = 8f

    init {
        setBackgroundColor(cardColor)
        clipToPadding = true
        
        titleView = TextView(context).apply {
            textSize = 18f
            setPadding(24, 24, 24, 8)
        }
        subtitleView = TextView(context).apply {
            textSize = 14f
            setPadding(24, 0, 24, 24)
        }
        
        addView(titleView)
        addView(subtitleView)
    }

    @MorphoAttr("title")
    fun setTitle(title: String) {
        titleView.text = title
    }

    @MorphoAttr("subtitle")
    fun setSubtitle(subtitle: String) {
        subtitleView.text = subtitle
        subtitleView.visibility = if (subtitle.isNotEmpty()) VISIBLE else GONE
    }

    @MorphoAttr("cardColor", type = AttrType.COLOR)
    fun setCardColor(@ColorInt color: Int) {
        cardColor = color
        setBackgroundColor(color)
    }

    @MorphoAttr("elevation", type = AttrType.FLOAT)
    fun setCardElevation(elevation: Float) {
        elevationPx = elevation
        outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
    }

    fun reset() {
        titleView.text = ""
        subtitleView.text = ""
        setCardColor(0xFFFFFFFF.toInt())
    }
}
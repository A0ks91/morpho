package com.morpho.core.inflation

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.morpho.api.Morpho
import java.io.InputStream
import java.io.ByteArrayInputStream

class MorphoViewStub @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var layoutResource: String? = null
    private var layoutStream: InputStream? = null
    private var cacheKey: String? = null
    private var inflated = false
    private var inflateOnInit = true
    
    private var onInflated: ((View) -> Unit)? = null
    
    init {
        visibility = GONE
    }
    
    fun setLayout(layout: String, cacheKey: String? = null) {
        this.layoutResource = layout
        this.cacheKey = cacheKey
    }
    
    fun setLayoutStream(stream: InputStream, cacheKey: String? = null) {
        this.layoutStream = stream
        this.cacheKey = cacheKey
    }
    
    fun setInflateOnInit(inflate: Boolean) {
        this.inflateOnInit = inflate
    }
    
    fun setOnInflatedListener(listener: (View) -> Unit) {
        this.onInflated = listener
    }
    
    fun inflate(): View {
        if (inflated) {
            return getChildAt(0) ?: throw IllegalStateException("No child after inflate")
        }
        
        val view: View = try {
            val stream = if (layoutResource != null) {
                context.assets.open(layoutResource!!)
            } else if (layoutStream != null) {
                layoutStream!!
            } else {
                throw IllegalStateException("No layout set")
            }
            val result = Morpho.inflateAsync(this, stream, cacheKey)
            result.getOrThrow()
        } catch (e: Exception) {
            throw IllegalStateException("Failed to inflate: ${e.message}", e)
        }
        
        inflated = true
        visibility = VISIBLE
        onInflated?.invoke(view)
        return view
    }
    
    fun isInflated(): Boolean = inflated
    
    fun getInflatedView(): View? = if (inflated) getChildAt(0) else null
    
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (inflateOnInit && !inflated && (layoutResource != null || layoutStream != null)) {
            try {
                inflate()
            } catch (e: Exception) {
                Log.w("MorphoViewStub", "Failed to inflate view stub", e)
            }
        }
    }
}
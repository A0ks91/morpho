package com.morpho.core.inflation

import android.content.Context
import android.util.AttributeSet
import android.util.Log
import android.view.View
import android.widget.FrameLayout
import com.morpho.api.Morpho
import java.io.InputStream

public class MorphoViewStub
    @JvmOverloads
    constructor(
        context: Context,
        attrs: AttributeSet? = null,
        defStyleAttr: Int = 0,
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

        public fun setLayout(
            layout: String,
            cacheKey: String? = null,
        ) {
            this.layoutResource = layout
            this.cacheKey = cacheKey
        }

        public fun setLayoutStream(
            stream: InputStream,
            cacheKey: String? = null,
        ) {
            this.layoutStream = stream
            this.cacheKey = cacheKey
        }

        public fun setInflateOnInit(inflate: Boolean) {
            this.inflateOnInit = inflate
        }

        public fun setOnInflatedListener(listener: (View) -> Unit) {
            this.onInflated = listener
        }

        public fun inflate(): View {
            if (inflated) {
                return getChildAt(0) ?: throw com.morpho.core.error.MorphoInflateException("No child after inflate")
            }

            val view: View =
                try {
                    val resource = layoutResource
                    val provided = layoutStream
                    val stream =
                        when {
                            resource != null -> context.assets.open(resource)
                            provided != null -> provided
                            else -> throw com.morpho.core.error.MorphoInflateException("No layout set")
                        }
                    Morpho.inflateSync(this, stream, cacheKey).getOrThrow()
                } catch (e: Exception) {
                    throw com.morpho.core.error.MorphoInflateException("Failed to inflate: ${e.message}", e)
                }

            inflated = true
            visibility = VISIBLE
            onInflated?.invoke(view)
            return view
        }

        public fun isInflated(): Boolean = inflated

        public fun getInflatedView(): View? = if (inflated) getChildAt(0) else null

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

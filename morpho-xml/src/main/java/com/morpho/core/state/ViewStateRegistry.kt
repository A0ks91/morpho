package com.morpho.core.state

import android.view.View
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/**
 * ViewStateRegistry with lazy initialization.
 * Serializers are loaded on-demand to reduce startup overhead.
 */
public object ViewStateRegistry {
    private val serializers = ConcurrentHashMap<Class<out View>, ViewStateSerializer<out View>>()
    private val initialized = AtomicReference(false)

    /**
     * Tag key under which Morpho's src attribute records the resource id it applied, so the state
     * serializer can keep the id instead of the drawable.
     */
    @com.morpho.annot.MorphoInternalApi public const val IMAGE_SRC_TAG: Int = 0x7A0B1C67

    /**
     * Opt-in: keep a programmatic drawable as a scaled-down bitmap in saved state. Off by default
     * because a bitmap in saved state is a memory and disk cost; kept bitmaps are capped at
     * [MAX_BITMAP_BYTES] of raw pixels.
     */
    @Volatile public var saveImageBitmaps: Boolean = false

    /** The most raw ARGB bytes an opt-in kept bitmap may occupy (64 KiB, about 128x128 pixels). */
    public const val MAX_BITMAP_BYTES: Int = 64 * 1024

    @Suppress("UNCHECKED_CAST")
    public fun <T : View> getSerializer(clazz: Class<T>): ViewStateSerializer<T>? {
        if (!initialized.get()) {
            synchronized(this) {
                if (!initialized.get()) {
                    registerDefaults()
                    initialized.set(true)
                }
            }
        }
        // Exact match first, then walk superclasses so subclasses (AppCompatTextView,
        // Button, EditText...) reuse their parent's serializer.
        var c: Class<*>? = clazz
        while (c != null && View::class.java.isAssignableFrom(c)) {
            serializers[c]?.let { return it as? ViewStateSerializer<T> }
            c = c.superclass
        }
        return null
    }

    @Synchronized
    private fun registerDefaults() {
        register(TextView::class.java, TextViewSerializer())
        register(CheckBox::class.java, CheckBoxSerializer())
        register(ScrollView::class.java, ScrollViewSerializer())
        register(ImageView::class.java, ImageViewSerializer())
        register(ProgressBar::class.java, ProgressBarSerializer())
    }

    public fun <T : View> register(
        clazz: Class<T>,
        serializer: ViewStateSerializer<T>,
    ) {
        serializers[clazz] = serializer
    }
}

public class TextViewSerializer : ViewStateSerializer<TextView> {
    override fun serialize(view: TextView): ViewState {
        val text = view.text
        // A spanned text keeps its styling the same way the platform freezes it: through
        // TextUtils' parcel format, with the plain string kept as the fallback.
        if (text is android.text.Spanned) {
            val parcel = android.os.Parcel.obtain()
            return try {
                android.text.TextUtils.writeToParcel(text, parcel, 0)
                SpannedState(text.toString(), parcel.marshall())
            } finally {
                parcel.recycle()
            }
        }
        return TextState(text.toString())
    }

    override fun deserialize(
        view: TextView,
        state: ViewState,
    ) {
        when (state) {
            is TextState -> view.text = state.text
            is SpannedState -> {
                val restored =
                    try {
                        val parcel = android.os.Parcel.obtain()
                        try {
                            parcel.unmarshall(state.parcel, 0, state.parcel.size)
                            parcel.setDataPosition(0)
                            android.text.TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(parcel)
                        } finally {
                            parcel.recycle()
                        }
                    } catch (e: Exception) {
                        null
                    }
                view.text = restored ?: state.text
            }
        }
    }
}

public class CheckBoxSerializer : ViewStateSerializer<CheckBox> {
    override fun serialize(view: CheckBox): ViewState = CheckState(view.isChecked)

    override fun deserialize(
        view: CheckBox,
        state: ViewState,
    ) {
        if (state is CheckState) view.isChecked = state.isChecked
    }
}

public class ScrollViewSerializer : ViewStateSerializer<ScrollView> {
    override fun serialize(view: ScrollView): ViewState = ScrollState(view.scrollX, view.scrollY)

    override fun deserialize(
        view: ScrollView,
        state: ViewState,
    ) {
        if (state is ScrollState) view.scrollTo(state.scrollX, state.scrollY)
    }
}

/**
 * Keeps an ImageView's image. What is kept depends on where the image came from:
 *
 * - Set from a resource through Morpho's src attribute: the resource id, which costs one int.
 *   This is the normal case.
 * - Set programmatically: nothing, unless the caller opts into [ViewStateRegistry.saveImageBitmaps],
 *   which keeps a copy scaled down to at most [ViewStateRegistry.MAX_BITMAP_BYTES] of raw pixels.
 *   A bitmap in saved state is a memory and disk cost, so it is off by default.
 */
public class ImageViewSerializer : ViewStateSerializer<ImageView> {
    override fun serialize(view: ImageView): ViewState? {
        val resId = view.getTag(ViewStateRegistry.IMAGE_SRC_TAG) as? Int
        if (resId != null && resId != 0) return ImageResState(resId)
        if (!ViewStateRegistry.saveImageBitmaps) return null
        val drawable = view.drawable ?: return null
        val dw = drawable.intrinsicWidth
        val dh = drawable.intrinsicHeight
        if (dw <= 0 || dh <= 0) return null
        // Scale down until the raw ARGB size fits the cap; a full-size bitmap can be megabytes.
        var scale = 1.0
        while (dw * dh * scale * scale * 4.0 > ViewStateRegistry.MAX_BITMAP_BYTES) scale /= 2.0
        val w = maxOf(1, (dw * scale).toInt())
        val h = maxOf(1, (dh * scale).toInt())
        val bitmap =
            try {
                android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
                    val canvas = android.graphics.Canvas(b)
                    drawable.setBounds(0, 0, w, h)
                    drawable.draw(canvas)
                }
            } catch (e: OutOfMemoryError) {
                return null
            }
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        bitmap.recycle()
        val argb = ByteArray(pixels.size * 4)
        for (i in pixels.indices) {
            val p = pixels[i]
            argb[i * 4] = (p ushr 24).toByte()
            argb[i * 4 + 1] = (p ushr 16).toByte()
            argb[i * 4 + 2] = (p ushr 8).toByte()
            argb[i * 4 + 3] = p.toByte()
        }
        return ImageBitmapState(w, h, argb)
    }

    override fun deserialize(
        view: ImageView,
        state: ViewState,
    ) {
        when (state) {
            is ImageResState -> view.setImageResource(state.resId)
            is ImageBitmapState -> {
                val pixels = IntArray(state.width * state.height)
                for (i in pixels.indices) {
                    val o = i * 4
                    pixels[i] =
                        (state.argb[o].toInt() and 0xff shl 24) or
                            (state.argb[o + 1].toInt() and 0xff shl 16) or
                            (state.argb[o + 2].toInt() and 0xff shl 8) or
                            (state.argb[o + 3].toInt() and 0xff)
                }
                view.setImageBitmap(android.graphics.Bitmap.createBitmap(pixels, state.width, state.height, android.graphics.Bitmap.Config.ARGB_8888))
            }
        }
    }
}

public class ProgressBarSerializer : ViewStateSerializer<ProgressBar> {
    override fun serialize(view: ProgressBar): ViewState = ProgressState(view.progress)

    override fun deserialize(
        view: ProgressBar,
        state: ViewState,
    ) {
        if (state is ProgressState && !view.isIndeterminate) view.progress = state.progress
    }
}

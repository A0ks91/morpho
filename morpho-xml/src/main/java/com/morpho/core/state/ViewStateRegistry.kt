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
    override fun serialize(view: TextView): ViewState = TextState(view.text.toString())

    override fun deserialize(
        view: TextView,
        state: ViewState,
    ) {
        if (state is TextState) view.text = state.text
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

public class ImageViewSerializer : ViewStateSerializer<ImageView> {
    // Note: Image resource serialization is complex (URI vs DrawableId); for now, dummy.
    override fun serialize(view: ImageView): ViewState? = null

    override fun deserialize(
        view: ImageView,
        state: ViewState,
    ) {}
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

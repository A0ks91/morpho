package com.morpho.core.bind

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.TextView
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.ViewAdapter
import java.util.concurrent.ConcurrentHashMap

/** Variable scope that stores real typed values (Int, Float, Boolean, String, objects). */
@com.morpho.annot.MorphoInternalApi public class SimpleBindable : Bindable {
    private val values = HashMap<Int, Any?>()

    @Synchronized
    override fun get(propId: Int): Any? = values[propId]

    @Synchronized
    override fun set(
        propId: Int,
        value: Any?,
    ) {
        if (value == null) values.remove(propId) else values[propId] = value
    }

    public fun setInt(
        propId: Int,
        value: Int,
    ): Unit = set(propId, value)

    public fun setString(
        propId: Int,
        value: String,
    ): Unit = set(propId, value)

    public fun getString(propId: Int): String? = get(propId) as? String

    @Synchronized
    public fun clear(): Unit = values.clear()
}

public class ViewDataBinder {
    private val binder = ViewDataBinderImpl()

    /**
     * The screen this binder belongs to, set when the engine stores it. Used to remember the last
     * value a binding applied, so a restored screen can show it on its first frame.
     */
    internal var screenKey: String?
        get() = binder.screenKey
        set(value) {
            binder.screenKey = value
        }

    public fun bindViewModel(vm: Any): Unit = binder.bindViewModel(vm)

    /** Stops listening to the view model. Call when the binder is dropped, so the model does not keep it alive. */
    public fun close(): Unit = binder.close()

    public fun bind(
        view: View,
        expressions: IntArray,
        attrIds: IntArray,
    ): Unit = binder.bind(view, expressions, attrIds)

    public fun bind(
        view: View,
        declarations: List<BindingDeclaration>,
    ) {
        if (declarations.isEmpty()) return
        binder.bindWithTwoWay(view, declarations)
    }

    public fun bindRecursive(
        view: View,
        boundViews: Map<View, BindingSet>,
    ): Unit = binder.bindRecursive(view, boundViews)

    public fun rebindAll(): Unit = binder.rebindAll()

    public fun applyTwoWay(
        view: View,
        attrId: Int,
        value: Any?,
    ): Unit = binder.applyTwoWay(view, attrId, value)

    public fun clear(): Unit = binder.clear()

    public fun setVariable(
        name: String,
        value: Any?,
    ): Unit = binder.setVariable(name, value)
}

public data class BindingSet(
    val expressions: IntArray,
    val attrIds: IntArray,
)

private const val STACK_SIZE = 64

/**
 * View tag key (application-id space) holding the two-way [android.text.TextWatcher]
 * a binding installed, so a re-bind replaces it instead of stacking a new one and
 * [com.morpho.core.pool.ViewPool.reset] can strip it (review round 4 F9).
 */
@com.morpho.annot.MorphoInternalApi public const val INVERSE_WATCHER_TAG: Int = 0x7A0B1C2D

private class ViewDataBinderImpl : PropertyObserver {
    /**
     * Weak identity key: the binder must never keep a bound view alive after
     * the screen that owned it is gone (review: strong keys in [active]
     * retained every bound view of up to 64 cached screens). Identity-based
     * because a view may override equals/hashCode; null referents compare
     * unequal so dead keys never match live ones.
     */
    private class WeakViewKey(
        view: View,
    ) {
        private val identity = System.identityHashCode(view)
        private val ref = java.lang.ref.WeakReference(view)
        val view: View? get() = ref.get()

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is WeakViewKey) return false
            val v = ref.get()
            return v != null && v === other.ref.get()
        }

        override fun hashCode(): Int = identity
    }

    private val active = ConcurrentHashMap<WeakViewKey, BindingSet>()
    private var viewModel: Bindable? = null
    private var simpleScope = SimpleBindable()

    /** View model values win over plain variables. */
    private val scope =
        object : Bindable {
            override fun get(propId: Int): Any? = viewModel?.get(propId) ?: simpleScope.get(propId)

            override fun set(
                propId: Int,
                value: Any?,
            ) {
                val vm = viewModel
                if (vm != null) vm.set(propId, value) else simpleScope.set(propId, value)
            }
        }

    private var removeVmObserver: (() -> Unit)? = null
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /**
     * One evaluation stack for the binder instead of one per bound view: a screen of 300 bound views
     * used to allocate 300 arrays of 64 slots on every bind. Reused only when nothing above is
     * evaluating, so a rebind triggered from inside a property setter still gets its own stack.
     */
    private val evalStack = arrayOfNulls<Any?>(STACK_SIZE)
    private var evaluating = false

    private inline fun <T> withStack(block: (Array<Any?>) -> T): T {
        val outer = !evaluating
        val stack = if (outer) evalStack else arrayOfNulls<Any?>(STACK_SIZE)
        if (outer) evaluating = true
        try {
            return block(stack)
        } finally {
            if (outer) evaluating = false
        }
    }

    fun close() {
        removeVmObserver?.invoke()
        removeVmObserver = null
    }

    fun bindViewModel(vm: Any) {
        removeVmObserver?.invoke()
        removeVmObserver = null
        viewModel = if (vm is Bindable) vm else null
        // When the view model changes from app code, re-apply bindings on the main thread.
        (vm as? ObservableBindable)?.let { observable ->
            removeVmObserver = observable.addObserver { mainHandler.post { rebindAll() } }
        }
        rebindAll()
    }

    fun bind(
        view: View,
        expressions: IntArray,
        attrIds: IntArray,
    ) {
        val set = BindingSet(expressions, attrIds)
        active[WeakViewKey(view)] = set
        withStack { applyBindings(view, set, it) }
    }

    private fun applyBindings(
        view: View,
        set: BindingSet,
        stack: Array<Any?>,
    ) {
        val expressions = set.expressions
        for (i in set.attrIds.indices) {
            val n = ExpressionParser.evaluate(expressions, expressions[i * 2], expressions[i * 2 + 1], scope, stack, 0)
            if (n > 0) applyToView(view, set.attrIds[i], stack[n - 1])
        }
    }

    fun bindWithTwoWay(
        view: View,
        declarations: List<BindingDeclaration>,
    ) {
        val (oneWayDecls, twoWayDecls) = declarations.partition { !it.isTwoWay }
        twoWayDecls.forEach { decl ->
            val attrId = decl.attrId
            val propId = ExpressionParser.extractPropertyId(decl.expression)
            if (propId >= 0) {
                registerInverseListener(view, attrId, propId)
            } else {
                // A path expression (@={user.name}) has no single property to
                // write back to; degrade to one-way audibly (full review F14).
                android.util.Log.w("Morpho", "Two-way binding on a non-property expression degrades to one-way")
            }
        }
        // Apply one-way bindings (including two-way declarations as one-way)
        bindImpl(view, declarations)
    }

    private fun bindImpl(
        view: View,
        declarations: List<BindingDeclaration>,
    ) {
        if (declarations.isEmpty()) return
        val n = declarations.size
        val attrIds = IntArray(n)
        val totalLen = declarations.sumOf { it.expression.size }
        val merged = IntArray(n * 2 + totalLen)
        var offset = n * 2
        for (i in 0 until n) {
            val expr = declarations[i].expression
            attrIds[i] = declarations[i].attrId
            merged[i * 2] = offset
            merged[i * 2 + 1] = expr.size
            expr.copyInto(merged, offset)
            offset += expr.size
        }
        bind(view, merged, attrIds)
    }

    fun bindRecursive(
        view: View,
        boundViews: Map<View, BindingSet>,
    ) {
        boundViews.forEach { (v, bs) -> bind(v, bs.expressions, bs.attrIds) }
    }

    fun rebindAll() {
        withStack { stack ->
            // One pass: apply live bindings, sweep keys whose views were collected.
            val iter = active.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                val view = entry.key.view
                if (view == null) iter.remove() else applyBindings(view, entry.value, stack)
            }
        }
    }

    private fun registerInverseListener(
        view: View,
        attrId: Int,
        propId: Int,
    ) {
        when (attrId) {
            Attr.TEXT -> {
                if (view is TextView) {
                    // Replace, never stack: every watcher keeps writing into the
                    // binder that installed it, so stale ones corrupt new scopes.
                    (view.getTag(INVERSE_WATCHER_TAG) as? TextWatcher)?.let { view.removeTextChangedListener(it) }
                    val watcher =
                        object : TextWatcher {
                            private var suppress = false

                            override fun beforeTextChanged(
                                s: CharSequence?,
                                start: Int,
                                count: Int,
                                after: Int,
                            ) {}

                            override fun onTextChanged(
                                s: CharSequence?,
                                start: Int,
                                before: Int,
                                count: Int,
                            ) {}

                            override fun afterTextChanged(s: Editable?) {
                                if (suppress) return
                                suppress = true
                                applyTwoWay(view, propId, s?.toString() ?: "")
                                suppress = false
                            }
                        }
                    view.setTag(INVERSE_WATCHER_TAG, watcher)
                    view.addTextChangedListener(watcher)
                }
            }
            Attr.CLICKABLE, Attr.ENABLED -> {
                view.setOnClickListener {
                    com.morpho.core.interaction.InteractionController.emit(
                        view,
                        Attr.ON_CLICK,
                        com.morpho.core.events
                            .MorphoEvent("onClick"),
                    )
                    val vm = viewModel ?: return@setOnClickListener
                    // Write back the property the attribute names (full review F6):
                    // a clickable binding used to store isEnabled.
                    vm.set(propId, if (attrId == Attr.ENABLED) view.isEnabled else view.isClickable)
                }
            }
            Attr.CHECKED -> {
                (view as? android.widget.CompoundButton)?.setOnCheckedChangeListener { _, isChecked ->
                    com.morpho.core.interaction.InteractionController.emit(
                        view,
                        Attr.ON_CHECKED_CHANGED,
                        com.morpho.core.events
                            .MorphoEvent("onCheckedChanged", value = isChecked),
                    )
                    scope.set(propId, isChecked)
                }
            }
            Attr.PROGRESS -> {
                // ProgressBar only dispatches on actual changes, so a
                // same-value write-back cannot loop.
                (view as? android.widget.SeekBar)?.setOnSeekBarChangeListener(
                    object : android.widget.SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(
                            seekBar: android.widget.SeekBar,
                            progress: Int,
                            fromUser: Boolean,
                        ) {
                            com.morpho.core.interaction.InteractionController.emit(
                                seekBar,
                                Attr.ON_PROGRESS_CHANGED,
                                com.morpho.core.events
                                    .MorphoEvent("onProgressChanged", value = progress, action = if (fromUser) 1 else 0),
                            )
                            scope.set(propId, progress)
                        }

                        override fun onStartTrackingTouch(seekBar: android.widget.SeekBar) {}

                        override fun onStopTrackingTouch(seekBar: android.widget.SeekBar) {}
                    },
                )
            }
            Attr.RATING -> {
                (view as? android.widget.RatingBar)?.setOnRatingBarChangeListener { _, rating, fromUser ->
                    com.morpho.core.interaction.InteractionController.emit(
                        view,
                        Attr.ON_PROGRESS_CHANGED,
                        com.morpho.core.events
                            .MorphoEvent("onProgressChanged", value = rating, action = if (fromUser) 1 else 0),
                    )
                    scope.set(propId, rating)
                }
            }
        }
    }

    fun applyTwoWay(
        view: View,
        attrId: Int,
        value: Any?,
    ) {
        if (value != null) scope.set(attrId, value)
    }

    /**
     * The screen this binder belongs to, set when the engine stores it. Used to remember the last
     * value a binding applied, so a restored screen can show it on its first frame.
     */
    internal var screenKey: String? = null

    private fun applyToView(
        view: View,
        attrId: Int,
        value: Any?,
    ) {
        // Remember what the binding actually put on the view. Hierarchy state covers what a widget
        // keeps for itself; a TextView keeps nothing, so this is what a restore has to replay.
        screenKey?.let { com.morpho.api.MorphoBindingValues.record(it, attrId, value) }
        when (attrId) {
            Attr.TEXT ->
                (view as? TextView)?.let { tv ->
                    val next = value?.let(::textOf) ?: ""
                    // Same text: setting it again moves the cursor to the start and fires the text watcher once more.
                    if (!contentEquals(tv.text, next)) tv.text = next
                }
            Attr.VISIBILITY -> view.visibility = visibilityOf(value)
            Attr.ALPHA -> view.alpha = (value as? Number)?.toFloat() ?: 1f
            Attr.BACKGROUND -> (value as? Number)?.let { view.setBackgroundColor(it.toInt()) }
            Attr.ENABLED -> view.isEnabled = ExpressionParser.truthy(value)
            Attr.CLICKABLE -> view.isClickable = ExpressionParser.truthy(value)
            Attr.CHECKED -> (view as? android.widget.Checkable)?.isChecked = ExpressionParser.truthy(value)
            Attr.PROGRESS -> (value as? Number)?.let { (view as? android.widget.ProgressBar)?.progress = it.toInt() }
            Attr.RATING -> (value as? Number)?.let { (view as? android.widget.RatingBar)?.rating = it.toFloat() }
            Attr.TEXT_SIZE -> (value as? Number)?.let { (view as? TextView)?.textSize = it.toFloat() }
            else -> {
                val adapter = ViewFactoryRegistry.getAdapterByView(view) ?: return
                @Suppress("UNCHECKED_CAST")
                (adapter as ViewAdapter<View>).applyAttribute(view, attrId, rawOf(value))
            }
        }
    }

    private fun contentEquals(
        current: CharSequence?,
        next: String,
    ): Boolean {
        if (current == null || current.length != next.length) return false
        for (i in next.indices) if (current[i] != next[i]) return false
        return true
    }

    private fun textOf(v: Any): String =
        when (v) {
            is Float -> if (v % 1f == 0f && kotlin.math.abs(v) < 1e9f) v.toInt().toString() else v.toString()
            is Double -> if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 1e9) v.toInt().toString() else v.toString()
            else -> v.toString()
        }

    private fun visibilityOf(v: Any?): Int =
        when (v) {
            is Boolean -> if (v) View.VISIBLE else View.GONE
            is Number ->
                when (v.toInt()) {
                    0 -> View.VISIBLE
                    1 -> View.INVISIBLE
                    else -> View.GONE
                }
            "visible" -> View.VISIBLE
            "invisible" -> View.INVISIBLE
            else -> View.GONE
        }

    /**
     * Adapters and KSP-generated setters receive values with their real types
     * (String stays a String, Float stays a Float, Boolean stays a Boolean).
     * The old raw-int contract mangled bound values: strings became an
     * attribute id (0 when unknown) and floats/booleans became int bits that
     * generated setters (`value as Float` / `value as Boolean`) could not cast.
     */
    private fun rawOf(v: Any?): Any =
        when (v) {
            null -> 0
            is Double -> v.toFloat()
            is Long -> v.toInt()
            is Float, is Int, is Boolean, is String -> v
            is Number -> v.toFloat()
            else -> v
        }

    fun clear() {
        active.clear()
        simpleScope.clear()
        viewModel = null
    }

    fun setVariable(
        name: String,
        value: Any?,
    ) {
        simpleScope.set(ExpressionParser.idFor(name), value)
        rebindAll()
    }

    override fun onChanged(
        sender: Int,
        propertyId: Int,
    ) {
        rebindAll()
    }
}

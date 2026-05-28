package com.morpho.core.bind

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ThreadLocalBuffers
import com.morpho.view.adapter.ViewAdapter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class SimpleBindable : Bindable {
    private val values = IntArray(128)
    private val hasValue = LongArray(2)
    private val strings = StringStore()

    override fun get(propId: Int): Any? {
        if (propId < 0 || propId >= 128) return null
        val bit = 1L shl propId
        if ((hasValue[propId ushr 6] and bit) == 0L) return null
        strings.get(propId)?.let { return it }
        return values[propId]
    }

    override fun set(propId: Int, value: Any?) {
        if (propId < 0 || propId >= 128) return
        val bit = 1L shl propId
        hasValue[propId ushr 6] = hasValue[propId ushr 6] or bit
        if (value is String) {
            values[propId] = Attr.fromString(value)
            strings.put(propId, value)
        } else {
            values[propId] = value.hashCode()
        }
    }

    fun setInt(propId: Int, value: Int) {
        val bit = 1L shl propId
        hasValue[propId ushr 6] = hasValue[propId ushr 6] or bit
        values[propId] = value
    }

    fun setString(propId: Int, value: String) {
        val bit = 1L shl propId
        hasValue[propId ushr 6] = hasValue[propId ushr 6] or bit
        values[propId] = Attr.fromString(value)
        strings.put(propId, value)
    }

    fun getString(propId: Int): String? = strings.get(propId)

    fun clear() {
        hasValue[0] = 0L; hasValue[1] = 0L
        strings.clear()
    }
}

class ViewDataBinder {
    private val binder = ViewDataBinderImpl()
    fun bindViewModel(vm: Any) = binder.bindViewModel(vm)
    fun bind(view: View, expressions: IntArray, attrIds: IntArray) = binder.bind(view, expressions, attrIds)
    fun bind(view: View, declarations: List<BindingDeclaration>) {
        if (declarations.isEmpty()) return
        binder.bindWithTwoWay(view, declarations)
    }
    fun bindRecursive(view: View, boundViews: Map<View, BindingSet>) = binder.bindRecursive(view, boundViews)
    fun rebindAll() = binder.rebindAll()
    fun applyTwoWay(view: View, attrId: Int, value: Any?) = binder.applyTwoWay(view, attrId, value)
    fun clear() = binder.clear()
    fun setVariable(name: String, value: Any?) = binder.setVariable(name, value)
}

data class BindingSet(
    val expressions: IntArray,
    val attrIds: IntArray
)

private class ViewDataBinderImpl : PropertyObserver {
    private val active = ConcurrentHashMap<View, BindingSet>()
    private val twoWayAttrs = ConcurrentHashMap<View, IntArray>()  // view -> [attrId, propId] pairs
    private var viewModel: Bindable? = null
    private var simpleScope = SimpleBindable()
    private val bindings = CopyOnWriteArrayList<Pair<IntArray, IntArray>>()

    fun bindViewModel(vm: Any) {
        viewModel = if (vm is Bindable) vm else null
        simpleScope.setInt(
            Attr.fromString("viewModel"),
            vm.hashCode()
        )
        rebindAll()
    }

    fun bind(view: View, expressions: IntArray, attrIds: IntArray) {
        active[view] = BindingSet(expressions, attrIds)
        bindings.add(expressions to attrIds)

        val stack = ThreadLocalBuffers.intArray(64)

        for (i in attrIds.indices) {
            val exprStart = expressions[i * 2]
            val exprLen = expressions[i * 2 + 1]
            val resultCount = ExpressionParser.evaluate(expressions, exprStart, exprLen, simpleScope, stack, 0)
            if (resultCount > 0) {
                val result = stack[resultCount - 1]
                applyToView(view, attrIds[i], result)
            }
        }
    }

    fun bindWithTwoWay(view: View, declarations: List<BindingDeclaration>) {
        val twoWayList = mutableListOf<Int>()
        val (oneWayDecls, twoWayDecls) = declarations.partition { !it.isTwoWay }
        twoWayDecls.forEach { decl ->
            val attrId = decl.attrId
            val propId = ExpressionParser.extractPropertyId(decl.expression)
            if (propId >= 0) {
                twoWayList.add(attrId)
                twoWayList.add(propId)
                registerInverseListener(view, attrId, propId)
            }
        }
        if (twoWayList.isNotEmpty()) {
            twoWayAttrs[view] = twoWayList.toIntArray()
        }
        // Apply one-way bindings (including two-way declarations as one-way)
        bindImpl(view, declarations)
    }

    private fun bindImpl(view: View, declarations: List<BindingDeclaration>) {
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

    fun bindRecursive(view: View, boundViews: Map<View, BindingSet>) {
        boundViews.forEach { (v, bs) -> bind(v, bs.expressions, bs.attrIds) }
    }

    fun rebindAll() {
        val stack = ThreadLocalBuffers.intArray(64)
        for ((expressions, attrIds) in bindings) {
            for ((view, bs) in active) {
                for (i in attrIds.indices) {
                    val exprStart = expressions[i * 2]
                    val exprLen = expressions[i * 2 + 1]
                    val resultCount = ExpressionParser.evaluate(expressions, exprStart, exprLen, simpleScope, stack, 0)
                    if (resultCount > 0) {
                        val result = stack[resultCount - 1]
                        applyToView(view, attrIds[i], result)
                    }
                }
            }
        }
    }

    private fun registerInverseListener(view: View, attrId: Int, propId: Int) {
        when (attrId) {
            Attr.TEXT -> {
                if (view is TextView) {
                    view.addTextChangedListener(object : TextWatcher {
                        private var suppress = false
                        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                        override fun afterTextChanged(s: Editable?) {
                            if (suppress) return
                            suppress = true
                            applyTwoWay(view, propId, s?.toString() ?: "")
                            suppress = false
                        }
                    })
                }
            }
            Attr.CLICKABLE, Attr.ENABLED -> {
                view.setOnClickListener {
                    val vm = viewModel ?: return@setOnClickListener
                    vm.set(propId, if (view.isEnabled) 1 else 0)
                }
            }
        }
    }

    fun applyTwoWay(view: View, attrId: Int, value: Any?) {
        val vm = viewModel ?: return
        if (value is Int) {
            vm.set(attrId, value)
        } else if (value is String) {
            if (vm is SimpleBindable) {
                vm.setString(attrId, value)
            } else {
                vm.set(attrId, Attr.fromString(value))
            }
        }
    }

    private fun applyToView(view: View, attrId: Int, value: Int) {
        when (attrId) {
            Attr.TEXT -> (view as? android.widget.TextView)?.text = Attr.nameFor(value) ?: return
            Attr.VISIBILITY -> {
                view.visibility = when (value) { 0 -> View.VISIBLE; 1 -> View.INVISIBLE; else -> View.GONE }
            }
            Attr.ALPHA -> view.alpha = java.lang.Float.intBitsToFloat(value)
            Attr.BACKGROUND -> view.setBackgroundColor(value)
            Attr.ENABLED -> view.isEnabled = value != 0
            Attr.CLICKABLE -> view.isClickable = value != 0
            Attr.TEXT_SIZE -> (view as? android.widget.TextView)?.textSize = java.lang.Float.intBitsToFloat(value)
            else -> {
                val adapter = ViewFactoryRegistry.getAdapterByView(view)
                if (adapter != null) {
                    @Suppress("UNCHECKED_CAST")
                    val va = adapter as ViewAdapter<View>
                    va.applyAttribute(view, attrId, value)
                }
            }
        }
    }

    fun clear() {
        active.clear()
        bindings.clear()
        simpleScope.clear()
        viewModel = null
    }

    fun setVariable(name: String, value: Any?) {
        val id = Attr.fromString(name)
        if (value is Int) simpleScope.setInt(id, value)
        rebindAll()
    }

    override fun onChanged(sender: Int, propertyId: Int) {
        rebindAll()
    }
}

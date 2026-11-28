package com.morpho.core.bind

import android.widget.EditText
import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BoundTextSameValueTest {
    private class MapBindable : Bindable {
        val map = HashMap<Int, Any?>()
        override fun get(propId: Int): Any? = map[propId]
        override fun set(propId: Int, value: Any?) { map[propId] = value }
    }

    @Test fun rebindingWithTheSameTextKeepsTheCursorAndDoesNotFireWatchers() {
        val binder = ViewDataBinder()
        val vm = MapBindable()
        vm.map[ExpressionParser.idFor("name")] = "hello"
        binder.bindViewModel(vm)
        val view = EditText(RuntimeEnvironment.getApplication())
        binder.bind(view, listOf(BindingDeclaration(Attr.TEXT, ExpressionParser.parse("name"), isTwoWay = false)))
        assertEquals("hello", view.text.toString())
        view.setSelection(3)
        var edits = 0
        view.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { edits++ }
        })
        binder.rebindAll()
        assertEquals(0, edits)
        assertEquals(3, view.selectionStart)
        vm.map[ExpressionParser.idFor("name")] = "world"
        binder.rebindAll()
        assertEquals("world", view.text.toString())
    }
}

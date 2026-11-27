package com.morpho.core.vm

import android.widget.Button
import com.morpho.core.bind.BindingDeclaration
import com.morpho.core.bind.ExpressionParser
import com.morpho.core.bind.ViewDataBinder
import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Full review F4/F6: the ViewModel must read back what setValue wrote
 * (isLoading/error used to write to props but read from the UiState flow),
 * and a two-way writeback must store the property its attribute names
 * (a clickable binding used to store isEnabled).
 */
@RunWith(RobolectricTestRunner::class)
class ViewModelBinderFixesTest {
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Test fun setValueOnReservedKeysIsReadable() {
        val vm = MorphoViewModel()
        vm.setValue("isLoading", true)
        vm.setValue("error", "boom")
        assertEquals(true, vm.getValue("isLoading"))
        assertEquals("boom", vm.getValue("error"))
        assertEquals(true, vm.state.value.isLoading)
        assertEquals("boom", vm.state.value.error)
    }

    @Test fun setLoadingIsReadableViaGetValue() {
        val vm = MorphoViewModel()
        vm.setLoading(true)
        assertEquals(true, vm.getValue("isLoading"))
    }

    private fun twoWay(attrId: Int, name: String) =
        BindingDeclaration(attrId, ExpressionParser.parse(name), isTwoWay = true)

    @Test fun twoWayEnabledWritesBackIsEnabled() {
        val vm = MorphoViewModel()
        val binder = ViewDataBinder()
        binder.bindViewModel(vm)
        val view = Button(ctx)
        binder.bind(view, listOf(twoWay(Attr.ENABLED, "uiEnabled")))
        view.isEnabled = false
        view.performClick()
        assertEquals(false, vm.getValue("uiEnabled"))
    }

    @Test fun twoWayClickableWritesBackIsClickable() {
        val vm = MorphoViewModel()
        val binder = ViewDataBinder()
        binder.bindViewModel(vm)
        val view = Button(ctx)
        binder.bind(view, listOf(twoWay(Attr.CLICKABLE, "uiClickable")))
        view.isClickable = true
        view.isEnabled = false
        view.performClick()
        // The written value must be isClickable (true), not isEnabled (false).
        assertEquals(true, vm.getValue("uiClickable"))
    }
}

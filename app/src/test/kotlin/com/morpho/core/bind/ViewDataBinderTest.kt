package com.morpho.core.bind

import android.content.Context
import android.view.View
import android.widget.TextView
import org.robolectric.RuntimeEnvironment
import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ViewDataBinderTest {

    private lateinit var context: Context

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
    }

    private fun decl(attr: Int, source: String) =
        BindingDeclaration(attr, ExpressionParser.parse(source))

    @Test fun textBindsAndUpdatesWhenVariableChanges() {
        val binder = ViewDataBinder()
        val view = TextView(context)
        binder.setVariable("title", "Hello")
        binder.bind(view, listOf(decl(Attr.TEXT, "title")))
        assertEquals("Hello", view.text.toString())

        binder.setVariable("title", "Bye")
        assertEquals("Bye", view.text.toString())
    }

    @Test fun eachViewKeepsItsOwnBinding() {
        val binder = ViewDataBinder()
        val a = TextView(context)
        val b = TextView(context)
        binder.setVariable("x", "A")
        binder.setVariable("y", "B")
        binder.bind(a, listOf(decl(Attr.TEXT, "x")))
        binder.bind(b, listOf(decl(Attr.TEXT, "y")))
        binder.rebindAll()
        assertEquals("A", a.text.toString())
        assertEquals("B", b.text.toString())
    }

    @Test fun visibilityFromBooleanAndTernary() {
        val binder = ViewDataBinder()
        val view = TextView(context)
        binder.setVariable("loading", true)
        binder.bind(view, listOf(decl(Attr.VISIBILITY, "loading ? 0 : 2")))
        assertEquals(View.VISIBLE, view.visibility)
        binder.setVariable("loading", false)
        assertEquals(View.GONE, view.visibility)
    }

    @Test fun numbersShowWithoutTrailingZero() {
        val binder = ViewDataBinder()
        val view = TextView(context)
        binder.setVariable("n", 3)
        binder.bind(view, listOf(decl(Attr.TEXT, "n + 1")))
        assertEquals("4", view.text.toString())
    }

    @Test fun adapterBoundValuesKeepTheirRealTypes() {
        com.morpho.core.view.BuiltinAdapters.registerAll(context)
        com.morpho.core.render.DirectAttributeSetters.clear()
        val binder = ViewDataBinder()
        val view = TextView(context)
        val received = java.util.concurrent.atomic.AtomicReference<Any?>()
        com.morpho.core.render.attrs.CustomAttributes.seed("captureAttrForBindingTest", 2049)
        val attrId = Attr.fromString("captureAttrForBindingTest")
        com.morpho.core.render.DirectAttributeSetters.register(attrId) { _, value -> received.set(value) }

        binder.setVariable("s", "hello")
        binder.bind(view, listOf(decl(attrId, "s")))
        assertEquals("hello", received.get())

        binder.setVariable("f", 0.5f)
        binder.bind(view, listOf(decl(attrId, "f")))
        assertEquals(0.5f, received.get())

        binder.setVariable("b", true)
        binder.bind(view, listOf(decl(attrId, "b")))
        assertEquals(true, received.get())

        binder.setVariable("i", 7)
        binder.bind(view, listOf(decl(attrId, "i")))
        assertEquals(7, received.get())
        com.morpho.core.render.DirectAttributeSetters.clear()
    }

    private class RecordingBindable : Bindable {
        val written = HashMap<Int, Any?>()
        override fun get(propId: Int): Any? = written[propId]
        override fun set(propId: Int, value: Any?) { written[propId] = value }
    }

    private fun twoWayDecl(attr: Int, source: String) =
        BindingDeclaration(attr, ExpressionParser.parse(source), isTwoWay = true)

    @Test fun twoWayCheckedWritesBackToModel() {
        val binder = ViewDataBinder()
        val vm = RecordingBindable()
        binder.bindViewModel(vm)
        val checkBox = android.widget.CheckBox(context)
        binder.bind(checkBox, listOf(twoWayDecl(Attr.CHECKED, "darkMode")))

        checkBox.isChecked = true

        val propId = ExpressionParser.extractPropertyId(ExpressionParser.parse("darkMode"))
        assertEquals(true, vm.written[propId])
    }

    @Test fun checkedBindsFromModelToView() {
        val binder = ViewDataBinder()
        val checkBox = android.widget.CheckBox(context)
        binder.setVariable("darkMode", true)
        binder.bind(checkBox, listOf(decl(Attr.CHECKED, "darkMode")))
        assertEquals(true, checkBox.isChecked)

        binder.setVariable("darkMode", false)
        assertEquals(false, checkBox.isChecked)
    }

    @Test fun twoWayProgressWritesBackToModel() {
        val binder = ViewDataBinder()
        val vm = RecordingBindable()
        binder.bindViewModel(vm)
        val seekBar = android.widget.SeekBar(context)
        binder.bind(seekBar, listOf(twoWayDecl(Attr.PROGRESS, "volume")))

        seekBar.progress = 40

        val propId = ExpressionParser.extractPropertyId(ExpressionParser.parse("volume"))
        assertEquals(40, vm.written[propId])
    }

    @Test fun twoWayRatingWritesBackToModel() {
        val binder = ViewDataBinder()
        val vm = RecordingBindable()
        binder.bindViewModel(vm)
        val ratingBar = android.widget.RatingBar(context)
        binder.bind(ratingBar, listOf(twoWayDecl(Attr.RATING, "score")))

        ratingBar.rating = 3.5f

        val propId = ExpressionParser.extractPropertyId(ExpressionParser.parse("score"))
        assertEquals(3.5f, vm.written[propId])
    }

    @Test fun binderReleasesCollectedViews() {
        val binder = ViewDataBinder()
        var view: TextView? = TextView(context)
        binder.setVariable("t", "x")
        binder.bind(view!!, listOf(decl(Attr.TEXT, "t")))
        val ref = java.lang.ref.WeakReference(view)
        view = null
        var tries = 0
        while (ref.get() != null && tries < 50) { System.gc(); Thread.sleep(20); tries++ }
        assertNull("binder must not retain bound views after they are garbage", ref.get())
    }

    @Test fun progressAndRatingBindFromModelToView() {
        val binder = ViewDataBinder()
        val seekBar = android.widget.SeekBar(context)
        val ratingBar = android.widget.RatingBar(context)
        binder.setVariable("volume", 30)
        binder.setVariable("score", 2.5f)
        binder.bind(seekBar, listOf(decl(Attr.PROGRESS, "volume")))
        binder.bind(ratingBar, listOf(decl(Attr.RATING, "score")))
        assertEquals(30, seekBar.progress)
        assertEquals(2.5f, ratingBar.rating)

        binder.setVariable("volume", 10)
        binder.setVariable("score", 1f)
        assertEquals(10, seekBar.progress)
        assertEquals(1f, ratingBar.rating)
    }

    @Test fun viewModelChangesPushToBoundViews() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val vm = com.morpho.core.vm.MorphoViewModel()
        vm.setValue("greeting", "hello")
        val binder = com.morpho.core.bind.ViewDataBinder()
        binder.bindViewModel(vm)
        val tv = android.widget.TextView(ctx)
        binder.bind(tv, listOf(decl(com.morpho.core.render.Attr.TEXT, "greeting")))
        assertEquals("hello", tv.text.toString())
        vm.setValue("greeting", "world")
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("world", tv.text.toString())
    }

    @Test fun twoWayWritesLandInTheViewModel() {
        val ctx = org.robolectric.RuntimeEnvironment.getApplication()
        val vm = com.morpho.core.vm.MorphoViewModel()
        val binder = com.morpho.core.bind.ViewDataBinder()
        binder.bindViewModel(vm)
        val et = android.widget.EditText(ctx)
        binder.bind(et, listOf(com.morpho.core.bind.BindingDeclaration(com.morpho.core.render.Attr.TEXT, com.morpho.core.bind.ExpressionParser.getOrParse("note"), isTwoWay = true)))
        et.setText("typed")
        assertEquals("typed", vm.getValue("note"))
    }

    @Test fun closeRemovesTheViewModelObserver() {
        var observers = 0
        val vm = object : com.morpho.core.bind.ObservableBindable {
            override fun get(propId: Int): Any? = null
            override fun set(propId: Int, value: Any?) {}
            override fun addObserver(listener: () -> Unit): () -> Unit {
                observers++
                return { observers-- }
            }
        }
        val b = ViewDataBinder()
        b.bindViewModel(vm)
        org.junit.Assert.assertEquals(1, observers)
        b.close()
        org.junit.Assert.assertEquals(0, observers)
    }
}

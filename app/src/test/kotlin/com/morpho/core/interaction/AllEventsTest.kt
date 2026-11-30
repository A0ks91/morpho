package com.morpho.core.interaction

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import com.morpho.core.events.ActionHandler
import com.morpho.core.events.ActionRegistry
import com.morpho.core.events.MorphoEvent
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.ActionBinding
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.JsonLayoutScanner
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Every declarative event reaches its ActionHandler with the right payload. */
@RunWith(RobolectricTestRunner::class)
class AllEventsTest {
    private val seen = ArrayList<MorphoEvent>()
    private val ctx get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        seen.clear()
        BuiltinAdapters.registerAll(ctx)
        ActionRegistry.register("cap", object : ActionHandler {
            override fun handle(context: android.content.Context, view: View, binding: ActionBinding) {}
            override fun handle(context: android.content.Context, view: View, binding: ActionBinding, event: MorphoEvent) { seen += event }
        })
    }

    private fun inflate(type: String, vararg events: String): View {
        val inter = events.joinToString(",") { "\"$it\":{\"action\":\"cap\",\"debounceMs\":0}" }
        val json = """{"version":1,"root":{"type":"$type","interaction":{$inter}}}"""
        val node = JsonLayoutScanner(json).parseDocument()
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(node))
    }

    private fun last(type: String): MorphoEvent = seen.last { it.type == type }

    @Test fun touchObservesAndDoesNotConsume() {
        val v = inflate("Button", "onTouch")
        val ev = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 5f, 7f, 0)
        val consumed = v.dispatchTouchEvent(ev)
        assertEquals(MotionEvent.ACTION_DOWN, last("onTouch").action)
        assertEquals(5f, last("onTouch").x, 0f)
        assertTrue(consumed) // a Button handles the touch itself; the observer did not steal it
    }

    @Test fun keyEvent() {
        val v = inflate("Button", "onKey")
        v.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A))
        assertEquals(KeyEvent.KEYCODE_A, last("onKey").value)
    }

    @Test fun textChangedCarriesText() {
        val v = inflate("EditText", "onTextChanged") as EditText
        v.setText("hello")
        assertEquals("hello", last("onTextChanged").value)
    }

    @Test fun checkedChanged() {
        val v = inflate("CheckBox", "onCheckedChanged") as CheckBox
        v.isChecked = true
        assertEquals(true, last("onCheckedChanged").value)
    }

    @Test fun progressChanged() {
        val v = inflate("SeekBar", "onProgressChanged") as SeekBar
        v.progress = 30
        assertEquals(30, last("onProgressChanged").value)
    }

    @Test fun clickLongClickFocusBlur() {
        val v = inflate("Button", "onClick", "onLongClick", "onFocusChange", "onFocusGained", "onBlur") as Button
        v.performClick(); v.performLongClick()
        assertNotNull(seen.firstOrNull { it.type == "onClick" })
        assertNotNull(seen.firstOrNull { it.type == "onLongClick" })
        v.isFocusable = true; v.isFocusableInTouchMode = true
        v.getOnFocusChangeListener()!!.onFocusChange(v, true)
        v.getOnFocusChangeListener()!!.onFocusChange(v, false)
        assertNotNull(seen.firstOrNull { it.type == "onFocusGained" })
        assertNotNull(seen.firstOrNull { it.type == "onBlur" })
    }

    @Test fun scrollHoverDragGenericContext() {
        val v = inflate("Button", "onScrollChanged", "onHover", "onDrag", "onGenericMotion", "onContextClick")
        v.scrollTo(0, 40)
        assertEquals(40f, last("onScrollChanged").y, 0f)
        val dispatchHover = View::class.java.getDeclaredMethod("dispatchHoverEvent", MotionEvent::class.java)
        dispatchHover.isAccessible = true
        dispatchHover.invoke(v, MotionEvent.obtain(0, 0, MotionEvent.ACTION_HOVER_ENTER, 1f, 2f, 0))
        assertNotNull(seen.firstOrNull { it.type == "onHover" })
        v.dispatchGenericMotionEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_SCROLL, 1f, 2f, 0))
        assertNotNull(seen.firstOrNull { it.type == "onGenericMotion" })
        v.performContextClick()
        assertNotNull(seen.firstOrNull { it.type == "onContextClick" })
    }

    @Test fun attachAndDetach() {
        val v = inflate("Button", "onAttach", "onDetach")
        val parent = android.widget.FrameLayout(ctx)
        val activity = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        activity.setContentView(parent)
        parent.addView(v)
        assertNotNull(seen.firstOrNull { it.type == "onAttach" })
        parent.removeView(v)
        assertNotNull(seen.firstOrNull { it.type == "onDetach" })
    }

    @Test fun poolResetRemovesEveryListener() {
        val v = inflate("EditText", "onTextChanged", "onKey", "onTouch") as EditText
        ViewPool.reset(v)
        seen.clear()
        BuiltinAdapters.registerAll(ctx)
        v.setText("x")
        v.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A))
        v.dispatchTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 1f, 1f, 0))
        assertEquals(0, seen.size)
    }

    @Test fun chipCloseIconTapFiresOnCloseIconClick() {
        ctx.setTheme(com.google.android.material.R.style.Theme_Material3_Light)
        val v = inflate("Chip", "onCloseIconClick") as com.google.android.material.chip.Chip
        v.isCloseIconVisible = true
        v.performCloseIconClick()
        assertEquals(1, seen.count { it.type == "onCloseIconClick" })
    }
}

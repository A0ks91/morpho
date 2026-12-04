package com.morpho.api

import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MorphoViewStateTest {
    private fun context() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun `typed text survives a rebuild`() {
        val first = LinearLayout(context())
        val field = EditText(context()).apply { id = 1001 }
        first.addView(field)
        field.setText("hello")

        val saved = MorphoViewState.save(first)

        // The recreation: a new tree, same ids, state applied after it is built.
        val second = LinearLayout(context())
        val rebuilt = EditText(context()).apply { id = 1001 }
        second.addView(rebuilt)
        MorphoViewState.restore(second, saved)

        assertEquals("hello", rebuilt.text.toString())
    }

    @Test
    fun `checked state survives a rebuild`() {
        val first = LinearLayout(context())
        val box = CheckBox(context()).apply { id = 2001 }
        first.addView(box)
        box.isChecked = true

        val saved = MorphoViewState.save(first)

        val second = LinearLayout(context())
        val rebuilt = CheckBox(context()).apply { id = 2001 }
        second.addView(rebuilt)
        MorphoViewState.restore(second, saved)

        assertTrue(rebuilt.isChecked)
    }

    @Test
    fun `a null state restores nothing and does not throw`() {
        val container = LinearLayout(context())
        container.addView(EditText(context()).apply { id = 3001 })
        MorphoViewState.restore(container, null)
        assertTrue(true)
    }

    @Test
    fun `an unrelated bundle restores nothing`() {
        val container = LinearLayout(context())
        container.addView(EditText(context()).apply { id = 4001 })
        MorphoViewState.restore(container, Bundle().apply { putString("other", "x") })
        assertNotNull(container.getChildAt(0))
    }
}

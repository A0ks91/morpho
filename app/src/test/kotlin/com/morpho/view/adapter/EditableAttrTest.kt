package com.morpho.view.adapter

import android.widget.EditText
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class EditableAttrTest {
    private fun edit(attrs: Map<String, Any>): EditText {
        val ctx = RuntimeEnvironment.getApplication()
        ViewFactoryRegistry.clear(); BuiltinAdapters.registerAll(ctx)
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(LayoutNode(type = "EditText", attributes = attrs))) as EditText
    }

    @Test fun editableFalseRemovesKeyListener() {
        val e = edit(mapOf("editable" to false))
        assertNull(e.keyListener); assertFalse(e.isCursorVisible)
    }

    @Test fun editableDefaultKeepsKeyListener() = assertNotNull(edit(mapOf("hint" to "x")).keyListener)
}

package com.morpho.core.parser

import com.morpho.core.render.Attr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
class TagAttrTest {
    @Test fun tagIsARealAttribute() {
        assertNotEquals(0, Attr.fromString("tag"))
        assertEquals(Attr.TAG, Attr.fromString("tag"))
    }

    @Test fun tagSurvivesCompileAsString() {
        val bp = BlueprintCompiler().compile(LayoutNode(type = "View", attributes = mapOf("tag" to "hero")))
        assertEquals("hero", bp.typedAttrs?.getString(Attr.TAG))
    }
}

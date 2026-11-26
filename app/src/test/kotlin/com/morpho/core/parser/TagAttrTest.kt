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

    @Test fun getStringAttrReadsTheTypedStore() {
        val bp = BlueprintCompiler().compile(LayoutNode(type = "Toolbar", attributes = mapOf("title" to "Home", "orientation" to "vertical")))
        assertEquals("Home", bp.getStringAttr(Attr.TITLE))
        assertEquals("vertical", bp.getStringAttr(Attr.ORIENTATION))
    }
}

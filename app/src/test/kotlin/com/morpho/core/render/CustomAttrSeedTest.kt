package com.morpho.core.render

import com.morpho.core.render.Attr
import com.morpho.core.render.attrs.CustomAttributes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A declared attribute keeps the id the build gave it, and a name the server invents later can
 * never be handed that same id.
 */
class CustomAttrSeedTest {
    @After
    fun cleanUp() {
        CustomAttributes.clearCustomAttrs()
    }

    @Test
    fun aSeededNameResolvesToItsCompileTimeId() {
        CustomAttributes.seed("cardColor", 2048)
        assertEquals(2048, CustomAttributes.getCustomAttrId("cardColor"))
        assertEquals("cardColor", CustomAttributes.getCustomAttrName(2048))
    }

    @Test
    fun anUndeclaredNameHasNoId() {
        assertNull("nothing is allocated at runtime", CustomAttributes.getCustomAttrId("serverMadeThisUp"))
        assertEquals(0, Attr.fromString("serverMadeThisUp"))
    }

    @Test
    fun seedingTheSameNameTwiceKeepsTheFirstId() {
        CustomAttributes.seed("cardColor", 2048)
        CustomAttributes.seed("cardColor", 2049)
        assertEquals(2048, CustomAttributes.getCustomAttrId("cardColor"))
        assertNull(CustomAttributes.getCustomAttrName(2049))
    }
}

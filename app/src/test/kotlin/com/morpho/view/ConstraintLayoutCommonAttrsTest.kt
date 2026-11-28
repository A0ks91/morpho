package com.morpho.view

import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ConstraintLayoutCommonAttrsTest {
    private val ctx = RuntimeEnvironment.getApplication()

    @Before fun registerAdapters() {
        com.morpho.core.view.ViewFactoryRegistry.clear(); com.morpho.core.view.BuiltinAdapters.registerAll(ctx)
    }

    @Test fun aConstraintLayoutKeepsAlphaVisibilityAndSidePadding() {
        val json = """{"version":1,"root":{"type":"ConstraintLayout","attributes":{"alpha":0.5,"visibility":"invisible","paddingLeft":7,"paddingTop":9,"contentDescription":"box"},"children":[{"type":"View"},{"type":"View"}]}}"""
        val node = MoshiStreamingParser().parse(json.byteInputStream())
        val v = ViewInflator(ctx).inflate(BlueprintCompiler().compile(node)) as ConstraintLayout
        assertEquals(0.5f, v.alpha, 0.001f)
        assertEquals(View.INVISIBLE, v.visibility)
        assertEquals(7, v.paddingLeft)
        assertEquals(9, v.paddingTop)
        assertEquals("box", v.contentDescription)
    }
}

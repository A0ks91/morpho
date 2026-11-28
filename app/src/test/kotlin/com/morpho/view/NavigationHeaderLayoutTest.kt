package com.morpho.view

import android.view.ContextThemeWrapper
import android.view.View
import android.widget.TextView
import com.google.android.material.navigation.NavigationView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** headerLayout names a real layout resource: NavigationView inflates it as a header view. */
@RunWith(RobolectricTestRunner::class)
class NavigationHeaderLayoutTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    init {
        BuiltinAdapters.registerAll(ctx)
    }

    private fun inflate(attrs: String): View {
        val json = """{"version":1,"root":{"type":"NavigationView","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"match_parent"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun headerLayoutInflatesTheRealLayout() {
        val nv = inflate("\"headerLayout\":\"@layout/morpho_test_nav_header\"") as NavigationView
        assertEquals(1, nv.headerCount)
        val title = nv.getHeaderView(0)!!.findViewById<TextView>(
            ctx.resources.getIdentifier("morpho_test_header_title", "id", ctx.packageName),
        )
        assertNotNull(title)
        assertEquals("Header", title.text.toString())
    }

    @Test fun unknownHeaderLayoutIsSkippedWithoutCrash() {
        val nv = inflate("\"headerLayout\":\"@layout/no_such_layout\"") as NavigationView
        assertEquals(0, nv.headerCount)
    }
}

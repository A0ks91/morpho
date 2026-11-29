package com.morpho.core.inflate

import android.content.Context
import android.view.ViewGroup
import com.morpho.core.lifecycle.PersistenceMode
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.pool.ViewPool
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PersistentReuseTest {
    private lateinit var context: Context

    @Before fun setUp() {
        context = RuntimeEnvironment.getApplication()
        BuiltinAdapters.registerAll(context)
        ViewPool.reset()
    }

    private fun bp(
        extraChild: String,
        text: String = "one",
    ): ViewBlueprint {
        val json = """
            {"version":1,"root":{"type":"LinearLayout","id":"root","attributes":{"orientation":"vertical"},
             "children":[
              {"type":"TextView","id":"title","attributes":{"text":"$text"}}
              $extraChild
             ]}}
        """.trimIndent()
        return BlueprintCompiler()
            .compile(MoshiStreamingParser().parse(json.byteInputStream()))
            .copy(persistence = PersistenceMode.PERSISTENT)
    }

    @Test fun persistentViewPicksUpAChangedChildList() {
        val inflator = ViewInflator(context)
        val first = inflator.inflate(bp("")) as ViewGroup
        assertEquals(1, first.childCount)
        val second = inflator.inflate(bp(""",{"type":"TextView","id":"more","attributes":{"text":"two"}}""")) as ViewGroup
        assertEquals(2, second.childCount)
    }

    @Test fun persistentViewPicksUpChangedChildText() {
        val inflator = ViewInflator(context)
        val first = inflator.inflate(bp("", text = "one")) as ViewGroup
        assertEquals("one", (first.getChildAt(0) as android.widget.TextView).text.toString())
        val second = inflator.inflate(bp("", text = "two")) as ViewGroup
        assertEquals("two", (second.getChildAt(0) as android.widget.TextView).text.toString())
    }
}

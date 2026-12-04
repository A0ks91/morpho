package com.morpho.core.inflate

import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.morpho.core.error.MorphoException
import com.morpho.core.parser.LayoutDocument
import com.morpho.core.parser.LayoutNode
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A multi-root document inflates every root, or one root by id, and refuses an id it does not have. */
@RunWith(RobolectricTestRunner::class)
class MultiRootInflateTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Before
    fun registerWidgets() {
        com.morpho.core.view.ViewFactoryRegistry.clear()
        com.morpho.core.view.BuiltinAdapters.registerAll(context)
        com.morpho.core.pool.ViewPool.reset()
    }

    private fun document() =
        LayoutDocument(
            listOf(
                LayoutNode(type = "LinearLayout", id = "toolbar"),
                LayoutNode(type = "FrameLayout", id = "content", children = listOf(LayoutNode(type = "TextView", id = "body"))),
            ),
        )

    @Test
    fun everyRootInflatesInDeclarationOrder() {
        val views = ViewInflator(context).inflateDocument(document())
        assertEquals(2, views.size)
        assertEquals(ViewInflator.stableViewId("toolbar"), views[0].id)
        assertEquals(ViewInflaterIds.idOf("content"), views[1].id)
    }

    @Test
    fun oneRootInflatesByItsId() {
        val view = ViewInflator(context).inflateRoot(document(), "content")
        assertTrue(view is FrameLayout)
        assertEquals(ViewInflaterIds.idOf("content"), view.id)
        assertEquals(1, (view as FrameLayout).childCount)
        assertTrue(view.getChildAt(0) is TextView)
    }

    @Test
    fun anUnknownRootIdFailsLoudly() {
        try {
            ViewInflator(context).inflateRoot(document(), "drawer")
            fail("an unknown root id must not inflate anything")
        } catch (e: MorphoException) {
            assertEquals(MorphoException.Code.MISSING_ROOT, e.code)
            assertTrue(e.message!!.contains("toolbar"))
        }
    }
}

/** Blueprint ids map to stable view ids; kept here so the test reads the same way the inflator does. */
private object ViewInflaterIds {
    fun idOf(blueprintId: String): Int = ViewInflator.stableViewId(blueprintId)
}

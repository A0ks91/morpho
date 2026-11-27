package com.morpho.list

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * RecyclerView pools holders by view type. A header's type must follow that header, not its position,
 * or removing the first header makes the second one reuse the removed header's holder.
 */
@RunWith(RobolectricTestRunner::class)
class HeaderFooterTypesTest {
    private val ctx = RuntimeEnvironment.getApplication()
    private fun adapter() = MorphoListAdapter<String>(
        sameItem = { a, b -> a == b },
        createItemView = { p, _ -> TextView(p.context) },
        bindItem = { v, item, _ -> (v as TextView).text = item },
    )

    @Test fun headerTypeSurvivesRemovingAnEarlierHeader() {
        val a = adapter(); val h1 = View(ctx); val h2 = View(ctx)
        a.addHeader(h1); a.addHeader(h2)
        val typeOfH2 = a.getItemViewType(1)
        assertNotEquals(a.getItemViewType(0), typeOfH2)
        a.removeHeader(h1)
        assertEquals(typeOfH2, a.getItemViewType(0))
        val parent: ViewGroup = FrameLayout(ctx)
        assertSame(h2, a.onCreateViewHolder(parent, typeOfH2).itemView)
    }

    @Test fun footerTypeSurvivesRemovingAnEarlierFooter() {
        val a = adapter(); val f1 = View(ctx); val f2 = View(ctx)
        a.addFooter(f1); a.addFooter(f2)
        val typeOfF2 = a.getItemViewType(1)
        a.removeFooter(f1)
        assertEquals(typeOfF2, a.getItemViewType(0))
        assertSame(f2, a.onCreateViewHolder(FrameLayout(ctx), typeOfF2).itemView)
    }
}

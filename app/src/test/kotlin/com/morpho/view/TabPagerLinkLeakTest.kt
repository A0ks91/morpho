package com.morpho.view

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.morpho.core.inflate.ViewInflator
import com.morpho.view.adapter.TabPagerLink
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.lang.ref.WeakReference

/** TabPagerLink's side tables must not keep a linked TabLayout (and its Activity) alive. */
@RunWith(RobolectricTestRunner::class)
class TabPagerLinkLeakTest {
    private class Page(v: View) : RecyclerView.ViewHolder(v)

    private fun link(ctx: Context): WeakReference<TabLayout> {
        val root = FrameLayout(ctx)
        val tl = TabLayout(ctx)
        val pager = ViewPager2(ctx)
        pager.id = ViewInflator.stableViewId("pg")
        pager.adapter =
            object : RecyclerView.Adapter<Page>() {
                override fun onCreateViewHolder(p: ViewGroup, t: Int) = Page(View(p.context))
                override fun onBindViewHolder(h: Page, i: Int) {}
                override fun getItemCount() = 2
            }
        root.addView(tl)
        root.addView(pager)
        TabPagerLink.remember(tl, "pg")
        TabPagerLink.linkAll(root)
        assertTrue(tl.tabCount >= 0)
        return WeakReference(tl)
    }

    @Test fun linkedTabLayoutCanBeCollected() {
        val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
        val ref = link(ctx)
        repeat(10) {
            System.gc()
            if (ref.get() == null) return@repeat
            Thread.sleep(20)
        }
        assertNull(ref.get())
    }
}

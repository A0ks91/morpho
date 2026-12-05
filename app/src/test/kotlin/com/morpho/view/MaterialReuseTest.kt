package com.morpho.view

import android.content.Context
import android.content.res.ColorStateList
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.circularreveal.CircularRevealRelativeLayout
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.google.android.material.tabs.TabLayout
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import com.morpho.view.adapter.RangeSliderAdapter
import com.morpho.view.adapter.SliderAdapter
import com.morpho.view.adapter.TabLayoutAdapter
import com.morpho.view.adapter.TabPagerLink
import com.morpho.view.adapter.TabSizing
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Material views that a recycled screen reuses: what one screen set must not follow the view to the next. */
@RunWith(RobolectricTestRunner::class)
class MaterialReuseTest {
    private val ctx: Context =
        ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)

    init { BuiltinAdapters.registerAll(ctx) }

    private fun inflate(
        type: String,
        attrs: String = "",
    ): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    private val red: ColorStateList = ColorStateList.valueOf(0xFFFF0000.toInt())

    @Test fun `a recycled slider goes back to its created range and value`() {
        val adapter = SliderAdapter()
        val view = adapter.createView(ctx) as Slider
        val created = Slider(ctx)
        adapter.captureDefaults(view)
        view.valueFrom = 10f
        view.valueTo = 60f
        view.stepSize = 5f
        view.value = 40f
        adapter.resetForPool(view)
        assertEquals(created.valueFrom, view.valueFrom, 0f)
        assertEquals(created.valueTo, view.valueTo, 0f)
        assertEquals(created.value, view.value, 0f)
        assertEquals(created.stepSize, view.stepSize, 0f)
    }

    @Test fun `a recycled range slider goes back to its created range and values`() {
        val adapter = RangeSliderAdapter()
        val view = adapter.createView(ctx) as RangeSlider
        val created = RangeSlider(ctx)
        adapter.captureDefaults(view)
        view.valueTo = 100f
        view.stepSize = 10f
        view.values = listOf(20f, 80f)
        adapter.resetForPool(view)
        assertEquals(created.values, view.values)
        assertEquals(created.valueFrom, view.valueFrom, 0f)
        assertEquals(created.valueTo, view.valueTo, 0f)
        assertEquals(created.stepSize, view.stepSize, 0f)
    }

    @Test fun `a recycled tab layout forgets the previous tab sizes`() {
        val adapter = TabLayoutAdapter()
        val view = adapter.createView(ctx) as TabLayout
        val fresh = TabLayout(ctx)
        view.addTab(view.newTab().setText("One"))
        fresh.addTab(fresh.newTab().setText("One"))
        TabSizing.setStart(view, 40)
        assertEquals(40, view.getTabAt(0)!!.view!!.paddingStart)
        adapter.resetForPool(view)
        view.addTab(view.newTab().setText("One"))
        TabSizing.apply(view)
        assertEquals(fresh.getTabAt(0)!!.view!!.paddingStart, view.getTabAt(0)!!.view!!.paddingStart)
    }

    @Test fun `a circular reveal relative layout takes gravity`() {
        val view = inflate("CircularRevealRelativeLayout", """"gravity":"center"""")
        assertEquals(Gravity.CENTER, (view as CircularRevealRelativeLayout).gravity)
    }

    @Test fun `a recycled slider goes back to its created sizes and tints`() {
        val adapter = SliderAdapter()
        val view = adapter.createView(ctx) as Slider
        val created = Slider(ctx)
        adapter.captureDefaults(view)
        view.trackHeight = created.trackHeight + 8
        view.thumbRadius = created.thumbRadius + 6
        view.trackActiveTintList = red
        adapter.resetForPool(view)
        assertEquals(created.trackHeight, view.trackHeight)
        assertEquals(created.thumbRadius, view.thumbRadius)
        assertEquals(created.trackActiveTintList.defaultColor, view.trackActiveTintList.defaultColor)
    }

    @Test fun `a recycled range slider goes back to its created sizes and tints`() {
        val adapter = RangeSliderAdapter()
        val view = adapter.createView(ctx) as RangeSlider
        val created = RangeSlider(ctx)
        adapter.captureDefaults(view)
        view.trackHeight = created.trackHeight + 8
        view.thumbRadius = created.thumbRadius + 6
        view.thumbTintList = red
        adapter.resetForPool(view)
        assertEquals(created.trackHeight, view.trackHeight)
        assertEquals(created.thumbRadius, view.thumbRadius)
        assertEquals(created.thumbTintList.defaultColor, view.thumbTintList.defaultColor)
    }

    private class Page(v: View) : RecyclerView.ViewHolder(v)

    private fun pager(
        id: String,
        pages: Int,
    ): ViewPager2 = ViewPager2(ctx).apply {
        this.id = ViewInflator.stableViewId(id)
        adapter =
            object : RecyclerView.Adapter<Page>() {
                override fun onCreateViewHolder(
                    parent: ViewGroup,
                    viewType: Int,
                ) = Page(View(parent.context))

                override fun onBindViewHolder(holder: Page, position: Int) {}

                override fun getItemCount() = pages
            }
    }

    @Test fun `a reused tab layout follows the pager of the screen it now belongs to`() {
        val first = FrameLayout(ctx)
        val tabs = TabLayout(ctx)
        val oldPager = pager("pg", 2)
        first.addView(tabs)
        first.addView(oldPager)
        TabPagerLink.remember(tabs, "pg", autoRefresh = true, smoothScroll = false)
        TabPagerLink.linkAll(first)

        val second = FrameLayout(ctx)
        val newPager = pager("pg", 3)
        first.removeView(tabs)
        second.addView(tabs)
        second.addView(newPager)
        TabPagerLink.remember(tabs, "pg", autoRefresh = true, smoothScroll = false)
        TabPagerLink.linkAll(second)

        tabs.getTabAt(1)?.select()
        assertEquals(1, newPager.currentItem)
        assertEquals(0, oldPager.currentItem)
    }

    @Test fun `a reused tab layout drops the link when its screen names another pager`() {
        val root = FrameLayout(ctx)
        val tabs = TabLayout(ctx)
        val pager = pager("other", 2)
        root.addView(tabs)
        root.addView(pager)
        TabPagerLink.remember(tabs, "pg", autoRefresh = true, smoothScroll = false)
        TabPagerLink.linkAll(root)
        TabPagerLink.remember(tabs, "other", autoRefresh = true, smoothScroll = false)
        TabPagerLink.linkAll(root)
        tabs.getTabAt(1)?.select()
        assertEquals(1, pager.currentItem)
    }
}

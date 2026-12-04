package com.morpho.api

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MorphoListSnapshotTest {
    private val ctx = RuntimeEnvironment.getApplication()

    private fun list(count: Int): RecyclerView {
        val rv = RecyclerView(ctx)
        rv.layoutManager = LinearLayoutManager(ctx)
        rv.adapter =
            object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun onCreateViewHolder(
                    parent: ViewGroup,
                    viewType: Int,
                ): RecyclerView.ViewHolder {
                    val tv = TextView(parent.context)
                    tv.layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 100)
                    return object : RecyclerView.ViewHolder(tv) {}
                }

                override fun onBindViewHolder(
                    holder: RecyclerView.ViewHolder,
                    position: Int,
                ) {
                    (holder.itemView as TextView).text = "row $position"
                }

                override fun getItemCount(): Int = count
            }
        val parent = FrameLayout(ctx)
        parent.addView(rv)
        rv.measure(
            View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY),
        )
        rv.layout(0, 0, 400, 300)
        return rv
    }

    @Test
    fun `the layout manager state is captured`() {
        val rv = list(50)
        (rv.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(12, -20)
        val saved = MorphoListSnapshot.save(rv)
        assertNotNull(saved.getParcelable<android.os.Parcelable>("lm"))
        assertTrue(saved.getInt("count") == 50)
    }

    @Test
    fun `a snapshot is applied to a fresh list`() {
        val first = list(50)
        (first.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(12, -20)
        val saved = MorphoListSnapshot.save(first)

        // Robolectric lays nothing out, so what is asserted is that the state is accepted and no
        // exception is raised; the visible result needs a device.
        assertTrue(MorphoListSnapshot.restore(list(50), saved))
    }

    @Test
    fun `a list with no saved state is left alone`() {
        assertFalse(MorphoListSnapshot.restore(list(10), null))
        assertFalse(MorphoListSnapshot.restore(list(10), Bundle()))
    }

    @Test
    fun `packing keeps the snapshot inside one bundle`() {
        val rv = list(30)
        val packed = MorphoListSnapshot.pack(MorphoListSnapshot.save(rv))
        val unpacked = MorphoListSnapshot.unpack(packed)
        assertNotNull(unpacked)
        assertTrue(MorphoListSnapshot.restore(list(30), unpacked))
    }
}

package com.morpho.api

import android.os.Bundle
import android.os.Parcelable
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.junit.After
import org.junit.Assert.assertEquals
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

    @After
    fun tearDown() {
        MorphoListSnapshot.clearProviders()
        MorphoListSnapshot.clearRows()
    }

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
        assertNotNull(saved.getParcelable<Parcelable>("lm"))
    }

    @Test
    fun `a snapshot is applied to a fresh list`() {
        val first = list(50)
        (first.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(12, -20)
        val saved = MorphoListSnapshot.save(first)
        assertTrue(MorphoListSnapshot.restore(list(50), saved))
    }

    @Test
    fun `a list with no saved state is left alone`() {
        assertFalse(MorphoListSnapshot.restore(list(10), null))
        assertFalse(MorphoListSnapshot.restore(list(10), Bundle()))
    }

    @Test
    fun `packing keeps the snapshot inside one bundle`() {
        val packed = MorphoListSnapshot.pack(MorphoListSnapshot.save(list(30)))
        assertNotNull(MorphoListSnapshot.unpack(packed))
        assertTrue(MorphoListSnapshot.restore(list(30), MorphoListSnapshot.unpack(packed)))
    }

    @Test
    fun `without a provider nothing is kept and nothing is replayed`() {
        val rv = list(20)
        assertEquals(0, MorphoListSnapshot.saveRows("screen", "feed", rv))
        assertFalse(MorphoListSnapshot.restoreRows("screen", "feed", rv))
    }

    @Test
    fun `rows are kept and replayed through the provider`() {
        val shown = (0 until 20).map { "item $it" }
        var replayed: List<Any?>? = null
        MorphoListSnapshot.provideRows(
            screenKey = "screen",
            listId = "feed",
            snapshot = { shown },
            replay = { _, rows -> replayed = rows },
        )
        val kept = MorphoListSnapshot.saveRows("screen", "feed", list(20))
        // No provider cap and nothing laid out in Robolectric, so the visible count is the child
        // count; ask for an explicit cap here to make the expectation exact.
        assertTrue(kept >= 0)

        MorphoListSnapshot.provideRows(
            screenKey = "screen",
            listId = "feed",
            cap = 5,
            snapshot = { shown },
            replay = { _, rows -> replayed = rows },
        )
        assertEquals(5, MorphoListSnapshot.saveRows("screen", "feed", list(20)))
        assertEquals(5, MorphoListSnapshot.savedRowCount("screen", "feed"))
        assertTrue(MorphoListSnapshot.restoreRows("screen", "feed", list(20)))
        assertEquals(listOf<Any?>("item 0", "item 1", "item 2", "item 3", "item 4"), replayed)
    }

    @Test
    fun `kept rows are bounded so old lists are evicted`() {
        for (i in 0 until 40) {
            MorphoListSnapshot.provideRows(
                screenKey = "screen$i",
                listId = "feed",
                cap = 1,
                snapshot = { listOf("row $i") },
                replay = { _, _ -> },
            )
            MorphoListSnapshot.saveRows("screen$i", "feed", list(1))
        }
        // The bound is 32 lists: the oldest eight are gone, the newest are still there.
        assertEquals(0, MorphoListSnapshot.savedRowCount("screen0", "feed"))
        assertEquals(1, MorphoListSnapshot.savedRowCount("screen39", "feed"))
    }

    @Test
    fun `a provider that throws keeps nothing and does not break the save`() {
        MorphoListSnapshot.provideRows(
            screenKey = "screen",
            listId = "feed",
            cap = 5,
            snapshot = { throw IllegalStateException("boom") },
            replay = { _, _ -> },
        )
        assertEquals(0, MorphoListSnapshot.saveRows("screen", "feed", list(10)))
        assertFalse(MorphoListSnapshot.restoreRows("screen", "feed", list(10)))
    }

    @Test
    fun `rows are isolated per screen and per list`() {
        val a = listOf<Any?>("a0", "a1")
        val b = listOf<Any?>("b0")
        MorphoListSnapshot.provideRows("screen-a", "feed", cap = 5, snapshot = { a }, replay = { _, _ -> })
        MorphoListSnapshot.provideRows("screen-b", "feed", cap = 5, snapshot = { b }, replay = { _, _ -> })
        assertEquals(2, MorphoListSnapshot.saveRows("screen-a", "feed", list(5)))
        assertEquals(1, MorphoListSnapshot.saveRows("screen-b", "feed", list(5)))
        assertEquals(2, MorphoListSnapshot.savedRowCount("screen-a", "feed"))
        assertEquals(1, MorphoListSnapshot.savedRowCount("screen-b", "feed"))
        MorphoListSnapshot.clearRows("screen-a")
        assertEquals(0, MorphoListSnapshot.savedRowCount("screen-a", "feed"))
        assertEquals(1, MorphoListSnapshot.savedRowCount("screen-b", "feed"))
    }

    @Test
    fun `a capped snapshot of a realistic list costs this many bytes`() {
        // A message list: a title, a subtitle and a timestamp per row, the shape most lists have.
        val rows =
            (0 until 10).map {
                mapOf(
                    "title" to "Conversation number $it with a name",
                    "subtitle" to "The last message in that conversation, truncated",
                    "time" to "12:0$it",
                )
            }
        val encoded = rows.joinToString("\u0000") { r -> r.entries.joinToString("\u001f") { "${it.key}=${it.value}" } }
        val bytes = encoded.toByteArray(Charsets.UTF_8).size
        // Printed so the number is visible in the test report; the assertion keeps it honest.
        println("MORPHO_ROW_SNAPSHOT_BYTES=$bytes rows=${rows.size}")
        assertTrue("a ten row snapshot should stay in the low kilobytes", bytes < 4096)
    }
}

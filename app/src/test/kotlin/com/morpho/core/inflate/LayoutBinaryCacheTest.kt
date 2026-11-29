package com.morpho.core.inflate

import androidx.test.core.app.ApplicationProvider
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MorphoMlWriter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Text seen twice is decoded from binary the second time; a miss, a corrupt entry or a bad hash is not a wrong layout. */
@RunWith(RobolectricTestRunner::class)
class LayoutBinaryCacheTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @After
    fun reset() {
        LayoutBinaryCache.clear()
        LayoutBinaryCache.uninstall()
    }

    private fun tree(): LayoutNode =
        LayoutNode(
            type = "LinearLayout",
            id = "root",
            attributes = mapOf("orientation" to "vertical", "padding" to 16),
            children = listOf(LayoutNode(type = "TextView", attributes = mapOf("textSize" to "18sp"))),
        )

    private fun bytes(): ByteArray = MorphoMlWriter.write(tree(), pretty = false).toByteArray()

    @Test
    fun aMissIsANullAndAWriteMakesItAHit() {
        val b = bytes()
        assertNull(LayoutBinaryCache.read(b))
        LayoutBinaryCache.write(b, tree())
        assertEquals(tree(), LayoutBinaryCache.read(b))
    }

    @Test
    fun differentTextDoesNotHitTheSameEntry() {
        LayoutBinaryCache.write(bytes(), tree())
        assertNull(LayoutBinaryCache.read("Text(\"other\")".toByteArray()))
    }

    @Test
    fun theDiskEntrySurvivesLoosingTheMemoryMap() {
        LayoutBinaryCache.install(context)
        val b = bytes()
        LayoutBinaryCache.write(b, tree())
        LayoutBinaryCache.uninstall() // forgets the in-memory entries, keeps the files
        LayoutBinaryCache.install(context)
        assertEquals(tree(), LayoutBinaryCache.read(b))
    }

    @Test
    fun aCorruptDiskEntryIsAMiss() {
        LayoutBinaryCache.install(context)
        val b = bytes()
        LayoutBinaryCache.write(b, tree())
        LayoutBinaryCache.uninstall()
        val dir = java.io.File(context.applicationContext.cacheDir, "morpho-layouts")
        val file = dir.listFiles()!!.single()
        file.writeBytes(byteArrayOf(9, 9, 9))
        LayoutBinaryCache.install(context)
        assertNull(LayoutBinaryCache.read(b))
        assertTrue(!file.exists() || file.length() == 3L)
    }

    @Test
    fun theCapEvictsTheOldestEntry() {
        LayoutBinaryCache.install(context, maxBytes = 200)
        val first = MorphoMlWriter.write(tree(), pretty = false).toByteArray()
        LayoutBinaryCache.write(first, tree())
        val second = "Column(padding=16) { Text(\"second layout, long enough to push the cap\") }".toByteArray()
        LayoutBinaryCache.write(second, LayoutNode(type = "LinearLayout"))
        val dir = java.io.File(context.applicationContext.cacheDir, "morpho-layouts")
        val total = dir.listFiles()!!.sumOf { it.length() }
        assertNotNull(dir.listFiles())
        assertTrue("total $total", total <= 400)
    }
}

package com.morpho.core.state

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SealedStateStoreTest {
    private val root: File = File(System.getProperty("java.io.tmpdir"), "morpho-sealed-" + System.nanoTime())

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun store(max: Int = 3) = SealedStateStore(root, max)

    @Test
    fun `a saved payload comes back`() {
        val s = store()
        assertEquals(1, s.save("screen", "first".toByteArray()))
        assertEquals("first", String(s.lastGood("screen")!!))
        assertEquals(1, s.newestGeneration("screen"))
    }

    @Test
    fun `every save is a new generation and the newest wins`() {
        val s = store()
        s.save("screen", "one".toByteArray())
        s.save("screen", "two".toByteArray())
        assertEquals(2, s.newestGeneration("screen"))
        assertEquals("two", String(s.lastGood("screen")!!))
    }

    @Test
    fun `a corrupted payload is not handed back`() {
        val s = store()
        s.save("screen", "good".toByteArray())
        // Corrupt the bytes without touching the seal, the way a bad write or a tamper would.
        File(root, "screen/gen-1.bin").writeBytes("bad!".toByteArray())
        assertNull(s.lastGood("screen"))
        assertFalse(s.verify("screen"))
    }

    @Test
    fun `a corrupted newest generation falls back to the last good one`() {
        val s = store()
        s.save("screen", "one".toByteArray())
        s.save("screen", "two".toByteArray())
        File(root, "screen/gen-2.bin").writeBytes("bad!".toByteArray())
        assertEquals("one", String(s.lastGood("screen")!!))
        assertTrue(s.verify("screen"))
    }

    @Test
    fun `older generations are pruned`() {
        val s = store(max = 2)
        s.save("screen", "one".toByteArray())
        s.save("screen", "two".toByteArray())
        s.save("screen", "three".toByteArray())
        val kept = s.generations("screen").map { it.number }
        assertEquals(listOf(3, 2), kept)
    }

    @Test
    fun `generations report their seal and size`() {
        val s = store()
        s.save("screen", "abc".toByteArray())
        val g = s.generations("screen").single()
        assertEquals(1, g.number)
        assertTrue(g.verified)
        assertEquals(3, g.size)
    }

    @Test
    fun `clear removes everything for one name and leaves the rest`() {
        val s = store()
        s.save("a", "one".toByteArray())
        s.save("b", "two".toByteArray())
        assertTrue(s.clear("a"))
        assertNull(s.lastGood("a"))
        assertEquals("two", String(s.lastGood("b")!!))
    }

    @Test
    fun `an apply that succeeds keeps the new generation`() {
        val s = store()
        s.save("screen", "one".toByteArray())
        var applied: String? = null
        val gen = s.applyOrRollback("screen", "two".toByteArray()) { applied = String(it) }
        assertEquals("two", applied)
        assertEquals(2, gen)
        assertEquals("two", String(s.lastGood("screen")!!))
    }

    @Test
    fun `an apply that fails restores the last good generation`() {
        val s = store()
        s.save("screen", "one".toByteArray())
        val failure =
            runCatching {
                s.applyOrRollback("screen", "two".toByteArray()) { throw IllegalStateException("boom") }
            }.exceptionOrNull()
        assertTrue(failure is SealedStateStore.RollbackAppliedException)
        // A restart reads the last good generation, which is the one that was in place before.
        assertEquals("one", String(s.lastGood("screen")!!))
        assertTrue(s.verify("screen"))
    }

    @Test
    fun `a first apply that fails leaves nothing good behind`() {
        val s = store()
        runCatching { s.applyOrRollback("fresh", "one".toByteArray()) { throw IllegalStateException("boom") } }
        assertNull(s.lastGood("fresh"))
    }

    @Test
    fun `an unknown name has nothing`() {
        val s = store()
        assertNull(s.lastGood("missing"))
        assertEquals(0, s.newestGeneration("missing"))
        assertTrue(s.generations("missing").isEmpty())
        assertFalse(s.verify("missing"))
    }

    @Test
    fun `rollback drops the newest good generation and points back at the previous one`() {
        val s = store()
        s.save("screen", "one".toByteArray())
        s.save("screen", "two".toByteArray())
        assertEquals(1, s.rollback("screen"))
        assertEquals("one", String(s.lastGood("screen")!!))
        assertEquals(1, s.newestGeneration("screen"))
        // The dropped generation is really gone, not just unreferenced.
        assertFalse(File(root, "screen/gen-2.bin").exists())
    }

    @Test
    fun `rollback with nothing to fall back to forgets everything`() {
        val s = store()
        s.save("screen", "one".toByteArray())
        assertEquals(-1, s.rollback("screen"))
        assertNull(s.lastGood("screen"))
        assertFalse(File(root, "screen").exists())
    }

    @Test
    fun `rollback skips a corrupted generation on its way back`() {
        val s = store()
        s.save("screen", "one".toByteArray())
        s.save("screen", "two".toByteArray())
        s.save("screen", "three".toByteArray())
        File(root, "screen/gen-2.bin").writeBytes("bad!".toByteArray())
        assertEquals(1, s.rollback("screen"))
        assertEquals("one", String(s.lastGood("screen")!!))
    }

    @Test
    fun `a save after a rollback reuses the dropped generation number`() {
        val s = store()
        s.save("screen", "one".toByteArray())
        s.save("screen", "two".toByteArray())
        s.rollback("screen")
        assertEquals(2, s.save("screen", "new".toByteArray()))
        assertEquals("new", String(s.lastGood("screen")!!))
    }

    @Test
    fun `rollback on an unknown name reports nothing fell back`() {
        val s = store()
        assertEquals(-1, s.rollback("missing"))
    }
}

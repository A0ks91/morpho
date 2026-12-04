package com.morpho.core.state

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class ScopedStateStoreTest {
    private val root: File = File(System.getProperty("java.io.tmpdir"), "morpho-scoped-" + System.nanoTime())

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun store() = ScopedStateStore(root)

    @Test
    fun `a saved file comes back from its scope`() {
        val s = store()
        assertEquals(1, s.save("activity.main.page.home", "feed_patch", "first".toByteArray()))
        assertEquals("first", String(s.lastGood("activity.main.page.home", "feed_patch")!!))
        assertTrue(s.verify("activity.main.page.home", "feed_patch"))
    }

    @Test
    fun `several files in one scope are versioned and rolled back alone`() {
        val s = store()
        val scope = "activity.main.page.home"
        s.save(scope, "feed_patch", "feed-1".toByteArray())
        s.save(scope, "header_patch", "header-1".toByteArray())
        s.save(scope, "feed_patch", "feed-2".toByteArray())
        assertEquals(1, s.rollback(scope, "feed_patch"))
        // The rolled-back file is at its previous generation; the sibling file is untouched.
        assertEquals("feed-1", String(s.lastGood(scope, "feed_patch")!!))
        assertEquals("header-1", String(s.lastGood(scope, "header_patch")!!))
    }

    @Test
    fun `the same file name in different scopes is independent`() {
        val s = store()
        s.save("activity.main.page.home", "patch", "home".toByteArray())
        s.save("activity.main.page.settings", "patch", "settings".toByteArray())
        assertEquals("home", String(s.lastGood("activity.main.page.home", "patch")!!))
        assertEquals("settings", String(s.lastGood("activity.main.page.settings", "patch")!!))
    }

    @Test
    fun `a nested scope does not leak into its parents or siblings`() {
        val s = store()
        s.save("activity.main.page.home", "patch", "page".toByteArray())
        s.save("activity.main.page.home.area.feed", "patch", "area".toByteArray())
        s.save("activity.main.page.home.area.feed.view.card", "patch", "view".toByteArray())
        assertEquals("page", String(s.lastGood("activity.main.page.home", "patch")!!))
        assertEquals("area", String(s.lastGood("activity.main.page.home.area.feed", "patch")!!))
        assertEquals("view", String(s.lastGood("activity.main.page.home.area.feed.view.card", "patch")!!))
        // Rolling back the view's file leaves the area and page versions alone.
        s.save("activity.main.page.home.area.feed.view.card", "patch", "view-2".toByteArray())
        assertEquals(1, s.rollback("activity.main.page.home.area.feed.view.card", "patch"))
        assertEquals("view", String(s.lastGood("activity.main.page.home.area.feed.view.card", "patch")!!))
        assertEquals("area", String(s.lastGood("activity.main.page.home.area.feed", "patch")!!))
        assertEquals("page", String(s.lastGood("activity.main.page.home", "patch")!!))
    }

    @Test
    fun `clearing a scope removes its own files but not its nested scopes`() {
        val s = store()
        s.save("activity.main.page.home", "patch", "page".toByteArray())
        s.save("activity.main.page.home.area.feed", "patch", "area".toByteArray())
        assertTrue(s.clearScope("activity.main.page.home"))
        assertNull(s.lastGood("activity.main.page.home", "patch"))
        assertEquals("area", String(s.lastGood("activity.main.page.home.area.feed", "patch")!!))
    }

    @Test
    fun `rolling back a scope rolls back its own files only, never its children`() {
        val s = store()
        val page = "activity.main.page.home"
        val area = "activity.main.page.home.area.feed"
        s.save(page, "a_patch", "a-1".toByteArray())
        s.save(page, "a_patch", "a-2".toByteArray())
        s.save(page, "b_patch", "b-1".toByteArray())
        s.save(page, "b_patch", "b-2".toByteArray())
        s.save(area, "patch", "area-1".toByteArray())
        s.save(area, "patch", "area-2".toByteArray())
        val results = s.rollbackScope(page)
        // Both of the page's own files went back one generation.
        assertEquals(mapOf("a_patch" to 1, "b_patch" to 1), results)
        assertEquals("a-1", String(s.lastGood(page, "a_patch")!!))
        assertEquals("b-1", String(s.lastGood(page, "b_patch")!!))
        // The child scope kept its newest generation.
        assertEquals("area-2", String(s.lastGood(area, "patch")!!))
    }

    @Test
    fun `files and scopes list what is directly inside a scope`() {
        val s = store()
        s.save("activity.main.page.home", "b_patch", "b".toByteArray())
        s.save("activity.main.page.home", "a_patch", "a".toByteArray())
        s.save("activity.main.page.home.area.feed", "patch", "area".toByteArray())
        assertEquals(listOf("a_patch", "b_patch"), s.files("activity.main.page.home"))
        // The nested scope's file does not show up in the parent's listing.
        assertEquals(listOf("activity.main.page.home.area"), s.scopes("activity.main.page.home"))
        assertEquals(listOf("patch"), s.files("activity.main.page.home.area.feed"))
    }

    @Test
    fun `an apply that fails inside one file rolls that file back alone`() {
        val s = store()
        val scope = "activity.main.page.home"
        s.save(scope, "feed_patch", "good".toByteArray())
        s.save(scope, "header_patch", "header".toByteArray())
        val failure =
            runCatching {
                s.applyOrRollback(scope, "feed_patch", "broken".toByteArray()) { throw IllegalStateException("boom") }
            }.exceptionOrNull()
        assertTrue(failure is SealedStateStore.RollbackAppliedException)
        assertEquals("good", String(s.lastGood(scope, "feed_patch")!!))
        assertEquals("header", String(s.lastGood(scope, "header_patch")!!))
    }

    @Test
    fun `a scope or file name outside the allowed characters is rejected`() {
        val s = store()
        for (scope in listOf("activity.main..page", "activity.main.page home", "../up", "activity.main.page-home")) {
            try {
                s.save(scope, "patch", "x".toByteArray())
                fail("scope should have been rejected: $scope")
            } catch (expected: IllegalArgumentException) {
            }
        }
        try {
            s.save("activity.main", "not/a/path", "x".toByteArray())
            fail("file name should have been rejected")
        } catch (expected: IllegalArgumentException) {
        }
        // Nothing was written by any of the rejected calls.
        assertFalse(root.exists() && root.list()!!.isNotEmpty())
    }

    @Test
    fun `an unknown scope has nothing`() {
        val s = store()
        assertNull(s.lastGood("missing", "patch"))
        assertTrue(s.files("missing").isEmpty())
        assertTrue(s.scopes("missing").isEmpty())
        assertFalse(s.verify("missing", "patch"))
        assertEquals(-1, s.rollback("missing", "patch"))
    }
}

package com.morpho.devtools

import android.content.pm.ApplicationInfo
import com.morpho.sdui.LayoutHttpClient
import com.morpho.sdui.LayoutHttpResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class HotReloadTest {
    private var body = "v1"
    private var offline = false
    private val client = LayoutHttpClient { _, _ ->
        if (offline) throw IOException("down")
        LayoutHttpResponse(200, "OK", body)
    }
    private val seen = mutableListOf<String>()

    private fun reload(debuggable: Boolean): HotReload {
        val app = RuntimeEnvironment.getApplication()
        if (debuggable) app.applicationInfo.flags = app.applicationInfo.flags or ApplicationInfo.FLAG_DEBUGGABLE
        else app.applicationInfo.flags = app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE.inv()
        return HotReload(app, "http://x/a.json", client = client) { seen += it }
    }

    @Test fun firstFetchIsBaselineThenChangesFire() {
        val r = reload(true)
        assertFalse(r.checkOnce())
        assertFalse(r.checkOnce())
        body = "v2"
        assertTrue(r.checkOnce())
        assertFalse(r.checkOnce())
        assertEquals(listOf("v2"), seen)
    }

    @Test fun offlineIsNoChange() {
        val r = reload(true)
        r.checkOnce()
        offline = true
        body = "v2"
        assertFalse(r.checkOnce())
        assertTrue(seen.isEmpty())
    }

    @Test fun neverRunsInNonDebuggableApps() {
        val r = reload(false)
        r.checkOnce(); body = "v2"
        assertFalse(r.checkOnce())
        assertTrue(seen.isEmpty())
    }

    @Test fun throwingCallbackDoesNotBreakPolling() {
        val app = RuntimeEnvironment.getApplication()
        app.applicationInfo.flags = app.applicationInfo.flags or ApplicationInfo.FLAG_DEBUGGABLE
        var calls = 0
        val r = HotReload(app, "http://x/a.json", client = client) { calls++; if (calls == 1) error("bad layout") }
        r.checkOnce()
        body = "v2"
        assertFalse(r.checkOnce())   // callback threw: reported as no applied change, no crash
        body = "v3"
        assertTrue(r.checkOnce())    // next change still delivered
        assertEquals(2, calls)
    }

    @Test fun aPatchChangesTheLayoutAndAStalePatchKeepsIt() {
        val r = reload(true)
        body = "<a>one</a>\n<b>two</b>"
        assertFalse(r.applyPatch(patchOf("x", "y")))     // no baseline yet
        r.checkOnce()
        val next = "<a>one</a>\n<b>TWO</b>"
        val good = com.morpho.core.patch.LayoutPatch(
            com.morpho.core.patch.LayoutPatcher.sha256(body),
            com.morpho.core.patch.LayoutPatcher.sha256(next),
            listOf(com.morpho.core.patch.TextEdit(2, 4, 2, 7, "TWO")),
        )
        assertTrue(r.applyPatch(good))
        assertEquals(listOf(next), seen)
        assertFalse(r.applyPatch(good))                   // base is now different: rejected, nothing delivered
        assertEquals(listOf(next), seen)
    }

    @Test fun aPatchIsIgnoredInNonDebuggableApps() {
        val r = reload(false)
        assertFalse(r.applyPatch(patchOf("a", "b")))
        assertTrue(seen.isEmpty())
    }

    private fun patchOf(from: String, to: String) = com.morpho.core.patch.LayoutPatch(
        com.morpho.core.patch.LayoutPatcher.sha256(from),
        com.morpho.core.patch.LayoutPatcher.sha256(to),
        listOf(com.morpho.core.patch.TextEdit(1, 1, 1, 2, to)),
    )
}

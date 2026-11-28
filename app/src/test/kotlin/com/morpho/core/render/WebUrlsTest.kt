package com.morpho.core.render

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebUrlsTest {
    @Test fun webAndAssetUrlsAreAllowed() {
        for (u in listOf("https://a.com/x", "HTTP://a.com", " https://a.com ", "about:blank", "file:///android_asset/p.html", "file:///android_res/raw/p.html")) {
            assertTrue(u, WebUrls.isAllowed(u))
        }
    }

    @Test fun scriptIntentContentAndOtherFileUrlsAreRejected() {
        for (u in listOf(null, "", "  ", "javascript:alert(1)", "JaVaScRiPt:alert(1)", "intent://x#Intent;end", "content://x/y", "file:///data/data/app/x", "file:///sdcard/x", "data:text/html,hi", "ftp://a.com", "//a.com")) {
            assertFalse(u.toString(), WebUrls.isAllowed(u))
        }
    }

    @Test fun mediaUrisAllowWebResourceAndAssetOnly() {
        for (u in listOf("https://a.com/v.mp4", "http://a.com/v.mp4", "android.resource://com.x/raw/v", "file:///android_asset/v.mp4")) assertTrue(u, WebUrls.isAllowedMedia(u))
        for (u in listOf(null, "", "content://media/external/video/1", "file:///sdcard/v.mp4", "file:///data/data/x/v", "javascript:x", "rtsp://a.com/v")) assertFalse(u.toString(), WebUrls.isAllowedMedia(u))
    }
}

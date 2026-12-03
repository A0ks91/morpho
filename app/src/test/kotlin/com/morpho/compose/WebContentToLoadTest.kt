package com.morpho.compose

import com.morpho.compose.nativeui.NativeSpec
import com.morpho.compose.nativeui.webContentToLoad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The WebView `html` attribute: markup wins over the url, and an unchanged payload is not loaded twice. */
class WebContentToLoadTest {
    private fun spec(
        url: String = "",
        html: String = "",
    ) = NativeSpec.WebView(url, html = html)

    @Test fun htmlWinsOverTheUrl() {
        assertEquals("html:<b>hi</b>", webContentToLoad(null, spec("https://a.example/", "<b>hi</b>")))
    }

    @Test fun anUnchangedHtmlPayloadIsNotLoadedAgain() {
        assertNull(webContentToLoad("html:<b>hi</b>", spec(html = "<b>hi</b>")))
        assertEquals("html:<b>ho</b>", webContentToLoad("html:<b>hi</b>", spec(html = "<b>ho</b>")))
    }

    @Test fun aUrlLoadsWhenThereIsNoHtml() {
        assertEquals("https://a.example/x", webContentToLoad(null, spec(url = "https://a.example/x")))
        assertNull(webContentToLoad("https://a.example/x", spec(url = "https://a.example/x")))
        assertNull(webContentToLoad(null, spec(url = "javascript:alert(1)")))
    }
}

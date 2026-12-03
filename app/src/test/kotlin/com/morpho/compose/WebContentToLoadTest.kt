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
        assertEquals("html:https://a.example/\n<b>hi</b>", webContentToLoad(null, spec("https://a.example/", "<b>hi</b>")))
    }

    @Test fun anUnchangedHtmlPayloadIsNotLoadedAgain() {
        assertNull(webContentToLoad("html:\n<b>hi</b>", spec(html = "<b>hi</b>")))
        assertEquals("html:\n<b>ho</b>", webContentToLoad("html:\n<b>hi</b>", spec(html = "<b>ho</b>")))
    }

    @Test fun markupLoadsAgainstItsBaseSoRelativeLinksResolve() {
        // the url is the base when the layout carries both, an explicit baseUrl wins over it, and a new base reloads
        assertEquals("html:https://a.example/\n<b>hi</b>", webContentToLoad(null, spec("https://a.example/", "<b>hi</b>")))
        val based = NativeSpec.WebView("https://a.example/", html = "<b>hi</b>", baseUrl = "https://cdn.example/")
        assertEquals("html:https://cdn.example/\n<b>hi</b>", webContentToLoad(null, based))
        assertEquals("html:https://cdn2.example/\n<b>hi</b>", webContentToLoad("html:https://cdn.example/\n<b>hi</b>", NativeSpec.WebView("https://a.example/", html = "<b>hi</b>", baseUrl = "https://cdn2.example/")))
        // nothing to resolve against, and a javascript: url is never used as a base
        assertEquals("html:\n<b>hi</b>", webContentToLoad(null, spec(html = "<b>hi</b>")))
        assertEquals("html:\n<b>hi</b>", webContentToLoad(null, spec("javascript:alert(1)", "<b>hi</b>")))
    }

    @Test fun aUrlLoadsWhenThereIsNoHtml() {
        assertEquals("https://a.example/x", webContentToLoad(null, spec(url = "https://a.example/x")))
        assertNull(webContentToLoad("https://a.example/x", spec(url = "https://a.example/x")))
        assertNull(webContentToLoad(null, spec(url = "javascript:alert(1)")))
    }
}

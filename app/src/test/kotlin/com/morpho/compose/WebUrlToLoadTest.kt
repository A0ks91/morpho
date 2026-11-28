package com.morpho.compose

import com.morpho.compose.nativeui.webUrlToLoad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebUrlToLoadTest {
    @Test fun loadsANewUrlOnce() {
        assertEquals("https://a.example/x", webUrlToLoad(null, " https://a.example/x "))
        assertNull(webUrlToLoad("https://a.example/x", "https://a.example/x"))
        assertEquals("https://b.example/", webUrlToLoad("https://a.example/x", "https://b.example/"))
    }

    @Test fun refusesADisallowedScheme() {
        assertNull(webUrlToLoad(null, "javascript:alert(1)"))
    }
}

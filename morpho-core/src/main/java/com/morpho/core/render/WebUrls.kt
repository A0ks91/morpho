package com.morpho.core.render

/** Which URLs a layout may load into a WebView. A layout can come from a server, so it never gets `javascript:`, `intent:`, `content:` or arbitrary `file:` URLs. */
@com.morpho.annot.MorphoInternalApi
public object WebUrls {
    private val ALLOWED = listOf("https://", "http://", "about:", "file:///android_asset/", "file:///android_res/")

    public fun isAllowed(url: String?): Boolean {
        val u = url?.trim().orEmpty()
        return u.isNotEmpty() && ALLOWED.any { u.startsWith(it, ignoreCase = true) }
    }

    private val MEDIA = listOf("https://", "http://", "android.resource://", "file:///android_asset/")

    /** Which URIs a layout may give a VideoView: web, app resources and assets. Never `content:` or other local files. */
    public fun isAllowedMedia(uri: String?): Boolean {
        val u = uri?.trim().orEmpty()
        return u.isNotEmpty() && MEDIA.any { u.startsWith(it, ignoreCase = true) }
    }
}

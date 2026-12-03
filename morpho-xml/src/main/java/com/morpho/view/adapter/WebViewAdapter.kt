package com.morpho.view.adapter

import android.content.Context
import android.webkit.WebView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * View adapter for [android.webkit.WebView] that maps server-driven blueprint attributes
 * to native WebView properties.
 *
 * This adapter handles only common view properties (visibility, alpha, background, padding)
 * via [ViewPropertyApplier.applyCommonAttributes]. WebView-specific attributes (URL, JavaScript
 * settings, etc.) can be added as the server-driven UI schema evolves.
 *
 * This adapter is registered in the morpho view factory under the "WebView" type key and is
 * used whenever the server-driven UI tree contains a web content node.
 *
 * @see ViewAdapter
 * @see ViewPropertyApplier
 */
@com.morpho.annot.MorphoInternalApi public class WebViewAdapter : ViewAdapter<WebView> {
    /**
     * Creates a new [WebView] instance with the given context.
     *
     * @param context The Android [Context] used to instantiate the WebView.
     * @return A new, uninitialized [WebView].
     */
    override fun createView(context: Context): WebView = WebView(context)

    /**
     * Applies blueprint attributes to the [WebView].
     *
     * Delegates entirely to [ViewPropertyApplier.applyCommonAttributes] to handle shared view
     * properties (visibility, alpha, background, padding). WebView-specific attributes
     * can be added here as needed.
     *
     * @param view The [WebView] to configure.
     * @param blueprint The blueprint containing attribute values to apply.
     */
    override fun applyAttributes(
        view: WebView,
        blueprint: ViewBlueprint,
    ) {
        /** Apply shared view properties: visibility, alpha, background, padding. */
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        val st = view.settings
        // Safe defaults: JavaScript stays off unless the layout asks for it.
        blueprint.flag(Attr.JAVASCRIPT_ENABLED)?.let { st.javaScriptEnabled = it }
        blueprint.flag(Attr.DOM_STORAGE)?.let { st.domStorageEnabled = it }
        blueprint.string(Attr.USER_AGENT)?.let { if (it.isNotBlank()) st.userAgentString = it }
        blueprint.flag(Attr.SUPPORT_ZOOM)?.let {
            st.setSupportZoom(it)
            st.builtInZoomControls = it
            st.displayZoomControls = false
        }
        val html = blueprint.string(Attr.WEB_HTML)
        val url = blueprint.string(Attr.WEB_URL)?.trim()
        if (html != null) {
            // Relative links and images inside the markup resolve against baseUrl, else the url when the layout has both.
            val base = (blueprint.string(Attr.WEB_BASE_URL)?.trim().orEmpty().ifEmpty { url.orEmpty() })
                .takeIf { it.isNotEmpty() && com.morpho.core.render.WebUrls.isAllowed(it) }
            view.loadDataWithBaseURL(base, html, "text/html", "UTF-8", null)
        } else if (!url.isNullOrEmpty() && url != view.url) {
            // Only web, file and asset schemes: no javascript: or intent: URLs from a layout.
            val ok = com.morpho.core.render.WebUrls.isAllowed(url)
            if (ok) view.loadUrl(url)
        }
    }

    /**
     * Resets the [WebView] to its default state for safe reuse from a view pool.
     *
     * Clears morpho tags (blueprint ID, interaction data, state checksum) and loads a blank
     * page to clear any previously loaded web content.
     *
     * @param view The [WebView] to reset.
     */
    override fun reset(view: WebView) {
        /** Clear morpho tags (blueprint ID, interaction data, state checksum) from the previous binding. */
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        /** Load a blank page to clear any previously loaded web content. */
        view.loadUrl("about:blank")
    }
}

package com.morpho.view.adapter

import android.content.Context
import android.webkit.WebView
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/** Adapter for WebView: JavaScript, DOM storage, user agent, zoom and html/url loading. */
@com.morpho.annot.MorphoInternalApi public class WebViewAdapter : ViewAdapter<WebView>, TableDrivenAdapter {
    private companion object {
        @Volatile private var table: Array<AttrRow?>? = null

        private fun table(): Array<AttrRow?> {
            table?.let { return it }
            val t =
                AttrTable.build(
                    // Safe defaults: JavaScript stays off unless the layout asks for it.
                    Attr.JAVASCRIPT_ENABLED to AttrRow { v, bp -> bp.flag(Attr.JAVASCRIPT_ENABLED)?.let { (v as WebView).settings.javaScriptEnabled = it } },
                    Attr.DOM_STORAGE to AttrRow { v, bp -> bp.flag(Attr.DOM_STORAGE)?.let { (v as WebView).settings.domStorageEnabled = it } },
                    Attr.USER_AGENT to AttrRow { v, bp ->
                        bp.string(Attr.USER_AGENT)?.let { if (it.isNotBlank()) (v as WebView).settings.userAgentString = it }
                    },
                    Attr.SUPPORT_ZOOM to AttrRow { v, bp ->
                        bp.flag(Attr.SUPPORT_ZOOM)?.let {
                            val st = (v as WebView).settings
                            st.setSupportZoom(it)
                            st.builtInZoomControls = it
                            st.displayZoomControls = false
                        }
                    },
                    // html wins over url; the row reads both, so it lands the same content from either key.
                    Attr.WEB_HTML to AttrRow { v, bp -> load(v as WebView, bp) },
                    Attr.WEB_URL to AttrRow { v, bp -> load(v as WebView, bp) },
                    Attr.WEB_BASE_URL to AttrRow { v, bp -> load(v as WebView, bp) },
                )
            table = t
            return t
        }

        /** html wins over url, and relative links resolve against the base url when one is allowed. */
        private fun load(
            view: WebView,
            bp: ViewBlueprint,
        ) {
            val html = bp.string(Attr.WEB_HTML)
            val url = bp.string(Attr.WEB_URL)?.trim()
            if (html != null) {
                val base = (bp.string(Attr.WEB_BASE_URL)?.trim().orEmpty().ifEmpty { url.orEmpty() })
                    .takeIf { it.isNotEmpty() && com.morpho.core.render.WebUrls.isAllowed(it) }
                view.loadDataWithBaseURL(base, html, "text/html", "UTF-8", null)
            } else if (!url.isNullOrEmpty() && url != view.url) {
                // Only web, file and asset schemes: no javascript: or intent: URLs from a layout.
                if (com.morpho.core.render.WebUrls.isAllowed(url)) view.loadUrl(url)
            }
        }
    }

    override fun attrTableIds(): IntArray = AttrTable.idsOf(table())
    override fun createView(context: Context): WebView = WebView(context)

    override fun applyAttributes(
        view: WebView,
        blueprint: ViewBlueprint,
    ) {
        // Shared view properties first.
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        AttrTable.apply(table(), view, blueprint)
    }

    override fun reset(view: WebView) {
        // Clear the previous binding.
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        MorphoTags.setStateChecksum(view, 0)
        // Blank page clears loaded content.
        view.loadUrl("about:blank")
    }
}

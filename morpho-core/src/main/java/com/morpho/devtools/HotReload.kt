package com.morpho.devtools

import android.content.Context
import android.content.pm.ApplicationInfo
import com.morpho.sdui.LayoutHttpClient
import com.morpho.sdui.UrlConnectionLayoutClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Development aid: polls a layout URL on your dev machine and calls [onChange]
 * with the new JSON whenever it changes, so you can re-inflate without a rebuild.
 *
 * It refuses to run unless the app is debuggable, so it cannot ship active in
 * a release build by accident.
 *
 * ```
 * val reload = HotReload(context, "http://10.0.2.2:8080/home.json") { json -> render(json) }
 * reload.start(scope)
 * ```
 */
public class HotReload(
    private val context: Context,
    private val url: String,
    private val intervalMs: Long = 1000,
    private val client: LayoutHttpClient = UrlConnectionLayoutClient(connectTimeoutMs = 1000, readTimeoutMs = 2000, allowInsecureHttp = true),
    private val onChange: (String) -> Unit,
) {
    private var lastBody: String? = null
    private var job: Job? = null

    public val enabled: Boolean
        get() = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    /** One poll. Returns true when the layout changed and [onChange] ran. Network errors count as "no change"; so does an [onChange] that throws (logged). */
    public fun checkOnce(): Boolean {
        if (!enabled) return false
        val body =
            try {
                val r = client.get(url, mapOf("Accept" to "application/json", "Cache-Control" to "no-cache"))
                if (r.code == 200) r.body else null
            } catch (e: java.io.IOException) {
                null
            } ?: return false
        if (body == lastBody) return false
        val first = lastBody == null
        lastBody = body
        // The first fetch is the baseline, not a change.
        if (first) return false
        // A broken edit must not kill the dev loop: the callback's failure is logged and the next change still arrives.
        try {
            onChange(body)
        } catch (e: Exception) {
            android.util.Log.w("HotReload", "onChange failed for the latest layout", e)
            return false
        }
        return true
    }

    /**
     * Applies a text patch to the layout the last poll saw and calls [onChange] with the result. Returns false, with
     * the current layout kept, when there is no baseline yet, the app is not debuggable, the patch is rejected (stale
     * base, bad position, overlap, wrong hash) or [onChange] throws. This path only handles layout text.
     */
    public fun applyPatch(patch: com.morpho.core.patch.LayoutPatch): Boolean {
        if (!enabled) return false
        val current = lastBody ?: return false
        val result = com.morpho.core.patch.LayoutPatcher.apply(current, patch)
        if (result !is com.morpho.core.patch.PatchResult.Applied) return false
        try {
            onChange(result.text)
        } catch (e: Exception) {
            android.util.Log.w("HotReload", "onChange failed for the patched layout", e)
            return false
        }
        lastBody = result.text
        return true
    }

    public fun start(scope: CoroutineScope) {
        if (!enabled || job?.isActive == true) return
        job =
            scope.launch(Dispatchers.IO) {
                while (isActive) {
                    checkOnce()
                    delay(intervalMs)
                }
            }
    }

    public fun stop() {
        job?.cancel()
        job = null
    }
}

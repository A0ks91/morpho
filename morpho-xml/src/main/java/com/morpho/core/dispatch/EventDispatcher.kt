package com.morpho.core.dispatch

import android.content.Context
import android.view.View
import com.morpho.core.events.ActionRegistry
import com.morpho.core.events.MorphoEvent
import com.morpho.core.parser.ActionBinding
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

@com.morpho.annot.MorphoInternalApi public object EventDispatcher {
    private val lastExecutionMap = ConcurrentHashMap<ViewKey, Long>()

    /**
     * Default debounce window; [ActionBinding.debounceMs] overrides it
     * (review round 1 #24: the binding fields were never read).
     */
    private const val DEFAULT_DEBOUNCE_MS = 300L

    /**
     * Keys by view identity, not View.hashCode: a weak key whose referent was
     * collected must never NPE in hashCode (review round 1 #24), and identity
     * survives a view that overrides hashCode.
     */
    private class ViewKey(
        view: View,
        val action: String,
    ) {
        private val identity = System.identityHashCode(view)
        val viewRef = WeakReference(view)

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ViewKey) return false
            val v = viewRef.get()
            val ov = other.viewRef.get()
            return v != null && v === ov && action == other.action
        }

        override fun hashCode(): Int = identity * 31 + action.hashCode()
    }

    /** Continuous events must not be debounced unless the layout asks for it. */
    private val STREAMING =
        setOf(
            "onTouch",
            "onKey",
            "onScrollChanged",
            "onDrag",
            "onHover",
            "onGenericMotion",
            "onTextChanged",
            "onProgressChanged",
            "onLayoutChange",
            "onCheckedChanged",
            "onEditorAction",
            "onItemSelected",
            "onAttach",
            "onDetach",
        )

    public fun dispatch(
        context: Context,
        view: View,
        eventType: String,
        binding: ActionBinding,
        event: MorphoEvent? = null,
    ) {
        val debounceMs = binding.debounceMs?.toLong() ?: if (eventType in STREAMING) 0L else DEFAULT_DEBOUNCE_MS
        if (debounceMs > 0) {
            val now = android.os.SystemClock.elapsedRealtime() // monotonic: wall-clock changes cannot break debounce
            val key = ViewKey(view, binding.action)
            val lastTime = lastExecutionMap[key]
            if (lastTime != null && now - lastTime < debounceMs) return
            lastExecutionMap[key] = now
            // Dead keys never leave a ConcurrentHashMap on their own; sweep
            // occasionally so long sessions do not leak entries (#24).
            if (lastExecutionMap.size > 256) sweepDeadKeys()
        }

        val handler = ActionRegistry.getHandler(binding.action)
        handler?.handle(context, view, binding, event ?: MorphoEvent(eventType))
    }

    private fun sweepDeadKeys() {
        val iter = lastExecutionMap.entries.iterator()
        while (iter.hasNext()) {
            if (iter
                    .next()
                    .key.viewRef
                    .get() == null
            ) {
                iter.remove()
            }
        }
    }

    public fun evictView(view: View) {
        val iter = lastExecutionMap.entries.iterator()
        while (iter.hasNext()) {
            val key = iter.next().key
            val v = key.viewRef.get()
            if (v == null || v === view) {
                iter.remove()
            }
        }
    }
}

package com.morpho.core.interaction
import android.annotation.SuppressLint

import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.AdapterView
import android.widget.CompoundButton
import android.widget.RatingBar
import android.widget.SeekBar
import android.widget.TextView
import com.morpho.core.dispatch.EventDispatcher
import com.morpho.core.events.MorphoEvent
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ActionBinding
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewHooks

/**
 * Binds every declarative event (Attr.ON_*) of a blueprint to the matching Android listener.
 * Listeners read their [ActionBinding] from the view's [InteractionTag] at event time, so
 * re-binding a recycled or patched view only swaps data. Whatever has to be removed later
 * (additive listeners) is remembered in [Installed] so [scrub] can undo it.
 */
@com.morpho.annot.MorphoInternalApi public class InteractionController {
    public fun bind(
        view: View,
        blueprint: ViewBlueprint,
    ) {
        val keys = blueprint.interactKeys
        if (keys.isEmpty()) {
            clearEvents(view)
            return
        }
        // Fresh blueprint: start from its events only (a patched view drops events it no longer has).
        var tag: InteractionTag? = null
        for (i in keys.indices) {
            val id = keys[i]
            if (id !in EVENT_IDS) continue
            tag = (tag ?: InteractionTag.EMPTY).with(id, blueprint.interactActions[i])
        }
        if (tag == null) {
            clearEvents(view)
            return
        }
        // A patch that drops one event must also drop that event's listener (it would stay and keep the view looking clickable).
        (MorphoTags.getInteractionData(view) as? InteractionTag)?.let { old -> dropRemoved(view, old, tag) }
        MorphoTags.setInteractionData(view, tag)
        install(view, tag)
    }

    private fun dropRemoved(
        view: View,
        old: InteractionTag,
        new: InteractionTag,
    ) {
        for (id in old.eventIds()) {
            if (new.has(id)) continue
            when (id) {
                Attr.ON_CLICK -> view.setOnClickListener(null)
                Attr.ON_LONG_CLICK -> view.setOnLongClickListener(null)
                Attr.ON_KEY -> view.setOnKeyListener(null)
                Attr.ON_SCROLL_CHANGED -> view.setOnScrollChangeListener(null)
                Attr.ON_DRAG -> view.setOnDragListener(null)
                Attr.ON_HOVER -> view.setOnHoverListener(null)
                Attr.ON_GENERIC_MOTION -> view.setOnGenericMotionListener(null)
                Attr.ON_CONTEXT_CLICK -> view.setOnContextClickListener(null)
                Attr.ON_CHECKED_CHANGED -> (view as? CompoundButton)?.setOnCheckedChangeListener(null)
                Attr.ON_EDITOR_ACTION -> (view as? TextView)?.setOnEditorActionListener(null)
                Attr.ON_CLOSE_ICON_CLICK -> ViewHooks.closeIcon?.setListener(view, null)
            }
        }
    }

    /**
     * A blueprint with no (valid) events removes what a previous blueprint
     * installed: without this a patched or recycled view kept firing stale
     * actions (full review F5).
     */
    private fun clearEvents(view: View) {
        if (MorphoTags.getInteractionData(view) == null &&
            view.getTag(MorphoTags.KEY_INSTALLED_EVENTS) == null
        ) {
            return
        }
        MorphoTags.setInteractionData(view, null)
        scrub(view)
    }

    public companion object {
        private val EVENT_IDS: Set<Int> = (Attr.ON_CLICK..Attr.ON_CLOSE_ICON_CLICK).toHashSet()

        /** Streaming-friendly: the id of the event, looked up at event time. */
        private fun tagOf(view: View?): InteractionTag? = MorphoTags.getInteractionData(view) as? InteractionTag

        /** Fires [id] on [view] if the layout declared it. Returns true when a binding existed. */
        @JvmStatic
        @com.morpho.annot.MorphoInternalApi public fun emit(
            view: View,
            id: Int,
            event: MorphoEvent,
        ): Boolean {
            val b = tagOf(view)?.get(id) ?: return false
            EventDispatcher.dispatch(view.context, view, event.type, b, event)
            return true
        }

        private fun fire(
            view: View,
            id: Int,
            event: MorphoEvent,
        ) {
            emit(view, id, event)
        }

        /** Installs listeners for every event in [tag]; idempotent per view. */
        private fun install(
            view: View,
            tag: InteractionTag,
        ) {
            val inst = installedOf(view)
            if (tag.has(Attr.ON_CLICK)) view.setOnClickListener(CLICK)
            if (tag.has(Attr.ON_LONG_CLICK)) view.setOnLongClickListener(LONG_CLICK)
            if (tag.has(Attr.ON_FOCUS_CHANGE) || tag.has(Attr.ON_BLUR) || tag.has(Attr.ON_FOCUS_GAINED)) {
                view.setOnFocusChangeListener(FOCUS)
            }
            if (tag.has(Attr.ON_TOUCH) || tag.has(Attr.ON_DOUBLE_CLICK)) {
                if (inst.touch == null) inst.touch = TouchHub(view)
                view.setOnTouchListener(inst.touch)
            }
            if (tag.has(Attr.ON_KEY)) view.setOnKeyListener(KEY)
            if (tag.has(Attr.ON_SCROLL_CHANGED)) view.setOnScrollChangeListener(SCROLL)
            if (tag.has(Attr.ON_DRAG)) view.setOnDragListener(DRAG)
            if (tag.has(Attr.ON_HOVER)) view.setOnHoverListener(HOVER)
            if (tag.has(Attr.ON_GENERIC_MOTION)) view.setOnGenericMotionListener(GENERIC)
            if (tag.has(Attr.ON_CONTEXT_CLICK)) view.setOnContextClickListener(CONTEXT)
            if (tag.has(Attr.ON_TEXT_CHANGED) && view is TextView && inst.text == null) {
                inst.text =
                    object : android.text.TextWatcher {
                        override fun beforeTextChanged(
                            s: CharSequence?,
                            st: Int,
                            c: Int,
                            a: Int,
                        ) {}

                        override fun onTextChanged(
                            s: CharSequence?,
                            st: Int,
                            b: Int,
                            c: Int,
                        ) {
                            fire(view, Attr.ON_TEXT_CHANGED, MorphoEvent("onTextChanged", value = s?.toString() ?: ""))
                        }

                        override fun afterTextChanged(s: android.text.Editable?) {}
                    }.also { view.addTextChangedListener(it) }
            }
            if (tag.has(Attr.ON_EDITOR_ACTION) && view is TextView) view.setOnEditorActionListener(EDITOR)
            if (tag.has(Attr.ON_CHECKED_CHANGED) && view is CompoundButton) view.setOnCheckedChangeListener(CHECKED)
            if (tag.has(Attr.ON_PROGRESS_CHANGED)) {
                if (view is SeekBar) {
                    view.setOnSeekBarChangeListener(SEEK)
                } else if (view is RatingBar) {
                    view.setOnRatingBarChangeListener(RATING)
                }
            }
            if (tag.has(Attr.ON_ITEM_SELECTED) && view is AdapterView<*>) view.onItemSelectedListener = ITEM
            if ((tag.has(Attr.ON_ATTACH) || tag.has(Attr.ON_DETACH)) && inst.attach == null) {
                inst.attach =
                    object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) {
                            fire(v, Attr.ON_ATTACH, MorphoEvent("onAttach"))
                        }

                        override fun onViewDetachedFromWindow(v: View) {
                            fire(v, Attr.ON_DETACH, MorphoEvent("onDetach"))
                        }
                    }.also { view.addOnAttachStateChangeListener(it) }
            }
            if (tag.has(Attr.ON_LAYOUT_CHANGE) && inst.layout == null) {
                inst.layout =
                    View
                        .OnLayoutChangeListener { v, l, t, r, b, _, _, _, _ ->
                            fire(v, Attr.ON_LAYOUT_CHANGE, MorphoEvent("onLayoutChange", value = intArrayOf(l, t, r, b)))
                        }.also { view.addOnLayoutChangeListener(it) }
            }
            if (tag.has(Attr.ON_REFRESH) && ViewHooks.refresh?.isRefreshLayout(view) == true) {
                ViewHooks.refresh?.setListener(view) { fire(view, Attr.ON_REFRESH, MorphoEvent("onRefresh")) }
            }
            if (tag.has(Attr.ON_CLOSE_ICON_CLICK)) {
                ViewHooks.closeIcon?.let { h -> if (h.isCloseable(view)) h.setListener(view) { fire(view, Attr.ON_CLOSE_ICON_CLICK, MorphoEvent("onCloseIconClick")) } }
            }
        }

        /** Listeners that are additive (not replaced by a setter) and must be removed on recycle. */
        private class Installed {
            var touch: TouchHub? = null
            var text: android.text.TextWatcher? = null
            var attach: View.OnAttachStateChangeListener? = null
            var layout: View.OnLayoutChangeListener? = null
        }

        private fun installedOf(view: View): Installed {
            (view.getTag(MorphoTags.KEY_INSTALLED_EVENTS) as? Installed)?.let { return it }
            return Installed().also { view.setTag(MorphoTags.KEY_INSTALLED_EVENTS, it) }
        }

        /** Removes every event listener this controller installed. Used when a view is recycled. */
        @JvmStatic
        @com.morpho.annot.MorphoInternalApi public fun scrub(view: View) {
            val inst = view.getTag(MorphoTags.KEY_INSTALLED_EVENTS) as? Installed
            view.setOnKeyListener(null)
            view.setOnScrollChangeListener(null)
            view.setOnDragListener(null)
            view.setOnHoverListener(null)
            view.setOnGenericMotionListener(null)
            view.setOnContextClickListener(null)
            if (inst != null) {
                inst.text?.let { (view as? TextView)?.removeTextChangedListener(it) }
                inst.attach?.let { view.removeOnAttachStateChangeListener(it) }
                inst.layout?.let { view.removeOnLayoutChangeListener(it) }
                view.setTag(MorphoTags.KEY_INSTALLED_EVENTS, null)
            }
            if (view is TextView) view.setOnEditorActionListener(null)
            if (view is SeekBar) view.setOnSeekBarChangeListener(null)
            if (view is RatingBar) view.setOnRatingBarChangeListener(null)
            if (view is AdapterView<*>) view.onItemSelectedListener = null
            ViewHooks.refresh?.let { if (it.isRefreshLayout(view)) it.setListener(view, null) }
        }

        private val CLICK = View.OnClickListener { v -> fire(v, Attr.ON_CLICK, MorphoEvent("onClick")) }

        private val LONG_CLICK =
            View.OnLongClickListener { v ->
                // Only consume the event when we actually dispatched (review round 1 #10).
                emit(v, Attr.ON_LONG_CLICK, MorphoEvent("onLongClick"))
            }

        /**
         * onFocusChange keeps its original meaning (fires when focus is gained);
         * onFocusGained is the same moment under a clearer name, onBlur is focus lost.
         */
        private val FOCUS =
            View.OnFocusChangeListener { v, has ->
                if (has) {
                    fire(v, Attr.ON_FOCUS_CHANGE, MorphoEvent("onFocusChange", value = true))
                    fire(v, Attr.ON_FOCUS_GAINED, MorphoEvent("onFocusGained", value = true))
                } else {
                    fire(v, Attr.ON_BLUR, MorphoEvent("onBlur", value = false))
                }
            }

        private val KEY =
            View.OnKeyListener { v, code, ev ->
                fire(v, Attr.ON_KEY, MorphoEvent("onKey", value = code, action = ev.action, keyEvent = ev))
                false
            }

        private val SCROLL =
            View.OnScrollChangeListener { v, sx, sy, ox, oy ->
                fire(v, Attr.ON_SCROLL_CHANGED, MorphoEvent("onScrollChanged", value = ox to oy, x = sx.toFloat(), y = sy.toFloat()))
            }

        private val DRAG =
            View.OnDragListener { v, ev ->
                fire(v, Attr.ON_DRAG, MorphoEvent("onDrag", action = ev.action, x = ev.x, y = ev.y))
                true
            }

        private val HOVER =
            View.OnHoverListener { v, ev ->
                fire(v, Attr.ON_HOVER, MorphoEvent("onHover", action = ev.action, x = ev.x, y = ev.y, motionEvent = ev))
                false
            }

        private val GENERIC =
            View.OnGenericMotionListener { v, ev ->
                fire(v, Attr.ON_GENERIC_MOTION, MorphoEvent("onGenericMotion", action = ev.action, x = ev.x, y = ev.y, motionEvent = ev))
                false
            }

        private val CONTEXT =
            View.OnContextClickListener { v ->
                emit(v, Attr.ON_CONTEXT_CLICK, MorphoEvent("onContextClick"))
            }

        private val EDITOR =
            TextView.OnEditorActionListener { v, actionId, _ ->
                fire(v, Attr.ON_EDITOR_ACTION, MorphoEvent("onEditorAction", value = actionId))
                false
            }

        private val CHECKED =
            CompoundButton.OnCheckedChangeListener { v, checked ->
                fire(v, Attr.ON_CHECKED_CHANGED, MorphoEvent("onCheckedChanged", value = checked))
            }

        private val SEEK =
            object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    s: SeekBar,
                    p: Int,
                    fromUser: Boolean,
                ) {
                    fire(s, Attr.ON_PROGRESS_CHANGED, MorphoEvent("onProgressChanged", value = p, action = if (fromUser) 1 else 0))
                }

                override fun onStartTrackingTouch(s: SeekBar) {}

                override fun onStopTrackingTouch(s: SeekBar) {}
            }

        private val RATING =
            RatingBar.OnRatingBarChangeListener { r, rating, fromUser ->
                fire(r, Attr.ON_PROGRESS_CHANGED, MorphoEvent("onProgressChanged", value = rating, action = if (fromUser) 1 else 0))
            }

        private val ITEM =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    p: AdapterView<*>,
                    v: View?,
                    position: Int,
                    id: Long,
                ) {
                    fire(p, Attr.ON_ITEM_SELECTED, MorphoEvent("onItemSelected", value = position))
                }

                override fun onNothingSelected(p: AdapterView<*>) {
                    fire(p, Attr.ON_ITEM_SELECTED, MorphoEvent("onItemSelected", value = -1))
                }
            }

        /** One touch listener serving both onTouch (raw stream) and onDoubleClick (gesture). */
        // Observe-only: onTouch returns false so clicks, scrolls and long presses keep working; performClick does not apply.
        @SuppressLint("ClickableViewAccessibility")
        private class TouchHub(
            view: View,
        ) : View.OnTouchListener {
            private val gestures =
                GestureDetector(
                    view.context,
                    object : GestureDetector.SimpleOnGestureListener() {
                        override fun onDoubleTap(e: MotionEvent): Boolean {
                            fire(view, Attr.ON_DOUBLE_CLICK, MorphoEvent("onDoubleClick", action = e.action, x = e.x, y = e.y))
                            return false
                        }
                    },
                )

            override fun onTouch(
                v: View,
                ev: MotionEvent,
            ): Boolean {
                if (tagOf(v)?.has(Attr.ON_DOUBLE_CLICK) == true) gestures.onTouchEvent(ev)
                fire(v, Attr.ON_TOUCH, MorphoEvent("onTouch", action = ev.actionMasked, x = ev.x, y = ev.y, motionEvent = ev))
                return false // observe only: clicks, scrolls and long presses keep working
            }
        }

        /** Wires one event programmatically, keeping every event already bound. */
        @JvmStatic
        public fun bindDirect(
            view: View,
            eventAttrId: Int,
            actionName: String?,
        ) {
            if (eventAttrId !in EVENT_IDS) return
            val old = tagOf(view) ?: InteractionTag.EMPTY
            val tag = old.with(eventAttrId, ActionBinding(actionName ?: ""))
            MorphoTags.setInteractionData(view, tag)
            install(view, tag)
        }
    }
}

/** The events a view reacts to, keyed by Attr.ON_* id. Immutable; [with] returns a copy. */
@com.morpho.annot.MorphoInternalApi public class InteractionTag private constructor(
    private val ids: IntArray,
    private val bindings: Array<ActionBinding>,
) {
    public fun get(id: Int): ActionBinding? {
        for (i in ids.indices) if (ids[i] == id) return bindings[i]
        return null
    }

    public fun has(id: Int): Boolean = get(id) != null

    internal fun eventIds(): IntArray = ids

    public fun with(
        id: Int,
        binding: ActionBinding,
    ): InteractionTag {
        for (i in ids.indices) {
            if (ids[i] == id) {
                val b = bindings.copyOf()
                b[i] = binding
                return InteractionTag(ids, b)
            }
        }
        return InteractionTag(ids + id, bindings + binding)
    }

    public companion object {
        public val EMPTY: InteractionTag = InteractionTag(IntArray(0), emptyArray())
    }
}

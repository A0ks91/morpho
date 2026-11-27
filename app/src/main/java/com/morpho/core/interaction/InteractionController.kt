package com.morpho.core.interaction

import android.view.View
import com.morpho.core.render.Attr
import com.morpho.core.dispatch.EventDispatcher
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ActionBinding
import com.morpho.core.parser.ViewBlueprint

internal class InteractionController {

    fun bind(view: View, blueprint: ViewBlueprint) {
        val context = view.context
        val clickBinding = blueprint.getInteraction(Attr.ON_CLICK)
        val longClickBinding = blueprint.getInteraction(Attr.ON_LONG_CLICK)
        val focusBinding = blueprint.getInteraction(Attr.ON_FOCUS_CHANGE)

        if (clickBinding == null && longClickBinding == null && focusBinding == null) return

        MorphoTags.setInteractionData(view, InteractionTag(clickBinding, longClickBinding, focusBinding))

        if (clickBinding != null) view.setOnClickListener(CLICK_HANDLER)
        if (longClickBinding != null) view.setOnLongClickListener(LONG_CLICK_HANDLER)
        if (focusBinding != null) view.setOnFocusChangeListener(FOCUS_HANDLER)
    }

    companion object {
        private val CLICK_HANDLER = View.OnClickListener { view ->
            val tag = MorphoTags.getInteractionData(view) as? InteractionTag ?: return@OnClickListener
            tag.onClick?.let { EventDispatcher.dispatch(view.context, view, "onClick", it) }
        }

        private val LONG_CLICK_HANDLER = View.OnLongClickListener { view ->
            val tag = MorphoTags.getInteractionData(view) as? InteractionTag ?: return@OnLongClickListener false
            // Only consume the event when we actually dispatched (review round 1 #10).
            tag.onLongClick?.let { EventDispatcher.dispatch(view.context, view, "onLongClick", it); true } ?: false
        }

        private val FOCUS_HANDLER = View.OnFocusChangeListener { view, hasFocus ->
            if (!hasFocus) return@OnFocusChangeListener
            val tag = MorphoTags.getInteractionData(view) as? InteractionTag ?: return@OnFocusChangeListener
            tag.onFocusChange?.let { EventDispatcher.dispatch(view.context, view, "onFocusChange", it) }
        }

        @JvmStatic
        fun bindDirect(view: View, eventAttrId: Int, actionName: String?) {
            val context = view.context
            val binding = ActionBinding(actionName ?: "")
            // Merge with what is already bound, so wiring a second event keeps the first.
            val old = MorphoTags.getInteractionData(view) as? InteractionTag
            MorphoTags.setInteractionData(view, InteractionTag(
                onClick = if (eventAttrId == Attr.ON_CLICK) binding else old?.onClick,
                onLongClick = if (eventAttrId == Attr.ON_LONG_CLICK) binding else old?.onLongClick,
                onFocusChange = if (eventAttrId == Attr.ON_FOCUS_CHANGE) binding else old?.onFocusChange
            ))
            when (eventAttrId) {
                Attr.ON_CLICK -> view.setOnClickListener(CLICK_HANDLER)
                Attr.ON_LONG_CLICK -> view.setOnLongClickListener(LONG_CLICK_HANDLER)
                Attr.ON_FOCUS_CHANGE -> view.setOnFocusChangeListener(FOCUS_HANDLER)
            }
        }
    }
}

internal data class InteractionTag(
    val onClick: ActionBinding?,
    val onLongClick: ActionBinding?,
    val onFocusChange: ActionBinding?
)

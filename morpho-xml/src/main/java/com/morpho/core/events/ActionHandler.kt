package com.morpho.core.events

import android.content.Context
import android.view.View
import com.morpho.core.parser.ActionBinding

/**
 * Interface for executable logic triggered by an event.
 */
public interface ActionHandler {
    public fun handle(
        context: Context,
        view: View,
        binding: ActionBinding,
    )

    /**
     * Same as [handle] but also receives the event details (touch position, key code, new text,
     * checked state, ...). Override this when you need them; the default forwards to [handle].
     */
    public fun handle(
        context: Context,
        view: View,
        binding: ActionBinding,
        event: MorphoEvent,
    ) {
        handle(context, view, binding)
    }
}

/**
 * Details of a view event delivered to an [ActionHandler].
 *
 * - [type]: the event name, e.g. "onTouch", "onTextChanged".
 * - [value]: text (onTextChanged), Boolean (onCheckedChanged), Int progress (onProgressChanged),
 *   Int key code (onKey), Int position (onItemSelected), Int action id (onEditorAction).
 * - [action]: MotionEvent/DragEvent action for touch, hover, drag and generic motion events.
 * - [x], [y]: pointer position, or the new scroll position for onScrollChanged.
 * - [motionEvent] / [keyEvent]: the raw event, valid only during the call.
 */
public class MorphoEvent(
    public val type: String,
    public val value: Any? = null,
    public val action: Int = 0,
    public val x: Float = 0f,
    public val y: Float = 0f,
    public val motionEvent: android.view.MotionEvent? = null,
    public val keyEvent: android.view.KeyEvent? = null,
)

public class ToastAction : ActionHandler {
    override fun handle(
        context: Context,
        view: View,
        binding: ActionBinding,
    ) {
        val message = binding.target ?: "Action Triggered"
        android.widget.Toast
            .makeText(context, message, android.widget.Toast.LENGTH_SHORT)
            .show()
    }
}

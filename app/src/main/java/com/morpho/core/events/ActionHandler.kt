package com.morpho.core.events

import android.content.Context
import android.view.View
import com.morpho.core.parser.ActionBinding

/**
 * Interface for executable logic triggered by an event.
 */
public interface ActionHandler {
    public fun handle(context: Context, view: View, binding: ActionBinding)
}

internal class ToastAction : ActionHandler {
    override fun handle(context: Context, view: View, binding: ActionBinding) {
        val message = binding.target ?: "Action Triggered"
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
    }
}

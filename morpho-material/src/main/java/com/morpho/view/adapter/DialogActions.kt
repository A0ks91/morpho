package com.morpho.view.adapter

import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.widget.TextView
import androidx.fragment.app.FragmentActivity
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.morpho.control.MorphoView
import com.morpho.core.parser.ActionBinding
import com.morpho.core.events.ActionHandler
import com.morpho.core.events.ActionRegistry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Material dialogs a layout can open by name, through the action whitelist:
 * - `datePicker`: shows a MaterialDatePicker. `target` is the layout id of the view that receives the chosen date as
 *   `yyyy-MM-dd` (its `text`); without a target the clicked view gets it when it is a TextView.
 * - `timePicker`: shows a MaterialTimePicker (24 hour). Result is `HH:mm`, delivered the same way.
 * - `bottomSheet`: shows a BottomSheetDialog whose content comes from [bottomSheetContent] for the action's `target` key.
 * Picked values also go to [onResult]. Pickers need a FragmentActivity context; on any other context the action does nothing.
 */
@com.morpho.annot.MorphoInternalApi public object DialogActions {
    public const val DATE_PICKER: String = "datePicker"
    public const val TIME_PICKER: String = "timePicker"
    public const val BOTTOM_SHEET: String = "bottomSheet"
    public const val TAG_DATE: String = "morpho-date-picker"
    public const val TAG_TIME: String = "morpho-time-picker"

    /** Receives every picked value: kind is [DATE_PICKER] or [TIME_PICKER], target is the action's `target`. */
    @Volatile public var onResult: ((kind: String, target: String?, value: String) -> Unit)? = null

    /** Supplies the content of a bottom sheet for a `target` key; null shows nothing. */
    @Volatile public var bottomSheetContent: ((context: Context, key: String) -> View?)? = null

    public fun register() {
        ActionRegistry.register(DATE_PICKER, DatePickerAction())
        ActionRegistry.register(TIME_PICKER, TimePickerAction())
        ActionRegistry.register(BOTTOM_SHEET, BottomSheetAction())
    }

    internal fun activityOf(context: Context): FragmentActivity? {
        var c: Context? = context
        while (c is ContextWrapper) {
            if (c is FragmentActivity) return c
            c = c.baseContext
        }
        return c as? FragmentActivity
    }

    @com.morpho.annot.MorphoInternalApi public fun deliver(
        kind: String,
        view: View,
        target: String?,
        value: String,
    ) {
        val receiver = target?.let { MorphoView.find(view.rootView, it) } ?: view
        if (receiver is TextView) receiver.text = value
        onResult?.invoke(kind, target, value)
    }

    @com.morpho.annot.MorphoInternalApi public fun formatDate(utcMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(utcMillis))

    @com.morpho.annot.MorphoInternalApi public fun formatTime(
        hour: Int,
        minute: Int,
    ): String = String.format(Locale.US, "%02d:%02d", hour, minute)
}

private class DatePickerAction : ActionHandler {
    override fun handle(
        context: Context,
        view: View,
        binding: ActionBinding,
    ) {
        val activity = DialogActions.activityOf(context) ?: return
        if (activity.supportFragmentManager.findFragmentByTag(DialogActions.TAG_DATE) != null) return
        val picker = MaterialDatePicker.Builder.datePicker().build()
        picker.addOnPositiveButtonClickListener { DialogActions.deliver(DialogActions.DATE_PICKER, view, binding.target, DialogActions.formatDate(it)) }
        picker.show(activity.supportFragmentManager, DialogActions.TAG_DATE)
    }
}

private class TimePickerAction : ActionHandler {
    override fun handle(
        context: Context,
        view: View,
        binding: ActionBinding,
    ) {
        val activity = DialogActions.activityOf(context) ?: return
        if (activity.supportFragmentManager.findFragmentByTag(DialogActions.TAG_TIME) != null) return
        val picker = MaterialTimePicker.Builder().setTimeFormat(TimeFormat.CLOCK_24H).build()
        picker.addOnPositiveButtonClickListener {
            DialogActions.deliver(DialogActions.TIME_PICKER, view, binding.target, DialogActions.formatTime(picker.hour, picker.minute))
        }
        picker.show(activity.supportFragmentManager, DialogActions.TAG_TIME)
    }
}

private class BottomSheetAction : ActionHandler {
    override fun handle(
        context: Context,
        view: View,
        binding: ActionBinding,
    ) {
        val key = binding.target?.takeIf { it.isNotBlank() } ?: return
        val content = DialogActions.bottomSheetContent?.invoke(context, key) ?: return
        BottomSheetDialog(context).apply { setContentView(content) }.show()
    }
}

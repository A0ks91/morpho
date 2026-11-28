package com.morpho.view.adapter

import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.widget.AbsSeekBar
import android.widget.CheckedTextView
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import com.morpho.core.render.Attr

/** Attr rows for plain framework views. */
@com.morpho.annot.MorphoInternalApi public object CoreAttrRows {
    public val rows: List<FamilyAttr<*, *>> =
        listOf(
            row<android.view.ViewStub, String>(Attr.STUB_LAYOUT, { bp, id -> bp.string(id) }, { null }, { v, x ->
                com.morpho.core.render.MorphoResources
                    .idOf(v.context, x, "layout")
                    .takeIf {
                        it !=
                            0
                    }?.let { v.layoutResource = it }
            }, { it.layoutResource = 0 }),
            row<TextView, (TextView) -> Unit>(Attr.TEXT_APPEARANCE, textStyle, textSnapshot, { v, f -> f(v) }),
            row<CompoundButton, ColorStateList>(Attr.BUTTON_TINT, csl, {
                androidx.core.widget.CompoundButtonCompat
                    .getButtonTintList(it)
            }, { v, x ->
                androidx.core.widget.CompoundButtonCompat
                    .setButtonTintList(v, x)
            }),
            row<CompoundButton, PorterDuff.Mode>(Attr.BUTTON_TINT_MODE, tintMode, {
                (it as? androidx.core.widget.TintableCompoundButton)?.supportButtonTintMode
                    ?: androidx.core.widget.CompoundButtonCompat
                        .getButtonTintMode(it)
            }, { v, x ->
                androidx.core.widget.CompoundButtonCompat
                    .setButtonTintMode(v, x)
            }),
            row<ImageView, PorterDuff.Mode>(Attr.IMAGE_TINT_MODE, tintMode, { it.imageTintMode }, { v, x -> v.imageTintMode = x }),
            row<TextView, PorterDuff.Mode>(Attr.DRAWABLE_TINT_MODE, tintMode, { it.compoundDrawableTintMode }, { v, x ->
                v.compoundDrawableTintMode =
                    x
            }),
            row<AbsSeekBar, PorterDuff.Mode>(
                Attr.TICK_MARK_TINT_MODE,
                tintMode,
                { it.tickMarkTintMode },
                { v, x -> v.tickMarkTintMode = x },
            ),
            row<CheckedTextView, PorterDuff.Mode>(Attr.CHECK_MARK_TINT_MODE, tintMode, { it.checkMarkTintMode }, { v, x ->
                v.checkMarkTintMode =
                    x
            }),
            row<Spinner, CharSequence>(Attr.SPINNER_PROMPT, text, { it.prompt }, { v, x -> v.prompt = x }),
            row<Spinner, Int>(Attr.DROP_DOWN_WIDTH, int, { it.dropDownWidth }, { v, x -> v.dropDownWidth = x }),
            row<Spinner, Int>(Attr.DROP_DOWN_VERTICAL_OFFSET, int, { it.dropDownVerticalOffset }, { v, x -> v.dropDownVerticalOffset = x }),
            row<Spinner, Int>(
                Attr.DROP_DOWN_HORIZONTAL_OFFSET,
                int,
                { it.dropDownHorizontalOffset },
                { v, x -> v.dropDownHorizontalOffset = x },
            ),
            row<Spinner, List<String>>(Attr.SPINNER_ENTRIES, entries, { null }, { v, x ->
                v.adapter =
                    android.widget.ArrayAdapter(v.context, android.R.layout.simple_spinner_item, x).also {
                        it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    }
            }, {
                it.adapter =
                    null
            }),
        ).also { l -> l.filter { it.type == CompoundButton::class.java }.forEach { it.priority = 10 } }
}

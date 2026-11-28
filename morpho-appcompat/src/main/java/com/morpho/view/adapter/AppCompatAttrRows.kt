package com.morpho.view.adapter

import android.graphics.PorterDuff
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.widget.Toolbar
import com.morpho.core.render.Attr

/** Attr rows for AppCompat views. */
@com.morpho.annot.MorphoInternalApi public object AppCompatAttrRows {
    public val rows: List<FamilyAttr<*, *>> =
        listOf(
        row<androidx.appcompat.widget.SwitchCompat, Int>(Attr.S4B_SWITCH_PADDING, int, { it.switchPadding }, { v, x -> v.switchPadding = x }),
        row<androidx.appcompat.widget.SwitchCompat, Int>(Attr.S4B_SWITCH_MIN_WIDTH, int, { it.switchMinWidth }, { v, x -> v.switchMinWidth = x }),
        row<androidx.appcompat.widget.SwitchCompat, Int>(Attr.S4B_THUMB_TEXT_PADDING, int, { it.thumbTextPadding }, { v, x -> v.thumbTextPadding = x }),
        row<androidx.appcompat.widget.SwitchCompat, Boolean>(Attr.S4B_SPLIT_TRACK, flag, { it.splitTrack }, { v, x -> v.splitTrack = x }),
        row<androidx.appcompat.widget.SwitchCompat, Boolean>(Attr.S4B_SHOW_TEXT, flag, { it.showText }, { v, x -> v.showText = x }),
            row<SwitchCompat, PorterDuff.Mode>(Attr.THUMB_TINT_MODE, tintMode, { it.thumbTintMode }, { v, x -> v.thumbTintMode = x }),
            row<SwitchCompat, PorterDuff.Mode>(Attr.TRACK_TINT_MODE, tintMode, { it.trackTintMode }, { v, x -> v.trackTintMode = x }),
            row<SwitchCompat, CharSequence>(Attr.TEXT_ON, text, { it.textOn }, { v, x -> v.textOn = x }),
            row<SwitchCompat, CharSequence>(Attr.TEXT_OFF, text, { it.textOff }, { v, x -> v.textOff = x }),
            row<Toolbar, Int>(
                Attr.CONTENT_INSET_LEFT,
                int,
                { it.contentInsetLeft },
                { v, x -> v.setContentInsetsAbsolute(x, v.contentInsetRight) },
            ),
            row<Toolbar, Int>(
                Attr.CONTENT_INSET_RIGHT,
                int,
                { it.contentInsetRight },
                { v, x -> v.setContentInsetsAbsolute(v.contentInsetLeft, x) },
            ),
            row<Toolbar, Int>(Attr.CONTENT_INSET_START_WITH_NAV, int, { it.contentInsetStartWithNavigation }, { v, x ->
                v.contentInsetStartWithNavigation =
                    x
            }),
            row<Toolbar, Int>(Attr.CONTENT_INSET_END_WITH_ACTIONS, int, { it.contentInsetEndWithActions }, { v, x ->
                v.contentInsetEndWithActions =
                    x
            }),
        )
}

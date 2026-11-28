package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.view.View
import android.widget.CompoundButton
import com.google.android.material.bottomappbar.BottomAppBar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigation.NavigationView
import com.google.android.material.navigationrail.NavigationRailView
import com.google.android.material.progressindicator.BaseProgressIndicator
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.radiobutton.MaterialRadioButton
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import android.widget.ImageView
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.CheckedTextView
import android.widget.AbsSeekBar
import androidx.appcompat.widget.SwitchCompat
import androidx.appcompat.widget.Toolbar
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.chip.Chip
import java.util.concurrent.ConcurrentHashMap

/** Attr rows for AppCompat views. */
internal object AppCompatAttrRows {

    val rows: List<FamilyAttr<*, *>> = listOf(
        row<SwitchCompat, PorterDuff.Mode>(Attr.THUMB_TINT_MODE, tintMode, { it.thumbTintMode }, { v, x -> v.thumbTintMode = x }),
        row<SwitchCompat, PorterDuff.Mode>(Attr.TRACK_TINT_MODE, tintMode, { it.trackTintMode }, { v, x -> v.trackTintMode = x }),
        row<SwitchCompat, CharSequence>(Attr.TEXT_ON, text, { it.textOn }, { v, x -> v.textOn = x }),
        row<SwitchCompat, CharSequence>(Attr.TEXT_OFF, text, { it.textOff }, { v, x -> v.textOff = x }),
        row<Toolbar, Int>(Attr.CONTENT_INSET_LEFT, int, { it.contentInsetLeft }, { v, x -> v.setContentInsetsAbsolute(x, v.contentInsetRight) }),
        row<Toolbar, Int>(Attr.CONTENT_INSET_RIGHT, int, { it.contentInsetRight }, { v, x -> v.setContentInsetsAbsolute(v.contentInsetLeft, x) }),
        row<Toolbar, Int>(Attr.CONTENT_INSET_START_WITH_NAV, int, { it.contentInsetStartWithNavigation }, { v, x -> v.contentInsetStartWithNavigation = x }),
        row<Toolbar, Int>(Attr.CONTENT_INSET_END_WITH_ACTIONS, int, { it.contentInsetEndWithActions }, { v, x -> v.contentInsetEndWithActions = x }),
    )
}

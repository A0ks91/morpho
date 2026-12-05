package com.morpho.view.adapter

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.PorterDuff
import android.graphics.drawable.Drawable
import androidx.appcompat.widget.SwitchCompat
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class SwitchCompatAdapter : ViewAdapter<SwitchCompat> {
    /**
     * What a switch was created with. Every value here is set only when a layout names the attribute, so a
     * recycled switch would otherwise keep the previous layout's thumb, track, tints and on/off text.
     */
    private class SwitchDefaults(
        val textOn: CharSequence?,
        val textOff: CharSequence?,
        val thumbTint: ColorStateList?,
        val trackTint: ColorStateList?,
        val thumbTintMode: PorterDuff.Mode?,
        val trackTintMode: PorterDuff.Mode?,
        val thumb: Drawable?,
        val track: Drawable?,
        val switchPadding: Int,
        val switchMinWidth: Int,
        val thumbTextPadding: Int,
        val splitTrack: Boolean,
        val showText: Boolean,
    )

    override fun createView(context: Context): SwitchCompat = SwitchCompat(context)

    override fun captureDefaults(view: SwitchCompat) {
        CreatedDefaults.capture(
            view,
            SwitchDefaults(
                textOn = view.textOn,
                textOff = view.textOff,
                thumbTint = view.thumbTintList,
                trackTint = view.trackTintList,
                thumbTintMode = view.thumbTintMode,
                trackTintMode = view.trackTintMode,
                thumb = view.thumbDrawable,
                track = view.trackDrawable,
                switchPadding = view.switchPadding,
                switchMinWidth = view.switchMinWidth,
                thumbTextPadding = view.thumbTextPadding,
                splitTrack = view.splitTrack,
                showText = view.showText,
            ),
        )
    }

    override fun resetForPool(view: SwitchCompat) {
        val created = CreatedDefaults.get(view) as? SwitchDefaults ?: return
        if (view.textOn != created.textOn) view.textOn = created.textOn
        if (view.textOff != created.textOff) view.textOff = created.textOff
        if (view.thumbTintList !== created.thumbTint) view.thumbTintList = created.thumbTint
        if (view.trackTintList !== created.trackTint) view.trackTintList = created.trackTint
        if (view.thumbTintMode != created.thumbTintMode) view.thumbTintMode = created.thumbTintMode
        if (view.trackTintMode != created.trackTintMode) view.trackTintMode = created.trackTintMode
        if (view.thumbDrawable !== created.thumb) view.thumbDrawable = created.thumb
        if (view.trackDrawable !== created.track) view.trackDrawable = created.track
        if (view.switchPadding != created.switchPadding) view.switchPadding = created.switchPadding
        if (view.switchMinWidth != created.switchMinWidth) view.switchMinWidth = created.switchMinWidth
        if (view.thumbTextPadding != created.thumbTextPadding) view.thumbTextPadding = created.thumbTextPadding
        if (view.splitTrack != created.splitTrack) view.splitTrack = created.splitTrack
        if (view.showText != created.showText) view.showText = created.showText
    }

    override fun applyAttributes(
        view: SwitchCompat,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyAll(
            view,
            blueprint,
            AttrHandler { v, attrId, value, _ ->
                val sw = v as SwitchCompat
                when (attrId) {
                    Attr.TEXT_SIZE -> sw.textSize = Float.fromBits(value)
                    Attr.TEXT_COLOR -> sw.setTextColor(value)
                    Attr.CHECKED -> sw.isChecked = value == 1
                }
            },
        )
        blueprint.colorStateList(Attr.THUMB_TINT)?.let { view.thumbTintList = it }
        blueprint.colorStateList(Attr.TRACK_TINT)?.let { view.trackTintList = it }
        blueprint.typedAttrs?.let { typed ->
            view.text = typed.getString(Attr.TEXT) ?: ""
            typed.getString(Attr.SWITCH_TEXT_ON)?.let { view.textOn = it }
            typed.getString(Attr.SWITCH_TEXT_OFF)?.let { view.textOff = it }
        }
    }

    override fun reset(view: SwitchCompat) {
        MorphoTags.setBlueprintId(view, null)
        MorphoTags.setInteractionData(view, null)
        view.isChecked = false
        view.text = ""
    }
}

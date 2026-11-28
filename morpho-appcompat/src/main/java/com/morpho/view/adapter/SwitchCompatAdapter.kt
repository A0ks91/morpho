package com.morpho.view.adapter

import android.content.Context
import androidx.appcompat.widget.SwitchCompat
import com.morpho.core.inflate.MorphoTags
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class SwitchCompatAdapter : ViewAdapter<SwitchCompat> {
    override fun createView(context: Context): SwitchCompat = SwitchCompat(context)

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
        MorphoTags.setStateChecksum(view, 0)
        view.isChecked = false
        view.text = ""
    }
}

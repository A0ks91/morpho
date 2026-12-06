package com.morpho.view.adapter

import android.content.Context
import androidx.appcompat.widget.LinearLayoutCompat
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame

/**
 * LinearLayoutCompat is not a LinearLayout subclass, so it gets its own adapter. The attributes are read
 * through the same reader as LinearLayout, so `orientation` and `gravity` mean the same thing on both.
 */
@com.morpho.annot.MorphoInternalApi public class LinearLayoutCompatAdapter : ViewAdapter<LinearLayoutCompat> {
    override fun createView(context: Context): LinearLayoutCompat = LinearLayoutCompat(context)

    override fun captureDefaults(view: LinearLayoutCompat) {
        CreatedDefaults.capture(view, CreatedDefaults.OrientationAndGravity(view.orientation, view.gravity))
    }

    override fun resetForPool(view: LinearLayoutCompat) {
        val created = CreatedDefaults.get(view) as? CreatedDefaults.OrientationAndGravity ?: return
        if (view.orientation != created.orientation) view.orientation = created.orientation
        if (view.gravity != created.gravity) view.gravity = created.gravity
    }

    override fun applyAttributes(
        view: LinearLayoutCompat,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        LayoutAttrParsing.orientationOrNull(frame)?.let { view.orientation = it }
        LayoutAttrParsing.gravityOrNull(frame)?.let { view.gravity = it }
    }
}

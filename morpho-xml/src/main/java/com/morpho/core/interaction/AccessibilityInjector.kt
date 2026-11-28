package com.morpho.core.interaction

import android.view.View
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

/**
 * Applies accessibility metadata declared in the blueprint.
 *
 * Only attributes that exist in the blueprint are applied; no delegates are
 * installed, so adapters and user code keep full control of accessibility
 * delegates.
 */
@com.morpho.annot.MorphoInternalApi public object AccessibilityInjector {
    public fun inject(
        view: View,
        blueprint: ViewBlueprint,
    ) {
        blueprint.getAccess(Attr.CONTENT_DESCRIPTION)?.let {
            view.contentDescription = it
        }
        // The values are node ids; they become the same stable view ids the inflater gives those nodes.
        if (blueprint.accessKeys.size > 1 || (blueprint.accessKeys.size == 1 && blueprint.accessKeys[0] != Attr.CONTENT_DESCRIPTION)) {
            blueprint.getAccess(Attr.NEXT_FOCUS_DOWN)?.let { view.nextFocusDownId = ViewInflator.stableViewId(it) }
            blueprint.getAccess(Attr.NEXT_FOCUS_UP)?.let { view.nextFocusUpId = ViewInflator.stableViewId(it) }
            blueprint.getAccess(Attr.NEXT_FOCUS_LEFT)?.let { view.nextFocusLeftId = ViewInflator.stableViewId(it) }
            blueprint.getAccess(Attr.NEXT_FOCUS_RIGHT)?.let { view.nextFocusRightId = ViewInflator.stableViewId(it) }
            blueprint.getAccess(Attr.NEXT_FOCUS_FORWARD)?.let { view.nextFocusForwardId = ViewInflator.stableViewId(it) }
        }
    }
}

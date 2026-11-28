package com.morpho.core.interaction

import android.view.View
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
    }
}

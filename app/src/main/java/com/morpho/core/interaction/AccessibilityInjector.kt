package com.morpho.core.interaction

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import com.morpho.core.render.Attr
import com.morpho.core.parser.ViewBlueprint

/**
 * Injects accessibility metadata using integer-mapped lookups (Morpho Style).
 */
object AccessibilityInjector {

    fun inject(view: View, blueprint: ViewBlueprint) {
        val contentDesc = blueprint.getAccess(Attr.CONTENT_DESCRIPTION)
        if (contentDesc != null) {
            view.contentDescription = contentDesc
        }

        ViewCompat.setAccessibilityDelegate(view, object : AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
            }
        })
    }

    @JvmStatic
    fun injectDirect(view: View, keyId: Int, value: String?) {
        when (keyId) {
            Attr.CONTENT_DESCRIPTION -> view.contentDescription = value
        }
    }
}

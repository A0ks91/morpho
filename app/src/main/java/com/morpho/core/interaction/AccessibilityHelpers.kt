package com.morpho.core.interaction

import android.view.View
import android.view.accessibility.AccessibilityNodeInfo

object AccessibilityHelpers {
    fun setDescription(view: View, description: String) {
        view.contentDescription = description
        view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    @Suppress("DEPRECATION")
    fun announce(view: View, text: String) {
        view.announceForAccessibility(text)
    }

    fun setClickable(view: View, onClick: () -> Unit) {
        view.isClickable = true
        view.setOnClickListener { onClick() }
    }

    fun setRole(view: View, roleDescription: String) {
        view.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(
                host: View,
                info: AccessibilityNodeInfo
            ) {
                super.onInitializeAccessibilityNodeInfo(host, info)
            }
        }
    }
}

object A11yAnnouncer {
    private var lastAnnouncement = ""
    private var lastTime = 0L
    
    @Suppress("DEPRECATION")
    fun announce(view: View, message: String) {
        val now = System.currentTimeMillis()
        if (message != lastAnnouncement || now - lastTime > 2000) {
            lastAnnouncement = message
            lastTime = now
            view.announceForAccessibility(message)
        }
    }
}
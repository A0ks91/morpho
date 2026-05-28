package com.morpho.core.lifecycle

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Point
import android.os.Build
import android.view.WindowManager

object MultiWindowSupport {
    private val listeners = mutableListOf<(Boolean, Configuration) -> Unit>()

    fun isInMultiWindow(activity: Activity): Boolean {
        return activity.isInMultiWindowMode
    }

    fun getWindowSize(activity: Activity): Point {
        val display = if (Build.VERSION.SDK_INT >= 33) activity.display else @Suppress("DEPRECATION") activity.windowManager.defaultDisplay
        val size = Point()
        display?.let { @Suppress("DEPRECATION") it.getSize(size) }
        return size
    }

    fun getWindowSizeInfo(activity: Activity): WindowSizeInfo {
        val display = if (Build.VERSION.SDK_INT >= 33) activity.display else @Suppress("DEPRECATION") activity.windowManager.defaultDisplay
        val size = Point()
        display?.let { @Suppress("DEPRECATION") it.getSize(size) }
        val config = activity.resources.configuration
        return WindowSizeInfo(
            widthPx = size.x,
            heightPx = size.y,
            widthDp = config.screenWidthDp,
            heightDp = config.screenHeightDp,
            isMultiWindow = activity.isInMultiWindowMode,
            isTablet = (config.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK) >= Configuration.SCREENLAYOUT_SIZE_LARGE,
            orientation = config.orientation,
            smallestWidthDp = config.smallestScreenWidthDp
        )
    }

    fun isTablet(activity: Activity): Boolean {
        val config = activity.resources.configuration
        return (config.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK) >= Configuration.SCREENLAYOUT_SIZE_LARGE
                || config.screenWidthDp >= 600
    }

    fun isFoldable(activity: Activity): Boolean {
        return activity.packageManager.hasSystemFeature("android.hardware.sensor.hinge_sensor")
    }

    fun onMultiWindowChanged(activity: Activity, inMultiWindow: Boolean) {
        val config = activity.resources.configuration
        listeners.forEach { it(inMultiWindow, config) }
    }

    fun addListener(listener: (Boolean, Configuration) -> Unit) { listeners.add(listener) }
    fun removeListener(listener: (Boolean, Configuration) -> Unit) { listeners.remove(listener) }
}

data class WindowSizeInfo(
    val widthPx: Int,
    val heightPx: Int,
    val widthDp: Int,
    val heightDp: Int,
    val isMultiWindow: Boolean,
    val isTablet: Boolean,
    val orientation: Int,
    val smallestWidthDp: Int
) {
    val isLandscape: Boolean get() = orientation == Configuration.ORIENTATION_LANDSCAPE
    val isPortrait: Boolean get() = orientation == Configuration.ORIENTATION_PORTRAIT
    val isCompact: Boolean get() = widthDp < 600
    val isMedium: Boolean get() = widthDp in 600..839
    val isExpanded: Boolean get() = widthDp >= 840
}

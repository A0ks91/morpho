package com.morpho.view.adapter

import android.content.Context
import android.view.View

/**
 * Views from androidx libraries the host app may or may not ship. Morpho adds no dependency: when the class is on the
 * classpath (host app uses it) the type is registered, otherwise it is simply absent. Looked up once, by name.
 */
private val OPTIONAL_VIEWS =
    listOf(
        "SlidingPaneLayout" to "androidx.slidingpanelayout.widget.SlidingPaneLayout",
        "ViewPager" to "androidx.viewpager.widget.ViewPager",
        "PagerTabStrip" to "androidx.viewpager.widget.PagerTabStrip",
        "PagerTitleStrip" to "androidx.viewpager.widget.PagerTitleStrip",
        "CircularProgressDrawableView" to "androidx.swiperefreshlayout.widget.CircularProgressDrawable",
    )

/**
 * Registers each optional type to be looked up on first use. A class the host app does not ship fails then with a
 * NoClassDefFoundError, which the registry treats as "type not registered" and logs once, so nothing is loaded at startup.
 */
@com.morpho.annot.MorphoInternalApi public fun registerOptionalViews(reg: (String, () -> ViewAdapter<out View>) -> Unit) {
    for ((name, cls) in OPTIONAL_VIEWS) {
        reg(name) {
            val ctor =
                try {
                    Class.forName(cls).takeIf { View::class.java.isAssignableFrom(it) }?.getConstructor(Context::class.java)
                } catch (e: ReflectiveOperationException) {
                    null
                } ?: throw NoClassDefFoundError(cls)
            SimpleViewAdapter { c: Context -> ctor.newInstance(c) as View }
        }
    }
}

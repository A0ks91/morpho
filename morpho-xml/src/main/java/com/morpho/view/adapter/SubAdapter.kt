package com.morpho.view.adapter

import android.content.Context
import android.view.View

/** Same attributes as [TextViewAdapter] plus `checked` for toggles, for the AppCompat and Material text widgets. */
@com.morpho.annot.MorphoInternalApi public fun <T : View> sub(create: (Context) -> T, base: ViewAdapter<out View>): ViewAdapter<T> {
    @Suppress("UNCHECKED_CAST")
    return SubclassAdapter(create, base as ViewAdapter<View>) as ViewAdapter<T>
}

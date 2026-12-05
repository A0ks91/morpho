package com.morpho.view.widgets

import android.content.Context
import android.view.View
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.*
import com.morpho.view.adapter.CardViewAdapter
import com.morpho.view.adapter.ConstraintLayoutAdapter
import com.morpho.view.adapter.CoordinatorLayoutAdapter
import com.morpho.view.adapter.ViewAdapter
import com.morpho.view.adapter.ViewPager2Adapter

/** ConstraintLayout, ViewPager, flexbox, swipe-refresh, cardview and other androidx views: every type this set adds to the registry. */
@com.morpho.annot.MorphoInternalApi public object ExtrasWidgets : WidgetSet {
    private val layoutParams =
        com.morpho.core.view.ViewHooks.LayoutParamsHook {
            p,
            bp,
            e,
            id,
            ->
            com.morpho.view.adapter.ExtrasLayoutParams
                .create(p, bp, e, id)
        }
    private val refreshHook =
        object : com.morpho.core.view.ViewHooks.RefreshHook {
            override fun isRefreshLayout(view: View) = view is androidx.swiperefreshlayout.widget.SwipeRefreshLayout

            override fun setListener(
                view: View,
                listener: (() -> Unit)?,
            ) {
                (view as androidx.swiperefreshlayout.widget.SwipeRefreshLayout).setOnRefreshListener(
                    listener?.let { l ->
                        androidx.swiperefreshlayout.widget.SwipeRefreshLayout
                            .OnRefreshListener { l() }
                    },
                )
            }

            override fun setRefreshing(
                view: View,
                refreshing: Boolean,
            ) {
                (view as androidx.swiperefreshlayout.widget.SwipeRefreshLayout).isRefreshing =
                    refreshing
            }
        }

    override fun register() {
        com.morpho.core.view.ViewHooks
            .addLayoutParams(layoutParams)
        com.morpho.core.view.ViewHooks.refresh = refreshHook

        for (i in NAMES.indices) {
            val name = NAMES[i]
            ViewFactoryRegistry.registerLazy(name) { create(i) }
        }
        registerOptionalViews { name, supplier -> ViewFactoryRegistry.registerLazy(name, supplier) }

    }

    /** The type names this set registers, in the same order as [create]. */
    private val NAMES: Array<String> =
        arrayOf(
            "ConstraintLayout",
            "CoordinatorLayout",
            "ViewPager2",
            "CardView",
            "Guideline",
            "Barrier",
            "FlexboxLayout",
            "SwipeRefreshLayout",
            "DrawerLayout",
            "Group",
            "Flow",
            "Layer",
            "Placeholder",
            "MotionLayout",
        )

    /** One switch instead of one supplier lambda per type: each lambda is a class the JVM loads during init. */
    private fun create(i: Int): ViewAdapter<out View> =
        when (i) {
        0 -> ConstraintLayoutAdapter()
        1 -> CoordinatorLayoutAdapter()
        2 -> ViewPager2Adapter()
        3 -> CardViewAdapter()
        4 -> guidelineAdapter()
        5 -> BarrierAdapter()
        6 -> FlexboxLayoutAdapter()
        7 -> SwipeRefreshLayoutAdapter()
        8 -> com.morpho.view.adapter.DrawerLayoutAdapter()
        9 -> SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Group(c) }
        10 -> SimpleViewAdapter { c: Context -> androidx.constraintlayout.helper.widget.Flow(c) }
        11 -> SimpleViewAdapter { c: Context -> androidx.constraintlayout.helper.widget.Layer(c) }
        12 -> SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Placeholder(c) }
        13 -> sub({ c: Context -> androidx.constraintlayout.motion.widget.MotionLayout(c) }, ConstraintLayoutAdapter())
            else -> throw IllegalArgumentException("no extras adapter at index $i")
        }
}

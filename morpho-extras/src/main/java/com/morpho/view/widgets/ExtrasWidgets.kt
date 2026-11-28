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

        fun reg(
            name: String,
            a: ViewAdapter<out View>,
        ) = ViewFactoryRegistry.register(name, a)
        reg("ConstraintLayout", ConstraintLayoutAdapter())
        reg("CoordinatorLayout", CoordinatorLayoutAdapter())
        reg("ViewPager2", ViewPager2Adapter())
        reg("CardView", CardViewAdapter())
        reg("Guideline", guidelineAdapter())
        reg("Barrier", BarrierAdapter())
        reg("FlexboxLayout", FlexboxLayoutAdapter())
        reg("SwipeRefreshLayout", SwipeRefreshLayoutAdapter())
        reg(
            "DrawerLayout",
            com.morpho.view.adapter
                .DrawerLayoutAdapter(),
        )
        reg("Group", SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Group(c) })
        reg(
            "Flow",
            SimpleViewAdapter { c: Context ->
                androidx.constraintlayout.helper.widget
                    .Flow(c)
            },
        )
        reg(
            "Layer",
            SimpleViewAdapter { c: Context ->
                androidx.constraintlayout.helper.widget
                    .Layer(c)
            },
        )
        reg("Placeholder", SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Placeholder(c) })
        reg(
            "MotionLayout",
            sub({ c: Context ->
                androidx.constraintlayout.motion.widget
                    .MotionLayout(c)
            }, ConstraintLayoutAdapter()),
        )
        registerOptionalViews(::reg)
    }
}

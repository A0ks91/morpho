package com.morpho.navigation

import android.content.Context
import android.view.View
import com.morpho.core.events.ActionHandler
import com.morpho.core.events.ActionRegistry
import com.morpho.core.parser.ActionBinding

/** Implemented by the host app (Navigation Compose, fragments, activities...). */
public fun interface MorphoNavigator {
    public fun navigate(
        context: Context,
        route: String,
    )
}

/**
 * Wires the layout actions `navigate` (target = route) and `back` to a
 * [MorphoNavigator]. A server layout can only reach routes you allow.
 *
 * ```
 * MorphoNavigation.install(allowedRoutes = setOf("detail", "settings")) { ctx, route -> nav.navigate(route) }
 * ```
 */
public object MorphoNavigation {
    public const val ACTION_NAVIGATE: String = "navigate"
    public const val ACTION_BACK: String = "back"

    /**
     * @param allowedRoutes routes a layout may open; null allows any (only do that for layouts you ship yourself).
     * @param onBack defaults to the Activity back dispatcher when the context is an Activity.
     */
    public fun install(
        allowedRoutes: Set<String>?,
        onBack: (Context) -> Unit = { ctx -> (ctx as? androidx.activity.ComponentActivity)?.onBackPressedDispatcher?.onBackPressed() },
        navigator: MorphoNavigator,
    ) {
        ActionRegistry.register(ACTION_NAVIGATE, NavigateAction(allowedRoutes, navigator))
        ActionRegistry.register(
            ACTION_BACK,
            object : ActionHandler {
                override fun handle(
                    context: Context,
                    view: View,
                    binding: ActionBinding,
                ) = onBack(context)
            },
        )
    }
}

public class NavigateAction(
    private val allowedRoutes: Set<String>?,
    private val navigator: MorphoNavigator,
) : ActionHandler {
    override fun handle(
        context: Context,
        view: View,
        binding: ActionBinding,
    ) {
        val route = binding.target?.takeIf { it.isNotBlank() } ?: return
        if (allowedRoutes != null && route !in allowedRoutes) return
        navigator.navigate(context, route)
    }
}

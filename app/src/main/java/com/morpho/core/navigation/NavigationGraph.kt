package com.morpho.core.navigation

import android.net.Uri
import java.util.Stack

data class NavDestination(
    val route: String,
    val layoutKey: String,
    val arguments: Map<String, String> = emptyMap(),
    val enterAnimation: String? = null,
    val exitAnimation: String? = null
)

class NavigationGraph(private val startRoute: String) {
    private val destinations = mutableMapOf<String, NavDestination>()
    private val backStack = Stack<NavDestination>()
    private val listeners = mutableListOf<(NavDestination) -> Unit>()

    var current: NavDestination? = null
        private set

    fun register(destination: NavDestination) {
        destinations[destination.route] = destination
    }

    fun registerAll(vararg dests: NavDestination) {
        dests.forEach { register(it) }
    }

    fun navigate(route: String, arguments: Map<String, String> = emptyMap()): Boolean {
        val dest = destinations[route] ?: return false
        current?.let { backStack.push(it) }
        val resolved = dest.copy(arguments = arguments)
        current = resolved
        listeners.forEach { it(resolved) }
        return true
    }

    fun navigateDeepLink(uri: Uri): Boolean {
        val path = uri.path ?: return false
        val args = mutableMapOf<String, String>()
        for (key in uri.queryParameterNames) {
            uri.getQueryParameter(key)?.let { args[key] = it }
        }
        for ((route, dest) in destinations) {
            if (route == path || matchesPattern(route, path)) {
                return navigate(dest.route, args)
            }
        }
        return false
    }

    fun goBack(): Boolean {
        if (backStack.isEmpty()) return false
        current = backStack.pop()
        current?.let { listeners.forEach { l -> l(it) } }
        return true
    }

    fun goBackToRoot() {
        backStack.clear()
        val dest = destinations[startRoute] ?: return
        current = dest
        listeners.forEach { it(dest) }
    }

    fun addListener(listener: (NavDestination) -> Unit) { listeners.add(listener) }
    fun removeListener(listener: (NavDestination) -> Unit) { listeners.remove(listener) }

    fun canGoBack(): Boolean = backStack.isNotEmpty()

    companion object {
        fun create(startRoute: String, init: NavigationGraph.() -> Unit): NavigationGraph {
            val graph = NavigationGraph(startRoute)
            graph.apply(init)
            graph.current = graph.destinations[startRoute]
            return graph
        }
    }

    private fun matchesPattern(pattern: String, path: String): Boolean {
        val patternParts = pattern.split("/")
        val pathParts = path.split("/")
        if (patternParts.size != pathParts.size) return false
        return patternParts.zip(pathParts).all { (p, a) -> p == a || p.startsWith("{") }
    }

    private fun extractArguments(pattern: String, path: String): Map<String, String> {
        val args = mutableMapOf<String, String>()
        val patternParts = pattern.split("/")
        val pathParts = path.split("/")
        for (i in patternParts.indices) {
            if (patternParts[i].startsWith("{") && patternParts[i].endsWith("}")) {
                val key = patternParts[i].trimStart('{').trimEnd('}')
                if (i < pathParts.size) args[key] = pathParts[i]
            }
        }
        return args
    }
}

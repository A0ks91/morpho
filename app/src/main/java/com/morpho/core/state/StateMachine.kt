package com.morpho.core.state

sealed class Transition(open val name: String) {
    object Idle : Transition("idle")
    object Loading : Transition("loading")
    object Success : Transition("success")
    object Error : Transition("error")
    object Empty : Transition("empty")
    data class Custom(override val name: String) : Transition(name)
}

data class StateDefinition<S : Any>(
    val transitions: Map<String, Set<String>>,
    val onEnter: Map<String, suspend (S) -> S> = emptyMap(),
    val onExit: Map<String, suspend (S) -> S> = emptyMap()
)

class StateMachine<S : Any>(
    private val definition: StateDefinition<S>,
    initialState: S
) {
    private var currentState: S = initialState
    private val listeners = mutableListOf<(S, S) -> Unit>()

    fun getState(): S = currentState

    fun transition(event: String, transform: ((S) -> S)? = null): Boolean {
        val currentName = getTransitionName(currentState)
        val allowed = definition.transitions[currentName] ?: return false
        if (event !in allowed) return false
        val oldState = currentState
        definition.onExit[event]?.let { /* would suspend */ }
        currentState = transform?.invoke(currentState) ?: currentState
        definition.onEnter[event]?.let { /* would suspend */ }
        listeners.forEach { it(oldState, currentState) }
        return true
    }

    fun addListener(listener: (S, S) -> Unit) { listeners.add(listener) }
    fun removeListener(listener: (S, S) -> Unit) { listeners.remove(listener) }

    companion object {
        fun <S : Any> defaultStateMachine(initial: S, states: Set<String>): StateDefinition<S> {
            val allTransitions = mutableMapOf<String, Set<String>>()
            for (state in states) {
                allTransitions[state] = states - state
            }
            return StateDefinition(allTransitions)
        }

        fun <S : Any> linearStates(initial: S, vararg orderedStates: String): StateDefinition<S> {
            val allTransitions = mutableMapOf<String, Set<String>>()
            for (i in orderedStates.indices) {
                val next = if (i + 1 < orderedStates.size) setOf(orderedStates[i + 1]) else emptySet()
                val prev = if (i > 0) setOf(orderedStates[i - 1]) else emptySet()
                allTransitions[orderedStates[i]] = next + prev
            }
            return StateDefinition(allTransitions)
        }
    }

    private fun getTransitionName(state: S): String = when (state) {
        is Transition -> state.name
        is Enum<*> -> state.name
        else -> state.toString()
    }
}

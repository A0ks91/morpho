package com.morpho.core.bind

import android.view.View
import android.widget.TextView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class FlowBinding private constructor(
    private val lifecycleOwner: LifecycleOwner
) {
    private val jobs = mutableListOf<Job>()

    fun <T> bindText(view: TextView, flow: Flow<T>) {
        val job = lifecycleOwner.lifecycle.coroutineScope.launch {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                flow.collect { value ->
                    view.text = value.toString()
                }
            }
        }
        jobs.add(job)
    }

    fun <T> bindVisibility(view: View, flow: Flow<T>) {
        val job = lifecycleOwner.lifecycle.coroutineScope.launch {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                flow.collect { value ->
                    view.visibility = when (value) {
                        is Boolean -> if (value) View.VISIBLE else View.GONE
                        is Int -> value
                        else -> View.VISIBLE
                    }
                }
            }
        }
        jobs.add(job)
    }

    fun <T> bindAlpha(view: View, flow: Flow<T>) {
        val job = lifecycleOwner.lifecycle.coroutineScope.launch {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                flow.collect { value ->
                    view.alpha = (value as? Number)?.toFloat() ?: 1f
                }
            }
        }
        jobs.add(job)
    }

    fun <T : Any> bindState(view: TextView, stateFlow: StateFlow<T>) {
        val job = lifecycleOwner.lifecycle.coroutineScope.launch {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                stateFlow.collect { value ->
                    view.text = value.toString()
                }
            }
        }
        jobs.add(job)
    }

    fun cancelAll() {
        jobs.forEach { it.cancel() }
        jobs.clear()
    }

    companion object {
        fun create(owner: LifecycleOwner): FlowBinding {
            return FlowBinding(owner)
        }
    }
}

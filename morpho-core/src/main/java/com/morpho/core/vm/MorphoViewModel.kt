package com.morpho.core.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.morpho.core.bind.Bindable
import com.morpho.core.bind.ObservableBindable
import com.morpho.core.render.Attr
import com.morpho.core.bind.ExpressionParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Immutable snapshot of everything the UI reads from [MorphoViewModel]. */
public data class MorphoUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
)

/**
 * Single source of truth for UI state: one immutable [MorphoUiState] exposed as a
 * [StateFlow]. Callers change it only through the methods below (unidirectional
 * data flow). The [Bindable] view reads the same snapshot for layout bindings.
 */
public class MorphoViewModel :
    ViewModel(),
    Bindable,
    ObservableBindable {
    private val _state = MutableStateFlow(MorphoUiState())
    public val state: StateFlow<MorphoUiState> = _state.asStateFlow()

    /** Arbitrary layout properties, keyed by attribute id (see [setValue]). */
    private val props = java.util.concurrent.ConcurrentHashMap<Int, Any>()
    private val observers = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

    override fun get(propId: Int): Any? {
        val current = _state.value
        return when (propId) {
            IS_LOADING_ID -> current.isLoading
            ERROR_ID -> current.error
            else -> props[propId]
        }
    }

    override fun set(
        propId: Int,
        value: Any?,
    ) {
        // Reserved keys write the same store get() reads (full review F4):
        // setValue("isLoading", ...) used to land in props and stay invisible
        // to getValue, which reads the UiState flow.
        when (propId) {
            IS_LOADING_ID -> {
                val loading = value as? Boolean ?: value?.toString().equals("true", ignoreCase = true)
                _state.update { it.copy(isLoading = loading) }
            }
            ERROR_ID -> _state.update { it.copy(error = value?.toString()) }
            // ConcurrentHashMap rejects null values: null means "no value".
            else -> if (value == null) props.remove(propId) else props[propId] = value
        }
        notifyChanged()
    }

    /** Sets the property a layout binds to as `@{name}` (or two-way `@={name}`). */
    public fun setValue(
        name: String,
        value: Any?,
    ): Unit = set(ExpressionParser.idFor(name), value)

    /** Reads a property set through [setValue] or a two-way binding. */
    public fun getValue(name: String): Any? = get(ExpressionParser.idFor(name))

    override fun addObserver(listener: () -> Unit): () -> Unit {
        observers.add(listener)
        return { observers.remove(listener) }
    }

    private fun notifyChanged() {
        // One failing observer must not stop the others or undo the write that triggered the notification.
        for (observer in observers) runCatching(observer).onFailure { android.util.Log.w("MorphoViewModel", "Observer failed", it) }
    }

    public fun setLoading(loading: Boolean) {
        _state.update { it.copy(isLoading = loading) }
        notifyChanged()
    }

    public fun setError(error: String?) {
        _state.update { it.copy(error = error) }
        notifyChanged()
    }

    public fun getError(): String? = _state.value.error

    public companion object {
        private val IS_LOADING_ID = Attr.IS_LOADING
        private val ERROR_ID = Attr.ERROR
    }
}

public class MorphoViewModelStore : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()
    private val provider = ViewModelProvider(this)

    public fun <T : ViewModel> get(clazz: Class<T>): T = provider[clazz]

    public fun clear(): Unit = viewModelStore.clear()
}

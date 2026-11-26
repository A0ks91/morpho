package com.morpho.core.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.morpho.core.bind.Bindable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.morpho.core.render.Attr

/** Immutable snapshot of everything the UI reads from [MorphoViewModel]. */
public data class MorphoUiState(
    val isLoading: Boolean = false,
    val error: String? = null
)

/**
 * Single source of truth for UI state: one immutable [MorphoUiState] exposed as a
 * [StateFlow]. Callers change it only through the methods below (unidirectional
 * data flow). The [Bindable] view reads the same snapshot for layout bindings.
 */
public class MorphoViewModel : ViewModel(), Bindable {

    private val _state = MutableStateFlow(MorphoUiState())
    public val state: StateFlow<MorphoUiState> = _state.asStateFlow()

    override fun get(propId: Int): Any? {
        val current = _state.value
        return when (propId) {
            IS_LOADING_ID -> current.isLoading
            ERROR_ID -> current.error
            else -> null
        }
    }

    override fun set(propId: Int, value: Any?) {
        // ViewModel properties are read-only from bindings
    }

    public fun setLoading(loading: Boolean): Unit = _state.update { it.copy(isLoading = loading) }

    public fun setError(error: String?): Unit = _state.update { it.copy(error = error) }

    public fun getError(): String? = _state.value.error

    public companion object {
        private val IS_LOADING_ID = Attr.registerCustomAttr("isLoading")
        private val ERROR_ID = Attr.registerCustomAttr("error")
    }
}

public class MorphoViewModelStore : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()
    private val provider = ViewModelProvider(this)

    public fun <T : ViewModel> get(clazz: Class<T>): T = provider[clazz]

    public fun clear(): Unit = viewModelStore.clear()
}

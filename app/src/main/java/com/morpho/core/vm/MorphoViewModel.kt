package com.morpho.core.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.morpho.core.bind.Bindable
import com.morpho.core.bind.IntProperty
import com.morpho.core.render.Attr

class MorphoViewModel : ViewModel(), Bindable {
    private val loadingProp = IntProperty(Attr.fromString("isLoading"), 0)
    private val errorProp = IntProperty(Attr.fromString("error"), 0)

    override fun get(propId: Int): Any? {
        return when (propId) {
            Attr.fromString("isLoading") -> loadingProp.getInt()
            Attr.fromString("error") -> errorProp.getInt()
            else -> null
        }
    }

    override fun set(propId: Int, value: Any?) {
        // ViewModel properties are typically read-only from bindings
    }

    fun setLoading(loading: Boolean) {
        loadingProp.set(if (loading) 1 else 0)
    }

    fun setError(error: String?) {
        errorProp.set(error?.hashCode() ?: 0)
    }
}

class MorphoViewModelStore : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    private val provider = ViewModelProvider(this)

    fun <T : ViewModel> get(clazz: Class<T>): T = provider[clazz]

    fun clear() = viewModelStore.clear()
}

package com.morpho.core.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.morpho.core.bind.Bindable
import com.morpho.core.bind.IntProperty
import com.morpho.core.render.Attr

class MorphoViewModel : ViewModel(), Bindable {

    private val loadingProp = IntProperty(IS_LOADING_ID, 0)

    @Volatile
    private var errorMessage: String? = null

    override fun get(propId: Int): Any? {
        return when (propId) {
            IS_LOADING_ID -> loadingProp.getInt()
            ERROR_ID -> errorMessage
            else -> null
        }
    }

    override fun set(propId: Int, value: Any?) {
        // ViewModel properties are read-only from bindings
    }

    fun setLoading(loading: Boolean) {
        loadingProp.set(if (loading) 1 else 0)
    }

    fun setError(error: String?) {
        errorMessage = error
    }

    fun getError(): String? = errorMessage

    companion object {
        private val IS_LOADING_ID = Attr.registerCustomAttr("isLoading")
        private val ERROR_ID = Attr.registerCustomAttr("error")
    }
}

class MorphoViewModelStore : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    private val provider = ViewModelProvider(this)

    fun <T : ViewModel> get(clazz: Class<T>): T = provider[clazz]

    fun clear() = viewModelStore.clear()
}

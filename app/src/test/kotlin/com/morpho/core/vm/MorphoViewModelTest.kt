package com.morpho.core.vm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MorphoViewModelTest {

    @Test fun startsIdle() {
        val vm = MorphoViewModel()
        assertEquals(MorphoUiState(), vm.state.value)
    }

    @Test fun updatesProduceNewImmutableSnapshots() {
        val vm = MorphoViewModel()
        val before = vm.state.value
        vm.setLoading(true)
        vm.setError("boom")
        assertEquals(MorphoUiState(), before)
        assertEquals(MorphoUiState(isLoading = true, error = "boom"), vm.state.value)
        assertEquals("boom", vm.getError())
    }

    @Test fun bindableReadsTheSameState() {
        val vm = MorphoViewModel()
        vm.setLoading(true)
        val loadingId = com.morpho.core.render.Attr.registerCustomAttr("isLoading")
        assertEquals(true, vm.get(loadingId))
        vm.setError(null)
        assertNull(vm.get(com.morpho.core.render.Attr.registerCustomAttr("error")))
        assertTrue(vm.state.value.isLoading)
    }
}

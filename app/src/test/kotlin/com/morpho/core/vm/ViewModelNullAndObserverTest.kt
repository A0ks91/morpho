package com.morpho.core.vm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Null values and a throwing observer must not break the view model (a two-way binding can write null). */
@RunWith(RobolectricTestRunner::class)
class ViewModelNullAndObserverTest {
    @Test fun settingNullClearsTheValueInsteadOfThrowing() {
        val vm = MorphoViewModel()
        vm.setValue("nullableName", "Omar")
        assertEquals("Omar", vm.getValue("nullableName"))
        vm.setValue("nullableName", null)
        assertNull(vm.getValue("nullableName"))
    }

    @Test fun aThrowingObserverDoesNotStopTheOthersOrTheWrite() {
        val vm = MorphoViewModel()
        var seen = 0
        vm.addObserver { error("observer failure") }
        vm.addObserver { seen++ }
        vm.setValue("observedKey", 1)
        assertEquals(1, vm.getValue("observedKey")); assertEquals(1, seen)
    }
}

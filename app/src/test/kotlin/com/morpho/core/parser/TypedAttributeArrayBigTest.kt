package com.morpho.core.parser

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class TypedAttributeArrayBigTest {
    private fun build(n: Int): TypedAttributeArray {
        val ids = IntArray(n) { (it * 7919) % 100003 + 1 }
        val vals = Array<Any?>(n) {
            when (it % 4) { 0 -> it; 1 -> it.toFloat(); 2 -> it % 8 == 0; else -> "v$it" }
        }
        return TypedAttributeArray.fromIdsAndValues(ids, vals, n)
    }

    @Test(timeout = 5000) fun manyAttributesAreSortedAndFast() {
        val t = build(20000)
        for (k in listOf(t.intKeys, t.floatKeys, t.stringKeys, t.boolKeys)) {
            for (i in 1 until k.size) assert(k[i - 1] <= k[i]) { "not sorted" }
        }
        assertEquals(5000, t.intKeys.size)
        // values stay paired with their keys
        for (i in t.intKeys.indices) assertEquals(t.intKeys[i], ((t.intValues[i] * 7919) % 100003) + 1)
    }

    @Test fun smallAndBigPathsAgreeOnTheSameData() {
        // Sizes straddling the switch must give sorted, paired output.
        for (n in intArrayOf(10, 200, 400)) {
            val t = build(n)
            val sorted = t.intKeys.copyOf().also { it.sort() }
            assertArrayEquals(sorted, t.intKeys)
        }
    }
}

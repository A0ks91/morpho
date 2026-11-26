package com.morpho.core.render

import java.lang.reflect.Modifier
import org.junit.Assert.assertTrue
import org.junit.Test

/** `Attr` is the single source of attribute ids: no id may be reused and every id needs a name. */
class AttrIdConsistencyTest {
    private val ids: Map<String, Int> = Attr::class.java.declaredFields
        .filter { Modifier.isStatic(it.modifiers) && it.type == Int::class.javaPrimitiveType && !it.name.startsWith("$") }
        .associate { it.isAccessible = true; it.name to it.getInt(null) }

    @Test fun idsAreUnique() {
        val dup = ids.entries.groupBy({ it.value }, { it.key }).filter { it.value.size > 1 }
        assertTrue("duplicate ids: $dup", dup.isEmpty())
    }

    @Test fun everyIdHasAName() {
        val missing = ids.filter { it.key != "CUSTOM_ATTR_START" && Attr.getName(it.value) == null }
        assertTrue("ids without a name: ${missing.keys}", missing.isEmpty())
    }

    @Test fun nameLookupRoundTrips() {
        for ((n, id) in ids) {
            if (n == "CUSTOM_ATTR_START") continue
            val name = Attr.getName(id)!!
            assertTrue("$n: $name resolves to ${Attr.fromString(name)} not $id", Attr.fromString(name) == id)
        }
    }
}

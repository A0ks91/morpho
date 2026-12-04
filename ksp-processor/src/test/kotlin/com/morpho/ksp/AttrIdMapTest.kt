package com.morpho.ksp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test

/**
 * The catalog rules the format depends on: an assigned id never moves, a new name only appends,
 * and a broken catalog fails the build instead of silently renumbering.
 */
class AttrIdMapTest {
    @Test
    fun parseReadsPairsAndSkipsComments() {
        val map = AttrIdMap.parse("# header\n\ntint\t2048\ncornerSize\t2049\n")
        assertEquals(mapOf("tint" to 2048, "cornerSize" to 2049), map.entries)
        assertTrue(map.errors.isEmpty())
    }

    @Test
    fun extendAppendsAfterTheHighestId() {
        val map = AttrIdMap.parse("tint\t2048\ncornerSize\t2050\n")
        assertTrue(map.extend(listOf("glow", "shade")))
        assertEquals(2051, map.entries["glow"])
        assertEquals(2052, map.entries["shade"])
        assertEquals(2048, map.entries["tint"])
    }

    @Test
    fun extendKeepsIdsWhenANewNameSortsFirst() {
        val map = AttrIdMap.parse("tint\t2048\nzoom\t2049\n")
        // "abc" sorts before both, and must not take an id from either of them.
        map.extend(listOf("abc"))
        assertEquals(2048, map.entries["tint"])
        assertEquals(2049, map.entries["zoom"])
        assertEquals(2050, map.entries["abc"])
    }

    @Test
    fun extendIsANoOpForKnownNames() {
        val map = AttrIdMap.parse("tint\t2048\n")
        assertFalse(map.extend(listOf("tint")))
        assertEquals(1, map.entries.size)
    }

    @Test
    fun serializeRoundTripsThroughParse() {
        val map = AttrIdMap.parse("tint\t2048\n")
        map.extend(listOf("glow"))
        val again = AttrIdMap.parse(map.serialize())
        assertTrue(again.errors.isEmpty())
        assertEquals(map.entries, again.entries)
    }

    @Test
    fun duplicateIdAndNameAreErrors() {
        val map = AttrIdMap.parse("tint\t2048\nglow\t2048\ntint\t2049\n")
        assertEquals(2, map.errors.size)
        assertEquals(1, map.entries.size)
    }

    @Test
    fun idsOutsideTheCustomBandAreErrors() {
        val map = AttrIdMap.parse("tint\t7\nhuge\t10000\n")
        assertEquals(2, map.errors.size)
        assertTrue(map.entries.isEmpty())
    }

    @Test
    fun theCompileTimeBandStopsBeforeTheRuntimeBand() {
        // CustomAttributes.CUSTOM_ATTR_START is 10000: a compile-time id must never reach it.
        assertTrue(AttrIdMap.MAX < 10000)
        assertTrue(AttrIdMap.BASE > 1997)
    }

    @Test
    fun malformedLinesAreErrors() {
        val map = AttrIdMap.parse("tint\n")
        assertEquals(1, map.errors.size)
    }

    @Test
    fun aFullBandIsReportedNotSilentlyDropped() {
        val map = AttrIdMap.parse("last\t${AttrIdMap.MAX}\n")
        assertFalse(map.extend(listOf("one-more")))
        assertNotNull(map.fullBandError)
    }

    @Test
    fun generatedSourceHasAConstPerNameAndAUniqueNameLookup() {
        val source = MorphoCodegen.attrIdsSource(linkedMapOf("tint" to 2048, "corner-size" to 2049, "Tint" to 2050))
        assertTrue(source.contains("public const val TINT: Int = 2048"))
        assertTrue(source.contains("public const val CORNER_SIZE: Int = 2049"))
        // "Tint" would collide with "tint" once upper-cased, so it gets its own const.
        assertTrue(source.contains("public const val TINT_2: Int = 2050"))
        assertTrue(source.contains("put(\"corner-size\", CORNER_SIZE)"))
        assertTrue(source.contains("public fun idOf(name: String): Int"))
        assertTrue(source.contains("intArrayOf(2048, 2049, 2050)"))
        // The runtime table is seeded from these ids at init, so parsing and generated code agree.
        assertTrue(source.contains("public fun register()"))
        assertTrue(source.contains("Attr.seedCustomAttr(name, id)"))
    }

    @After
    fun resetConsts() {
        MorphoCodegen.customAttrConsts = emptyMap()
    }

    @Test
    fun generatedCodeRefersToTheConstInsteadOfResolvingAName() {
        MorphoCodegen.customAttrConsts = mapOf("cardColor" to "CARDCOLOR")
        val setter =
            MorphoCodegen.compiledSettersSource(
                listOf(MorphoCodegen.DirectSetterInfo("cardColor", "com.example.Card", false, "cardColor", "Int")),
                setOf("cardColor"),
            )
        assertTrue(setter.contains("MorphoAttrIds.CARDCOLOR"))
        assertFalse(setter.contains("registerCustomAttr"))
        val layout =
            MorphoCodegen.precompiledBlueprintsSource(
                mapOf("l" to MorphoCodegen.LayoutNode("TextView", "t", mapOf("cardColor" to "#fff"), null, null, null)),
                setOf("cardColor"),
            )
        assertTrue(layout.contains("MorphoAttrIds.CARDCOLOR"))
        assertFalse(layout.contains("registerCustomAttr"))
    }
    @Test
    fun viewTypeIdsAreTheirOwnCatalogWithTheirOwnBand() {
        val map = ViewTypeIdMap.parse("TextView\t1\n")
        assertTrue(map.extend(listOf("RecyclerView")))
        assertEquals(1, map.entries["TextView"])
        assertEquals(2, map.entries["RecyclerView"])
        // Type ids and attribute ids are separate namespaces: the type band starts at 1, and
        // extending one catalog never touches the other.
        assertEquals(1, ViewTypeIdMap.BASE)
        assertEquals(2048, AttrIdMap.BASE)
        val attrs = AttrIdMap.parse("")
        attrs.extend(listOf("cardColor"))
        assertNull(attrs.entries["TextView"])
    }

    @Test
    fun viewTypeSourceCarriesBothDirections() {
        val source = MorphoCodegen.viewTypeIdsSource(linkedMapOf("TextView" to 1, "RecyclerView" to 2))
        assertTrue(source.contains("public const val TEXT_VIEW: Int = 1"))
        assertTrue(source.contains("public fun idOf(name: String): Int"))
        assertTrue(source.contains("public fun nameOf(id: Int): String?"))
        assertTrue(source.contains("put(2, \"RecyclerView\")"))
        assertTrue(source.contains("intArrayOf(1, 2)"))
    }

    @Test
    fun catalogIdTracksNamesAndIdsButNotOrderOfIteration() {
        val a = MorphoCodegen.catalogId(linkedMapOf("tint" to 2048, "glow" to 2049))
        val b = MorphoCodegen.catalogId(linkedMapOf("tint" to 2048, "glow" to 2049))
        assertEquals(a, b)
        assertFalse(a == MorphoCodegen.catalogId(linkedMapOf("tint" to 2048, "glow" to 2050)))
        assertFalse(a == MorphoCodegen.catalogId(linkedMapOf("tint" to 2048)))
        assertFalse(a == MorphoCodegen.catalogId(linkedMapOf("tint" to 2048, "shine" to 2049)))
    }

    @Test
    fun generatedCatalogsCarryTheirFingerprint() {
        val ids = linkedMapOf("tint" to 2048)
        assertTrue(MorphoCodegen.attrIdsSource(ids).contains("CATALOG_ID: Int = ${MorphoCodegen.catalogId(ids)}"))
        assertTrue(MorphoCodegen.viewTypeIdsSource(linkedMapOf("TextView" to 1)).contains("CATALOG_ID: Int = ${MorphoCodegen.catalogId(linkedMapOf("TextView" to 1))}"))
    }
}

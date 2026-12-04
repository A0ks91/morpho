package com.morpho.core.parser

import com.morpho.core.error.MorphoException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * MRPH version 5: types and attribute keys travel as catalog ids, the header carries both catalog
 * fingerprints, and a reader holding a different catalog refuses the payload instead of resolving
 * an id to the wrong name. Versions 4 and below keep decoding by name.
 */
class MorphoBinaryCatalogIdsTest {
    private val attributes = listOf("text", "textSize", "orientation")
    private val types = listOf("TextView", "LinearLayout")

    private fun installAttributeCatalog(catalogId: Int = 0x51A7) {
        MorphoCatalog.installAttributes(catalogId, IntArray(attributes.size) { 2048 + it }, attributes.toTypedArray())
    }

    private fun installTypeCatalog(catalogId: Int = 0x7E9) {
        MorphoCatalog.installViewTypes(catalogId, IntArray(types.size) { 1 + it }, types.toTypedArray())
    }

    @After
    fun cleanUp() {
        MorphoCatalog.clear()
    }

    private val tree =
        LayoutNode(
            type = "LinearLayout",
            id = "root",
            attributes = mapOf("orientation" to "vertical"),
            children =
                listOf(
                    LayoutNode(type = "TextView", id = "t", attributes = mapOf("text" to "hi", "textSize" to 14f)),
                ),
        )

    @Test
    fun withCatalogsInstalledTheWriterUsesVersionFive() {
        installAttributeCatalog()
        installTypeCatalog()
        val bytes = MorphoBinary.encode(tree)
        assertEquals(MorphoBinary.VERSION_WITH_IDS, bytes[4].toInt())
    }

    @Test
    fun idsRoundTripBackToTheSameTree() {
        installAttributeCatalog()
        installTypeCatalog()
        val bytes = MorphoBinary.encode(tree)
        assertEquals(tree, MorphoBinary.decode(bytes))
    }

    @Test
    fun idsAreShorterThanNames() {
        installAttributeCatalog()
        installTypeCatalog()
        val withIds = MorphoBinary.encode(tree).size
        MorphoCatalog.clear()
        val withNames = MorphoBinary.encode(tree).size
        assertTrue("ids should not cost more than names ($withIds vs $withNames)", withIds < withNames)
    }

    @Test
    fun aDifferentAttributeCatalogIsRefusedNotMisread() {
        installAttributeCatalog(catalogId = 0x51A7)
        installTypeCatalog()
        val bytes = MorphoBinary.encode(tree)
        // A build whose attribute catalog differs must not resolve those ids at all.
        installAttributeCatalog(catalogId = 0x1234)
        try {
            MorphoBinary.decode(bytes)
            fail("decoding against a different attribute catalog must fail")
        } catch (e: MorphoBinaryException) {
            assertEquals(MorphoException.Code.BINARY_CATALOG_MISMATCH, e.code)
            assertTrue(e.message!!.contains("attribute catalog"))
        }
    }

    @Test
    fun aDifferentViewTypeCatalogIsRefusedNotMisread() {
        installAttributeCatalog()
        installTypeCatalog(catalogId = 0x7E9)
        val bytes = MorphoBinary.encode(tree)
        installTypeCatalog(catalogId = 0x999)
        try {
            MorphoBinary.decode(bytes)
            fail("decoding against a different view-type catalog must fail")
        } catch (e: MorphoBinaryException) {
            assertEquals(MorphoException.Code.BINARY_CATALOG_MISMATCH, e.code)
            assertTrue(e.message!!.contains("view-type catalog"))
        }
    }

    @Test
    fun aPayloadWithIdsNeedsACatalogToRead() {
        installAttributeCatalog()
        installTypeCatalog()
        val bytes = MorphoBinary.encode(tree)
        MorphoCatalog.clear()
        try {
            MorphoBinary.decode(bytes)
            fail("decoding ids without a catalog must fail")
        } catch (e: MorphoBinaryException) {
            assertEquals(MorphoException.Code.BINARY_CATALOG_MISMATCH, e.code)
        }
    }

    @Test
    fun aNameBasedPayloadStillDecodesOnceCatalogsAreInstalled() {
        // Written by an older build: no catalogs installed, so it is name-based.
        val old = MorphoBinary.encode(tree)
        assertEquals(MorphoBinary.VERSION, old[4].toInt())
        installAttributeCatalog()
        installTypeCatalog()
        assertEquals(tree, MorphoBinary.decode(old))
    }

    @Test
    fun aTypeTheCatalogDoesNotKnowFallsBackToTheNameFormat() {
        installAttributeCatalog()
        // The view-type catalog is missing TextView, so ids cannot describe this tree.
        MorphoCatalog.installViewTypes(0x7E9, intArrayOf(1), arrayOf("LinearLayout"))
        val bytes = MorphoBinary.encode(tree)
        assertEquals(MorphoBinary.VERSION, bytes[4].toInt())
        assertEquals(tree, MorphoBinary.decode(bytes))
    }
}

/** Multi-root documents in the version 5 header: ordered roots, one parse, one data block. */
class MorphoBinaryMultiRootTest {
    private val attributes = listOf("text")
    private val types = listOf("LinearLayout", "TextView", "FrameLayout")

    private fun install() {
        MorphoCatalog.installAttributes(0x51A7, IntArray(attributes.size) { 2048 + it }, attributes.toTypedArray())
        MorphoCatalog.installViewTypes(0x7E9, IntArray(types.size) { 1 + it }, types.toTypedArray())
    }

    @After
    fun cleanUp() {
        MorphoCatalog.clear()
    }

    private fun document() =
        LayoutDocument(
            listOf(
                LayoutNode(type = "LinearLayout", id = "toolbar", attributes = mapOf("text" to "a")),
                LayoutNode(type = "FrameLayout", id = "content", children = listOf(LayoutNode(type = "TextView", id = "body"))),
            ),
        )

    @Test
    fun rootsRoundTripInDeclarationOrder() {
        install()
        val bytes = MorphoBinary.encodeDocument(document())
        assertEquals(MorphoBinary.VERSION_WITH_IDS, bytes[4].toInt())
        assertEquals(document(), MorphoBinary.decodeDocument(bytes))
    }

    @Test
    fun aSingleRootDocumentStillCarriesOneRoot() {
        install()
        val one = LayoutDocument(listOf(LayoutNode(type = "TextView", id = "t")))
        assertEquals(one, MorphoBinary.decodeDocument(MorphoBinary.encodeDocument(one)))
    }

    @Test
    fun decodeReturnsTheFirstRootOfAMultiRootDocument() {
        install()
        val bytes = MorphoBinary.encodeDocument(document())
        assertEquals("toolbar", MorphoBinary.decode(bytes).id)
    }

    @Test
    fun rootsAreFindableByIdAndSingleRefusesToGuess() {
        val doc = document()
        assertEquals("content", doc.root("content")?.id)
        assertEquals(null, doc.root("nope"))
        try {
            doc.single()
            fail("a two-root document has no single root")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("2 roots"))
        }
    }

    @Test
    fun aMultiRootDocumentWithoutCatalogsIsRefusedRatherThanDowngraded() {
        val bytes = runCatching { MorphoBinary.encodeDocument(document()) }
        assertTrue(bytes.isFailure)
        assertTrue(bytes.exceptionOrNull()!!.message!!.contains("version 5"))
    }

    @Test
    fun aNameBasedSingleRootPayloadStillDecodes() {
        val old = MorphoBinary.encode(LayoutNode(type = "TextView", id = "t", attributes = mapOf("text" to "hi")))
        install()
        assertEquals("t", MorphoBinary.decodeDocument(old).roots.single().id)
    }
}

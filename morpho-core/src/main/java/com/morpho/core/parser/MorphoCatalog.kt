package com.morpho.core.parser

/**
 * The runtime view of the build's id catalogs: which integer id stands for which attribute or
 * view-type name, and which catalog those ids came from.
 *
 * Generated code installs both catalogs once at initialization (see the KSP processor's
 * MorphoAttrIds and MorphoViewTypeIds). The binary format uses this to write ids instead of names
 * and to turn them back into names on decode, and the catalog fingerprint lets a reader reject a
 * payload written against a different catalog instead of resolving an id to the wrong name.
 *
 * Empty until installed: a build without the processor keeps the name-based format.
 */
@com.morpho.annot.MorphoInternalApi public object MorphoCatalog {
    /** Fingerprint of the installed attribute catalog, or 0 when none is installed. */
    @Volatile
    public var attributeCatalogId: Int = 0
        private set

    /** Fingerprint of the installed view-type catalog, or 0 when none is installed. */
    @Volatile
    public var viewTypeCatalogId: Int = 0
        private set

    @Volatile private var attrNames: Map<Int, String> = emptyMap()

    @Volatile private var typeNames: Map<Int, String> = emptyMap()

    @Volatile private var attrIds: Map<String, Int> = emptyMap()

    @Volatile private var typeIds: Map<String, Int> = emptyMap()

    /** True when a catalog is installed, so the id-based format can be written. */
    public val hasCatalogs: Boolean get() = attributeCatalogId != 0 && viewTypeCatalogId != 0

    /**
     * Installs the attribute catalog. [ids] and [names] are parallel arrays in assignment order,
     * which is the order the fingerprint was computed over.
     */
    public fun installAttributes(
        catalogId: Int,
        ids: IntArray,
        names: Array<String>,
    ) {
        require(ids.size == names.size) { "attribute catalog: ${ids.size} ids but ${names.size} names" }
        val byId = HashMap<Int, String>(ids.size * 2)
        val byName = HashMap<String, Int>(ids.size * 2)
        for (i in ids.indices) {
            byId[ids[i]] = names[i]
            byName[names[i]] = ids[i]
        }
        attrNames = byId
        attrIds = byName
        attributeCatalogId = catalogId
    }

    /** Installs the view-type catalog, in the same parallel-array shape. */
    public fun installViewTypes(
        catalogId: Int,
        ids: IntArray,
        names: Array<String>,
    ) {
        require(ids.size == names.size) { "view-type catalog: ${ids.size} ids but ${names.size} names" }
        val byId = HashMap<Int, String>(ids.size * 2)
        val byName = HashMap<String, Int>(ids.size * 2)
        for (i in ids.indices) {
            byId[ids[i]] = names[i]
            byName[names[i]] = ids[i]
        }
        typeNames = byId
        typeIds = byName
        viewTypeCatalogId = catalogId
    }

    /** The name an attribute id stands for, or null when this catalog does not know it. */
    public fun attributeName(id: Int): String? = attrNames[id]

    /** The name a view-type id stands for, or null when this catalog does not know it. */
    public fun viewTypeName(id: Int): String? = typeNames[id]

    /** The id a view-type name was assigned, or 0 when this catalog does not know it. */
    public fun viewTypeId(name: String): Int = typeIds[name] ?: 0

    /** The id an attribute name was assigned, or 0 when this catalog does not know it. */
    public fun attributeId(name: String): Int = attrIds[name] ?: 0

    /** Forgets both catalogs; used by tests that install deliberately different ones. */
    public fun clear() {
        attrNames = emptyMap()
        attrIds = emptyMap()
        typeNames = emptyMap()
        typeIds = emptyMap()
        attributeCatalogId = 0
        viewTypeCatalogId = 0
    }
}

package com.morpho.core.parser

import com.morpho.core.bind.BindingDeclaration

/**
 * What a version 6 document carries: the compiled plan, and the variables and bindings the layout declared.
 */
public data class PlanContent(
    val roots: List<ViewBlueprint>,
    val variables: Map<String, String> = emptyMap(),
    val bindings: Map<String, List<BindingDeclaration>> = emptyMap(),
)

/**
 * The version 6 document: a header naming the catalogs the plan was written against, then the plan, then whatever
 * optional sections the layout actually has.
 *
 * The header is what makes the plan safe to read: attribute and view-type ids only mean what they meant when the
 * document was written, so a document built against another catalog is refused instead of being misread.
 */
@com.morpho.annot.MorphoInternalApi
public object PlanDocument {
    /** Magic (4) + version (1) + attribute catalog (4) + view-type catalog (4). */
    public const val HEADER_BYTES: Int = 13

    private const val OFFSET_ATTRIBUTE_CATALOG = 5
    private const val OFFSET_VIEW_TYPE_CATALOG = 9

    /** One byte after the plan says which optional sections follow. */
    private const val TAIL_VARIABLES = 1
    private const val TAIL_BINDINGS = 2

    /** True when [bytes] is a document that carries a compiled plan rather than a node tree. */
    public fun isPlan(bytes: ByteArray): Boolean =
        bytes.size >= HEADER_BYTES && MorphoBinary.isBinary(bytes, bytes.size) && bytes[4].toInt() == MorphoBinary.VERSION_WITH_PLAN

    /** Writes [roots] as a version 6 document carrying their compiled plan and their bindings. */
    public fun encode(
        roots: List<ViewBlueprint>,
        variables: Map<String, String> = emptyMap(),
        bindings: Map<String, List<BindingDeclaration>> = emptyMap(),
    ): ByteArray {
        val plan = PlanCodec.encode(roots)
        val tail = PlanWriter()
        tail.varint(plan.size)
        tail.write(plan)
        // One byte says which optional sections follow. A layout with no variables and no bindings writes a zero
        // here and stops, so the reader looks for neither and allocates neither.
        var tailBits = 0
        if (variables.isNotEmpty()) tailBits = tailBits or TAIL_VARIABLES
        if (bindings.isNotEmpty()) tailBits = tailBits or TAIL_BINDINGS
        tail.varint(tailBits)
        if (tailBits and TAIL_VARIABLES != 0) {
            tail.varint(variables.size)
            for ((name, value) in variables) {
                tail.str(name)
                tail.str(value)
            }
        }
        if (tailBits and TAIL_BINDINGS != 0) {
            tail.varint(bindings.size)
            for ((path, declarations) in bindings) {
                tail.str(path)
                tail.varint(declarations.size)
                for (d in declarations) {
                    tail.varint(d.attrId)
                    tail.varint(if (d.isTwoWay) 1 else 0)
                    tail.varint(d.expression.size)
                    for (token in d.expression) tail.zigzag(token)
                }
            }
        }
        return withHeader(tail.toByteArray())
    }

    public fun encode(
        root: ViewBlueprint,
        variables: Map<String, String> = emptyMap(),
        bindings: Map<String, List<BindingDeclaration>> = emptyMap(),
    ): ByteArray = encode(listOf(root), variables, bindings)

    /**
     * The content [bytes] carries, or null when the document is not a plan document. A document built against a
     * different catalog is refused: its ids would mean something else.
     */
    public fun decode(bytes: ByteArray): PlanContent? {
        if (!isPlan(bytes)) return null
        checkHeader(bytes)

        val head = PlanReader(bytes, HEADER_BYTES)
        val planSize = head.varint()
        val planStart = head.position()
        val roots = PlanCodec.decode(bytes, planStart)

        val tail = PlanReader(bytes, planStart + planSize)
        val tailBits = tail.varint()
        var variables: Map<String, String> = emptyMap()
        if (tailBits and TAIL_VARIABLES != 0) {
            val count = tail.varint()
            val map = LinkedHashMap<String, String>(count * 2)
            repeat(count) { map[tail.str()!!] = tail.str()!! }
            variables = map
        }
        var bindings: Map<String, List<BindingDeclaration>> = emptyMap()
        if (tailBits and TAIL_BINDINGS != 0) {
            val count = tail.varint()
            val map = LinkedHashMap<String, List<BindingDeclaration>>(count * 2)
            repeat(count) {
                val path = tail.str()!!
                val declarationCount = tail.varint()
                val declarations = ArrayList<BindingDeclaration>(declarationCount)
                repeat(declarationCount) {
                    val attrId = tail.varint()
                    val twoWay = tail.varint() == 1
                    val expression = IntArray(tail.varint()) { tail.zigzag() }
                    declarations.add(BindingDeclaration(attrId, expression, twoWay))
                }
                map[path] = declarations
            }
            bindings = map
        }
        return PlanContent(roots, variables, bindings)
    }

    /**
     * The plan's nodes read as [PlanNode]s: the same bytes [decode] reads, past the same header, into the read path's
     * own node. Null when [bytes] is not a plan document.
     */
    public fun decodeNodes(bytes: ByteArray): List<PlanNode>? {
        if (!isPlan(bytes)) return null
        checkHeader(bytes)
        val head = PlanReader(bytes, HEADER_BYTES)
        head.varint()
        return PlanCodec.decodeNodes(bytes, head.position())
    }

    /** Refuses a document built against another catalog: its ids would mean something else here. */
    private fun checkHeader(bytes: ByteArray) {
        val attrCatalog = readInt(bytes, OFFSET_ATTRIBUTE_CATALOG)
        val typeCatalog = readInt(bytes, OFFSET_VIEW_TYPE_CATALOG)
        if (MorphoCatalog.attributeCatalogId != 0 && attrCatalog != MorphoCatalog.attributeCatalogId) {
            throw IllegalArgumentException("this plan was written against a different catalog ($attrCatalog, installed ${MorphoCatalog.attributeCatalogId})")
        }
        if (MorphoCatalog.viewTypeCatalogId != 0 && typeCatalog != MorphoCatalog.viewTypeCatalogId) {
            throw IllegalArgumentException("this plan was written against a different catalog ($typeCatalog, installed ${MorphoCatalog.viewTypeCatalogId})")
        }
    }

    private fun withHeader(body: ByteArray): ByteArray {
        val out = ByteArray(HEADER_BYTES + body.size)
        System.arraycopy(MorphoBinary.MAGIC_BYTES, 0, out, 0, 4)
        out[4] = MorphoBinary.VERSION_WITH_PLAN.toByte()
        writeInt(out, OFFSET_ATTRIBUTE_CATALOG, MorphoCatalog.attributeCatalogId)
        writeInt(out, OFFSET_VIEW_TYPE_CATALOG, MorphoCatalog.viewTypeCatalogId)
        System.arraycopy(body, 0, out, HEADER_BYTES, body.size)
        return out
    }

    private fun readInt(
        bytes: ByteArray,
        at: Int,
    ): Int =
        ((bytes[at].toInt() and 0xFF) shl 24) or
            ((bytes[at + 1].toInt() and 0xFF) shl 16) or
            ((bytes[at + 2].toInt() and 0xFF) shl 8) or
            (bytes[at + 3].toInt() and 0xFF)

    private fun writeInt(
        bytes: ByteArray,
        at: Int,
        value: Int,
    ) {
        bytes[at] = (value ushr 24).toByte()
        bytes[at + 1] = (value ushr 16).toByte()
        bytes[at + 2] = (value ushr 8).toByte()
        bytes[at + 3] = value.toByte()
    }
}

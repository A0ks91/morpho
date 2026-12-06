package com.morpho.core.parser

import com.morpho.core.lifecycle.PersistenceMode
import java.io.InputStream

/**
 * MRPH, Morpho's compact binary layout format.
 *
 * ```
 * "MRPH" version(1 byte)
 * strings: count, then (byte length, UTF-8 bytes) each     -- every string once
 * data section (version 3 and up; empty on version 4 without a data block)
 * node:    type, flags, then the parts the flags announce
 * ```
 * Version 2 is a plain layout, 3 adds the data block, 4 adds document names. Integers are
 * LEB128 varints (zigzag for signed values), so small numbers and string indexes cost one
 * byte. Decoding is one forward pass over a byte array.
 */
public object MorphoBinary {
    public const val VERSION: Int = 2

    /** Version written when the document carries a data block (imports and variables). */
    public const val VERSION_WITH_DATA: Int = 3

    /**
     * Version written when any node carries a document name (a self-named layout). A version 4
     * document always carries the data section (empty when the layout has no data block), so the
     * reader finds everything by version alone.
     */
    public const val VERSION_WITH_NAME: Int = 4

    /**
     * Version written when the build installed id catalogs (see [MorphoCatalog]): node types travel
     * as view-type ids and attribute keys as attribute ids, and the header carries both catalog
     * fingerprints so a reader holding a different catalog refuses the payload instead of mapping
     * an id to the wrong name. Versions 2 to 4 keep decoding by name exactly as before.
     */
    public const val VERSION_WITH_IDS: Int = 5

    /** Version 6 carries a compiled plan instead of a node tree (see [PlanDocument]). */
    public const val VERSION_WITH_PLAN: Int = 6
    private val MAGIC = byteArrayOf('M'.code.toByte(), 'R'.code.toByte(), 'P'.code.toByte(), 'H'.code.toByte())

    /** True when [head] (at least 5 bytes) starts a MRPH document. */
    public fun isBinary(
        head: ByteArray,
        length: Int,
    ): Boolean = length >= 5 && head[0] == MAGIC[0] && head[1] == MAGIC[1] && head[2] == MAGIC[2] && head[3] == MAGIC[3] && head[4] in 1..8

    public fun encode(root: LayoutNode): ByteArray = MorphoBufferWriter().write(root)

    /**
     * Encodes a document with its ordered roots. A document with more than one root needs version 5
     * (the id-based header), because the root count only exists there; a one-root document is
     * written exactly as [encode] writes it.
     */
    public fun encodeDocument(document: LayoutDocument): ByteArray = MorphoBufferWriter().writeDocument(document)

    /** Decodes MRPH bytes into a document, keeping every root in declaration order. */
    public fun decodeDocument(bytes: ByteArray): LayoutDocument = MorphoBufferReader(bytes).readDocument()

    /** Encodes [root] together with its data block (version 3) so the layout round-trips losslessly. */
    public fun encode(
        root: LayoutNode,
        data: MoshiStreamingParser.DataBlock?,
    ): ByteArray = MorphoBufferWriter().write(root, data)

    public fun decode(bytes: ByteArray): LayoutNode = MorphoBufferReader(bytes).readRoot()

    /** Decodes [bytes] and returns the tree with its data block (null for version 2 documents or empty blocks). */
    public fun decodeWithData(bytes: ByteArray): Pair<LayoutNode, MoshiStreamingParser.DataBlock?> {
        val r = MorphoBufferReader(bytes)
        val root = r.readRoot()
        return root to r.dataBlock
    }

    // Node flag bits
    @com.morpho.annot.MorphoInternalApi public const val F_ID: Int = 1

    @com.morpho.annot.MorphoInternalApi public const val F_ATTRS: Int = 2

    @com.morpho.annot.MorphoInternalApi public const val F_PARAMS: Int = 4

    @com.morpho.annot.MorphoInternalApi public const val F_CHILDREN: Int = 8

    @com.morpho.annot.MorphoInternalApi public const val F_INTERACTION: Int = 16

    @com.morpho.annot.MorphoInternalApi public const val F_ACCESS: Int = 32

    @com.morpho.annot.MorphoInternalApi public const val F_BINDINGS: Int = 64

    @com.morpho.annot.MorphoInternalApi public const val F_PERSIST: Int = 128

    @com.morpho.annot.MorphoInternalApi public const val F_FOCUSABLE: Int = 256

    @com.morpho.annot.MorphoInternalApi public const val F_TOUCH: Int = 512

    @com.morpho.annot.MorphoInternalApi public const val F_DOCNAME: Int = 1024

    // Value tags
    @com.morpho.annot.MorphoInternalApi public const val T_INT: Int = 0

    @com.morpho.annot.MorphoInternalApi public const val T_FLOAT: Int = 1

    @com.morpho.annot.MorphoInternalApi public const val T_FALSE: Int = 2

    @com.morpho.annot.MorphoInternalApi public const val T_TRUE: Int = 3

    @com.morpho.annot.MorphoInternalApi public const val T_STRING: Int = 4

    @com.morpho.annot.MorphoInternalApi public const val T_LIST: Int = 5

    @com.morpho.annot.MorphoInternalApi public const val T_MAP: Int = 6

    @com.morpho.annot.MorphoInternalApi public const val T_DOUBLE: Int = 7

    @com.morpho.annot.MorphoInternalApi public const val T_LONG: Int = 8

    @com.morpho.annot.MorphoInternalApi public val MAGIC_BYTES: ByteArray get() = MAGIC
}

/** LayoutParser for MRPH data. */
public class MorphoBinaryParser : LayoutParser {
    override fun parse(inputStream: InputStream): LayoutNode = MorphoBinary.decode(inputStream.readBytes())
}

public class MorphoBinaryException(
    message: String,
    cause: Throwable? = null,
    context: com.morpho.core.error.ErrorContext = com.morpho.core.error.ErrorContext.EMPTY,
    code: com.morpho.core.error.MorphoException.Code = com.morpho.core.error.MorphoException.Code.BINARY_FORMAT,
) : com.morpho.core.error.MorphoParseException(code, message, cause, context)

/** Encodes a [LayoutNode] tree as MRPH bytes. */
public class MorphoBufferWriter {
    private var buf = ByteArray(256)
    private var len = 0
    private val strings = LinkedHashMap<String, Int>()
    private val stringBytes = ArrayList<ByteArray>()
    private var useIds = false

    public fun write(
        root: LayoutNode,
        data: MoshiStreamingParser.DataBlock? = null,
    ): ByteArray = writeDocument(LayoutDocument(listOf(root), data))

    /** Writes every root of [document] in order; only version 5 can carry more than one. */
    public fun writeDocument(document: LayoutDocument): ByteArray {
        val data = document.data
        len = 0
        strings.clear()
        stringBytes.clear()
        // Ids only when the build installed both catalogs and every name this tree uses is in
        // them; otherwise the name-based format is written exactly as before.
        useIds = MorphoCatalog.hasCatalogs && document.roots.all { resolvable(it) }
        require(useIds || document.roots.size == 1) {
            "a document with ${document.roots.size} roots needs version 5: install the id catalogs to write it"
        }
        val withData = data != null && (data.imports.isNotEmpty() || data.variables.isNotEmpty())
        // A named document is version 4, which always carries the data section (empty when the
        // layout has no data block): the reader finds it by version alone, before the nodes.
        val hasName = document.roots.any { named(it) }
        // Version 5 always carries the data section, like version 4: the reader finds every part
        // of the document by version alone.
        if (useIds || withData || hasName) {
            varint(data?.imports?.size ?: 0)
            for (i in data?.imports ?: emptyList()) varint(str(i))
            varint(data?.variables?.size ?: 0)
            for ((k, v) in data?.variables ?: emptyMap()) {
                varint(str(k))
                varint(str(v))
            }
        }
        if (useIds) varint(document.roots.size)
        for (r in document.roots) node(r)
        val body = buf.copyOf(len)
        // Header and string table are written after the body so each string is stored once.
        len = 0
        for (b in MorphoBinary.MAGIC_BYTES) byte(b.toInt())
        byte(
            when {
                useIds -> MorphoBinary.VERSION_WITH_IDS
                hasName -> MorphoBinary.VERSION_WITH_NAME
                withData -> MorphoBinary.VERSION_WITH_DATA
                else -> MorphoBinary.VERSION
            },
        )
        if (useIds) {
            varint(MorphoCatalog.attributeCatalogId)
            varint(MorphoCatalog.viewTypeCatalogId)
        }
        varint(stringBytes.size)
        for (b in stringBytes) {
            varint(b.size)
            bytes(b)
        }
        bytes(body)
        return buf.copyOf(len)
    }

    /** True when every type and attribute name this tree carries has an id in the installed catalogs. */
    private fun resolvable(n: LayoutNode): Boolean {
        if (MorphoCatalog.viewTypeId(n.type) == 0) return false
        n.attributes?.keys?.forEach { if (MorphoCatalog.attributeId(it) == 0) return false }
        n.layoutParams?.keys?.forEach { if (MorphoCatalog.attributeId(it) == 0) return false }
        return n.children.orEmpty().all { resolvable(it) }
    }

    private fun node(n: LayoutNode) {
        if (useIds) varint(MorphoCatalog.viewTypeId(n.type)) else varint(str(n.type))
        var f = 0
        if (n.id != null) f = f or MorphoBinary.F_ID
        if (!n.attributes.isNullOrEmpty()) f = f or MorphoBinary.F_ATTRS
        if (!n.layoutParams.isNullOrEmpty()) f = f or MorphoBinary.F_PARAMS
        if (!n.children.isNullOrEmpty()) f = f or MorphoBinary.F_CHILDREN
        if (!n.interaction.isNullOrEmpty()) f = f or MorphoBinary.F_INTERACTION
        if (n.accessibility != null) f = f or MorphoBinary.F_ACCESS
        if (!n.bindings.isNullOrEmpty()) f = f or MorphoBinary.F_BINDINGS
        if (n.persistence != PersistenceMode.TRANSIENT) f = f or MorphoBinary.F_PERSIST
        if (n.focusable != null) f = f or MorphoBinary.F_FOCUSABLE
        if (n.touchMode != null) f = f or MorphoBinary.F_TOUCH
        if (n.name != null) f = f or MorphoBinary.F_DOCNAME
        varint(f)
        n.id?.let { varint(str(it)) }
        if (f and MorphoBinary.F_ATTRS != 0) map(n.attributes!!, useIds)
        if (f and MorphoBinary.F_PARAMS != 0) map(n.layoutParams!!, useIds)
        if (f and MorphoBinary.F_CHILDREN != 0) {
            val kids = n.children!!
            varint(kids.size)
            for (k in kids) node(k)
        }
        if (f and MorphoBinary.F_INTERACTION != 0) {
            val m = n.interaction!!
            varint(m.size)
            for ((k, b) in m) {
                varint(str(k))
                action(b)
            }
        }
        n.accessibility?.let { access(it) }
        if (f and MorphoBinary.F_BINDINGS != 0) {
            val m = n.bindings!!
            varint(m.size)
            for ((k, v) in m) {
                varint(str(k))
                varint(str(v))
            }
        }
        if (f and MorphoBinary.F_PERSIST != 0) byte(n.persistence.ordinal)
        n.focusable?.let { byte(if (it) 1 else 0) }
        n.touchMode?.let { byte(it.ordinal) }
        n.name?.let { varint(str(it)) }
    }

    /** True when [n] or any node under it carries a document name. */
    private fun named(n: LayoutNode): Boolean {
        if (n.name != null) return true
        val kids = n.children ?: return false
        for (k in kids) if (named(k)) return true
        return false
    }

    private fun action(b: ActionBinding) {
        var f = 0
        if (b.target != null) f = f or 1
        if (b.debounceMs != null) f = f or 2
        if (b.preventDoubleTap != null) f = f or 4
        if (b.doubleTapWindowMs != null) f = f or 8
        if (b.validator != null) f = f or 16
        byte(f)
        varint(str(b.action))
        b.target?.let { varint(str(it)) }
        b.debounceMs?.let { svarint(it.toLong()) }
        b.preventDoubleTap?.let { byte(if (it) 1 else 0) }
        b.doubleTapWindowMs?.let { svarint(it.toLong()) }
        b.validator?.let { varint(str(it)) }
    }

    private fun access(a: AccessibilityMetadata) {
        val vals = arrayOf(a.contentDescription, a.nextFocusDown, a.nextFocusUp, a.nextFocusLeft, a.nextFocusRight, a.nextFocusForward)
        var f = 0
        for (i in vals.indices) if (vals[i] != null) f = f or (1 shl i)
        byte(f)
        for (v in vals) v?.let { varint(str(it)) }
    }

    private fun map(m: Map<String, Any>, attrIds: Boolean = false) {
        varint(m.size)
        for ((k, v) in m) {
            if (attrIds) varint(MorphoCatalog.attributeId(k)) else varint(str(k))
            value(v)
        }
    }

    private fun value(v: Any?) {
        when (v) {
            is Int -> {
                byte(MorphoBinary.T_INT)
                svarint(v.toLong())
            }
            is Long -> {
                byte(MorphoBinary.T_LONG)
                svarint(v)
            }
            is Float -> {
                byte(MorphoBinary.T_FLOAT)
                fixed32(java.lang.Float.floatToRawIntBits(v))
            }
            is Double -> {
                byte(MorphoBinary.T_DOUBLE)
                fixed64(java.lang.Double.doubleToRawLongBits(v))
            }
            is Boolean -> byte(if (v) MorphoBinary.T_TRUE else MorphoBinary.T_FALSE)
            is String -> {
                byte(MorphoBinary.T_STRING)
                varint(str(v))
            }
            is List<*> -> {
                byte(MorphoBinary.T_LIST)
                varint(v.size)
                for (x in v) value(x)
            }
            is Map<*, *> -> {
                byte(MorphoBinary.T_MAP)
                varint(v.size)
                for ((k, x) in v) {
                    varint(str(k.toString()))
                    value(x)
                }
            }
            else -> throw MorphoBinaryException(message = "MRPH cannot encode a value of type ${v?.javaClass?.name ?: "null"}; use Int, Long, Float, Double, Boolean, String, List or Map")
        }
    }

    private fun str(s: String): Int =
        strings.getOrPut(s) {
            stringBytes.add(s.toByteArray(Charsets.UTF_8))
            stringBytes.size - 1
        }

    private fun ensure(extra: Int) {
        if (len + extra > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, len + extra))
    }

    private fun byte(b: Int) {
        ensure(1)
        buf[len++] = b.toByte()
    }

    private fun bytes(b: ByteArray) {
        ensure(b.size)
        System.arraycopy(b, 0, buf, len, b.size)
        len += b.size
    }

    private fun varint(value: Int) {
        var v = value
        while (v and 0x7F.inv() != 0) {
            byte((v and 0x7F) or 0x80)
            v = v ushr 7
        }
        byte(v)
    }

    private fun svarint(value: Long) {
        var v = (value shl 1) xor (value shr 63)
        while (v and 0x7FL.inv() != 0L) {
            byte(((v and 0x7F) or 0x80).toInt())
            v = v ushr 7
        }
        byte(v.toInt())
    }

    private fun fixed32(v: Int) {
        for (i in 0..3) byte((v ushr (8 * i)) and 0xFF)
    }

    private fun fixed64(v: Long) {
        for (i in 0..7) byte(((v ushr (8 * i)) and 0xFF).toInt())
    }
}

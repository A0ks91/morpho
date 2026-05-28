package com.morpho.core.parser

import android.util.SparseArray
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MrphBlueprintReader(private val buf: ByteBuffer) {
    private var pos = 12
    private lateinit var pool: Array<String>

    init {
        buf.order(ByteOrder.LITTLE_ENDIAN)
    }

    fun readAll(): ViewBlueprint {
        initPool()
        return readNode()
    }

    private fun initPool() {
        val poolOffset = buf.getInt(8)
        pos = poolOffset
        val count = buf.getInt(pos); pos += 4
        pool = Array(count) {
            val len = buf.getInt(pos); pos += 4
            val bytes = ByteArray(len)
            buf.get(bytes)
            String(bytes)
        }
    }

    private fun readString(id: Int): String {
        return if (id in pool.indices) pool[id] else ""
    }

    private fun readNode(): ViewBlueprint {
        val type = readString(buf.getInt(pos)); pos += 4
        val idRaw = readString(buf.getInt(pos)); pos += 4
        val id = idRaw.takeIf { it.isNotEmpty() }
        val flags = buf.getInt(pos); pos += 4
        val width = buf.getInt(pos); pos += 4
        val height = buf.getInt(pos); pos += 4
        val weight = buf.getFloat(pos); pos += 4

        val childCount = buf.getInt(pos); pos += 4
        val children = if (childCount > 0) {
            val list = ArrayList<ViewBlueprint>(childCount)
            for (i in 0 until childCount) list.add(readNode())
            list
        } else emptyList()

        val attrCount = buf.getInt(pos); pos += 4
        val sparse = SparseArray<Any?>(attrCount)
        for (i in 0 until attrCount) {
            val key = buf.getInt(pos); pos += 4
            val valType = buf.get(pos).toInt() and 0xFF; pos += 1
            when (valType) {
                0 -> {
                    sparse.put(key, readString(buf.getInt(pos)))
                    pos += 4
                }
                1 -> {
                    val d = buf.getDouble(pos); pos += 8
                    val i = d.toInt()
                    sparse.put(key, if (d == i.toDouble()) i else d.toFloat())
                }
                2 -> {
                    sparse.put(key, buf.get(pos).toInt() != 0)
                    pos += 1
                }
            }
        }

        val typedAttrs = TypedAttributeArray.fromSparseArray(sparse)

        val iCount = buf.getInt(pos); pos += 4
        val interactKeys: IntArray
        val interactActions: Array<ActionBinding>
        if (iCount > 0) {
            val ik = IntArray(iCount)
            val ia = arrayOfNulls<ActionBinding>(iCount)
            for (i in 0 until iCount) {
                ik[i] = buf.getInt(pos); pos += 4
                val actionStrId = buf.getInt(pos); pos += 4
                ia[i] = ActionBinding(readString(actionStrId))
            }
            interactKeys = ik
            interactActions = ia.requireNoNulls()
        } else {
            interactKeys = intArrayOf()
            interactActions = emptyArray()
        }

        val aCount = buf.getInt(pos); pos += 4
        val accessKeys: IntArray
        val accessValues: Array<String?>
        if (aCount > 0) {
            val ak = IntArray(aCount)
            val av = arrayOfNulls<String>(aCount)
            for (i in 0 until aCount) {
                ak[i] = buf.getInt(pos); pos += 4
                av[i] = readString(buf.getInt(pos)); pos += 4
            }
            accessKeys = ak
            accessValues = av
        } else {
            accessKeys = intArrayOf()
            accessValues = emptyArray()
        }

        return ViewBlueprint(
            type = type,
            id = id,
            attrs = sparse,
            typedAttrs = typedAttrs,
            children = children,
            flags = flags,
            interactKeys = interactKeys,
            interactActions = interactActions,
            accessKeys = accessKeys,
            accessValues = accessValues,
            layoutParams = LayoutParamsBlueprint(
                width = width,
                height = height,
                weight = weight
            )
        )
    }
}

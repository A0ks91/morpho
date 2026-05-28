package com.morpho.core.parser

import android.util.SparseArray
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object MrphEncoder {

    private const val MAGIC = 0x4D524F48
    private const val VERSION = 1

    fun encode(blueprint: ViewBlueprint): ByteArray {
        val pool = mutableListOf<String>()
        pool.add("")
        collectStrings(blueprint, pool)

        val stream = ByteArrayOutputStream(4096)

        val poolBuf = ByteArrayOutputStream(1024)
        poolBuf.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(pool.size).array())
        for (s in pool) {
            val bytes = s.toByteArray(Charsets.UTF_8)
            poolBuf.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(bytes.size).array())
            poolBuf.write(bytes)
        }
        val poolBytes = poolBuf.toByteArray()
        val poolOffset = 12

        stream.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(MAGIC).array())
        stream.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(VERSION).array())
        stream.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(poolOffset).array())
        stream.write(poolBytes)

        stream.use { out ->
            val nodeBuf = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN)
            writeNode(nodeBuf, blueprint, pool)
            nodeBuf.flip()
            val arr = ByteArray(nodeBuf.remaining())
            nodeBuf.get(arr)
            out.write(arr)
        }

        return stream.toByteArray()
    }

    fun encodeToBuffer(blueprint: ViewBlueprint): ByteBuffer {
        val bytes = encode(blueprint)
        return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    }

    private fun collectStrings(node: ViewBlueprint, pool: MutableList<String>) {
        if (node.type.isNotEmpty() && node.type !in pool) pool.add(node.type)
        if (node.id != null && node.id !in pool) pool.add(node.id!!)
        for (i in 0 until node.attrs.size()) {
            val v = node.attrs.valueAt(i)
            if (v is String && v !in pool) pool.add(v)
        }
        for (action in node.interactActions) {
            if (action.action !in pool) pool.add(action.action)
        }
        for (i in node.accessValues.indices) {
            val v = node.accessValues[i]
            if (v != null && v !in pool) pool.add(v)
        }
        for (child in node.children) {
            collectStrings(child, pool)
        }
    }

    private fun poolIndexOf(pool: List<String>, s: String): Int {
        val idx = pool.indexOf(s)
        return if (idx < 0) 0 else idx
    }

    private fun writeNode(buf: ByteBuffer, node: ViewBlueprint, pool: List<String>) {
        buf.putInt(poolIndexOf(pool, node.type))
        buf.putInt(poolIndexOf(pool, node.id ?: ""))
        buf.putInt(node.flags)
        buf.putInt(node.layoutParams.width)
        buf.putInt(node.layoutParams.height)
        buf.putFloat(node.layoutParams.weight)
        buf.putInt(node.children.size)
        for (child in node.children) writeNode(buf, child, pool)

        val attrCount = node.attrs.size()
        buf.putInt(attrCount)
        for (i in 0 until attrCount) {
            val key = node.attrs.keyAt(i)
            val value = node.attrs.valueAt(i)
            buf.putInt(key)
            when (value) {
                is String -> {
                    buf.put(0)
                    buf.putInt(poolIndexOf(pool, value))
                }
                is Boolean -> {
                    buf.put(2)
                    buf.put(if (value) 1 else 0)
                }
                is Byte -> {
                    buf.put(1)
                    buf.putDouble(value.toDouble())
                }
                is Short -> {
                    buf.put(1)
                    buf.putDouble(value.toDouble())
                }
                is Int -> {
                    buf.put(1)
                    buf.putDouble(value.toDouble())
                }
                is Long -> {
                    buf.put(1)
                    buf.putDouble(value.toDouble())
                }
                is Float -> {
                    buf.put(1)
                    buf.putDouble(value.toDouble())
                }
                is Double -> {
                    buf.put(1)
                    buf.putDouble(value)
                }
                else -> {
                    buf.put(0)
                    buf.putInt(poolIndexOf(pool, value?.toString() ?: ""))
                }
            }
        }

        buf.putInt(node.interactKeys.size)
        for (i in node.interactKeys.indices) {
            buf.putInt(node.interactKeys[i])
            buf.putInt(poolIndexOf(pool, node.interactActions[i].action))
        }

        buf.putInt(node.accessKeys.size)
        for (i in node.accessKeys.indices) {
            buf.putInt(node.accessKeys[i])
            buf.putInt(poolIndexOf(pool, node.accessValues[i] ?: ""))
        }
    }
}

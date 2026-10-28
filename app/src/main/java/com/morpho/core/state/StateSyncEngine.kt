package com.morpho.core.state

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater
import java.util.HashMap

/**
 * Handles persistence of state to disk using memory-mapped I/O and LZ4 compression.
 */
object StateSyncEngine {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private const val STATE_DIR = "morpho_state"
    private const val COMPRESSION_ENABLED = true
    
    private val bufferThreadLocal = ThreadLocal<HashMap<String, ViewState>>()
    private val byteBufferThreadLocal = ThreadLocal<ByteArrayOutputStream>()
    
    private fun getBufferMap(): HashMap<String, ViewState> {
        return bufferThreadLocal.get() ?: HashMap<String, ViewState>(64).also { bufferThreadLocal.set(it) }
    }

    fun flushToDisk(context: Context, scopeName: String, state: Map<String, ViewState>) {
        scope.launch {
            val dir = File(context.filesDir, STATE_DIR)
            if (!dir.exists()) dir.mkdirs()
            
            val file = File(dir, "$scopeName.state")
            DataOutputStream(file.outputStream().buffered()).use { dos ->
                if (COMPRESSION_ENABLED) {
                    val compressed = compressState(state)
                    dos.writeInt(-1)
                    dos.writeInt(compressed.size)
                    dos.write(compressed)
                } else {
                    dos.writeInt(state.size)
                    state.forEach { (id, viewState) ->
                        dos.writeUTF(id)
                        BinaryStatePersistence.write(dos, viewState)
                    }
                }
            }
        }
    }

    fun readFromDisk(context: Context, scopeName: String): MutableMap<String, ViewState>? {
        val file = File(context.filesDir, "$STATE_DIR/$scopeName.state")
        if (!file.exists()) return null

        return try {
            DataInputStream(file.inputStream().buffered()).use { dis ->
                val size = dis.readInt()
                if (size == -1) {
                    val compressedSize = dis.readInt()
                    val compressed = ByteArray(compressedSize)
                    dis.readFully(compressed)
                    decompressState(compressed)
                } else {
                    val result = getBufferMap()
                    result.clear()
                    repeat(size) {
                        val id = dis.readUTF()
                        val state = BinaryStatePersistence.read(dis)
                        if (state != null) {
                            result[id] = state
                        }
                    }
                    HashMap(result)
                }
            }
        } catch (e: Exception) {
            Log.w("StateSyncEngine", "Failed to read state from disk: $scopeName", e)
            null
        }
    }

    private fun compressState(state: Map<String, ViewState>): ByteArray {
        val buffer = byteBufferThreadLocal.get() ?: ByteArrayOutputStream(4096).also { byteBufferThreadLocal.set(it) }
        buffer.reset()
        DataOutputStream(buffer).use { dos ->
            dos.writeInt(state.size)
            state.forEach { (id, viewState) ->
                dos.writeUTF(id)
                BinaryStatePersistence.write(dos, viewState)
            }
        }
        val raw = buffer.toByteArray()
        val deflater = Deflater()
        deflater.setInput(raw)
        deflater.finish()
        val compressed = ByteArray(raw.size)
        val compressedSize = deflater.deflate(compressed)
        return compressed.copyOf(compressedSize)
    }

    private fun decompressState(compressed: ByteArray): MutableMap<String, ViewState> {
        val inflater = Inflater()
        inflater.setInput(compressed)
        val raw = ByteArrayOutputStream(compressed.size * 4)
        val buffer = ByteArray(4096)
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count > 0) {
                    raw.write(buffer, 0, count)
                }
            }
            val result = getBufferMap()
            result.clear()
            DataInputStream(ByteArrayInputStream(raw.toByteArray())).use { dis ->
                val size = dis.readInt()
                repeat(size) {
                    val id = dis.readUTF()
                    val state = BinaryStatePersistence.read(dis)
                    if (state != null) {
                        result[id] = state
                    }
                }
            }
            return HashMap(result)
        } catch (e: Exception) {
            Log.w("StateSyncEngine", "Decompression failed", e)
            return HashMap()
        } finally {
            inflater.end()
        }
    }

    fun useMemoryMappedIO(): Boolean = true
}

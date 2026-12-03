package com.morpho.core.state

import android.content.Context
import android.util.Log
import com.morpho.core.concurrent.DefaultMorphoDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.util.HashMap
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Persists state to disk as a Deflate-compressed stream, written to a temp file and renamed so a crash never leaves a truncated file.
 */
@com.morpho.annot.MorphoInternalApi public object StateSyncEngine {
    private val scope = CoroutineScope(DefaultMorphoDispatchers.io + SupervisorJob())
    private const val STATE_DIR = "morpho_state"
    private const val COMPRESSION_ENABLED = true
    private const val MAX_STATE_BYTES = 32 * 1024 * 1024

    private val bufferThreadLocal = ThreadLocal<HashMap<String, ViewState>>()
    private val byteBufferThreadLocal = ThreadLocal<ByteArrayOutputStream>()

    private fun getBufferMap(): HashMap<String, ViewState> =
        bufferThreadLocal.get() ?: HashMap<String, ViewState>(64).also {
            bufferThreadLocal.set(it)
        }

    public fun flushToDisk(
        context: Context,
        scopeName: String,
        state: Map<String, ViewState>,
    ) {
        // Snapshot now: callers reuse and clear their map right after this returns, and the write
        // below runs later on another thread (it used to see an emptied map).
        val snapshot = HashMap(state)
        val filesDir = context.filesDir
        scope.launch {
            val dir = File(filesDir, STATE_DIR)
            if (!dir.exists()) dir.mkdirs()
            writeAtomically(File(dir, stateFileName(scopeName)), snapshot)
        }
    }

    /** Writes to a temp file and renames, so a crash mid-write never leaves a truncated state file. */
    @com.morpho.annot.MorphoInternalApi public fun writeAtomically(
        file: File,
        state: Map<String, ViewState>,
    ) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        DataOutputStream(tmp.outputStream().buffered()).use { dos ->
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
        if (!tmp.renameTo(file)) {
            file.delete()
            if (!tmp.renameTo(file)) tmp.delete()
        }
    }

    /** The state file name for a scope. Path characters are replaced, so a scope name can never point outside the state folder. */
    @com.morpho.annot.MorphoInternalApi public fun stateFileName(scopeName: String): String {
        var clean = true
        for (c in scopeName) if (c == '/' || c == '\\' || c == '\u0000') { clean = false; break }
        val base = if (clean) scopeName else scopeName.replace('/', '_').replace('\\', '_').replace('\u0000', '_')
        return (if (base.startsWith("..")) "_$base" else base) + ".state"
    }

    public fun readFromDisk(
        context: Context,
        scopeName: String,
    ): MutableMap<String, ViewState>? = readFile(File(File(context.filesDir, STATE_DIR), stateFileName(scopeName)))

    @com.morpho.annot.MorphoInternalApi public fun readFile(file: File): MutableMap<String, ViewState>? {
        if (!file.exists()) return null

        return try {
            DataInputStream(file.inputStream().buffered()).use { dis ->
                val size = dis.readInt()
                if (size == -1) {
                    val compressedSize = dis.readInt()
                    // A corrupt size must not allocate blindly.
                    if (compressedSize < 0 || compressedSize > file.length()) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.STATE, "corrupt state size")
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
            Log.w("StateSyncEngine", "Failed to read state from disk: ${file.name}", e)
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
        // Loop until finished: incompressible data can deflate to more bytes than the input, and a
        // single deflate() call into a raw.size buffer then silently truncated the state.
        val deflater = Deflater()
        try {
            deflater.setInput(raw)
            deflater.finish()
            val out = ByteArrayOutputStream(raw.size / 2 + 32)
            val chunk = ByteArray(4096)
            while (!deflater.finished()) out.write(chunk, 0, deflater.deflate(chunk))
            return out.toByteArray()
        } finally {
            deflater.end()
        }
    }

    private fun decompressState(compressed: ByteArray): MutableMap<String, ViewState> {
        val inflater = Inflater()
        inflater.setInput(compressed)
        val raw = ByteArrayOutputStream(minOf(compressed.size * 4, 1 shl 20))
        val buffer = ByteArray(4096)
        try {
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count > 0) {
                    raw.write(buffer, 0, count)
                    if (raw.size() > MAX_STATE_BYTES) throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.STATE, "State too large")
                } else if (inflater.needsInput() || inflater.needsDictionary()) {
                    // Truncated or corrupt stream: no more output can ever arrive.
                    throw com.morpho.core.error.MorphoException(com.morpho.core.error.MorphoException.Code.STATE, "Truncated compressed state")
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
}

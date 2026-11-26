package com.morpho.sdui

import java.io.File
import java.security.MessageDigest
import org.json.JSONObject

/** Small file-backed store so layouts survive process death and work offline. */
internal class DiskLayoutCache(private val dir: File) {
    fun read(key: String): SduiEngine.CachedLayout? = try {
        val f = file(key)
        if (!f.exists()) null else JSONObject(f.readText()).let {
            SduiEngine.CachedLayout(
                json = it.getString("json"),
                version = it.optInt("version", 1),
                etag = if (it.has("etag")) it.getString("etag") else null,
                lastModified = if (it.has("lm")) it.getString("lm") else null,
                cachedAt = it.optLong("at", 0L)
            )
        }
    } catch (e: Exception) {
        null // corrupt entry behaves like a miss
    }

    fun write(key: String, v: SduiEngine.CachedLayout) {
        try {
            dir.mkdirs()
            val o = JSONObject().put("json", v.json).put("version", v.version).put("at", v.cachedAt)
            v.etag?.let { o.put("etag", it) }
            v.lastModified?.let { o.put("lm", it) }
            val tmp = File(dir, file(key).name + ".tmp")
            tmp.writeText(o.toString())
            if (!tmp.renameTo(file(key))) tmp.delete()
        } catch (e: Exception) {
            // best effort: the in-memory cache still works
        }
    }

    fun clear() { dir.listFiles()?.forEach { it.delete() } }

    private fun file(key: String): File {
        val h = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, "$h.json")
    }
}

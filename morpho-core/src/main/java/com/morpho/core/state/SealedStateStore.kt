package com.morpho.core.state

import java.io.File
import java.security.MessageDigest

/**
 * Versioned, sealed, on-disk state that survives a restart, without knowing anything about updates.
 *
 * Every save writes a new generation: the payload, a seal (its SHA-256), and a small index that says
 * which generation is the newest good one. Writes are atomic (a temp file renamed into place), so a
 * crash mid-write leaves the previous generation intact rather than a half-written file. A read
 * verifies the seal before handing anything back, so a corrupted or tampered generation is reported
 * as a miss instead of being applied.
 *
 * This is the machinery morpho-update already had for layout patches, made general: a caller that
 * has nothing to do with updates can keep its own state here and get the same guarantees.
 */
public class SealedStateStore(
    private val root: File,
    private val maxGenerations: Int = 3,
) {
    /** One saved generation: its number, when it was written, and whether its seal checked out. */
    public class Generation(
        public val number: Int,
        public val writtenAt: Long,
        public val verified: Boolean,
        public val size: Int,
    )

    private fun dir(name: String): File = File(root, name)

    private fun payload(name: String, generation: Int): File = File(dir(name), "gen-$generation.bin")

    private fun sealOf(name: String, generation: Int): File = File(dir(name), "gen-$generation.sha")

    private fun indexFile(name: String): File = File(dir(name), "index")

    /**
     * Writes [bytes] as the next generation for [name]. Returns the generation number, or -1 when the
     * write failed, in which case the previous generation is untouched and still the newest good one.
     */
    public fun save(
        name: String,
        bytes: ByteArray,
    ): Int {
        return try {
            val d = dir(name)
            d.mkdirs()
            val next = newestGoodGeneration(name) + 1
            val target = payload(name, next)
            val tmp = File(d, "gen-$next.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) {
                tmp.delete()
                return -1
            }
            sealOf(name, next).writeText(sha256(bytes))
            // The index is written last: until it points at the new generation, the old one is
            // still what a reader sees, so an interrupted save never promotes a partial write.
            val indexTmp = File(d, "index.tmp")
            indexTmp.writeText(next.toString())
            if (!indexTmp.renameTo(indexFile(name))) {
                indexTmp.delete()
                return -1
            }
            prune(name)
            next
        } catch (e: Exception) {
            -1
        }
    }

    /**
     * Saves [bytes] as the next generation, then runs [apply] on them. If [apply] throws, the last
     * good generation is restored as a new generation and the exception is reported, so a failed
     * apply never leaves the newer bytes as the thing a restart would pick up.
     *
     * Returns the generation that is good after the call: the new one on success, the restored one
     * on failure, or -1 when there was nothing to fall back to.
     */
    public fun applyOrRollback(
        name: String,
        bytes: ByteArray,
        apply: (ByteArray) -> Unit,
    ): Int {
        val previous = lastGood(name)
        val generation = save(name, bytes)
        if (generation < 0) return -1
        return try {
            apply(bytes)
            generation
        } catch (e: Exception) {
            // With nothing to fall back to, the generation this call wrote must not stay good:
            // otherwise a restart would pick up bytes whose apply already failed.
            val restored = previous?.let { save(name, it) } ?: run { clear(name); -1 }
            throw RollbackAppliedException(name, generation, restored, e)
        }
    }

    /**
     * Drops the newest good generation for [name]: its payload and seal are deleted and the index
     * is pointed back at the previous good generation, which becomes what a restart would pick up.
     * Returns that generation's number, or -1 when there was nothing left to fall back to, in which
     * case everything saved for [name] is forgotten.
     */
    public fun rollback(name: String): Int {
        val newest = newestGoodGeneration(name)
        if (newest <= 0) return -1
        payload(name, newest).delete()
        sealOf(name, newest).delete()
        var previous = newest - 1
        while (previous > 0) {
            val file = payload(name, previous)
            val seal = readSeal(name, previous)
            if (file.isFile && seal != null && runCatching { seal == sha256(file.readBytes()) }.getOrDefault(false)) break
            previous--
        }
        if (previous <= 0) {
            clear(name)
            return -1
        }
        return try {
            val d = dir(name)
            val indexTmp = File(d, "index.tmp")
            indexTmp.writeText(previous.toString())
            if (!indexTmp.renameTo(indexFile(name))) {
                indexTmp.delete()
                return -1
            }
            previous
        } catch (e: Exception) {
            -1
        }
    }

    /** Thrown when an apply failed and the previous generation was restored in its place. */
    public class RollbackAppliedException(
        public val name: String,
        public val failedGeneration: Int,
        public val restoredGeneration: Int,
        cause: Throwable,
    ) : RuntimeException(
            "Applying generation $failedGeneration for $name failed; restored generation $restoredGeneration",
            cause,
        )

    /** The newest generation whose seal verifies, or null when there is none. */
    public fun lastGood(name: String): ByteArray? {
        val newest = newestGoodGeneration(name)
        if (newest <= 0) return null
        val file = payload(name, newest)
        if (!file.isFile) return null
        val bytes =
            try {
                file.readBytes()
            } catch (e: Exception) {
                return null
            }
        val expected = readSeal(name, newest) ?: return null
        return if (expected == sha256(bytes)) bytes else null
    }

    /** The newest generation number written for [name], good or not. 0 when nothing was saved. */
    public fun newestGeneration(name: String): Int = indexFile(name).takeIf { it.isFile }?.readText()?.trim()?.toIntOrNull() ?: 0

    /** True when [name] has a generation whose seal verifies. */
    public fun verify(name: String): Boolean = lastGood(name) != null

    /** What is on disk for [name], newest first. */
    public fun generations(name: String): List<Generation> {
        val d = dir(name)
        if (!d.isDirectory) return emptyList()
        val numbers =
            d.listFiles()
                ?.mapNotNull { f ->
                    val n = f.name.removePrefix("gen-").removeSuffix(".bin")
                    if (f.name.startsWith("gen-") && f.name.endsWith(".bin")) n.toIntOrNull() else null
                }?.sortedDescending() ?: return emptyList()
        return numbers.map { n ->
            val file = payload(name, n)
            val expected = readSeal(name, n)
            Generation(
                number = n,
                writtenAt = file.lastModified(),
                verified = expected != null && file.isFile && runCatching { expected == sha256(file.readBytes()) }.getOrDefault(false),
                size = file.length().toInt(),
            )
        }
    }

    /** Forgets everything saved for [name]. Returns true when the directory is gone. */
    public fun clear(name: String): Boolean = dir(name).deleteRecursively() || !dir(name).exists()

    private fun newestGoodGeneration(name: String): Int {
        var n = newestGeneration(name)
        while (n > 0) {
            val file = payload(name, n)
            val seal = readSeal(name, n)
            if (file.isFile && seal != null && runCatching { seal == sha256(file.readBytes()) }.getOrDefault(false)) return n
            n--
        }
        return 0
    }

    private fun readSeal(
        name: String,
        generation: Int,
    ): String? = sealOf(name, generation).takeIf { it.isFile }?.readText()?.trim()

    private fun prune(name: String) {
        val d = dir(name) ?: return
        // By generation number, not by write time: two saves in the same millisecond share a
        // timestamp, and pruning by time would then drop the newer of the two.
        val all =
            d.listFiles()?.filter { it.name.startsWith("gen-") && it.name.endsWith(".bin") }
                ?.sortedByDescending { it.name.removePrefix("gen-").removeSuffix(".bin").toIntOrNull() ?: 0 } ?: return
        for (f in all.drop(maxGenerations)) {
            val n = f.name.removePrefix("gen-").removeSuffix(".bin").toIntOrNull()
            f.delete()
            if (n != null) sealOf(name, n).delete()
        }
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xff
            sb.append(HEX[v ushr 4]).append(HEX[v and 15])
        }
        return sb.toString()
    }

    private companion object {
        const val HEX = "0123456789abcdef"
    }
}

package com.morpho.gradle

import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MoshiStreamingParser
import java.io.File

/** Converts layout files (JSON, MorphoML or Android XML) to MRPH binary. Only the files it is given. */
object LayoutPrecompiler {
    /**
     * Writes `<name>.mrph` for each of [files] into [outDir] and returns the written files.
     *
     * [strict] is for files the build named: a file that does not convert fails the build, with its
     * path in the message. Otherwise (files found by convention) it is reported through [warn] and
     * skipped, because the text layout it came from still loads at runtime.
     */
    fun convert(
        files: Collection<File>,
        outDir: File,
        strict: Boolean = true,
        warn: (String) -> Unit = {},
    ): List<File> {
        outDir.mkdirs()
        val written = ArrayList<File>(files.size)
        for (f in files) {
            val parser = MoshiStreamingParser()
            val node = try {
                f.inputStream().use { parser.parse(it) }
            } catch (e: Exception) {
                if (strict) throw com.morpho.core.error.MorphoParseException(message = "Cannot precompile ${f.path}: ${e.message}", cause = e)
                warn("Morpho: skipped ${f.path}: ${e.message}")
                continue
            }
            written += File(outDir, f.nameWithoutExtension + ".mrph").also {
                it.writeBytes(MorphoBinary.encode(node, parser.getDataBlock()))
            }
        }
        return written
    }
}

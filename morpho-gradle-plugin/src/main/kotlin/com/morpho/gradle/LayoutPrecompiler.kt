package com.morpho.gradle

import com.morpho.core.parser.MorphoBinary
import com.morpho.core.parser.MoshiStreamingParser
import java.io.File

/** Converts layout files (JSON, MorphoML or Android XML) to MRPH binary. Only the files it is given. */
object LayoutPrecompiler {
    /** Writes `<name>.mrph` for each of [files] into [outDir]; returns the written files. Fails naming the bad file. */
    fun convert(files: Collection<File>, outDir: File): List<File> {
        outDir.mkdirs()
        return files.map { f ->
            val parser = MoshiStreamingParser()
            val node = try {
                f.inputStream().use { parser.parse(it) }
            } catch (e: Exception) {
                throw IllegalArgumentException("Cannot precompile ${f.path}: ${e.message}", e)
            }
            File(outDir, f.nameWithoutExtension + ".mrph").also {
                it.writeBytes(MorphoBinary.encode(node, parser.getDataBlock()))
            }
        }
    }
}

package com.morpho.gradle

import org.gradle.api.Project
import java.io.File

/** Which layout files a precompile run converts. */
internal object LayoutDiscovery {
    private val EXTENSIONS = setOf("json", "mml", "morpho", "xml")

    /**
     * The files named in `morpho { precompileFiles = ... }` when there are any, otherwise every layout
     * under `src/main/assets` and `src/main/res/layout`. Convention over a list: a project that ships
     * layouts gets their binary form in its assets without naming each file.
     */
    fun layouts(
        project: Project,
        extension: MorphoPluginExtension,
    ): List<File> {
        if (extension.precompileFiles.isNotEmpty()) return extension.precompileFiles.map { project.file(it) }
        return listOf("src/main/assets", "src/main/res/layout")
            .flatMap { rel ->
                val dir = project.file(rel)
                if (!dir.isDirectory) {
                    emptyList()
                } else {
                    dir.walkTopDown().filter { it.isFile && it.extension.lowercase() in EXTENSIONS }.toList()
                }
            }.sortedBy { it.path }
    }
}

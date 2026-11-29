package com.morpho.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.io.File

class MorphoGradlePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("morpho", MorphoPluginExtension::class.java)
        // Opt-in precompile: runs only when called (./gradlew morphoPrecompileLayouts) and converts only
        // the files listed in `morpho { precompileFiles = listOf(...) }`. Empty by default: nothing is converted.
        project.tasks.register("morphoPrecompileLayouts", PrecompileLayoutsTask::class.java, org.gradle.api.Action<PrecompileLayoutsTask> {
            group = "morpho"
            description = "Converts the explicitly listed layout files to MRPH binary"
            inputFiles.from(project.provider { extension.precompileFiles.map { project.file(it) } })
            outputDir.set(project.layout.dir(project.provider {
                File(extension.precompileOutputDir ?: "${project.layout.buildDirectory.get().asFile}/morpho/precompiled")
            }))
        })

        // Android wiring lives in its own method so projects without AGP never load its classes.
        var wired = false
        val wire = org.gradle.api.Action<org.gradle.api.Plugin<*>> {
            if (!wired) { wired = true; AndroidWiring.wire(project, extension) }
        }
        project.plugins.withId("com.android.application", wire)
        project.plugins.withId("com.android.library", wire)
    }
}

@CacheableTask
abstract class GenerateMorphoResourcesTask : DefaultTask() {
    @get:Input
    abstract val packageName: Property<String>

    /** The app's merged `R.txt` (project, libraries and their dependencies). It is the only source of the table. */
    @get:org.gradle.api.tasks.InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val rTxtFiles: org.gradle.api.file.ConfigurableFileCollection

    /** The compile SDK's `data/res/values/public-final.xml`: the public framework resources and their ids. */
    @get:Optional
    @get:org.gradle.api.tasks.InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val androidPublicXml: org.gradle.api.file.RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val pkg = packageName.get()
        require(ResourceTableGenerator.isQualifiedName(pkg)) { "Invalid Morpho packageName: $pkg" }
        val files = rTxtFiles.files.filter { it.isFile }.sortedBy { it.path }
        if (files.isEmpty()) logger.warn("Morpho: no R.txt found, the resource table will be empty")
        val table = ResourceTableGenerator.addAndroid(
            ResourceTableGenerator.scan(files) { msg -> logger.warn(msg) },
            androidPublicXml.orNull?.asFile,
        )
        if (androidPublicXml.orNull == null) logger.warn("Morpho: compile SDK public-final.xml not found, @android: uses the built-in ids")
        val outFile = File(outputDir.asFile.get(), "${pkg.replace('.', '/')}/MorphoResources.kt")
        outFile.parentFile.mkdirs()
        outFile.writeText(ResourceTableGenerator.render(pkg, table))
        logger.lifecycle("Morpho: generated ${table.values.sumOf { it.size }} resource entries from R.txt")
    }
}

abstract class PrecompileLayoutsTask : DefaultTask() {
    @get:org.gradle.api.tasks.InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val inputFiles: org.gradle.api.file.ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val files = inputFiles.files.sortedBy { it.path }
        if (files.isEmpty()) {
            logger.lifecycle("Morpho: precompileFiles is empty, nothing converted")
            return
        }
        val written = LayoutPrecompiler.convert(files, outputDir.asFile.get())
        logger.lifecycle("Morpho: precompiled ${written.size} layout(s) to ${outputDir.asFile.get()}")
    }
}

open class MorphoPluginExtension {
    /** Layout files (paths relative to the project) that `morphoPrecompileLayouts` converts. Nothing else is touched. */
    var precompileFiles: List<String> = emptyList()
    var precompileOutputDir: String? = null
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var outputDir: String? = null
    var packageName: String? = null
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var layoutDir: String? = null
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var enablePreprocessing: Boolean = true
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var enableValidation: Boolean = true
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var minSdk: Int = 24
}

package com.morpho.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.io.File

class MorphoGradlePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("morpho", MorphoPluginExtension::class.java)
        // Converts the files listed in `morpho { precompileFiles = ... }`, or, when that list is empty,
        // every layout under src/main/assets and src/main/res/layout. Listed files must convert (the
        // build fails naming the bad one); discovered files that do not convert are a warning, because
        // the text layout they came from still loads.
        registerPrecompileTask(
            project,
            "morphoPrecompileLayouts",
            extension,
            project.layout.dir(project.provider {
                File(extension.precompileOutputDir ?: "${project.layout.buildDirectory.get().asFile}/morpho/precompiled")
            }),
            "Converts layouts to MRPH binary (the listed files, or every layout in the conventional folders)",
            strictWhenListed = true,
        )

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
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val rTxtFiles: ConfigurableFileCollection

    /** The compile SDK's `data/res/values/public-final.xml`: the public framework resources and their ids. */
    @get:Optional
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val androidPublicXml: org.gradle.api.file.RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val pkg = packageName.get()
        if (!ResourceTableGenerator.isQualifiedName(pkg)) throw com.morpho.core.error.MorphoConfigException("Invalid Morpho packageName: $pkg")
        val files = rTxtFiles.files.filter { it.isFile }.sortedBy { it.path }
        if (files.isEmpty()) logger.warn("Morpho: no R.txt found, the resource table will be empty")
        val table = ResourceTableGenerator.addAndroid(
            ResourceTableGenerator.scan(files) { msg -> logger.warn(msg) },
            androidPublicXml.orNull?.asFile,
        ) { msg -> logger.warn(msg) }
        if (androidPublicXml.orNull == null) logger.warn("Morpho: compile SDK public-final.xml not found, @android: uses the built-in ids")
        val outFile = File(outputDir.asFile.get(), "${pkg.replace('.', '/')}/MorphoResources.kt")
        outFile.parentFile.mkdirs()
        outFile.writeText(ResourceTableGenerator.render(pkg, table))
        logger.lifecycle("Morpho: generated ${table.values.sumOf { it.size }} resource entries from R.txt")
    }
}

@CacheableTask
abstract class PrecompileLayoutsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val inputFiles: ConfigurableFileCollection

    /** True when the files were named by the build, so a failure is an error; false for discovered files. */
    @get:Input
    abstract val strict: Property<Boolean>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val files = inputFiles.files.sortedBy { it.path }
        if (files.isEmpty()) {
            logger.lifecycle("Morpho: no layouts to precompile")
            return
        }
        val written = LayoutPrecompiler.convert(files, outputDir.asFile.get(), strict.getOrElse(true)) { msg -> logger.warn(msg) }
        logger.lifecycle("Morpho: precompiled ${written.size} of ${files.size} layout(s) to ${outputDir.asFile.get()}")
    }
}

open class MorphoPluginExtension {
    /** Layout files (paths relative to the project) that `morphoPrecompileLayouts` converts. Nothing else is touched. */
    var precompileFiles: List<String> = emptyList()
    var precompileOutputDir: String? = null
    var packageName: String? = null
}

/**
 * The one place a layout-precompile task is configured. Two of them exist per Android module (the named one and
 * the per-variant one that feeds the variant's assets), and they differ only in output directory and strictness.
 */
internal fun registerPrecompileTask(
    project: Project,
    name: String,
    extension: MorphoPluginExtension,
    outDir: org.gradle.api.provider.Provider<org.gradle.api.file.Directory>,
    taskDescription: String,
    strictWhenListed: Boolean,
): org.gradle.api.tasks.TaskProvider<PrecompileLayoutsTask> =
    project.tasks.register(
        name,
        PrecompileLayoutsTask::class.java,
        org.gradle.api.Action<PrecompileLayoutsTask> {
            group = "morpho"
            description = taskDescription
            inputFiles.from(project.provider { LayoutDiscovery.layouts(project, extension) })
            strict.set(project.provider { strictWhenListed && extension.precompileFiles.isNotEmpty() })
            outputDir.set(outDir)
        },
    )

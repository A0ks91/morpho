package com.morpho.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import java.io.File

class MorphoGradlePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("morpho", MorphoPluginExtension::class.java)
        val ace = project.extensions.findByType(
            com.android.build.api.variant.AndroidComponentsExtension::class.java
        )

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

        ace?.onVariants { variant ->
            val outputDir = project.layout.buildDirectory.dir("generated/morpho/${variant.name}")
            val genTask = project.tasks.register(
                "morphoGenerate${variant.name.replaceFirstChar { it.uppercase() }}Resources",
                GenerateMorphoResourcesTask::class.java,
                object : org.gradle.api.Action<GenerateMorphoResourcesTask> {
                    override fun execute(task: GenerateMorphoResourcesTask) {
                        task.packageName.set(
                            project.providers.provider {
                                extension.packageName ?: "com.morpho.generated"
                            }
                        )
                        task.rPackageName.set(
                            project.providers.provider {
                                extension.rPackageName ?: variant.namespace.orNull ?: "com.morpho"
                            }
                        )
                        task.resDir.set(
                            project.layout.dir(project.providers.provider {
                                File(extension.resDir ?: "${project.projectDir}/src/main/res/values")
                            })
                        )
                        task.outputDir.set(outputDir)
                    }
                }
            )

            // Register generated source directory (IDE-visible after sync)
            variant.sources.java?.let { src ->
                src.addGeneratedSourceDirectory(genTask) { it.outputDir }
            }
            variant.sources.kotlin?.let { src ->
                src.addGeneratedSourceDirectory(genTask) { it.outputDir }
            }
        }
    }
}

@CacheableTask
abstract class GenerateMorphoResourcesTask : DefaultTask() {
    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val rPackageName: Property<String>

    /** The `res/values` directory. Tracked as a real input so edits regenerate the table. */
    @get:Optional
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val resDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val pkg = packageName.get()
        val rPkg = rPackageName.get()
        require(ResourceTableGenerator.isQualifiedName(pkg)) { "Invalid Morpho packageName: $pkg" }
        require(ResourceTableGenerator.isQualifiedName(rPkg)) { "Invalid Morpho rPackageName: $rPkg" }
        val dir = resDir.orNull?.asFile
        val files = dir?.takeIf { it.isDirectory }
            ?.listFiles { f -> f.isFile && f.name.endsWith(".xml") }?.sortedBy { it.name }.orEmpty()
        val scan = ResourceTableGenerator.scan(files) { msg -> logger.warn(msg) }
        val outFile = File(outputDir.asFile.get(), "${pkg.replace('.', '/')}/MorphoResources.kt")
        outFile.parentFile.mkdirs()
        outFile.writeText(ResourceTableGenerator.render(pkg, rPkg, scan))
        logger.lifecycle("Morpho: generated ${scan.values.sumOf { it.size }} resource entries")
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
    var resDir: String? = null
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var outputDir: String? = null
    var packageName: String? = null
    var rPackageName: String? = null
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var layoutDir: String? = null
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var enablePreprocessing: Boolean = true
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var enableValidation: Boolean = true
    @Deprecated("Not used by the plugin; setting it has no effect and it will be removed.")
    var minSdk: Int = 24
}

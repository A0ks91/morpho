package com.morpho.gradle

import org.gradle.api.Project
import java.io.File

/** Holds every reference to AGP classes, so projects without the Android plugin never load them. */
internal object AndroidWiring {
    fun wire(project: Project, extension: MorphoPluginExtension) {
        val ace = project.extensions.findByType(
            com.android.build.api.variant.AndroidComponentsExtension::class.java
        )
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
                        // The merged runtime symbol list of the variant lists the app and every library resource.
                        task.rTxtFiles.from(
                            project.fileTree(
                                project.layout.buildDirectory.get().asFile.resolve("intermediates/runtime_symbol_list/${variant.name}")
                            ).also { tree -> tree.include("**/R.txt") }
                        )
                        task.dependsOn(
                            project.tasks.matching { t ->
                                t.name == "process${variant.name.replaceFirstChar { c -> c.uppercase() }}Resources"
                            }
                        )
                        // android.jar sits in platforms/android-NN; the framework ids are in its data/res/values.
                        task.androidPublicXml.set(
                            ace.sdkComponents.bootClasspath.map { files ->
                                val jar = files.map { it.asFile }.firstOrNull { it.name == "android.jar" }
                                val xml = jar?.parentFile?.resolve("data/res/values/public-final.xml")
                                project.layout.file(project.provider { xml?.takeIf { it.isFile } }).get()
                            }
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

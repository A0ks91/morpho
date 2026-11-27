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

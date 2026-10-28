package com.morpho.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.work.InputChanges
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class MorphoGradlePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("morpho", MorphoPluginExtension::class.java)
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
                            project.providers.provider {
                                extension.resDir ?: "${project.projectDir}/src/main/res/values"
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

abstract class GenerateMorphoResourcesTask : DefaultTask() {
    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val rPackageName: Property<String>

    @get:Input
    abstract val resDir: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate(inputs: InputChanges) {
        val pkg = packageName.get()
        val rPkg = rPackageName.get()
        val dir = File(resDir.get())

        val colors = mutableListOf<ColorEntry>()
        val strings = mutableListOf<StringEntry>()
        val styles = mutableListOf<StyleEntry>()
        val dimens = mutableListOf<DimenEntry>()
        val integers = mutableListOf<IntegerEntry>()
        val bools = mutableListOf<BoolEntry>()

        if (dir.exists() && dir.isDirectory) {
            val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
            dir.listFiles { f -> f.name.endsWith(".xml") }?.forEach { file ->
                try {
                    val doc = factory.newDocumentBuilder().parse(file)
                    doc.documentElement?.let { root ->
                        if (root.tagName != "resources") return@let
                        for (i in 0 until root.childNodes.length) {
                            val node = root.childNodes.item(i)
                            if (node.nodeType != Node.ELEMENT_NODE) continue
                            val el = node as Element
                            val name = el.getAttribute("name") ?: continue
                            when (el.tagName) {
                                "color" -> colors.add(ColorEntry(name, el.textContent.trim()))
                                "string" -> strings.add(StringEntry(name, el.textContent.trim()))
                                "style" -> {
                                    val parent = el.getAttribute("parent").ifEmpty { null }
                                    val items = mutableListOf<Pair<String, String>>()
                                    for (j in 0 until el.childNodes.length) {
                                        val child = el.childNodes.item(j)
                                        if (child.nodeType == Node.ELEMENT_NODE)
                                            items.add((child as Element).tagName to child.textContent.trim())
                                    }
                                    styles.add(StyleEntry(name, parent, items))
                                }
                                "dimen" -> dimens.add(DimenEntry(name, el.textContent.trim()))
                                "integer" -> integers.add(IntegerEntry(name, el.textContent.trim()))
                                "bool" -> bools.add(BoolEntry(name, el.textContent.trim()))
                            }
                        }
                    }
                } catch (e: Exception) {
                    logger.warn("Failed to parse resource file: ${file.name}", e)
                }
            }
        }

        val code = buildString {
            appendLine("package $pkg")
            appendLine()
            appendLine("import $rPkg.R")
            appendLine("import com.morpho.core.resource.ResourcesBridge")
            appendLine("import com.morpho.core.resource.ResourcesTypes")
            appendLine()
            appendLine("object MorphoResources : ResourcesBridge {")
            appendLine()
            appendLine("    override fun getResId(type: ResourcesTypes, name: String): Int = when (type) {")
            if (colors.isNotEmpty()) {
                appendLine("        ResourcesTypes.COLOR -> when (name) {")
                for (c in colors) appendLine("            \"${c.name}\" -> R.color.${c.name}")
                appendLine("            else -> 0")
                appendLine("        }")
            }
            if (strings.isNotEmpty()) {
                appendLine("        ResourcesTypes.STRING -> when (name) {")
                for (s in strings) appendLine("            \"${s.name}\" -> R.string.${s.name}")
                appendLine("            else -> 0")
                appendLine("        }")
            }
            if (dimens.isNotEmpty()) {
                appendLine("        ResourcesTypes.DIMEN -> when (name) {")
                for (d in dimens) appendLine("            \"${d.name}\" -> R.dimen.${d.name}")
                appendLine("            else -> 0")
                appendLine("        }")
            }
            if (integers.isNotEmpty()) {
                appendLine("        ResourcesTypes.INTEGER -> when (name) {")
                for (i in integers) appendLine("            \"${i.name}\" -> R.integer.${i.name}")
                appendLine("            else -> 0")
                appendLine("        }")
            }
            if (bools.isNotEmpty()) {
                appendLine("        ResourcesTypes.BOOL -> when (name) {")
                for (b in bools) appendLine("            \"${b.name}\" -> R.bool.${b.name}")
                appendLine("            else -> 0")
                appendLine("        }")
            }
            if (styles.isNotEmpty()) {
                appendLine("        ResourcesTypes.STYLE -> when (name) {")
                for (st in styles)
                    appendLine("            \"${st.name}\" -> R.style.${st.name.replace('.', '_')}")
                appendLine("            else -> 0")
                appendLine("        }")
            }
            appendLine("        else -> 0")
            appendLine("    }")
            appendLine("}")
        }

        val outFile = File(outputDir.asFile.get(), "${pkg.replace('.', '/')}/MorphoResources.kt")
        outFile.parentFile.mkdirs()
        outFile.writeText(code)
        logger.lifecycle("Morpho: Generated resources at $outFile (${colors.size + strings.size + styles.size + dimens.size + integers.size + bools.size} entries)")
    }
}

data class ColorEntry(val name: String, val value: String)
data class StringEntry(val name: String, val value: String)
data class StyleEntry(val name: String, val parent: String?, val items: List<Pair<String, String>>)
data class DimenEntry(val name: String, val value: String)
data class IntegerEntry(val name: String, val value: String)
data class BoolEntry(val name: String, val value: String)

open class MorphoPluginExtension {
    var resDir: String? = null
    var outputDir: String? = null
    var packageName: String? = null
    var rPackageName: String? = null
    var layoutDir: String? = null
    var enablePreprocessing: Boolean = true
    var enableValidation: Boolean = true
    var minSdk: Int = 24
}

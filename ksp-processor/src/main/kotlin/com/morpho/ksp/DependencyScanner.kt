package com.morpho.ksp

import java.io.File
import java.util.zip.ZipFile

/**
 * Finds Morpho annotations inside dependency artifacts.
 *
 * A third-party view library ships compiled classes, so its annotations are only reachable by
 * reading those class files: KSP's symbol queries see the module being compiled, not the jars on
 * its classpath. This walks the artifacts once, keeps only classes that carry a Morpho annotation,
 * and caches the result per artifact so an incremental build does not rescan anything that has
 * not changed.
 */
public object DependencyScanner {
    /** One attribute discovered on a dependency view. */
    public data class DiscoveredAttribute(
        val name: String,
        val type: String,
        val setter: String?,
        val setterDescriptor: String?,
    )

    /** One view type discovered in a dependency. */
    public data class DiscoveredType(
        val type: String,
        val className: String,
        val priority: Int,
        val attributes: List<DiscoveredAttribute>,
    )

    /**
     * Scans [artifacts] (jars, aars, or directories of class files) and returns the view types
     * they declare, sorted by type name so the generated output is deterministic. Results are
     * cached in [cacheFile], keyed by artifact path, size and modification time.
     */
    public fun scan(
        artifacts: List<File>,
        cacheFile: File? = null,
    ): List<DiscoveredType> {
        val cache = Cache.read(cacheFile)
        val found = ArrayList<DiscoveredType>()
        for (artifact in artifacts) {
            if (!artifact.exists()) continue
            val key = "${artifact.absolutePath}:${artifact.length()}:${artifact.lastModified()}"
            val cached = cache.get(key)
            if (cached != null) {
                found.addAll(cached)
                continue
            }
            val discovered = scanArtifact(artifact)
            cache.put(key, discovered)
            found.addAll(discovered)
        }
        cache.write(cacheFile)
        return found.distinctBy { it.type }.sortedBy { it.type }
    }

    private fun scanArtifact(artifact: File): List<DiscoveredType> {
        if (artifact.isDirectory) {
            return artifact
                .walkTopDown()
                .filter { it.isFile && it.extension == "class" }
                .mapNotNull { read(it.readBytes()) }
                .toList()
        }
        if (artifact.extension != "jar" && artifact.extension != "aar") return emptyList()
        val out = ArrayList<DiscoveredType>()
        ZipFile(artifact).use { zip ->
            val entries = zip.entries().toList()
            // An AAR carries its classes in classes.jar, so scan that jar's entries as well.
            val nested = entries.firstOrNull { it.name == "classes.jar" }
            if (nested != null) {
                val tmp = File.createTempFile("morpho-aar-", ".jar")
                try {
                    zip.getInputStream(nested).use { input -> tmp.outputStream().use { input.copyTo(it) } }
                    ZipFile(tmp).use { inner -> collect(inner, out) }
                } finally {
                    tmp.delete()
                }
            }
            collect(zip, out)
        }
        return out
    }

    private fun collect(
        zip: ZipFile,
        out: MutableList<DiscoveredType>,
    ) {
        for (entry in zip.entries()) {
            if (!entry.name.endsWith(".class")) continue
            if (entry.name.endsWith("module-info.class")) continue
            val bytes = zip.getInputStream(entry).use { it.readBytes() }
            read(bytes)?.let { out.add(it) }
        }
    }

    /** Reads one class file into a discovered type, or null when it declares nothing of ours. */
    fun read(bytes: ByteArray): DiscoveredType? {
        val info = ClassFileAnnotations.parseWithMethods(bytes) ?: return null
        val view = info.annotation(ClassFileAnnotations.VIEW) ?: return null
        val type = (view["type"] as? String)?.takeIf { it.isNotBlank() } ?: info.name.substringAfterLast('/')
        val priority = (view["priority"] as? Int) ?: 0
        val attributes =
            info.methods.mapNotNull { method ->
                val attr = method.annotations[ClassFileAnnotations.ATTR] ?: return@mapNotNull null
                // The annotation's value is the attribute name; the annotated member is its setter.
                val name = (attr["value"] as? String)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                DiscoveredAttribute(
                    name = name,
                    type = (attr["type"] as? String) ?: "STRING",
                    setter = method.name,
                    setterDescriptor = method.descriptor,
                )
            }
        return DiscoveredType(type, info.name.replace('/', '.'), priority, attributes)
    }

    /** One cached scan per artifact, invalidated when the artifact changes on disk. */
    private class Cache(
        private val entries: MutableMap<String, MutableList<DiscoveredType>>,
        private val file: File?,
    ) {
        fun get(key: String): List<DiscoveredType>? = entries[key]

        fun put(
            key: String,
            value: List<DiscoveredType>,
        ) {
            entries[key] = value.toMutableList()
        }

        fun write(target: File?) {
            if (target == null) return
            target.parentFile?.mkdirs()
            target.writeText(
                buildString {
                    for ((key, types) in entries) {
                        for (t in types) {
                            append(key).append('\t')
                            append(t.type).append('\t')
                            append(t.className).append('\t')
                            append(t.priority).append('\t')
                            append(t.attributes.joinToString(",") { "${it.name}=${it.type}@${it.setter}@${it.setterDescriptor}" })
                            append('\n')
                        }
                    }
                },
            )
        }

        companion object {
            fun read(file: File?): Cache {
                if (file == null || !file.isFile) return Cache(LinkedHashMap(), file)
                val entries = LinkedHashMap<String, MutableList<DiscoveredType>>()
                for (line in file.readLines()) {
                    val parts = line.split('\t')
                    if (parts.size < 5) continue
                    val attributes =
                        parts[4].split(',').filter { it.isNotBlank() }.map { spec ->
                            val name = spec.substringBefore('=')
                            val rest = spec.substringAfter('=', "STRING")
                            val type = rest.substringBefore('@')
                            // name=TYPE@setter@descriptor: the descriptor is what says which type the
                            // setter takes, so a cached artifact still generates its typed setters.
                            val tail = rest.substringAfter('@', "")
                            val setter = tail.substringBefore('@').takeIf { it.isNotEmpty() && it != "null" }
                            val descriptor = tail.substringAfter('@', "").takeIf { it.isNotEmpty() }
                            DiscoveredAttribute(name, type, setter, descriptor)
                        }
                    entries.getOrPut(parts[0]) { mutableListOf() } +=
                        DiscoveredType(parts[1], parts[2], parts[3].toIntOrNull() ?: 0, attributes)
                }
                return Cache(entries, file)
            }
        }
    }
}

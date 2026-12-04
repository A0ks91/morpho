package com.morpho.core.state

import java.io.File

/**
 * Hierarchical, versioned state on top of [SealedStateStore]: a scope is a developer-declared
 * dotted identity such as `activity.main.page.home.area.feed`, and each scope holds any number of
 * independent files. Every (scope, file) pair is its own [SealedStateStore] name, so each file is
 * versioned, sealed, and rollback-able on its own.
 *
 * Isolation runs both ways: saving, rolling back, or clearing a file inside a view scope never
 * touches the page above it or a sibling view, and a page-level clear removes only the page's own
 * files, never the areas or views nested under it.
 *
 * Scope segments may contain letters, digits, and underscores; file names may also contain
 * hyphens. Anything else is rejected, which also keeps a scope from escaping its directory.
 */
public class ScopedStateStore(
    private val root: File,
    maxGenerations: Int = 3,
) {
    private val store = SealedStateStore(root, maxGenerations)

    /** Saves [bytes] as the next generation of [file] inside [scope]. See [SealedStateStore.save]. */
    public fun save(
        scope: String,
        file: String,
        bytes: ByteArray,
    ): Int = store.save(name(scope, file), bytes)

    /**
     * Saves [bytes] and runs [apply] on them, restoring the previous generation of this one file
     * when [apply] throws. Other files in the same scope are untouched.
     */
    public fun applyOrRollback(
        scope: String,
        file: String,
        bytes: ByteArray,
        apply: (ByteArray) -> Unit,
    ): Int = store.applyOrRollback(name(scope, file), bytes, apply)

    /** The newest verified bytes for [file] inside [scope], or null. */
    public fun lastGood(
        scope: String,
        file: String,
    ): ByteArray? = store.lastGood(name(scope, file))

    /**
     * Drops the newest good generation of this one file and points it back at the previous one.
     * Returns the generation that is good after the rollback, or -1 when none is left.
     */
    public fun rollback(
        scope: String,
        file: String,
    ): Int = store.rollback(name(scope, file))

    /**
     * Rolls back every file saved directly inside [scope], one generation each, and returns each
     * file's result as [rollback] reports it. Scopes nested under [scope] are not touched: a
     * page-level rollback never disturbs the areas or views under it, matching the rule that an
     * operation on a scope reaches only that scope's own files, in both directions.
     */
    public fun rollbackScope(scope: String): Map<String, Int> = files(scope).associateWith { store.rollback(name(scope, it)) }

    /** True when [file] inside [scope] has a generation whose seal verifies. */
    public fun verify(
        scope: String,
        file: String,
    ): Boolean = store.verify(name(scope, file))

    /** What is on disk for [file] inside [scope], newest first. */
    public fun generations(
        scope: String,
        file: String,
    ): List<SealedStateStore.Generation> = store.generations(name(scope, file))

    /** Forgets everything saved for [file] inside [scope]; the rest of the scope is untouched. */
    public fun clear(
        scope: String,
        file: String,
    ): Boolean = store.clear(name(scope, file))

    /**
     * Forgets every file saved directly inside [scope]. Scopes nested under it keep their files:
     * clearing a page never clears its areas or views.
     */
    public fun clearScope(scope: String): Boolean {
        val dir = File(root, pathOf(scope))
        if (!dir.isDirectory) return true
        var gone = true
        for (child in dir.listFiles().orEmpty()) {
            if (child.isDirectory && child.name.startsWith(FILE_PREFIX)) {
                gone = child.deleteRecursively() && gone
            }
        }
        return gone
    }

    /** The names of the files saved directly inside [scope], sorted. */
    public fun files(scope: String): List<String> {
        val dir = File(root, pathOf(scope))
        return dir.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith(FILE_PREFIX) }
            ?.map { it.name.removePrefix(FILE_PREFIX) }
            ?.sorted() ?: emptyList()
    }

    /** The full dotted names of the scopes nested directly under [scope], sorted. */
    public fun scopes(scope: String): List<String> {
        val dir = File(root, pathOf(scope))
        return dir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(FILE_PREFIX) }
            ?.map { if (scope.isEmpty()) it.name else "$scope.${it.name}" }
            ?.sorted() ?: emptyList()
    }

    private fun name(
        scope: String,
        file: String,
    ): String {
        require(scope.isNotEmpty()) { "A file always belongs to a scope" }
        require(file.matches(FILE_PATTERN)) { "A file name may use letters, digits, underscores, and hyphens only: $file" }
        return pathOf(scope) + "/" + FILE_PREFIX + file
    }

    private fun pathOf(scope: String): String {
        if (scope.isEmpty()) return ""
        val segments = scope.split('.')
        for (segment in segments) {
            require(segment.matches(SEGMENT_PATTERN)) { "A scope segment may use letters, digits, and underscores only: $scope" }
        }
        return segments.joinToString("/")
    }

    private companion object {
        const val FILE_PREFIX = "file--"
        val SEGMENT_PATTERN = Regex("[A-Za-z0-9_]+")
        val FILE_PATTERN = Regex("[A-Za-z0-9_-]+")
    }
}

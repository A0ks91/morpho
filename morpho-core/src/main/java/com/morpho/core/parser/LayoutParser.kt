package com.morpho.core.parser

import com.morpho.core.concurrent.DefaultMorphoDispatchers
import com.morpho.core.concurrent.MorphoDispatchers
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Interface for parsing raw layout source into a LayoutNode tree.
 */
@com.morpho.annot.MorphoInternalApi public interface LayoutParser {
    /**
     * Parses the given [InputStream] into a [LayoutNode].
     * @throws Exception if parsing fails or schema validation fails.
     */
    public fun parse(inputStream: InputStream): LayoutNode
}

/**
 * Async extension for parsing on background dispatcher.
 * Use for large layouts (>100 nodes) to avoid blocking UI thread.
 */
@com.morpho.annot.MorphoInternalApi public suspend fun LayoutParser.parseAsync(
    inputStream: InputStream,
    dispatchers: MorphoDispatchers = DefaultMorphoDispatchers
): LayoutNode =
    withContext(dispatchers.default) {
        parse(inputStream)
    }

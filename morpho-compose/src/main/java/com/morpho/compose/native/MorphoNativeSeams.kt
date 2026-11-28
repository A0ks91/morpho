package com.morpho.compose.nativeui

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.MoshiStreamingParser

/** Turns layout JSON (`{"root":{...}}`) into a [LayoutNode]. Replace it to add a cache, another format or a test double. */
public fun interface NativeLayoutParser {
    public fun parse(json: String): LayoutNode
}

/** Maps a [LayoutNode] to the [NativeSpec] the renderer draws. Replace it to change how a node type is drawn or to add one. */
public fun interface NativeSpecMapper {
    public fun map(node: LayoutNode): NativeSpec
}

/** The defaults: the streaming Moshi parser and [NativeMapper]. */
public object NativeDefaults {
    public val parser: NativeLayoutParser =
        NativeLayoutParser { json -> MoshiStreamingParser().parse(json.byteInputStream()) }

    public val mapper: NativeSpecMapper = NativeSpecMapper { node -> NativeMapper.map(node) }
}

/** The parser [MorphoNative] uses for JSON input. Provide another one with CompositionLocalProvider around it. */
public val LocalNativeLayoutParser: ProvidableCompositionLocal<NativeLayoutParser> =
    compositionLocalOf { NativeDefaults.parser }

/** The mapper [MorphoNative] uses for layout nodes, including list item templates. Provide another one with CompositionLocalProvider. */
public val LocalNativeSpecMapper: ProvidableCompositionLocal<NativeSpecMapper> =
    compositionLocalOf { NativeDefaults.mapper }

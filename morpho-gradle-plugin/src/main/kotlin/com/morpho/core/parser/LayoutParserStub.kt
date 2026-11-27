package com.morpho.core.parser

import java.io.InputStream

/** Build-time stand-in for the runtime's LayoutParser (which pulls in coroutines); same contract. */
internal interface LayoutParser {
    fun parse(inputStream: InputStream): LayoutNode
}

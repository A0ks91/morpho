package com.morpho.compose.nativeui

import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Absolute left/right plus logical start/end padding; start/end flip in RTL. */
internal fun Modifier.insets(i: NativeSpec.Insets): Modifier =
    this.absolutePadding(i.left.dp, i.top.dp, i.right.dp, i.bottom.dp).padding(start = i.start.dp, end = i.end.dp)

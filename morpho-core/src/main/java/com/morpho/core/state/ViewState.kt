package com.morpho.core.state

import java.io.Serializable

/**
 * Base interface for a serializable snapshot of a view's state.
 */
public interface ViewState : Serializable

public data class TextState(
    val text: String,
) : ViewState

public data class CheckState(
    val isChecked: Boolean,
) : ViewState

public data class ScrollState(
    val scrollX: Int,
    val scrollY: Int,
) : ViewState

public data class ProgressState(
    val progress: Int,
) : ViewState

/**
 * A spanned text snapshot: the plain text plus the parcel bytes the platform's own
 * TextUtils.CHAR_SEQUENCE_CREATOR reads back, so styling survives. The plain text is the
 * fallback when the parcel cannot be read. Not a data class: a data class compares the parcel
 * bytes by reference.
 */
public class SpannedState(
    public val text: String,
    public val parcel: ByteArray,
) : ViewState

/** An image that came from a resource: only the id is kept, which costs one int. */
public data class ImageResState(
    val resId: Int,
) : ViewState

/** An image kept as raw ARGB pixels, only ever written behind an explicit opt-in with a size cap. */
public class ImageBitmapState(
    public val width: Int,
    public val height: Int,
    public val argb: ByteArray,
) : ViewState

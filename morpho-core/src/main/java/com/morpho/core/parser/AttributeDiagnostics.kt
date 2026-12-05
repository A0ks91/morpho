package com.morpho.core.parser

import com.morpho.core.error.ErrorContext
import com.morpho.core.error.MorphoException

/** One attribute name a layout used that no catalog knows, and where it was used. */
public class UnknownAttribute(
    public val attribute: String,
    public val nodeType: String,
    /** `root/LinearLayout[0]/TextView[2]`: the path from the layout root to the node. */
    public val nodePath: String,
)

/**
 * What happens to an attribute name that no catalog knows, such as a name a server-supplied layout
 * invented. The node builds without that attribute, and the name is reported here instead of being
 * given an id at runtime, so a name can never take an id another name already owns.
 *
 * Set [handler] to receive the report. Leave [strict] false and the layout still loads; set it true
 * and the first unknown name fails the compile with [MorphoException.Code.UNKNOWN_ATTRIBUTE].
 */
public object AttributeDiagnostics {
    /** Receives every unknown attribute name of a compile. */
    public fun interface Handler {
        public fun onUnknownAttribute(unknown: UnknownAttribute)
    }

    @Volatile
    public var handler: Handler? = null

    /** When true, an unknown attribute name fails the compile instead of only being reported. */
    @Volatile
    public var strict: Boolean = false

    /** True when a report would go anywhere, so the compiler can skip building node paths. */
    internal val active: Boolean get() = handler != null || strict

    internal fun report(
        attribute: String,
        nodeType: String,
        nodePath: String,
    ) {
        handler?.onUnknownAttribute(UnknownAttribute(attribute, nodeType, nodePath))
        if (strict) {
            throw MorphoException(
                MorphoException.Code.UNKNOWN_ATTRIBUTE,
                "Unknown attribute \"$attribute\" on $nodeType at $nodePath",
                null,
                ErrorContext(viewType = nodeType, attribute = attribute),
            )
        }
    }

    /** Forgets the handler and turns strict mode off; used by tests. */
    public fun clear() {
        handler = null
        strict = false
    }
}

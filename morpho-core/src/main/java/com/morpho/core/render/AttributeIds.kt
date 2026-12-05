package com.morpho.core.render

import com.morpho.core.error.ErrorContext
import com.morpho.core.error.MorphoException

/**
 * Resolves an attribute name to its id at runtime for the few surfaces that take a name from the
 * app: a custom view's spec, a binding path and the view model's named values.
 *
 * There is no allocation here. A name is either a built-in attribute or one the build assigned an id
 * through the committed catalog, so the id is the same one generated code and layouts hold. A name
 * nobody declared is refused with the attribute, the surface and the declaration to add, because an
 * id invented at runtime could differ from the one the build gave the same name.
 */
public object AttributeIds {
    /**
     * The id for [name], or a failure naming [surface].
     *
     * @throws MorphoException with [MorphoException.Code.UNKNOWN_ATTRIBUTE] when no catalog knows the name.
     */
    public fun require(
        name: String,
        surface: String,
    ): Int {
        // fromString already checks the built-in table and then the ids the build seeded.
        val id = Attr.fromString(name)
        if (id != 0) return id
        throw MorphoException(
            MorphoException.Code.UNKNOWN_ATTRIBUTE,
            "$surface uses the attribute \"$name\", which no catalog declares. " +
                "Declare it with @MorphoAttr(\"$name\") on a class in the module the processor runs on, " +
                "build once, and commit the attribute catalog the build points at (morpho.attrIdsFile).",
            null,
            ErrorContext(attribute = name),
        )
    }
}

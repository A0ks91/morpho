package com.morpho.annot

/**
 * Marks code that is public only because Morpho's own modules need to share it. It is not part of the supported API and
 * can change in any release. Using it from app code is a compile error unless you opt in on purpose.
 */
@RequiresOptIn(level = RequiresOptIn.Level.ERROR, message = "This is internal to Morpho and can change without notice.")
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.CONSTRUCTOR,
    AnnotationTarget.TYPEALIAS,
    AnnotationTarget.FIELD,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.PROPERTY_SETTER,
)
@Retention(AnnotationRetention.BINARY)
public annotation class MorphoInternalApi

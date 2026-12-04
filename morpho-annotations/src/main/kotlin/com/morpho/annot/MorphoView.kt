package com.morpho.annot

/**
 * Marks a class as a Morpho view adapter, so a third-party view library can describe its own view
 * types and attributes without depending on Morpho at runtime.
 *
 * KSP reads this from the annotated library's class files and generates the registration code.
 * Retention is BINARY, which is Java's CLASS: the annotation has to survive into the class file of
 * a dependency, because that is the only place the processor can read it.
 *
 * @property type the view type string used in the layout's type field
 * @property priority adapter priority; higher is checked first when several claim a type
 * @property attrs attribute names this view handles, so code generation can be targeted
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
public annotation class MorphoView(
    val type: String,
    val priority: Int = 0,
    val attrs: Array<String> = [],
)

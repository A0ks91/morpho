package com.morpho.annot

/**
 * Annotation to declare view IDs used in layouts.
 * KSP will verify all @IdRef references exist.
 * 
 * Example:
 * ```kotlin
 * @IdRef("button_ok", "input_field")
 * class MyActivity : MorphoActivity()
 * ```
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class IdRef(val value: Array<String>)

/**
 * Annotation to declare layout files used by an activity.
 * Enables layout preloading at compile time.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class Layouts(val value: Array<String>)

/**
 * Annotation to mark a class as a layout preview provider.
 * Morpho will generate a preview at compile time.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.SOURCE)
annotation class LayoutPreview(
    val layout: String,
    val theme: String = ""
)
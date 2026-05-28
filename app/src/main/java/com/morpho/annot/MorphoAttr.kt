package com.morpho.annot

@Target(
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.FIELD,
    AnnotationTarget.CLASS
)
@Retention(AnnotationRetention.BINARY)
annotation class MorphoAttr(
    val value: String,
    val type: AttrType = AttrType.STRING
)

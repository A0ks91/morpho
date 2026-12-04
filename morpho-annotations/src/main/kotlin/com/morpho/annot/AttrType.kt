package com.morpho.annot

/**
 * The value type an attribute carries. Morpho uses it to convert a layout value once, at compile
 * time, instead of guessing at runtime.
 */
public enum class AttrType {
    STRING,
    INT,
    FLOAT,
    COLOR,
    DIMENSION,
    BOOLEAN,
}

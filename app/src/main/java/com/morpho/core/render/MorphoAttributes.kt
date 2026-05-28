package com.morpho.core.render

import java.util.concurrent.ConcurrentHashMap

@JvmInline
value class AttrKey(val id: Int)

@JvmInline
value class Dim(val px: Int) {
    companion object {
        const val MATCH_PARENT = -1
        const val WRAP_CONTENT = -2
        val ZERO = Dim(0)
    }
}

object Attr {
    // Common
    const val VISIBILITY = 1
    const val ALPHA = 2
    const val BACKGROUND = 3
    const val PADDING = 4
    const val PADDING_LEFT = 5
    const val PADDING_TOP = 6
    const val PADDING_RIGHT = 7
    const val PADDING_BOTTOM = 8
    const val ENABLED = 9
    const val CLICKABLE = 10

    // Text
    const val TEXT = 100
    const val TEXT_SIZE = 101
    const val TEXT_COLOR = 102
    const val TEXT_ALL_CAPS = 103
    const val HINT = 104

    // Image
    const val SCALE_TYPE = 200
    const val SRC = 201

    // Layout Specific
    const val ORIENTATION = 300
    const val GRAVITY = 301

    // Events
    const val ON_CLICK = 400
    const val ON_LONG_CLICK = 401
    const val ON_FOCUS_CHANGE = 402
    const val ON_TEXT_CHANGED = 403

    // Accessibility
    const val CONTENT_DESCRIPTION = 500
    const val NEXT_FOCUS_DOWN = 501
    const val NEXT_FOCUS_UP = 502

    // Transforms
    const val TRANSLATION_X = 600
    const val TRANSLATION_Y = 601
    const val TRANSLATION_Z = 602
    const val SCALE_X = 603
    const val SCALE_Y = 604
    const val ROTATION = 605
    const val ROTATION_X = 606
    const val ROTATION_Y = 607

    // Custom attrs start at 1000 (KSP-generated will use this range)
    const val CUSTOM_ATTR_START = 1000

    private val attrMap = hashMapOf(
        "visibility" to VISIBILITY,
        "alpha" to ALPHA,
        "background" to BACKGROUND,
        "padding" to PADDING,
        "paddingLeft" to PADDING_LEFT,
        "paddingTop" to PADDING_TOP,
        "paddingRight" to PADDING_RIGHT,
        "paddingBottom" to PADDING_BOTTOM,
        "enabled" to ENABLED,
        "clickable" to CLICKABLE,
        "text" to TEXT,
        "textSize" to TEXT_SIZE,
        "textColor" to TEXT_COLOR,
        "textAllCaps" to TEXT_ALL_CAPS,
        "hint" to HINT,
        "scaleType" to SCALE_TYPE,
        "src" to SRC,
        "orientation" to ORIENTATION,
        "gravity" to GRAVITY,
        "onClick" to ON_CLICK,
        "onLongClick" to ON_LONG_CLICK,
        "onFocusChange" to ON_FOCUS_CHANGE,
        "onTextChanged" to ON_TEXT_CHANGED,
        "contentDescription" to CONTENT_DESCRIPTION,
        "nextFocusDown" to NEXT_FOCUS_DOWN,
        "nextFocusUp" to NEXT_FOCUS_UP,
        "translationX" to TRANSLATION_X,
        "translationY" to TRANSLATION_Y,
        "translationZ" to TRANSLATION_Z,
        "scaleX" to SCALE_X,
        "scaleY" to SCALE_Y,
        "rotation" to ROTATION,
        "rotationX" to ROTATION_X,
        "rotationY" to ROTATION_Y
    )

    private val nameMap = hashMapOf(
        VISIBILITY to "visibility",
        ALPHA to "alpha",
        BACKGROUND to "background",
        PADDING to "padding",
        PADDING_LEFT to "paddingLeft",
        PADDING_TOP to "paddingTop",
        PADDING_RIGHT to "paddingRight",
        PADDING_BOTTOM to "paddingBottom",
        ENABLED to "enabled",
        CLICKABLE to "clickable",
        TEXT to "text",
        TEXT_SIZE to "textSize",
        TEXT_COLOR to "textColor",
        TEXT_ALL_CAPS to "textAllCaps",
        HINT to "hint",
        SCALE_TYPE to "scaleType",
        SRC to "src",
        ORIENTATION to "orientation",
        GRAVITY to "gravity",
        ON_CLICK to "onClick",
        ON_LONG_CLICK to "onLongClick",
        ON_FOCUS_CHANGE to "onFocusChange",
        ON_TEXT_CHANGED to "onTextChanged",
        CONTENT_DESCRIPTION to "contentDescription",
        NEXT_FOCUS_DOWN to "nextFocusDown",
        NEXT_FOCUS_UP to "nextFocusUp",
        TRANSLATION_X to "translationX",
        TRANSLATION_Y to "translationY",
        TRANSLATION_Z to "translationZ",
        SCALE_X to "scaleX",
        SCALE_Y to "scaleY",
        ROTATION to "rotation",
        ROTATION_X to "rotationX",
        ROTATION_Y to "rotationY"
    )

    private val customAttrMap = ConcurrentHashMap<String, Int>()
    private val idToName = ConcurrentHashMap<Int, String>()
    private var nextCustomId = CUSTOM_ATTR_START

    @JvmStatic
    fun fromString(key: String): Int = fromStringInline(key)

    @JvmStatic
    fun forName(name: String): Int = fromString(name)

    @JvmStatic
    fun registerCustomAttr(name: String): Int = customAttrMap.getOrPut(name) {
        val id = nextCustomId++
        idToName[id] = name
        id
    }

    @JvmStatic
    fun nameFor(id: Int): String? = nameMap[id] ?: idToName[id]

    @JvmStatic
    fun getName(id: Int): String? = nameFor(id)

    @JvmStatic
    fun getCustomAttrCount(): Int = customAttrMap.size

    @JvmStatic
    fun clearCustomAttrs() {
        customAttrMap.clear()
        idToName.clear()
        nextCustomId = CUSTOM_ATTR_START
    }

    @JvmStatic
    fun fromStringInline(key: String): Int {
        return when (key) {
            "visibility" -> VISIBILITY
            "alpha" -> ALPHA
            "background" -> BACKGROUND
            "padding" -> PADDING
            "paddingLeft" -> PADDING_LEFT
            "paddingTop" -> PADDING_TOP
            "paddingRight" -> PADDING_RIGHT
            "paddingBottom" -> PADDING_BOTTOM
            "enabled" -> ENABLED
            "clickable" -> CLICKABLE
            "text" -> TEXT
            "textSize" -> TEXT_SIZE
            "textColor" -> TEXT_COLOR
            "textAllCaps" -> TEXT_ALL_CAPS
            "hint" -> HINT
            "scaleType" -> SCALE_TYPE
            "src" -> SRC
            "orientation" -> ORIENTATION
            "gravity" -> GRAVITY
            "onClick" -> ON_CLICK
            "onLongClick" -> ON_LONG_CLICK
            "onFocusChange" -> ON_FOCUS_CHANGE
            "onTextChanged" -> ON_TEXT_CHANGED
            "contentDescription" -> CONTENT_DESCRIPTION
            "nextFocusDown" -> NEXT_FOCUS_DOWN
            "nextFocusUp" -> NEXT_FOCUS_UP
            "translationX" -> TRANSLATION_X
            "translationY" -> TRANSLATION_Y
            "translationZ" -> TRANSLATION_Z
            "scaleX" -> SCALE_X
            "scaleY" -> SCALE_Y
            "rotation" -> ROTATION
            "rotationX" -> ROTATION_X
            "rotationY" -> ROTATION_Y
            else -> customAttrMap[key] ?: 0
        }
    }
}

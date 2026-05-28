package com.morpho.core.resource

interface ResourcesBridge {
    fun getResId(type: ResourcesTypes, name: String): Int
}


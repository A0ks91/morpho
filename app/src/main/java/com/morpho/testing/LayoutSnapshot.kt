package com.morpho.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.inflate.ViewInflator
import java.io.ByteArrayInputStream

data class SnapshotResult(
    val bitmap: Bitmap,
    val view: View,
    val width: Int,
    val height: Int
)

object LayoutSnapshot {

    fun capture(
        blueprint: ViewBlueprint,
        width: Int = 1080,
        height: Int = 1920
    ): SnapshotResult {
        val inflater = ViewInflator(android.app.Application())
        val view = inflater.inflate(blueprint)
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        )
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val bitmap = Bitmap.createBitmap(view.measuredWidth, view.measuredHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        return SnapshotResult(bitmap, view, view.measuredWidth, view.measuredHeight)
    }

    fun captureFromJson(
        json: String,
        width: Int = 1080,
        height: Int = 1920
    ): SnapshotResult {
        val parser = MoshiStreamingParser()
        val compiler = BlueprintCompiler()
        val node = parser.parse(ByteArrayInputStream(json.toByteArray()))
        val blueprint = compiler.compile(node)
        return capture(blueprint, width, height)
    }

    fun diff(actual: Bitmap, expected: Bitmap): Float {
        if (actual.width != expected.width || actual.height != expected.height) return 1f
        val pixels1 = IntArray(actual.width * actual.height).also { actual.getPixels(it, 0, actual.width, 0, 0, actual.width, actual.height) }
        val pixels2 = IntArray(expected.width * expected.height).also { expected.getPixels(it, 0, expected.width, 0, 0, expected.width, expected.height) }
        var diffCount = 0
        for (i in pixels1.indices) {
            if (pixels1[i] != pixels2[i]) diffCount++
        }
        return diffCount.toFloat() / pixels1.size
    }
}

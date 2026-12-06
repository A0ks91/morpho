package com.morpho.view.adapter

import android.content.Context
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public fun guidelineAdapter(): SimpleViewAdapter<androidx.constraintlayout.widget.Guideline> =
    SimpleViewAdapter { c: Context -> androidx.constraintlayout.widget.Guideline(c) }

/** `Barrier`: `barrierDirection` (start, end, left, right, top, bottom) and `referencedIds` (comma-separated node ids). */
@com.morpho.annot.MorphoInternalApi public class BarrierAdapter : ViewAdapter<androidx.constraintlayout.widget.Barrier> {
    override fun createView(context: Context): androidx.constraintlayout.widget.Barrier = androidx.constraintlayout.widget.Barrier(context)

    override fun applyAttributes(
        view: androidx.constraintlayout.widget.Barrier,
        frame: ViewFrame,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, frame)
        frame.string(Attr.BARRIER_DIRECTION)?.let { name ->
            val d =
                when (name.trim().lowercase()) {
                    "left" -> androidx.constraintlayout.widget.Barrier.LEFT
                    "right" -> androidx.constraintlayout.widget.Barrier.RIGHT
                    "top" -> androidx.constraintlayout.widget.Barrier.TOP
                    "bottom" -> androidx.constraintlayout.widget.Barrier.BOTTOM
                    "start" -> androidx.constraintlayout.widget.Barrier.START
                    "end" -> androidx.constraintlayout.widget.Barrier.END
                    else -> null
                }
            if (d != null) view.type = d
        }
        frame.string(Attr.REFERENCED_IDS)?.let { list ->
            val ids =
                list
                    .split(
                        ',',
                    ).map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map {
                        com.morpho.core.inflate.ViewInflator
                            .stableViewId(it)
                    }
            view.referencedIds = ids.toIntArray()
        }
    }
}

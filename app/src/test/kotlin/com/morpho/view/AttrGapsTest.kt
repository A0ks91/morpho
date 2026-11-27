package com.morpho.view

import android.text.TextUtils
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.MoshiStreamingParser
import com.morpho.core.view.BuiltinAdapters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Attributes found missing by the adapter audit; each one is checked on the real view. */
@RunWith(RobolectricTestRunner::class)
class AttrGapsTest {
    private val ctx = ContextThemeWrapper(RuntimeEnvironment.getApplication(), com.google.android.material.R.style.Theme_Material3_DayNight)
    init { BuiltinAdapters.registerAll(ctx) }
    private fun inflate(type: String, attrs: String): View {
        val json = """{"version":1,"root":{"type":"$type","attributes":{$attrs},"layoutParams":{"width":"match_parent","height":"wrap_content"}}}"""
        return ViewInflator(ctx).inflate(BlueprintCompiler().compile(MoshiStreamingParser().parse(json.byteInputStream())))
    }

    @Test fun textEllipsizeLinesAutoLinkSelectable() {
        val t = inflate("TextView", "\"text\":\"hi\",\"ellipsize\":\"end\",\"minLines\":2,\"autoLink\":\"web|email\",\"textIsSelectable\":true") as TextView
        assertEquals(TextUtils.TruncateAt.END, t.ellipsize); assertEquals(2, t.minLines)
        assertTrue(t.autoLinkMask and android.text.util.Linkify.WEB_URLS != 0); assertTrue(t.isTextSelectable)
        val l = inflate("TextView", "\"lines\":3,\"ellipsize\":\"bogus\"") as TextView
        assertEquals(3, l.maxLines); assertEquals(3, l.minLines)
    }

    @Test fun imageTint() {
        val i = inflate("ImageView", "\"tint\":\"#FF0000\"") as ImageView
        assertEquals(android.graphics.Color.RED, i.imageTintList!!.defaultColor)
    }

    @Test fun ratingBarStarsStepIndicator() {
        val r = inflate("RatingBar", "\"numStars\":4,\"stepSize\":0.5,\"isIndicator\":true,\"rating\":2.5") as RatingBar
        assertEquals(4, r.numStars); assertEquals(0.5f, r.stepSize); assertTrue(r.isIndicator); assertEquals(2.5f, r.rating)
    }

    @Test fun switchThumbAndTrackTint() {
        val s = inflate("SwitchCompat", "\"thumbTint\":\"#00FF00\",\"trackTint\":\"#0000FF\"") as androidx.appcompat.widget.SwitchCompat
        assertEquals(android.graphics.Color.GREEN, s.thumbTintList!!.defaultColor); assertEquals(android.graphics.Color.BLUE, s.trackTintList!!.defaultColor)
    }
}

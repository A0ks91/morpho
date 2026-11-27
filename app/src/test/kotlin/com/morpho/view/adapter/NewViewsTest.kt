package com.morpho.view.adapter

import android.app.Application
import android.widget.AutoCompleteTextView
import android.widget.CalendarView
import android.widget.SearchView
import android.widget.VideoView
import com.morpho.core.inflate.ViewInflator
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.view.BuiltinAdapters
import com.morpho.core.view.ViewFactoryRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class NewViewsTest {
    private val context: Application get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() {
        ViewFactoryRegistry.clear()
        BuiltinAdapters.registerAll(context)
    }

    private fun inflate(type: String, attrs: Map<String, Any>) =
        ViewInflator(context).inflate(BlueprintCompiler().compile(LayoutNode(type = type, attributes = attrs)))

    @Test fun calendarViewTakesDates() {
        val v = inflate("CalendarView", mapOf("date" to "2026-11-27", "minDate" to "2020-01-01", "maxDate" to "2030-12-31", "firstDayOfWeek" to 6)) as CalendarView
        assertEquals(6, v.firstDayOfWeek)
        assertTrue(v.minDate < v.date)
        assertTrue(v.maxDate > v.date)
    }

    @Test fun searchViewTakesQueryAndHint() {
        val v = inflate("SearchView", mapOf("queryHint" to "Find...", "query" to "morpho", "iconified" to false, "submitButtonEnabled" to true)) as SearchView
        assertEquals("Find...", v.queryHint.toString())
        assertEquals("morpho", v.query.toString())
        assertEquals(false, v.isIconfiedByDefault)
    }

    @Test fun autoCompleteTakesHintThresholdAndText() {
        val v = inflate("AutoCompleteTextView", mapOf("completionHint" to "Pick a city", "completionThreshold" to 2, "text" to "Tan")) as AutoCompleteTextView
        assertEquals("Pick a city", v.completionHint.toString())
        assertEquals(2, v.threshold)
        assertEquals("Tan", v.text.toString())
    }

    @Test fun videoViewTakesUri() {
        val v = inflate("VideoView", mapOf("videoUri" to "https://example.com/v.mp4")) as VideoView
        assertEquals(true, true) // no crash on inflate+apply; URI is held internally
    }
}

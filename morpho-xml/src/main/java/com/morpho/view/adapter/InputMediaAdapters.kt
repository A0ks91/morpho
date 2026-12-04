package com.morpho.view.adapter
import androidx.core.net.toUri

import android.content.Context
import android.widget.AutoCompleteTextView
import android.widget.CalendarView
import android.widget.SearchView
import android.widget.VideoView
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import java.text.SimpleDateFormat
import java.util.Locale

/** CalendarView: date, minDate and maxDate as "yyyy-MM-dd" (or epoch millis), firstDayOfWeek 1-7. */
@com.morpho.annot.MorphoInternalApi public class CalendarViewAdapter : ViewAdapter<CalendarView> {
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun parseDate(v: Any?): Long? =
        when (v) {
            is Number -> v.toLong()
            is String ->
                v.toLongOrNull() ?: try {
                    fmt.parse(v)?.time
                } catch (e: Exception) {
                    null
                }
            else -> null
        }

    override fun createView(context: Context): CalendarView = CalendarView(context)

    override fun applyAttributes(
        view: CalendarView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        // Bounds before the date: CalendarView validates the date against them.
        parseDate(blueprint.getAttr(Attr.CAL_MIN_DATE))?.let { view.minDate = it }
        parseDate(blueprint.getAttr(Attr.CAL_MAX_DATE))?.let { view.maxDate = it }
        parseDate(blueprint.getAttr(Attr.CAL_DATE))?.let { view.date = it }
        blueprint.getIntAttr(Attr.CAL_FIRST_DAY_OF_WEEK).takeIf { it in 1..7 }?.let { view.firstDayOfWeek = it }
    }
}

/** SearchView: queryHint, query, iconified (no icon button) and submitButtonEnabled. */
@com.morpho.annot.MorphoInternalApi public class SearchViewAdapter : ViewAdapter<SearchView> {
    override fun createView(context: Context): SearchView = SearchView(context)

    override fun applyAttributes(
        view: SearchView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.getStringAttr(Attr.SEARCH_QUERY_HINT)?.let { view.queryHint = it }
        blueprint.getStringAttr(Attr.SEARCH_QUERY)?.let { view.setQuery(it, false) }
        blueprint.flag(Attr.SEARCH_ICONIFIED)?.let { view.setIconifiedByDefault(it) }
        blueprint.flag(Attr.SEARCH_SUBMIT_ENABLED)?.let { view.isSubmitButtonEnabled = it }
    }
}

/** AutoCompleteTextView: text handling plus completionHint and completionThreshold. */
@com.morpho.annot.MorphoInternalApi public class AutoCompleteAdapter : ViewAdapter<AutoCompleteTextView>, TableDrivenAdapter {
    override fun createView(context: Context): AutoCompleteTextView = AutoCompleteTextView(context)

    override fun applyAttributes(
        view: AutoCompleteTextView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        TextViewAdapter.applyText(view, blueprint)
        blueprint.getStringAttr(Attr.AC_COMPLETION_HINT)?.let { view.completionHint = it }
        blueprint.getIntAttr(Attr.AC_THRESHOLD).takeIf { it > 0 }?.let { view.threshold = it }
    }

    override fun attrTableIds(): IntArray = TextAttributes.editIds()

    override fun reset(view: AutoCompleteTextView) {
        view.text.clear()
    }
}

/** VideoView: videoUri (web, app resource or asset URIs only). Playback stays under the app's control. */
@com.morpho.annot.MorphoInternalApi public class VideoViewAdapter : ViewAdapter<VideoView> {
    override fun createView(context: Context): VideoView = VideoView(context)

    override fun applyAttributes(
        view: VideoView,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)
        blueprint.getStringAttr(Attr.VIDEO_URI)?.takeIf { com.morpho.core.render.WebUrls.isAllowedMedia(it) }?.let { view.setVideoURI(it.trim().toUri()) }
        if (blueprint.flag(Attr.MEDIA_CONTROLLER) ==
            true
        ) {
            view.setMediaController(android.widget.MediaController(view.context).also { it.setAnchorView(view) })
        }
        val loop = blueprint.flag(Attr.VIDEO_LOOP) == true
        val auto = blueprint.flag(Attr.VIDEO_AUTOPLAY) == true
        if (loop || auto) {
            view.setOnPreparedListener { mp ->
                mp.isLooping = loop
                if (auto) view.start()
            }
        }
    }
}

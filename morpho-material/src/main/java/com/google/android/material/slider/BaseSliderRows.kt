package com.google.android.material.slider

import android.content.res.ColorStateList
import com.morpho.core.render.Attr
import com.morpho.view.adapter.*

private const val TICK_AUTO_LIMIT = TickVisibilityMode.TICK_VISIBILITY_AUTO_LIMIT
private const val TICK_HIDDEN = TickVisibilityMode.TICK_VISIBILITY_HIDDEN
private const val TICK_AUTO_HIDE = TickVisibilityMode.TICK_VISIBILITY_AUTO_HIDE

private fun <S : BaseSlider<S, *, *>, T : Any> r(
    cls: Class<S>,
    id: Int,
    parse: (com.morpho.core.parser.ViewBlueprint, Int) -> T?,
    get: (S) -> T?,
    set: (S, T) -> Unit,
): FamilyAttr<S, T> = FamilyAttr(id, cls, parse, get, set)

/**
 * Attr rows shared by [Slider] and [RangeSlider]. Both extend Material's package-private `BaseSlider`, which no other
 * package can name, so the rows used to be written twice. This file uses Material's own package name so it can name
 * `BaseSlider` (plain Kotlin generics, no reflection): the list is written once and built for each class.
 */
internal fun <S : BaseSlider<S, *, *>> baseSliderRows(cls: Class<S>): List<FamilyAttr<S, *>> =
    listOf(
            r<S, Boolean>(cls, 
                Attr.SW_CENTERED,
                flag,
                { it.isCentered },
                { v, x -> v.setCentered(x) },
            ),
            r<S, Int>(cls, Attr.SW_CONTINUOUS_MODE_TICK_COUNT, int, {
                it.continuousModeTickCount
            }, { v, x ->
                v.continuousModeTickCount =
                    x
            }),
            r<S, ColorStateList>(cls, Attr.SW_HALO_COLOR, csl, { it.haloTintList }, { v, x ->
                v.haloTintList =
                    x
            }),
            r<S, Int>(cls, Attr.SW_HALO_RADIUS, int, { it.haloRadius }, { v, x -> v.haloRadius = x }),
            r<S, Float>(cls, Attr.SW_THUMB_ELEVATION, flt, { it.thumbElevation }, { v, x ->
                v.thumbElevation =
                    x
            }),
            r<S, Int>(cls, 
                Attr.SW_THUMB_HEIGHT,
                int,
                { it.thumbHeight },
                { v, x -> v.thumbHeight = x },
            ),
            r<S, Int>(cls, Attr.SW_THUMB_WIDTH, int, { it.thumbWidth }, { v, x -> v.thumbWidth = x }),
            r<S, ColorStateList>(cls, Attr.SW_THUMB_STROKE_COLOR, csl, {
                it.thumbStrokeColor
            }, { v, x ->
                v.thumbStrokeColor =
                    x
            }),
            r<S, Float>(cls, Attr.SW_THUMB_STROKE_WIDTH, flt, { it.thumbStrokeWidth }, { v, x ->
                v.thumbStrokeWidth =
                    x
            }),
            r<S, Int>(cls, Attr.SW_THUMB_TRACK_GAP_SIZE, int, { it.thumbTrackGapSize }, { v, x ->
                v.thumbTrackGapSize =
                    x
            }),
            r<S, ColorStateList>(cls, Attr.SW_TICK_COLOR, csl, {
                try {
                    it.tickTintList
                } catch (
                    e: IllegalStateException,
                ) {
                    it.tickInactiveTintList
                }
            }, { v, x ->
                v.tickTintList =
                    x
            }),
            r<S, ColorStateList>(cls, Attr.SW_TICK_COLOR_ACTIVE, csl, {
                it.tickActiveTintList
            }, { v, x ->
                v.tickActiveTintList =
                    x
            }),
            r<S, ColorStateList>(cls, Attr.SW_TICK_COLOR_INACTIVE, csl, {
                it.tickInactiveTintList
            }, { v, x ->
                v.tickInactiveTintList =
                    x
            }),
            r<S, Int>(cls, Attr.SW_TICK_RADIUS_ACTIVE, int, { it.tickActiveRadius }, { v, x ->
                v.tickActiveRadius =
                    x
            }),
            r<S, Int>(cls, Attr.SW_TICK_RADIUS_INACTIVE, int, { it.tickInactiveRadius }, { v, x ->
                v.tickInactiveRadius =
                    x
            }),
            r<S, Boolean>(cls, Attr.SW_TICK_VISIBLE, flag, {
                it.tickVisibilityMode != TICK_HIDDEN
            }, { v, x ->
                v.tickVisibilityMode = if (x) TICK_AUTO_LIMIT else TICK_HIDDEN
            }),
            r<S, Int>(cls, 
                Attr.SW_TICK_VISIBILITY_MODE,
                named(
                    mapOf(
                        "autolimit" to TICK_AUTO_LIMIT,
                        "autohide" to TICK_AUTO_HIDE,
                        "hidden" to TICK_HIDDEN,
                    ),
                ),
                { it.tickVisibilityMode },
                { v, x -> v.tickVisibilityMode = x },
            ),
            r<S, Int>(cls, Attr.SW_TRACK_CORNER_SIZE, int, { it.trackCornerSize }, { v, x ->
                v.trackCornerSize =
                    x
            }),
            r<S, Int>(cls, Attr.SW_TRACK_INSIDE_CORNER_SIZE, int, {
                it.trackInsideCornerSize
            }, { v, x ->
                v.trackInsideCornerSize =
                    x
            }),
            FamilyAttr<S, String>(
                Attr.S8_TRACK_ICON_ACTIVE_START,
                cls,
                ref,
                { null },
                { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.setTrackIconActiveStart(it) } },
                snapshot = { it.getTrackIconActiveStart() },
                revert = { v, o -> v.setTrackIconActiveStart(o as android.graphics.drawable.Drawable?) },
                restoresNull = true,
            ),
            FamilyAttr<S, String>(
                Attr.S8_TRACK_ICON_ACTIVE_END,
                cls,
                ref,
                { null },
                { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.setTrackIconActiveEnd(it) } },
                snapshot = { it.getTrackIconActiveEnd() },
                revert = { v, o -> v.setTrackIconActiveEnd(o as android.graphics.drawable.Drawable?) },
                restoresNull = true,
            ),
            FamilyAttr<S, String>(
                Attr.S8_TRACK_ICON_INACTIVE_START,
                cls,
                ref,
                { null },
                { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.setTrackIconInactiveStart(it) } },
                snapshot = { it.getTrackIconInactiveStart() },
                revert = { v, o -> v.setTrackIconInactiveStart(o as android.graphics.drawable.Drawable?) },
                restoresNull = true,
            ),
            FamilyAttr<S, String>(
                Attr.S8_TRACK_ICON_INACTIVE_END,
                cls,
                ref,
                { null },
                { v, x -> com.morpho.core.render.MorphoResources.drawable(v.context, x)?.let { v.setTrackIconInactiveEnd(it) } },
                snapshot = { it.getTrackIconInactiveEnd() },
                revert = { v, o -> v.setTrackIconInactiveEnd(o as android.graphics.drawable.Drawable?) },
                restoresNull = true,
            ),
            r<S, Int>(cls, Attr.SW_TRACK_ICON_SIZE, int, { it.trackIconSize }, { v, x ->
                v.trackIconSize =
                    x
            }),
            r<S, ColorStateList>(cls, Attr.SW_TRACK_ICON_ACTIVE_COLOR, csl, {
                it.trackIconActiveColor
            }, { v, x ->
                v.trackIconActiveColor =
                    x
            }),
            r<S, ColorStateList>(cls, Attr.SW_TRACK_ICON_INACTIVE_COLOR, csl, {
                it.trackIconInactiveColor
            }, { v, x ->
                v.trackIconInactiveColor =
                    x
            }),
            r<S, Int>(cls, Attr.LABEL_BEHAVIOR, named(mapOf("floating" to 0, "withinbounds" to 1, "gone" to 2, "visible" to 3)), {
                it.labelBehavior
            }, { v, x ->
                v.labelBehavior =
                    x
            }),
            r<S, Int>(cls, Attr.TRACK_STOP_INDICATOR_SIZE, int, { it.trackStopIndicatorSize }, { v, x -> v.trackStopIndicatorSize = x }),
    )

package com.morpho.view.adapter

import android.content.Context
import androidx.appcompat.widget.Toolbar
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.view.adapter.ViewPropertyApplier

internal class ToolbarAdapter : ViewAdapter<Toolbar> {
    override fun createView(context: Context): Toolbar {
        return Toolbar(context)
    }

    override fun applyAttributes(view: Toolbar, blueprint: ViewBlueprint) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)

        val title = blueprint.getStringAttr(Attr.TITLE)
        if (title != null) view.title = title

        val subtitle = blueprint.getStringAttr(Attr.SUBTITLE)
        if (subtitle != null) view.subtitle = subtitle

        val titleTextColor = blueprint.getIntAttr(Attr.TITLE_TEXT_COLOR)
        if (titleTextColor != 0) view.setTitleTextColor(titleTextColor)

        val subtitleTextColor = blueprint.getIntAttr(Attr.SUBTITLE_TEXT_COLOR)
        if (subtitleTextColor != 0) view.setSubtitleTextColor(subtitleTextColor)

        val navigationIcon = blueprint.getIntAttr(Attr.NAVIGATION_ICON)
        if (navigationIcon != 0) view.setNavigationIcon(navigationIcon)

        MenuItems.populate(view.menu, blueprint, showAsAction = true)

        if (blueprint.hasAttr(Attr.CONTENT_INSET_START) || blueprint.hasAttr(Attr.CONTENT_INSET_END)) {
            view.setContentInsetsRelative(
                blueprint.floatOrNull(Attr.CONTENT_INSET_START)?.toInt() ?: view.contentInsetStart,
                blueprint.floatOrNull(Attr.CONTENT_INSET_END)?.toInt() ?: view.contentInsetEnd
            )
        }
        blueprint.string(Attr.NAV_CONTENT_DESCRIPTION)?.let { view.navigationContentDescription = it }
        if (view is com.google.android.material.appbar.MaterialToolbar) blueprint.flag(Attr.TITLE_CENTERED)?.let { view.isTitleCentered = it }

        val logo = blueprint.getIntAttr(Attr.LOGO)
        if (logo != 0) view.setLogo(logo)
    }
}
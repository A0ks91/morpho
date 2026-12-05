package com.morpho.view.adapter

import android.content.Context
import androidx.appcompat.widget.Toolbar
import androidx.core.view.isNotEmpty
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr

@com.morpho.annot.MorphoInternalApi public class ToolbarAdapter : ViewAdapter<Toolbar> {
    /** The insets a toolbar was created with; each is set only when a layout names it, so a recycled one would keep the last layout's. */
    private class ToolbarDefaults(
        val insetLeft: Int,
        val insetRight: Int,
        val insetStart: Int,
        val insetEnd: Int,
        val startWithNav: Int,
        val endWithActions: Int,
    )

    override fun createView(context: Context): Toolbar = Toolbar(context)

    override fun captureDefaults(view: Toolbar) {
        CreatedDefaults.capture(
            view,
            ToolbarDefaults(
                insetLeft = view.contentInsetLeft,
                insetRight = view.contentInsetRight,
                insetStart = view.contentInsetStart,
                insetEnd = view.contentInsetEnd,
                startWithNav = view.contentInsetStartWithNavigation,
                endWithActions = view.contentInsetEndWithActions,
            ),
        )
    }

    override fun resetForPool(view: Toolbar) {
        val created = CreatedDefaults.get(view) as? ToolbarDefaults ?: return
        if (view.contentInsetLeft != created.insetLeft || view.contentInsetRight != created.insetRight) {
            view.setContentInsetsAbsolute(created.insetLeft, created.insetRight)
        }
        if (view.contentInsetStart != created.insetStart || view.contentInsetEnd != created.insetEnd) {
            view.setContentInsetsRelative(created.insetStart, created.insetEnd)
        }
        if (view.contentInsetStartWithNavigation != created.startWithNav) view.contentInsetStartWithNavigation = created.startWithNav
        if (view.contentInsetEndWithActions != created.endWithActions) view.contentInsetEndWithActions = created.endWithActions
    }

    override fun applyAttributes(
        view: Toolbar,
        blueprint: ViewBlueprint,
    ) {
        ViewPropertyApplier.applyCommonAttributes(view, blueprint)

        // A reused toolbar must not keep the title, subtitle, icons or menu of the layout it showed before.
        val title = blueprint.getStringAttr(Attr.TITLE)
        if (view.title?.toString() != title) view.title = title

        val subtitle = blueprint.getStringAttr(Attr.SUBTITLE)
        if (view.subtitle?.toString() != subtitle) view.subtitle = subtitle

        // Toolbar has no getter for either text color, so the color cannot be captured and put back: the view
        // is dropped on release instead, and the next layout builds a toolbar with its own theme colors.
        val titleTextColor = blueprint.getIntAttr(Attr.TITLE_TEXT_COLOR)
        if (titleTextColor != 0) {
            view.setTitleTextColor(titleTextColor)
            PostChildrenAttrs.markUnpoolable(view)
        }

        val subtitleTextColor = blueprint.getIntAttr(Attr.SUBTITLE_TEXT_COLOR)
        if (subtitleTextColor != 0) {
            view.setSubtitleTextColor(subtitleTextColor)
            PostChildrenAttrs.markUnpoolable(view)
        }

        val navigationIcon = blueprint.getIntAttr(Attr.NAVIGATION_ICON)
        if (navigationIcon != 0) view.setNavigationIcon(navigationIcon) else if (view.navigationIcon != null) view.navigationIcon = null

        if (MenuItems.titles(blueprint).isEmpty() && view.menu.isNotEmpty()) view.menu.clear()
        MenuItems.populate(view.menu, blueprint, showAsAction = true)

        if (blueprint.hasAttr(Attr.CONTENT_INSET_START) || blueprint.hasAttr(Attr.CONTENT_INSET_END)) {
            view.setContentInsetsRelative(
                blueprint.floatOrNull(Attr.CONTENT_INSET_START)?.toInt() ?: view.contentInsetStart,
                blueprint.floatOrNull(Attr.CONTENT_INSET_END)?.toInt() ?: view.contentInsetEnd,
            )
        }
        val navDesc = blueprint.string(Attr.NAV_CONTENT_DESCRIPTION)
        if (view.navigationContentDescription?.toString() != navDesc) view.navigationContentDescription = navDesc

        val logo = blueprint.getIntAttr(Attr.LOGO)
        if (logo != 0) view.setLogo(logo) else if (view.logo != null) view.logo = null
    }
}

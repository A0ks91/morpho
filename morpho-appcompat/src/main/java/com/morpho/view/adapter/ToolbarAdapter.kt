package com.morpho.view.adapter
import androidx.core.view.isNotEmpty

import android.content.Context
import androidx.appcompat.widget.Toolbar
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.render.Attr
import com.morpho.view.adapter.ViewPropertyApplier

@com.morpho.annot.MorphoInternalApi public class ToolbarAdapter : ViewAdapter<Toolbar> {
    override fun createView(context: Context): Toolbar = Toolbar(context)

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

        val titleTextColor = blueprint.getIntAttr(Attr.TITLE_TEXT_COLOR)
        if (titleTextColor != 0) view.setTitleTextColor(titleTextColor)

        val subtitleTextColor = blueprint.getIntAttr(Attr.SUBTITLE_TEXT_COLOR)
        if (subtitleTextColor != 0) view.setSubtitleTextColor(subtitleTextColor)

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

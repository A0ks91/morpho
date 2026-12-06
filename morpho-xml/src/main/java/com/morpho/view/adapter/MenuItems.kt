package com.morpho.view.adapter

import android.view.Menu
import android.view.MenuItem
import com.morpho.core.parser.ViewBlueprint
import com.morpho.core.parser.ViewFrame
import com.morpho.core.render.Attr

/** Builds menu entries from a comma separated `menuItems` attr ("Home,Search,Me"). Item ids are the positions. */
@com.morpho.annot.MorphoInternalApi public object MenuItems {
    public fun titles(bp: ViewFrame): List<String> =
        bp
            .string(Attr.MENU_ITEMS)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() } ?: emptyList()

    /** [max] caps the count for widgets that reject more (BottomNavigationView allows 5). Never throws. */
    public fun populate(
        menu: Menu,
        bp: ViewFrame,
        max: Int = Int.MAX_VALUE,
        showAsAction: Boolean = false,
        checkable: Boolean = false,
    ) {
        val items = titles(bp).take(max)
        if (items.isEmpty()) return
        menu.clear()
        items.forEachIndexed { i, t ->
            val item = menu.add(Menu.NONE, i, i, t)
            if (showAsAction) item.setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
        }
        if (checkable) menu.setGroupCheckable(Menu.NONE, true, true)
    }
}

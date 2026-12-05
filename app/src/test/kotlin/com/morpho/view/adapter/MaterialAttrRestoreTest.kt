package com.morpho.view.adapter

import android.view.ContextThemeWrapper
import androidx.cardview.widget.CardView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.navigation.NavigationView
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputLayout
import com.morpho.core.parser.BlueprintCompiler
import com.morpho.core.parser.LayoutNode
import com.morpho.core.parser.ViewBlueprint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Material widgets: what a layout sets only when it names it goes back to the created value when the view is recycled. */
@RunWith(RobolectricTestRunner::class)
class MaterialAttrRestoreTest {
    private val ctx: android.content.Context =
        ContextThemeWrapper(
            RuntimeEnvironment.getApplication(),
            com.google.android.material.R.style.Theme_Material3_DayNight,
        )

    private fun compiled(
        type: String,
        vararg attrs: Pair<String, Any>,
    ): ViewBlueprint = BlueprintCompiler().compile(LayoutNode(type = type, id = "v", attributes = attrs.toMap()))

    @Test fun `a recycled bottom bar drops the previous menu`() {
        val adapter = BottomNavigationViewAdapter()
        val view = adapter.createView(ctx) as BottomNavigationView
        adapter.applyAttributes(view, compiled("BottomNavigationView", "menuItems" to "Home,Search"))
        assertEquals(2, view.menu.size())
        adapter.resetForPool(view)
        assertEquals(0, view.menu.size())
    }

    @Test fun `a recycled navigation view drops the previous menu`() {
        val adapter = NavigationViewAdapter()
        val view = adapter.createView(ctx) as NavigationView
        adapter.applyAttributes(view, compiled("NavigationView", "menuItems" to "Inbox,Starred"))
        assertTrue(view.menu.size() > 0)
        adapter.resetForPool(view)
        assertEquals(0, view.menu.size())
    }

    @Test fun `a recycled tab layout drops the previous tabs`() {
        val adapter = TabLayoutAdapter()
        val view = adapter.createView(ctx) as TabLayout
        view.addTab(view.newTab().setText("One"))
        view.addTab(view.newTab().setText("Two"))
        adapter.resetForPool(view)
        assertEquals(0, view.tabCount)
    }

    @Test fun `a recycled text input layout drops its texts`() {
        val adapter = TextInputLayoutAdapter()
        val view = adapter.createView(ctx) as TextInputLayout
        view.hint = "Name"
        view.error = "Required"
        view.helperText = "Help"
        view.placeholderText = "Type"
        view.prefixText = "+20"
        view.suffixText = "kg"
        view.isCounterEnabled = true

        adapter.resetForPool(view)

        assertNull(view.hint)
        assertNull(view.error)
        assertNull(view.helperText)
        assertNull(view.placeholderText)
        assertNull(view.prefixText)
        assertNull(view.suffixText)
        assertEquals(false, view.isCounterEnabled)
    }

    @Test fun `a recycled chip group goes back to its created selection settings`() {
        val adapter = ChipGroupAdapter()
        val view = adapter.createView(ctx) as ChipGroup
        adapter.captureDefaults(view)
        val created = view.isSingleSelection

        view.isSingleSelection = !created
        view.isSelectionRequired = true
        adapter.resetForPool(view)

        assertEquals(created, view.isSingleSelection)
        assertEquals(false, view.isSelectionRequired)
    }

    @Test fun `a recycled toggle group goes back to its created selection settings`() {
        val adapter = ButtonGroupAdapter { c: android.content.Context -> MaterialButtonToggleGroup(c) }
        val view = adapter.createView(ctx) as MaterialButtonToggleGroup
        adapter.captureDefaults(view)
        val created = view.isSingleSelection

        view.isSingleSelection = !created
        adapter.resetForPool(view)

        assertEquals(created, view.isSingleSelection)
    }

    @Test fun `a recycled material button goes back to its created corner radius`() {
        val adapter = MaterialButtonAdapter()
        val view = adapter.createView(ctx) as MaterialButton
        adapter.captureDefaults(view)
        val created = view.cornerRadius

        view.cornerRadius = created + 12
        adapter.resetForPool(view)

        assertEquals(created, view.cornerRadius)
    }

    @Test fun `a recycled chip drops its icons and checkable flag`() {
        val adapter = ChipAdapter()
        val view = adapter.createView(ctx) as Chip
        adapter.captureDefaults(view)
        val createdCheckable = view.isCheckable

        view.isCheckable = !createdCheckable
        adapter.resetForPool(view)

        assertEquals(createdCheckable, view.isCheckable)
        assertNull(view.chipIcon)
        assertNull(view.closeIcon)
        assertNull(view.checkedIcon)
    }

    @Test fun `a recycled extended fab drops its icon`() {
        val adapter = ExtendedFloatingActionButtonAdapter()
        val view = adapter.createView(ctx) as ExtendedFloatingActionButton
        adapter.captureDefaults(view)
        view.icon = androidx.core.content.ContextCompat.getDrawable(ctx, android.R.drawable.ic_menu_add)

        adapter.resetForPool(view)

        assertNull(view.icon)
    }

    @Test fun `a material card gets the card defaults restored through its base adapter`() {
        val adapter = MaterialCardViewAdapter()
        val view = adapter.createView(ctx) as CardView
        adapter.captureDefaults(view)
        val created = view.radius

        view.radius = created + 8f
        adapter.resetForPool(view)

        assertEquals(created, view.radius, 0f)
    }
}

package com.morpho.view.widgets

import android.content.Context
import android.view.View
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomappbar.BottomAppBar
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButtonGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.carousel.MaskableFrameLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.circularreveal.CircularRevealFrameLayout
import com.google.android.material.circularreveal.CircularRevealGridLayout
import com.google.android.material.circularreveal.CircularRevealLinearLayout
import com.google.android.material.circularreveal.CircularRevealRelativeLayout
import com.google.android.material.circularreveal.cardview.CircularRevealCardView
import com.google.android.material.circularreveal.coordinatorlayout.CircularRevealCoordinatorLayout
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.radiobutton.MaterialRadioButton
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textview.MaterialTextView
import com.morpho.core.render.Attr
import com.morpho.core.view.ViewFactoryRegistry
import com.morpho.view.adapter.*
import com.morpho.view.adapter.BottomNavigationViewAdapter
import com.morpho.view.adapter.ChipAdapter
import com.morpho.view.adapter.ChipGroupAdapter
import com.morpho.view.adapter.CoordinatorLayoutAdapter
import com.morpho.view.adapter.DelayedCircularProgress
import com.morpho.view.adapter.DelayedLinearProgress
import com.morpho.view.adapter.ExtendedFloatingActionButtonAdapter
import com.morpho.view.adapter.FrameLayoutAdapter
import com.morpho.view.adapter.GridLayoutAdapter
import com.morpho.view.adapter.ImageViewAdapter
import com.morpho.view.adapter.LinearLayoutAdapter
import com.morpho.view.adapter.MaterialButtonAdapter
import com.morpho.view.adapter.MaterialCardViewAdapter
import com.morpho.view.adapter.ProgressBarAdapter
import com.morpho.view.adapter.SwitchCompatAdapter
import com.morpho.view.adapter.TabLayoutAdapter
import com.morpho.view.adapter.TextInputLayoutAdapter
import com.morpho.view.adapter.ToolbarAdapter
import com.morpho.view.adapter.ViewAdapter

/** Material3 views: every type this set adds to the registry. */
@com.morpho.annot.MorphoInternalApi public object MaterialWidgets : WidgetSet {
    private val tabChildren =
        com.morpho.core.view.ViewHooks.ChildrenHook { view, blueprint ->
            if (view is com.google.android.material.tabs.TabLayout) {
                // TabLayout only accepts TabItem children, so tabs are built from the blueprint instead.
                com.morpho.view.adapter.TabChildren
                    .populate(view, blueprint)
                com.morpho.view.adapter.TabPagerLink.remember(
                    view,
                    blueprint.getStringAttr(Attr.VIEW_PAGER),
                    blueprint.flag(Attr.TAB_AUTO_REFRESH) ?: true,
                    blueprint.flag(Attr.TAB_SMOOTH_SCROLL) ?: true,
                )
                true
            } else {
                false
            }
        }

    override fun register() {
        com.morpho.core.view.ViewHooks.closeIcon =
            object : com.morpho.core.view.ViewHooks.CloseIconHook {
                override fun isCloseable(view: View): Boolean = view is com.google.android.material.chip.Chip

                override fun setListener(
                    view: View,
                    listener: (() -> Unit)?,
                ) {
                    (view as? com.google.android.material.chip.Chip)?.setOnCloseIconClickListener(listener?.let { l -> View.OnClickListener { l() } })
                }
            }
        com.morpho.view.adapter.CarouselManagers.register()
        com.morpho.view.adapter.DialogActions.register()
        com.morpho.core.view.ViewHooks
            .addChildren(tabChildren)
        com.morpho.core.view.ViewHooks
            .addAfterInflate {
                com.morpho.view.adapter.TabPagerLink
                    .linkAll(it)
            }
        com.morpho.view.adapter.FamilyAttrs
            .registerLazy(com.morpho.view.adapter.MaterialAttrRowIds.ids) { com.morpho.view.adapter.MaterialAttrRows.rows }
        try {
            com.morpho.view.adapter.FamilyAttrs
                .registerLazy(com.morpho.view.adapter.MaterialAttrRowIds.buttonGroupIds) { com.morpho.view.adapter.MaterialAttrRows.buttonGroupRows() }
        } catch (e: LinkageError) {
            android.util.Log.w("Morpho", "MaterialButtonGroup is not in this Material version; its attrs are skipped", e)
        }

        fun reg(
            name: String,
            a: () -> ViewAdapter<out View>,
        ) = ViewFactoryRegistry.registerLazy(name, a)
        // Widgets that only exist in newer Material versions: a missing class skips that one type (logged), not the whole set.
        fun optional(block: () -> Unit) {
            try {
                block()
            } catch (e: LinkageError) {
                android.util.Log.w("Morpho", "a Material widget is not in this Material version and was not registered", e)
            }
        }
        Material114Widgets.register()
        Material113Widgets.register()
        val editText by lazy { editTextAdapter() }
        val linear by lazy { LinearLayoutAdapter() }
        val frame by lazy { FrameLayoutAdapter() }
        reg("TabLayout") { TabLayoutAdapter() }
        reg("Chip") { ChipAdapter() }
        reg("ChipGroup") { ChipGroupAdapter() }
        reg("MaterialButton") { MaterialButtonAdapter() }
        reg("ExtendedFloatingActionButton") { ExtendedFloatingActionButtonAdapter() }
        reg("BottomNavigationView") { BottomNavigationViewAdapter() }
        reg("TextInputLayout") { TextInputLayoutAdapter() }
        reg("TextInputEditText") { SubclassAdapter({ c: Context -> com.google.android.material.textfield.TextInputEditText(c) }, editText) }
        reg("MaterialDivider") { SimpleViewAdapter(::MaterialDivider) }
        reg("FloatingActionButton") { SubclassAdapter(::FloatingActionButton, ImageViewAdapter()) }
        reg("MaterialCardView") { SubclassAdapter(::MaterialCardView, MaterialCardViewAdapter()) }
        reg("MaterialToolbar") { SubclassAdapter(::MaterialToolbar, ToolbarAdapter()) }
        reg("AppBarLayout") { SubclassAdapter(::AppBarLayout, LinearLayoutAdapter()) }
        reg("Slider") { com.morpho.view.adapter
                .SliderAdapter() }
        reg("RangeSlider") { com.morpho.view.adapter
                .RangeSliderAdapter() }
        reg("Snackbar") { com.morpho.view.adapter
                .SnackbarAdapter() }
        reg("SideSheet") { com.morpho.view.adapter
                .SideSheetAdapter() }
        reg("BottomSheet") { com.morpho.view.adapter
                .BottomSheetAdapter() }
        reg("NavigationView") { com.morpho.view.adapter
                .NavigationViewAdapter() }
        reg("NavigationRailView") { com.morpho.view.adapter
                .NavigationRailViewAdapter() }
        reg("CollapsingToolbarLayout") { SubclassAdapter(::CollapsingToolbarLayout, FrameLayoutAdapter()) }
        reg("BottomAppBar") { SubclassAdapter(::BottomAppBar, ToolbarAdapter(), ConstructionOverlays::bottomAppBar) }
        reg("MaterialSwitch") { SubclassAdapter(::MaterialSwitch, SwitchCompatAdapter()) }
        reg("LinearProgressIndicator") { SubclassAdapter(::DelayedLinearProgress, ProgressBarAdapter()) }
        reg("CircularProgressIndicator") { SubclassAdapter(::DelayedCircularProgress, ProgressBarAdapter()) }
        reg("MaterialTextView") { TextWidgetAdapter({ c: Context -> MaterialTextView(c) }) }
        reg("MaterialCheckBox") { TextWidgetAdapter({ c: Context -> MaterialCheckBox(c) }) }
        reg("MaterialRadioButton") { TextWidgetAdapter({ c: Context -> MaterialRadioButton(c) }) }
        optional { reg("ShapeableImageView") { sub({ c: Context -> ShapeableImageView(c) }, ImageViewAdapter()) } }
        optional { reg("BottomSheetDragHandleView") { sub({ c: Context -> BottomSheetDragHandleView(c) }, ImageViewAdapter()) } }
        optional { reg("MaterialAutoCompleteTextView") { sub({ c: Context -> MaterialAutoCompleteTextView(c) }, AutoCompleteAdapter()) } }
        // Bare names mean the Material version wherever one exists. The AppCompat versions stay under their own names
        // (AppCompatButton, AppCompatTextView, SwitchCompat, AppCompatToolbar and so on), and a fully qualified
        // androidx.appcompat class keeps resolving to them. This set registers after AppCompat, so these win.
        @Suppress("UNCHECKED_CAST")
        fun <B : View, M : B> prefer(
            name: String,
            materialClass: Class<M>,
            material: (Context) -> B,
            plain: (Context) -> B,
            materialAdapter: () -> ViewAdapter<out B>,
            plainAdapter: () -> ViewAdapter<B>,
        ) = reg(name) { MaterialPreferredAdapter(materialClass, material, plain, lazy { materialAdapter() as ViewAdapter<B> }, lazy(plainAdapter)) }
        prefer("Button", MaterialButton::class.java, { c -> MaterialButton(c) }, { c -> android.widget.Button(c) }, { MaterialButtonAdapter() }, { ButtonAdapter() })
        prefer("TextView", MaterialTextView::class.java, { c -> MaterialTextView(c) }, { c -> android.widget.TextView(c) }, { TextViewAdapter() }, { TextViewAdapter() })
        prefer("CheckBox", MaterialCheckBox::class.java, { c -> MaterialCheckBox(c) }, { c -> android.widget.CheckBox(c) }, { checkBoxAdapter() }, { checkBoxAdapter() })
        prefer("RadioButton", MaterialRadioButton::class.java, { c -> MaterialRadioButton(c) }, { c -> android.widget.RadioButton(c) }, { radioButtonAdapter() }, { radioButtonAdapter() })
        prefer("Switch", MaterialSwitch::class.java, { c -> MaterialSwitch(c) }, { c -> android.widget.Switch(c) }, { SwitchCompatAdapter() }, { TextWidgetAdapter({ c: Context -> android.widget.Switch(c) }) })
        prefer("EditText", com.google.android.material.textfield.TextInputEditText::class.java, { c -> com.google.android.material.textfield.TextInputEditText(c) }, { c -> android.widget.EditText(c) }, { editText }, { editText })
        prefer("Toolbar", MaterialToolbar::class.java, { c -> MaterialToolbar(c) }, { c -> androidx.appcompat.widget.Toolbar(c) }, { ToolbarAdapter() }, { ToolbarAdapter() })
        optional { prefer("ImageView", ShapeableImageView::class.java, { c -> ShapeableImageView(c) }, { c -> android.widget.ImageView(c) }, { ImageViewAdapter() }, { ImageViewAdapter() }) }
        optional { prefer("AutoCompleteTextView", MaterialAutoCompleteTextView::class.java, { c -> MaterialAutoCompleteTextView(c) }, { c -> android.widget.AutoCompleteTextView(c) }, { AutoCompleteAdapter() }, { AutoCompleteAdapter() }) }
        reg("SearchBar") { sub({ c: Context ->
                com.google.android.material.search
                    .SearchBar(c)
            }, ToolbarAdapter()) }
        reg("MaterialSearchView") { sub({ c: Context ->
                com.google.android.material.search
                    .SearchView(c)
            }, FrameLayoutAdapter()) }
        reg("TabItem") { SimpleViewAdapter { c: Context ->
                com.google.android.material.tabs
                    .TabItem(c)
            } }
        optional { reg("CircularRevealLinearLayout") { sub({ c: Context -> CircularRevealLinearLayout(c) }, linear) } }
        optional { reg("MaskableFrameLayout") { sub({ c: Context -> MaskableFrameLayout(c) }, frame) } }
        optional { reg("CircularRevealFrameLayout") { sub({ c: Context -> CircularRevealFrameLayout(c) }, frame) } }
        optional { reg("CircularRevealGridLayout") { sub({ c: Context -> CircularRevealGridLayout(c) }, GridLayoutAdapter()) } }
        reg("CircularRevealRelativeLayout") { sub({ c: Context -> CircularRevealRelativeLayout(c) }, RelativeLayoutAdapter()) }
        optional { reg("CircularRevealCardView") { sub({ c: Context -> CircularRevealCardView(c) }, MaterialCardViewAdapter()) } }
        optional { reg("CircularRevealCoordinatorLayout") { sub({ c: Context -> CircularRevealCoordinatorLayout(c) }, CoordinatorLayoutAdapter()) } }
        optional { reg("QuickContactBadge") { sub({ c: Context -> android.widget.QuickContactBadge(c) }, ImageViewAdapter()) } }
        reg("CheckableImageButton") { sub({ c: Context ->
                com.google.android.material.internal
                    .CheckableImageButton(c)
            }, ImageViewAdapter()) }
    }
}

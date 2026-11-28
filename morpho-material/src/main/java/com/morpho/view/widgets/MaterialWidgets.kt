package com.morpho.view.widgets

import android.content.Context
import android.view.View
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomappbar.BottomAppBar
import com.google.android.material.bottomsheet.BottomSheetDragHandleView
import com.google.android.material.button.MaterialButtonGroup
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.card.MaterialCardView
import com.google.android.material.carousel.MaskableFrameLayout
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.circularreveal.CircularRevealFrameLayout
import com.google.android.material.circularreveal.CircularRevealGridLayout
import com.google.android.material.circularreveal.CircularRevealLinearLayout
import com.google.android.material.circularreveal.CircularRevealRelativeLayout
import com.google.android.material.circularreveal.cardview.CircularRevealCardView
import com.google.android.material.circularreveal.coordinatorlayout.CircularRevealCoordinatorLayout
import com.google.android.material.divider.MaterialDivider
import com.google.android.material.dockedtoolbar.DockedToolbarLayout
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.floatingtoolbar.FloatingToolbarLayout
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.listitem.ListItemCardView
import com.google.android.material.listitem.ListItemLayout
import com.google.android.material.listitem.ListItemRevealLayout
import com.google.android.material.loadingindicator.LoadingIndicator
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.overflow.OverflowLinearLayout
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
            .register(com.morpho.view.adapter.MaterialAttrRows.rows)

        fun reg(
            name: String,
            a: ViewAdapter<out View>,
        ) = ViewFactoryRegistry.register(name, a)
        val editText = editTextAdapter()
        val linear = LinearLayoutAdapter()
        val frame = FrameLayoutAdapter()
        reg("TabLayout", TabLayoutAdapter())
        reg("Chip", ChipAdapter())
        reg("ChipGroup", ChipGroupAdapter())
        reg("MaterialButton", MaterialButtonAdapter())
        reg("ExtendedFloatingActionButton", ExtendedFloatingActionButtonAdapter())
        reg("BottomNavigationView", BottomNavigationViewAdapter())
        reg("TextInputLayout", TextInputLayoutAdapter())
        reg("TextInputEditText", editText)
        reg("MaterialDivider", SimpleViewAdapter(::MaterialDivider))
        reg("FloatingActionButton", SubclassAdapter(::FloatingActionButton, ImageViewAdapter()))
        reg("MaterialCardView", SubclassAdapter(::MaterialCardView, MaterialCardViewAdapter()))
        reg("MaterialToolbar", SubclassAdapter(::MaterialToolbar, ToolbarAdapter()))
        reg("AppBarLayout", SubclassAdapter(::AppBarLayout, LinearLayoutAdapter()))
        reg(
            "Slider",
            com.morpho.view.adapter
                .SliderAdapter(),
        )
        reg(
            "RangeSlider",
            com.morpho.view.adapter
                .RangeSliderAdapter(),
        )
        reg(
            "Snackbar",
            com.morpho.view.adapter
                .SnackbarAdapter(),
        )
        reg(
            "SideSheet",
            com.morpho.view.adapter
                .SideSheetAdapter(),
        )
        reg(
            "BottomSheet",
            com.morpho.view.adapter
                .BottomSheetAdapter(),
        )
        reg(
            "NavigationView",
            com.morpho.view.adapter
                .NavigationViewAdapter(),
        )
        reg(
            "NavigationRailView",
            com.morpho.view.adapter
                .NavigationRailViewAdapter(),
        )
        reg("CollapsingToolbarLayout", SubclassAdapter(::CollapsingToolbarLayout, FrameLayoutAdapter()))
        reg("BottomAppBar", SubclassAdapter(::BottomAppBar, ToolbarAdapter(), ConstructionOverlays::bottomAppBar))
        reg("MaterialSwitch", SubclassAdapter(::MaterialSwitch, SwitchCompatAdapter()))
        reg("LinearProgressIndicator", SubclassAdapter(::DelayedLinearProgress, ProgressBarAdapter()))
        reg("CircularProgressIndicator", SubclassAdapter(::DelayedCircularProgress, ProgressBarAdapter()))
        reg("MaterialTextView", TextWidgetAdapter { c: Context -> MaterialTextView(c) })
        reg("MaterialCheckBox", TextWidgetAdapter { c: Context -> MaterialCheckBox(c) })
        reg("MaterialRadioButton", TextWidgetAdapter { c: Context -> MaterialRadioButton(c) })
        reg("ShapeableImageView", sub({ c: Context -> ShapeableImageView(c) }, ImageViewAdapter()))
        reg("BottomSheetDragHandleView", sub({ c: Context -> BottomSheetDragHandleView(c) }, ImageViewAdapter()))
        reg("MaterialAutoCompleteTextView", sub({ c: Context -> MaterialAutoCompleteTextView(c) }, AutoCompleteAdapter()))
        reg("LoadingIndicator", SimpleViewAdapter { c: Context -> LoadingIndicator(c) })
        reg("MaterialButtonGroup", ButtonGroupAdapter { c: Context -> MaterialButtonGroup(c) })
        reg(
            "MaterialSplitButton",
            ButtonGroupAdapter { c: Context ->
                com.google.android.material.button
                    .MaterialSplitButton(c)
            },
        )
        reg("MaterialButtonToggleGroup", ButtonGroupAdapter { c: Context -> MaterialButtonToggleGroup(c) })
        reg(
            "SearchBar",
            sub({ c: Context ->
                com.google.android.material.search
                    .SearchBar(c)
            }, ToolbarAdapter()),
        )
        reg(
            "MaterialSearchView",
            sub({ c: Context ->
                com.google.android.material.search
                    .SearchView(c)
            }, FrameLayoutAdapter()),
        )
        reg(
            "TabItem",
            SimpleViewAdapter { c: Context ->
                com.google.android.material.tabs
                    .TabItem(c)
            },
        )
        reg("OverflowLinearLayout", sub({ c: Context -> OverflowLinearLayout(c) }, linear))
        reg("CircularRevealLinearLayout", sub({ c: Context -> CircularRevealLinearLayout(c) }, linear))
        reg("MaskableFrameLayout", sub({ c: Context -> MaskableFrameLayout(c) }, frame))
        reg("CircularRevealFrameLayout", sub({ c: Context -> CircularRevealFrameLayout(c) }, frame))
        reg("DockedToolbarLayout", sub({ c: Context -> DockedToolbarLayout(c) }, frame))
        reg("FloatingToolbarLayout", sub({ c: Context -> FloatingToolbarLayout(c) }, frame))
        reg("ListItemLayout", sub({ c: Context -> ListItemLayout(c) }, frame))
        reg("ListItemRevealLayout", SimpleViewAdapter { c: Context -> ListItemRevealLayout(c) })
        reg("CircularRevealGridLayout", sub({ c: Context -> CircularRevealGridLayout(c) }, GridLayoutAdapter()))
        reg("CircularRevealRelativeLayout", SimpleViewAdapter { c: Context -> CircularRevealRelativeLayout(c) })
        reg("CircularRevealCardView", sub({ c: Context -> CircularRevealCardView(c) }, MaterialCardViewAdapter()))
        reg("ListItemCardView", sub({ c: Context -> ListItemCardView(c) }, MaterialCardViewAdapter()))
        reg("CircularRevealCoordinatorLayout", sub({ c: Context -> CircularRevealCoordinatorLayout(c) }, CoordinatorLayoutAdapter()))
        reg("QuickContactBadge", sub({ c: Context -> android.widget.QuickContactBadge(c) }, ImageViewAdapter()))
        reg(
            "CheckableImageButton",
            sub({ c: Context ->
                com.google.android.material.internal
                    .CheckableImageButton(c)
            }, ImageViewAdapter()),
        )
    }
}

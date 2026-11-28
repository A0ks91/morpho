# Changelog

All notable changes to Morpho are documented here. Format follows Keep a Changelog.

## [Unreleased]

### Changed
- Checked again with javap on Material 1.14.0 whether rail `headerMarginBottom`, `expandedMinWidth` and `expandedMaxWidth` can be done without reflection, and decided not to ship them. `headerMarginBottom` is only copied into the header's layout params inside `addHeaderView`, and Morpho adds no header, so there is nothing to set. The two widths are read only inside a private measure step that applies to the expanded rail alone; the public stand-ins (`setMinimumWidth`, a fixed layout width) also change the collapsed rail, so they would not match real Material. Nothing was added, so no behavior differs from Material.
- Compose tint modes are now checked by pixel against Android's own `PorterDuffColorFilter` (src_in, src_over, src_atop, multiply, screen, add), on opaque, half-transparent and fully transparent pixels. All six match within 2 of 255 per channel, so the mapping (multiply uses Compose Modulate, which is what Android uses) needed no change.
- The unit-test JVM now uses only the quick compiler (`-XX:TieredStopAtLevel=1`, one compiler thread). Measured on the 2 GB box, same settings, no cache: `:app:testDebugUnitTest` went from 3 min 7 s to 2 min 4 s (about 34% faster), all tests green. Tests are short and start many sandboxes, so the full optimizing compiler only used memory and CPU.
- The 14 AppCompat internal views (ButtonBarLayout, ActionBarContainer, DialogTitle and the like) are registered in their own class, so an AppCompat version where one is missing or locked skips those types (logged) instead of failing the whole AppCompat set. Lint now reports zero RestrictedApi findings for morpho-appcompat (it was 14).
- Material widgets that only exist in newer Material are registered in separate classes, so an older Material skips just those types instead of failing the whole set (1.13 lacks ListItem* and OverflowLinearLayout; 1.12 also lacks MaterialButtonGroup, toolbars and LoadingIndicator). `-Pmorpho.runtimeMaterialVersion=X` runs the unit tests on another Material: on 1.13.0 6 of 364 view tests fail and on 1.12.0 45, all because the tests themselves read attrs through getters that Material added later. Morpho itself does not crash.
- A rare attr whose Android or Material method is missing or not accessible in the installed library version (`NoSuchMethodError`, `IllegalAccessError`) no longer crashes: it is logged once and skipped from then on (no cost on the normal path). `-Pmorpho.materialVersion=X` builds morpho-material against another Material version. Lint `RestrictedApi` is off for morpho-material because every flagged setter is a normal public method called without reflection.
- Unit-test memory follows the machine: heap is a quarter of RAM between 512 MB and 2 GB, and the test JVM restarts every 20 classes below 4 GB RAM, every 60 below 8 GB, never at 8 GB or more (`-Pmorpho.test.heapMb`, `-Pmorpho.test.forkEvery` override).
- TextInputLayout `cursorColor` and `cursorErrorColor` are skipped below Android 10 (API 29) instead of crashing, and the slider tick modes use Material's own constants. Found by running lint on morpho-material, which now runs online. Lint reports no errors except 27 deliberate uses of Material's restricted (library-group) setters, such as the rail content container and the collapsing toolbar max lines; they are normal public methods at runtime, with no reflection.
- Fixed calls that need a newer Android than the minimum (API 24): the autoSize attrs (API 26), firstBaselineToTopHeight, lastBaselineToBottomHeight and the allCaps read in the text snapshot (API 28) are now skipped on older phones instead of crashing. Found by running Android lint, which now works on this box: the lint run was blocked by a crash inside one lint check (the thread checks, `WrongThread` and `ThreadConstraint`), which the modules now turn off. Lint reports zero errors for core, xml and compose; appcompat reports only intended uses of AppCompat internals.
- Compose native: `@color/x`, `@android:color/x`, `?attr/colorPrimary`, `?colorPrimary` resolve through the Context for image tint, MaterialButton backgroundTint/textColor and background/cardBackgroundColor; image `tintMode` (src_in, src_atop, multiply, screen, add, src_over) is honoured; shapes support `cornerFamily` (cut or rounded), per-corner `cornerSize*` and a `shapeAppearance` style (read through the Context, no reflection; fractions as percent).
- Compose native Spinner popup: the prompt is the popup title (`spinner-prompt`, only when set) and the selected row is highlighted and marked selected (`spinner-item-N`). Pixel tests added for the tab row indicator, TextInputLayout and Spinner. The Material icon paths from the previous change were diffed against google/material-design-icons (no differences).
- Compose native: search, clear, password eye and RatingBar star now draw the Material icon paths (scaled 24x24 path data, parsed once and cached) instead of hand-drawn lines; a selected chip shows a check icon (`chip-check-N`). The path strings were checked against the official google/material-design-icons SVG sources (same commands and numbers); pixel tests check that they draw.
- baselineAlignedChildIndex: pooled views are now keyed by the exact index they hold (`<type>#baseline<index>`), so a reused view always has the index the layout wants; a held index that points past the real child count marks the view as not poolable.
- The rare attrs of a node are found when the layout is compiled (a sorted key list on the blueprint), so a first inflate no longer scans the node; a node with none skips the rare-attr step entirely.
- Compose native Spinner looks like the classic Spinner (value, drop arrow, underline) instead of an outlined button; opening and selection behave as before.
- Compose native TextView `lines` is now exact (it reserves that many lines, not only a maximum), and `minLines` is read.
- Compose native ChipGroup no longer uses the experimental FlowRow and FilterChip: it has its own wrapping layout and a selectable chip made from stable APIs (same selection and action behavior).
- Rare attrs (Material, AppCompat, framework extras) are now looked up only for the attrs a node holds, and the matched handlers are remembered on the blueprint. JVM microbench, ns per apply for a blueprint inflated again: TextView 205 to about 80, MaterialButton 278 to about 20, TextInputLayout 559 to about 15. First inflate of a new blueprint is about equal to before.

### Added
- NavigationRailView `contentMarginTop` and `scrollingEnabled` work without a theme overlay: the rail passes both to its content container, whose setters are public, so they are set there (same call the constructor makes); a reused rail goes back to the theme's value. A test compares a rail built from a real style with one built from these attrs (same padding, scrolling, menu top, width). This replaces the rail overlay from the previous change. Still unsupported: `headerMarginBottom` (only applied when a header is added, which Morpho does not do) and `expandedMinWidth`/`expandedMaxWidth` (read only inside a private measure method).
- Material attrs that are only read in a view's constructor now work without reflection: `ViewAdapter.constructionOverlay(blueprint)` returns a theme overlay (a style resource shipped in morpho-material) and the pool keeps views per overlay, so reuse never mixes values. Supported: BottomAppBar `addElevationShadow`, `removeEmbeddedFabElevation`; NavigationRailView `scrollingEnabled`. `measureBottomPaddingFromLabelBaseline` (navigation bar and rail) is set through the menu view's public setter and restored on reuse. Limit: overlays are fixed styles, so only on/off attrs fit; arbitrary dimensions (rail contentMarginTop, headerMarginBottom, expandedMin/MaxWidth) cannot be made at runtime because Android needs a resource id for each value.
- `baselineAlignedChildIndex` also works on LinearLayoutCompat (the AppCompat set registers it), and a view that took the index is now pooled apart and reused for layouts that set it again (its old index must still fit the new children) instead of being dropped.
- Compose native: ImageView `tint`, MaterialButton `backgroundTint` and `textColor`, and MaterialCardView `cardCornerRadius`, `radius` and `cardBackgroundColor` are now applied.
- Compose native TabLayout: `tabMode=scrollable` uses a scrollable tab row, and TabItem children give the tab labels when there is no `tabs` attribute.
- Compose native SearchView shows a drawn search icon and a clear button that empties the query (reports `action:`), and TextInputLayout `endIconMode=password_toggle` has an eye button that shows or hides the text.
- Compose native RatingBar: stepSize 0.5 gives half stars (tap the left half of a star), and the stars are drawn as vector shapes instead of text glyphs.
- LinearLayout `baselineAlignedChildIndex`, applied after the children are added (an index with no child behind it is skipped). Android cannot reset it, so a view that took it is dropped on release instead of pooled.
- `docs/COVERAGE_LAYOUT.md`: every `layout_*` key per parent type, generated from the layout-param sources by `LayoutParamAttributeTableTest`, which also checks that each key really changes the LayoutParams.
- `autoSizePresetSizes` on TextView as an inline sp list ("12,14,18"), since a layout cannot reference an array resource. Navigation bar `labelMaxLines` and `labelFontScalingEnabled` now have real test assertions.
- Compose native path: RadioGroup (single selection), ChipGroup (single or multi selection) and SearchView.
- Compose native path: TextInputLayout (hint, helper, error, prefix, suffix), TabLayout and MaterialDivider.
- Compose native path: Spinner (dropdown) and RatingBar.
- Compose native path: AppCompat and Material aliases (TextView, Button, CheckBox, RadioButton, ImageView, cards, CoordinatorLayout, LinearLayoutCompat, ToggleButton), text attributes `lines`, `textAllCaps`, `letterSpacing`, `ellipsize`, EditText `inputType` password, `singleLine`, `maxLines`, and `enabled` on Button, EditText, CheckBox, Switch and RadioButton.
- Module split: `morpho-core`, `morpho-xml`, `morpho-compose` (depends only on core), `morpho-appcompat`, `morpho-material`, `morpho-extras`, `morpho-bom`; `:app` is the umbrella with bridge code and tests.
- Material and AppCompat coverage sweeps 1 to 8 (Slider, Chip, FAB, MaterialButton, TabLayout, NavigationRail, BottomAppBar, cards, switches, progress indicators, TextInputLayout, NavigationView items, drawable and style references, tab sizing), AppCompat internals, Carousel layout managers, date, time and bottom sheet actions. Exact lists with skip reasons are in docs/SUPPORTED.md.
- Abstract `ViewGroup` type resolves to FrameLayout.
- Compose: `NativeLayoutParser` and `NativeSpecMapper` fun interfaces with composition locals; `MorphoNative` takes `lists` as a parameter; shimmer placeholder `MorphoShimmerPlaceholder`; View `ShimmerDrawable` (both opt-in).
- Cold-inflate numbers in docs/PERFORMANCE.md (JVM only).
- Slider and RangeSlider attributes (`valueFrom`, `valueTo`, `stepSize`, `value`, `values`) with clamping and step snapping; `animateLayoutChanges` on any ViewGroup; Chip `checkedIconTint`, state-list colors and `ensureMinTouchTargetSize`; BottomNavigationView `itemBackground` and typed-store readers.
- Developer control (`MorphoView`): find views by layout id, read and set attributes by name through the same adapters as layouts, attach click, text-change and refresh listeners.
- Lists: RecyclerView `layoutManager` (linear, grid, staggered), `spanCount`, `orientation`, `reverseLayout`, `hasFixedSize`, `itemAnimator`; `MorphoListAdapter` (background DiffUtil, view types, headers/footers, item click, load-more); `Morpho.inflate(context, blueprint)` for item templates. ListView `dividerHeight`, `choiceMode`, `fastScrollEnabled`, `stackFromBottom`; GridView reads typed values.
- FlexboxLayout (container attrs and child `order`, `flexGrow`, `flexShrink`, `flexBasisPercent`, `alignSelf`) and SwipeRefreshLayout (`refreshing`, `colorScheme`, `progressBackgroundColor`, `distanceToTrigger`). New dependencies `androidx.swiperefreshlayout:swiperefreshlayout:1.2.0` and `com.google.android.flexbox:flexbox:3.0.0`, which apps receive transitively.
- Runtime modules (`MorphoModules`): load, replace and unload code in a running app (new classes, view adapters, layout actions) from a dex jar with a mandatory SHA-256; atomic replace with rollback. See docs/RUNTIME_MODULES.md. Not device-verified.
- Explicit API mode (strict) for the library: `internal` by default, `public` only for types developers use or that public signatures expose.
- Binary input: `Morpho.inflateSync/inflateAsync/parseBlueprint` accept a `ByteArray` (MRPH) beside JSON, XML and MorphoML.
- Full layout params: LinearLayout, FrameLayout, ConstraintLayout (constraints, bias, ratio, chains), CoordinatorLayout, RelativeLayout rules, GridLayout cells, `layout_gravity`, margin start/end/horizontal/vertical.
- More views: EditText family, CheckBox, RadioButton/Group, ToggleButton, SeekBar, ImageButton, View, Space, Switch, TextClock, Chronometer, Spinner, ViewFlipper, MaterialDivider, FAB, MaterialCardView, MaterialToolbar, AppBarLayout, Slider, RangeSlider, DrawerLayout, NavigationView, CollapsingToolbarLayout, BottomAppBar, MaterialSwitch, Linear/CircularProgressIndicator.
- More attributes: 15 text attrs, ImageView adjustViewBounds/maxWidth/maxHeight/cropToPadding, paddingHorizontal/Vertical, measureAllChildren, columnWidth, cardMaxElevation, contentPaddingStart/End, editable, tab inlineLabel/unboundedRipple/background, color state lists (`backgroundTintList`, `strokeTint`, `iconTintList` as a color or a state map).
- Faster JSON: hand-written `JsonLayoutScanner` (about 18% faster than the Moshi-based path in the benchmark). See docs/PERFORMANCE.md rounds 4 and 5.
- Android layout XML importer (`AndroidXmlImporter`, hand-written single-pass scanner): XML to LayoutNode, MorphoML or MRPH binary; `MoshiStreamingParser` auto-detects XML. See docs/XML_IMPORT.md.
- Disk layout cache uses a binary container (`MRPC`) instead of a JSON wrapper, and stores the layout pre-compiled to MRPH (with its data block) so warm starts skip text parsing. MRPH version 3 carries the data block (imports and variables); version 2 files still decode.
- Benchmarks: opt-in JVM microbenchmark of JSON vs MorphoML vs MRPH binary (size, parse, write), compile and diff, with measured numbers in docs/PERFORMANCE.md. `TypedAttributeArray` now has structural equality so `BlueprintDiffer` no longer reports every node as changed.
- Incremental reload: re-inflating into a container that already shows a Morpho tree now patches it in place with `ViewPatcher` and `BlueprintDiffer` (same view instances, only changed attributes and children touched; changed types or removed attributes rebuild just that node).
- MorphoML, Morpho's own layout language: `MorphoMlParser`, `MorphoMlWriter`, format auto-detection, linter support, docs/LANGUAGE.md.
- Theme tokens: `"@token/name"` values resolved from `MorphoTheme` with light and dark variants (follows system night mode).
- `MorphoLinter`: validates layout JSON (syntax, types, attributes, duplicate ids) without inflating.
- `SduiEngine`: pluggable `LayoutHttpClient`, optional disk cache, offline fallback to the last cached layout.
- `MorphoEngine` with constructor DI behind the static `Morpho` facade.
- Typed binding end to end.
- `MorphoViewModel` exposing a single immutable `MorphoUiState` StateFlow.
- Stateless Compose API: `rememberMorphoLayoutState`, `MorphoLayout`, sealed `MorphoLayoutState`.
- JSON layout schema (`docs/morpho-layout.schema.json`) with a test that keeps it in sync.
- Apache 2.0 license, maven-publish/signing config, JitPack config, tag-triggered release workflow.
- `:sample` application module; `:app` is the library.

### Fixed
- Compose: one gradient brush per spec and no state-set allocation for views without state backgrounds (not benchmarked).
- Flaky list-diff test now waits for the diff to settle.
- ImageView `scaleType` was never applied; `ViewBlueprint.hasAttr` and `getStringAttr` ignored typed strings.
- Saving state for text over 65535 UTF-8 bytes no longer fails (long-text record).
- Padding rules lived in three places with different behavior; now one `PaddingResolver` (side > horizontal/vertical > padding).
- Removed the unused Moshi dependencies and rules from the library module.
- `MorphoDelegate.onDestroy` no longer clears the shared transient view pool.
- The `tag` attribute is a real attribute (`Attr.TAG`) applied to `View.tag`.
- Compile is about 4x faster (single pass, primitive typed arrays); `PackedAttributeArray` has structural equality.
- Removed committed `gradle/wrapper/dists` files from git.
- Ternary evaluation, ViewModel reads, `rebindAll` cross product, id 0 collisions, 128-slot limit.
- Fixes from review rounds 1 to 3 (see PR #1).

# Android layout XML import

`MoshiStreamingParser.parse` detects input starting with `<` and routes it to `AndroidXmlImporter`
(single-pass pull parser). Also: `AndroidXmlImporter.toMorphoMl(xml)` and `toBinary(xml)`.

Mapping: package stripped from tags; `android:id` -> id; `layout_width/height` (`fill_parent` -> `match_parent`),
weight and margins (Start/End -> left/right) -> layoutParams; `onClick` -> ActionBinding;
`contentDescription` -> accessibility; `@{...}` -> bindings; other `android:`/`app:` attributes -> typed attributes;
`tools:` and `xmlns` skipped; `<merge>` -> FrameLayout; `include`, `fragment`, `ViewStub` skipped with a warning.
Dimension strings such as `16dp` resolve through `ResourceResolver`.

## include, fragment and ViewStub

The importer no longer drops these. They become `Include`, `Fragment` and `ViewStub` nodes, and the same names work in MorphoML (`Include(layout: "row")`) and JSON.

- `Include`: replaced at inflate time by the named layout. The include's `id`, layout params and `visibility` override the loaded root's. Cycles, missing layouts and nesting past 16 levels leave an empty FrameLayout and log a warning; they never crash.
- `ViewStub`: stays lazy. It inflates as a hidden FrameLayout; call `Morpho.inflateStub(view)` to load its layout and show it.
- `Fragment`: becomes a FrameLayout slot tagged `morpho.fragment:<class>`. Call `Morpho.attachFragments(root, activity)` with the hosting `FragmentActivity` to create and attach them; each node gets a result (the fragment or the reason it failed). A missing class or a missing androidx.fragment never throws.

Layouts are found by name in assets (name, `.json`, `.mml`, `.xml`), or through `Morpho.setLayoutSource { name -> InputStream? }`.

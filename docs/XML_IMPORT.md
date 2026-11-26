# Android layout XML import

`MoshiStreamingParser.parse` detects input starting with `<` and routes it to `AndroidXmlImporter`
(single-pass pull parser). Also: `AndroidXmlImporter.toMorphoMl(xml)` and `toBinary(xml)`.

Mapping: package stripped from tags; `android:id` -> id; `layout_width/height` (`fill_parent` -> `match_parent`),
weight and margins (Start/End -> left/right) -> layoutParams; `onClick` -> ActionBinding;
`contentDescription` -> accessibility; `@{...}` -> bindings; other `android:`/`app:` attributes -> typed attributes;
`tools:` and `xmlns` skipped; `<merge>` -> FrameLayout; `include`, `fragment`, `ViewStub` skipped with a warning.
Dimension strings such as `16dp` resolve through `ResourceResolver`.

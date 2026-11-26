# Changelog

All notable changes to Morpho are documented here. Format follows Keep a Changelog.

## [Unreleased]

### Added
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
- `MorphoDelegate.onDestroy` no longer clears the shared transient view pool.
- The `tag` attribute is a real attribute (`Attr.TAG`) applied to `View.tag`.
- Compile is about 4x faster (single pass, primitive typed arrays); `PackedAttributeArray` has structural equality.
- Removed committed `gradle/wrapper/dists` files from git.
- Ternary evaluation, ViewModel reads, `rebindAll` cross product, id 0 collisions, 128-slot limit.
- Fixes from review rounds 1 to 3 (see PR #1).

# Examples

Two screens. The first is written four ways (XML, typed XML, MorphoML, JSON and binary all load to the same tree); the
second, the dashboard, is written three ways (JSON, MorphoML, binary). `ExamplesTest` in the app module fails if the
formats of either screen ever disagree, and if a committed file is not exactly what its writer produces.

| File | What it is |
| --- | --- |
| `screen.xml` | plain Android layout XML, the form an Android project already has |
| `screen.typed.xml` | the same screen as typed XML: every value says where it goes and what it is |
| `screen.mml` | MorphoML, written by `MorphoMlWriter` from `screen.xml` |
| `screen.json` | JSON |
| `screen.mrph` | MRPH binary, written by `MorphoBinary.encode` from `screen.xml` |
| `dashboard.json` | a second, richer screen, written by hand in JSON |
| `dashboard.mml` | the same dashboard as MorphoML, written by `MorphoMlWriter` |
| `dashboard.mrph` | the same dashboard as MRPH binary (version 4, because it is a named document) |
| `broken.xml` | a layout with three mistakes |
| `broken.expected.txt` | what `AndroidXmlImporter.verify` reports for it, with line numbers |
| `morpho-attr-ids.txt` | the sample app's committed custom attribute id catalog: name and id per line, assigned once and never reassigned |
| `morpho-view-type-ids.txt` | the sample app's committed view type id catalog, same rule |
| `patches/` | view patches: `dashboard.ops.json` (inline) and `dashboard.mvp` (binary) |
| `custom-view/` | a `Gauge` view with its own attributes, and its own catalog pair |
| `multi-root/` | one document with three roots as `document.mrph`, and its own catalog pair |
| `rollback/` | two generations of one patch, `headline-v1.mvp` and `headline-v2.mvp`, for the scoped rollback |

## The id catalogs belong to an app

The two catalog files are one pair per app, never shared. The files in this folder's root are the sample app's pair (its
build points the KSP processor at them). `custom-view/` and `multi-root/` each carry their own pair, because a catalog
fixes the id of every name that app declares and a second app must not move them. A new example app brings its own pair.

## The dashboard

The first screen is deliberately plain. `dashboard.json` covers what a real screen adds on top of it: Material views
(`MaterialCardView`, `TextInputLayout` with `TextInputEditText`, `Slider`, `Chip`, `MaterialButton`), a two-way binding
(`"text": "@={state.query}"`, so the view writes back to the variable), a dotted-path binding (`@{user.profile.name}`),
an event with a target (`navigate` to `detail`), RTL-aware margins (`marginEnd`), accessibility fields including focus
order, and a document name. The name is why its binary is version 4: it travels as a `@name dashboard` directive in
MorphoML and as the document-name flag in binary, so a hot-update patch registered under `dashboard` applies however
the layout is loaded.

All three dashboard files have to agree with each other, and the committed MorphoML and binary have to be exactly what
the writers produce. Regenerate them after changing `dashboard.json`:

```sh
UPDATE_EXAMPLES=1 ./gradlew :app:testDebugUnitTest --tests '*ExamplesTest'
```

## Converting

In code:

```kotlin
val plain = AndroidXmlImporter.import(xml)                  // Android XML
val typed = AndroidXmlImporter.import(typedXml, typed = true) // typed XML
val problems = AndroidXmlImporter.verify(xml)                // every problem with its line
val mml = AndroidXmlImporter.toMorphoMl(xml)
val binary = AndroidXmlImporter.toBinary(xml)
```

From the command line, with `gradle :morpho-core:cliJar` and
`java -jar morpho-core/build/libs/morpho-cli.jar`:

```sh
# Android XML -> MorphoML
java -jar morpho-cli.jar import-xml examples/screen.xml examples/screen.mml
# MorphoML -> MRPH binary
java -jar morpho-cli.jar to-binary examples/screen.mml examples/screen.mrph
# MRPH binary -> MorphoML
java -jar morpho-cli.jar to-text examples/screen.mrph examples/screen.mml
```

## Why typed XML

Plain XML makes the reader guess: `2` is an Int, `true` is a Boolean, `16dp` is a
dimension, and `@{state.title}` is a binding. Typed XML says it instead, using the
same markers MorphoML uses: `as:` (attribute, string), `ai:` (attribute, int),
`ab:` (attribute, boolean), `ps:` (layout param, string), `pf:` (layout param,
float), `es:` (event), `bs:` (binding), `is:` (id), `ds:` (content description).
`import(xml, typed = true)` refuses a value with no marker, a marker that does not
match the attribute, or a value that does not fit its type, so nothing is guessed.
`docs/XML_IMPORT.md` has the full rules.

## The broken layout

```sh
$ java -jar morpho-cli.jar import-xml examples/broken.xml /tmp/out.mml
```

`broken.xml` fails instead of converting, with all three problems and their lines:

```
line 4: android:layout_width="wide" is not a dimension (16dp, 0dp, match_parent, wrap_content)
line 11: android:text="@string" is not a resource reference (@type/name or @+id/name)
line 14: duplicate id 'row', already declared on line 8
```

## Patches

`patches/dashboard.ops.json` is what a manifest `layoutPatches` entry carries inline: three ops on the dashboard, a
`set` (headline text size and color), a `replace` (the filter chip becomes a button and keeps the attributes the op does
not say), and a `remove` (the slider). `patches/dashboard.mvp` is the same patch as the compact binary a manifest
delivers by `url`. The test applies both to `dashboard.json` and checks they give the same tree, that an op whose target
is missing is skipped without failing the rest, and that the committed `.mvp` is exactly what `ViewPatchBinary.encode`
writes.

```kotlin
val (layout, ops) = ViewPatchBinary.decode(bytes)   // "dashboard", the three ops
val patched = ViewPatcher.apply(tree, ops).root
```

## A custom view

`custom-view/gauge.json` is one `Gauge` with four attributes of its own. The attribute names are declared in
`custom-view/morpho-attr-ids.txt` and the type in `custom-view/morpho-view-type-ids.txt`; the test seeds the ids from
those files the way generated code does, registers the view, and inflates the layout:

```kotlin
CustomViews.register("Gauge", { Gauge(it) }) {
    intAttr("gaugeMax", default = 100) { v, x -> v.max = x }
    floatAttr("gaugeLevel", default = 0f) { v, x -> v.level = x }
    stringAttr("gaugeUnit") { v, x -> v.unit = x }
    boolAttr("gaugeAnimated", default = true) { v, x -> v.animated = x }
}
```

## A multi-root document

Only binary and code carry several roots; JSON and MorphoML hold one. `multi-root/document.mrph` has three roots
(`toolbar`, `content`, `footer`), written in the version 5 binary, which needs the id catalogs, so the test installs the
pair beside it first. It checks the round trip, the root order, and that `inflateRoot(document, "content")` inflates
one root and `inflateDocument` all three.

## Rolling back by scope

`ScopedStateStore` keeps versioned, sealed files under a dotted scope: `activity.main`, then `.page.home`, `.area.feed`,
`.view.card`. The test saves `rollback/headline-v1.mvp` then `headline-v2.mvp` in each of the four scopes and shows that
rolling back the view, the page (`rollbackScope`) or the activity goes back one generation for that scope's own files
only, never the scopes nested under it or above it. A patch that does not decode (`applyOrRollback`) restores the
previous generation by itself.

Regenerate the binary files after changing a patch or the document:

```sh
UPDATE_EXAMPLES=1 ./gradlew :app:testDebugUnitTest --tests '*ExamplesSurfaceTest'
```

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
| `morpho-attr-ids.txt` | the committed custom attribute id catalog: name and id per line, assigned once and never reassigned |
| `morpho-view-type-ids.txt` | the committed view type id catalog, same rule |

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

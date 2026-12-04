# Android layout XML import

`MoshiStreamingParser.parse` detects input starting with `<` and routes it to `AndroidXmlImporter`
(single-pass scanner). Also: `AndroidXmlImporter.toMorphoMl(xml)`, `toBinary(xml)`, `verify(xml)`.

Mapping: package stripped from tags; `android:id` -> id (the only id attribute: another prefix's `id`, or a bare one, is refused, not silently treated as the view id); `layout_width/height` (`fill_parent` -> `match_parent`),
weight and margins (Start/End -> left/right) -> layoutParams; `onClick` -> ActionBinding;
`contentDescription` -> accessibility; `@{...}` -> bindings; other `android:`/`app:` attributes -> typed attributes;
`morpho:name` on the root element (prefix bound to `http://schemas.android.com/apk/morpho`) names the layout, its update identity for view patches; on a child, twice, or empty it is refused. `tools:` and `xmlns` skipped; `<merge>` -> FrameLayout; `include`, `fragment` and `ViewStub` become
`Include`, `Fragment` and `ViewStub` nodes that the engine expands when it inflates (see below).
Dimension strings such as `16dp` resolve through `ResourceResolver`.

## Verification

`import` either converts the whole document or throws. It never returns a half-read tree, and
`verify(xml)` returns the same problems as a list without converting. Every problem carries its line.

| Check | Example it refuses |
| --- | --- |
| well-formed: tags balance, values quoted, one root | `<LinearLayout><TextView></LinearLayout>` |
| root and element names are XML names | `<1View/>` |
| namespaces are known and declared | `xmlns:android="http://example.com/x"`, `foo:text="hi"` with no `xmlns:foo` |
| ids are references and unique | `android:id="title"`, two nodes with `@+id/title` |
| resource and theme references have the right shape | `@string`, `?attr/` |
| sizes and margins are dimensions | `android:layout_width="wide"` |
| size and nesting caps | over 8 MB of text, deeper than 200 levels |
| no document type declarations, entities, or instructions other than `<?xml ...?>` | `<!DOCTYPE layout [<!ENTITY x "y">]>` |

All problems are collected in one pass and listed together, up to 20 of them, so one run tells you
everything that is wrong instead of the first thing.

## Typed XML

Android XML does not say what a value is, so any reader has to guess that `true` is a Boolean and
`2` an Int. Typed XML writes the markers MorphoML writes, so the document says where each value goes
and what it is:

```xml
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:id="is:root"
    android:layout_width="ps:match_parent"
    android:layout_height="ps:wrap_content">

    <TextView
        android:id="is:title"
        android:layout_width="ps:match_parent"
        android:layout_height="ps:wrap_content"
        android:text="as:2"
        android:maxLines="ai:2"
        android:alpha="af:0.5"
        android:enabled="ab:true"
        android:textSize="as:18sp"
        android:onClick="es:openDetail"
        android:contentDescription="ds:Open detail"
        app:visible="bs:@{loading}" />
</LinearLayout>
```

The first letter is the destination (`a` attribute, `p` layout param, `e` event, `b` binding,
`i` id, `d` content description) and the second the type (`s` string, `i` int, `f` float,
`b` boolean). `AndroidXmlImporter.import(xml, typed = true)`:

- refuses a value with no marker, and lists the markers it accepts
- refuses a marker whose destination disagrees with the attribute name, so a value can never land in
  the wrong place (`android:layout_width="as:16dp"` is an error, not a silent attribute)
- refuses a value that does not fit its marked type (`ai:two`)
- still accepts `android:id="@+id/title"`, because that form already says both

Typed XML and plain XML of the same screen produce the same tree; the markers only remove the guessing.
Nothing is inferred from a typed document, so `Result.inferred` is empty.

## Plain XML: what it inferred

Plain Android XML stays the default and works as before. Because every value is read from its text,
`Result.inferred` lists what the importer decided, one line per attribute:

```
android:text -> attribute string
android:maxLines -> attribute int
android:alpha -> attribute number
android:enabled -> attribute boolean
android:text -> binding binding expression
```

So a guess that matters is visible in the result instead of silent.

## include, fragment and ViewStub

- `Include`: replaced at inflate time by the named layout. The include's `id`, layout params and `visibility` override the loaded root's. Cycles, missing layouts and nesting past 16 levels leave an empty FrameLayout and log a warning; they never crash.
- `ViewStub`: stays lazy. It inflates as a hidden FrameLayout; call `Morpho.inflateStub(view)` to load its layout and show it.
- `Fragment`: becomes a FrameLayout slot tagged `morpho.fragment:<class>`. Call `Morpho.attachFragments(root, activity)` with the hosting `FragmentActivity` to create and attach them; each node gets a result (the fragment or the reason it failed). A missing class or a missing androidx.fragment never throws.

Layouts are found by name in assets (name, `.mrph`, `.json`, `.mml`, `.xml`), or through `Morpho.setLayoutSource { name -> InputStream? }`.


## Events Android XML lacks

`android:onClick` is a real Android attribute. Every other Morpho event name can be written the same way with the `app:` prefix, for example `app:onCloseIconClick="removeTag"` on a Chip or `app:onLongClick="pin"`. The importer turns each into the action of that event, as JSON and MorphoML do. Android Studio shows these as unknown attributes (they are Morpho's), but the layout still parses.

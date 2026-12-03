# Format reference: every symbol, prefix and code

This page lists what each marker, prefix and code means in the three layout formats, so you know what to write. A test (`FormatReferenceDocTest`) checks the tables on this page against the code, so a change in the code that this page does not follow fails the build.

The three formats describe the same tree (`LayoutNode`): MorphoML (text, `.morpho`), JSON, and MRPH binary. Android layout XML is imported into the same tree. All of them can be converted to each other.

## 1. Typed markers (MorphoML and typed XML)

A marker is two letters and a colon in front of a value: `is:hello`, `ai:12`, `bs:@{loading}`. The first letter says where the value goes. The second says what type it is. The parser then takes the value exactly as written, with no guessing.

In MorphoML an argument is `name=marker value`, for example `id=is:hello` and `maxLines=ai:12`. Only the first argument of a node may leave out the name (it is the text). In XML the marker is the start of the attribute value: `android:id="is:hello"`.

| first letter | where the value goes |
| --- | --- |
| `a` | view attribute |
| `p` | layout param |
| `e` | event (`action` or `action:target`) |
| `b` | binding expression |
| `i` | node id |
| `d` | accessibility content description |

| second letter | type | written as |
| --- | --- | --- |
| `s` | string | `as:Hello` or `as:"Hello, world"` |
| `i` | int | `ai:12` |
| `f` | float | `af:0.5` |
| `b` | bool | `ab:true` |

Examples, each meaning one thing:

| written in MorphoML | meaning |
| --- | --- |
| `id=is:hello` | the node id is the string `hello` |
| `text=bs:"@{user.name}"` | a binding: the `text` attribute follows `user.name` |
| `title=bs:12` | a binding whose expression is the string `12` |
| `maxLines=ai:12` | an attribute `maxLines` with the int `12` |
| `textSize=as:16sp` | an attribute with the string `16sp` (a dimension is read when it is applied) |
| `width=ps:match_parent` | a layout param with the string `match_parent` |
| `margin=pi:16` | a layout param with the int `16` |
| `onClick=es:navigate:detail` | an event: action `navigate`, target `detail` |
| `contentDescription=ds:"Open detail"` | the content description |

Rules:
- A quoted value is always a string, so `ai:"16"` is an error. A value that does not fit its type (`ai:abc`) is an error.
- The marker wins over the argument name: `id=as:root` is an attribute called `id`, not the node id.
- In typed XML the destination must agree with the attribute name (an `onClick` marked `a` is refused), and `android:id="@+id/title"` is still accepted without a marker because it already says both.
- A value with no marker is still read the plain way (numbers become Int or Float, `true` and `false` become Boolean, everything else is a string).

```morphoml
Column(id=is:root, padding=ai:16, width=ps:match_parent) {
  Text("Hello", textSize=ai:18, onClick=es:navigate:detail, contentDescription=ds:"Open detail")
}
```

```xml
<TextView
    android:id="is:title"
    android:text="as:Hello"
    android:maxLines="ai:2"
    android:enabled="ab:true"
    app:visible="bs:@{loading}"
    android:onClick="es:onSubmit"
    android:layout_width="ps:match_parent" />
```

An imported XML layout can carry the same update identity as the JSON `"name"` field: put a `morpho:name` attribute on the root element, with the `morpho` prefix bound to `http://schemas.android.com/apk/morpho`:

```xml
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:morpho="http://schemas.android.com/apk/morpho"
    morpho:name="home"
    android:orientation="vertical">
```

The name belongs on the root element only; a `morpho:name` on a child, a second one, or an empty one is refused. A view patch registered under that name then applies however the layout is inflated, cache key or not.

## 2. MorphoML names

A MorphoML document may open with one `@name` directive (`@name home`, or a quoted `@name "my layout"`). It is the layout's update identity, the same role as the JSON `"name"` field and the XML `morpho:name` attribute: a view patch registered under it applies however the layout is inflated, cache key or not. A second `@name`, an empty name, or an unknown `@directive` is an error. `MorphoMlWriter` emits the directive when the tree is named.

| MorphoML name | becomes |
| --- | --- |
| `Column` | `LinearLayout`, `orientation` vertical |
| `Row` | `LinearLayout`, `orientation` horizontal |
| `Box` | `FrameLayout` |
| `Text` | `TextView` |
| `Image` | `ImageView` |
| `Scroll` | `ScrollView` |
| any other name | used as the view type as written |

| alias | attribute |
| --- | --- |
| `size` | `textSize` |
| `color` | `textColor` |

An unmarked argument goes to one of these places by its name:

- `id` is the node id, and `contentDescription` is the accessibility description.
- Layout params (`width height margin ...`):

<!-- list:layoutParams -->
`width`, `height`, `margin`, `marginLeft`, `marginTop`, `marginRight`, `marginBottom`, `weight`, `marginStart`, `marginEnd`, `marginHorizontal`, `marginVertical`, `layoutGravity`

- Parent-specific layout params: any name starting with `constraint`, `constrain` or `layout_`, and these relative and grid names:

<!-- list:parentParams -->
`below`, `above`, `toLeftOf`, `toRightOf`, `toStartOf`, `toEndOf`, `alignParentTop`, `alignParentBottom`, `alignParentLeft`, `alignParentRight`, `alignParentStart`, `alignParentEnd`, `centerInParent`, `centerHorizontal`, `centerVertical`, `alignTop`, `alignBottom`, `alignLeft`, `alignRight`, `alignBaseline`, `row`, `column`, `rowSpan`, `columnSpan`

- Events (value is `action` or `action:target`):

<!-- list:events -->
`onClick`, `onLongClick`, `onFocusChange`, `onTextChanged`, `onTouch`, `onKey`, `onScrollChanged`, `onDoubleClick`, `onDrag`, `onHover`, `onGenericMotion`, `onCheckedChanged`, `onEditorAction`, `onProgressChanged`, `onItemSelected`, `onBlur`, `onFocusGained`, `onAttach`, `onDetach`, `onLayoutChange`, `onContextClick`, `onRefresh`, `onCloseIconClick`

- A string containing `@{...}` is a binding expression.
- Everything else is a view attribute.

## 3. Value syntax (all formats)

| written | meaning |
| --- | --- |
| `16`, `0.5`, `true`, `false` | Int, Float, Boolean |
| `16dp`, `14sp`, `#RRGGBB`, `#AARRGGBB` | dimension and color strings, resolved when applied |
| `match_parent`, `wrap_content` | size keywords (`fill_parent` is read as `match_parent`) |
| `@{expr}` | one-way binding: the view follows the variable |
| `@={expr}` | two-way binding: the variable follows the view too |
| `@string/x`, `@color/x`, `@drawable/x`, `@dimen/x`, `@style/x`, `@layout/x` | Android resource reference |
| `?attr/x` | theme attribute reference |
| `@token/x` | design token |
| `@id/x`, `@+id/x` | id reference (XML ids) |

## 4. JSON

A document is an object with `root` (required), optional `version` (int), optional `name` (string) and optional `data` (object). `name` is the layout's own update identity: a view patch registered under it (from a hot-update manifest) applies however the layout is inflated, cache key or not. Every node is an object. The schema is `docs/morpho-layout.schema.json`.

| key | value |
| --- | --- |
| `type` | view type, required (`LinearLayout`, `TextView`, ...) |
| `id` | string |
| `persistence` | `PERSISTENT` or `TRANSIENT` (default) |
| `attributes` | object of view attributes |
| `layoutParams` | object of layout params |
| `children` | array of nodes |
| `interaction` | object: event name to action binding |
| `accessibility` | object, see below |
| `focusable` | boolean |
| `touchMode` | `CONSUME`, `PROPAGATE` or `INTERCEPT` |
| `bindings` | object: attribute name to expression |

Action binding: `action` (required), `target`, `debounceMs` (int), `preventDoubleTap` (bool), `doubleTapWindowMs` (int), `validator`.

Accessibility: `contentDescription`, `nextFocusDown`, `nextFocusUp`, `nextFocusLeft`, `nextFocusRight`, `nextFocusForward`.

```json
{
  "version": 1,
  "root": {
    "type": "LinearLayout",
    "id": "root",
    "attributes": {"orientation": "vertical", "padding": "16dp"},
    "layoutParams": {"width": "match_parent", "height": "wrap_content"},
    "children": [
      {
        "type": "TextView",
        "attributes": {"text": "Hello @{user.name}", "maxLines": 2},
        "interaction": {"onClick": {"action": "navigate", "target": "detail", "debounceMs": 300}},
        "accessibility": {"contentDescription": "Open detail"}
      }
    ]
  }
}
```

## 4b. MVP (view-patch binary)

`ViewPatchBinary` is the binary container for hot-update view patches (the `layoutPatches` ops): what a manifest delivers by `url`, what gets persisted, and what restore decodes — no JSON parsing on the device. The JSON ops form stays accepted everywhere; this is the fast path.

```
"MVP" version(1 byte, currently 1)
layout name: varint byte length, UTF-8 bytes
op count:    varint
per op:      kind byte (0 set, 1 remove, 2 replace), target string, then:
  set:       attrs map, layoutParams map  -- count, then (key string, typed value) each
  replace:   varint byte length, MRPH bytes of the view node
  remove:    nothing
typed value: tag byte (0 null, 1 int, 2 long, 3 double, 4 false, 5 true, 6 string,
             7 map, 8 list), then the value; maps and lists nest
```

Integers are LEB128 varints (zigzag for signed values); a double is 8 fixed bytes. There is no string table: payloads are a handful of ops, so one forward pass writes and reads them. `ViewPatchBinary.encode(layout, ops)` is the build-side writer, `decode` the reader; bad magic, a wrong version, truncation or trailing bytes are rejected.

## 5. MRPH binary

```
"MRPH" | version (1 byte) | string table | root node
```

Versions: 2 is a plain layout, 3 carries a data block (imports and variables) in front of the root, 4 also carries document names (the flag `F_DOCNAME` below) and always includes the data section, empty when the layout has no data block. The reader accepts versions 1 to 8 in the header check.

Integers are LEB128 varints (7 bits per byte, high bit set means more follow). Signed integers use zigzag first, so small negatives stay short. Float is 4 bytes and Double is 8 bytes, little endian.

String table: a count, then for each string its byte length and UTF-8 bytes. Every distinct string is stored once. Everywhere else a string is written as its index in the table.

Node: `type (string index) | flags (varint) | the parts the flags announce`, in this order: id, attributes, layoutParams, children, interaction, accessibility, bindings, persistence byte, focusable byte, touchMode byte. A map is a count followed by (key string index, value) pairs.

Node flag bits:

<!-- table:flags -->
| name | bit value | announces |
| --- | --- | --- |
| `F_ID` | 1 | id (string index) |
| `F_ATTRS` | 2 | attributes map |
| `F_PARAMS` | 4 | layoutParams map |
| `F_CHILDREN` | 8 | child count, then the child nodes |
| `F_INTERACTION` | 16 | event map to action bindings |
| `F_ACCESS` | 32 | accessibility block |
| `F_BINDINGS` | 64 | binding map (key index, expression index) |
| `F_PERSIST` | 128 | one byte: 0 `PERSISTENT`, 1 `TRANSIENT` |
| `F_FOCUSABLE` | 256 | one byte: 0 or 1 |
| `F_TOUCH` | 512 | one byte: 0 `CONSUME`, 1 `PROPAGATE`, 2 `INTERCEPT` |
| `F_DOCNAME` | 1024 | document name (string index), version 4 and up |

Value tags (one byte before every value):

<!-- table:tags -->
| name | tag | then |
| --- | --- | --- |
| `T_INT` | 0 | zigzag varint |
| `T_FLOAT` | 1 | 4 bytes |
| `T_FALSE` | 2 | nothing |
| `T_TRUE` | 3 | nothing |
| `T_STRING` | 4 | string index |
| `T_LIST` | 5 | count, then values |
| `T_MAP` | 6 | count, then (key index, value) pairs |
| `T_DOUBLE` | 7 | 8 bytes |
| `T_LONG` | 8 | zigzag varint |

Action binding block: one flags byte (1 target, 2 debounceMs, 4 preventDoubleTap, 8 doubleTapWindowMs, 16 validator), then the action string index, then the parts the flags announce in that order (target index, debounce varint, 0 or 1, window varint, validator index).

Accessibility block: one flags byte with a bit per field in this order: 1 `contentDescription`, 2 `nextFocusDown`, 4 `nextFocusUp`, 8 `nextFocusLeft`, 16 `nextFocusRight`, 32 `nextFocusForward`; then a string index for each set bit.

Worked example. The node `TextView` with id `hello` and attribute `maxLines` = 12 encodes to:

<!-- example:binary -->
`4D 52 50 48 02 03 08 54 65 78 74 56 69 65 77 05 68 65 6C 6C 6F 08 6D 61 78 4C 69 6E 65 73 00 03 01 01 02 00 18`

Read it as: `4D 52 50 48` is `MRPH`; `02` version; `03` three strings; `08` then `TextView`; `05` then `hello`; `08` then `maxLines`; the node starts at `00` (type is string 0), `03` flags (id and attributes), `01` id is string 1, `01` one attribute, `02` its key is string 2, `00` tag int, `18` zigzag of 12.

Corrupt or truncated input throws `MorphoBinaryException` and nothing else.

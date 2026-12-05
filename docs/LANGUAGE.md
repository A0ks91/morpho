# MorphoML

MorphoML is Morpho's own layout language. It reads and writes faster than JSON for UI trees, is easy to type by hand, and compiles to the same `LayoutNode` tree as the JSON format, so everything else (binding, pooling, caching) works unchanged.

```
Column(padding=16, width=match_parent) {
  Text("Hello @{user.name}", size=18sp, color=#333333)
  Row {
    Button("Go", onClick=navigate:detail, contentDescription="Open detail")
  }
}
```

The engine detects the format in that order: the MRPH binary magic first, then `{` at the first non-space character for JSON, and anything else is MorphoML. Files use the extension `.morpho`.

A document may open with one `@name` directive giving the layout its update identity, the same role as the JSON document's `"name"` field: a view patch registered under that name (from a hot-update manifest) applies however the layout is inflated, cache key or not. The value may be quoted or a bare word (`@name home`). A second `@name`, an empty name, or an unknown `@directive` is a syntax error. `MorphoMlWriter` emits the directive when the tree is named.

## Grammar

```
document  := directive* node
directive := "@name" ( quoted string | bare word )
node      := Name [ "(" args ")" ] [ "{" node* "}" ]
args      := arg ( "," arg )*
arg       := [ name "=" ] value        -- only the first argument may omit the name (it is the text)
value     := marker? ( "quoted string" | bare )
marker    := dest type ":"             -- a p e b i d, then s i f b; see Marked values and docs/FORMAT_REFERENCE.md
bare      := integer | decimal | true | false | word  (16dp, #333, match_parent ...)
comment   := "//" to end of line
```

Numbers, `true` and `false` become Int, Float and Boolean. Everything else is a string. A quoted value is always a string ("16" stays text).

## Marked values

A value may state where it goes and what type it is, which is what `MorphoMlWriter` writes:

```
Column(id=is:root, padding=ai:16, width=ps:match_parent) {
  Text("Hello", textSize=ai:18, onClick=es:navigate:detail, contentDescription=ds:"Open detail")
}
```

| first letter | where the value goes |
| --- | --- |
| `a` | view attribute |
| `p` | layout param |
| `e` | event (`action` or `action:target`) |
| `b` | binding expression |
| `i` | node id |
| `d` | accessibility content description |

| second letter | type |
| --- | --- |
| `s` | string |
| `i` | int |
| `f` | float |
| `b` | bool |

The parser reads the marker and takes the value as it is: no type guessing, and no lookup of where the argument goes. A marked value that does not fit its type is an error (`ai:abc` is not a valid int, `ai:"16"` is a quoted value). A value without a marker is read exactly as described above, so every hand-written document still loads; the marker wins over the argument name, so `id=as:root` is an attribute named `id`, not the node id. Write `MorphoMlWriter.write(node, typed = false)` for the plain form.

## Names

| MorphoML | Becomes |
| --- | --- |
| `Column` / `Row` | `LinearLayout` with `orientation` vertical / horizontal |
| `Box`, `Text`, `Image`, `Scroll` | `FrameLayout`, `TextView`, `ImageView`, `ScrollView` |
| any other name | used as the view type as is (`Button`, `RecyclerView`, ...) |
| `size`, `color` | `textSize`, `textColor` |

## Where each argument goes

- `id` is the node id.
- `width height margin marginLeft marginTop marginRight marginBottom weight` go to layout params.
- `onClick onLongClick onFocusChange onTextChanged` are actions: `onClick=navigate:detail` (action, then optional `:target`).
- `contentDescription` goes to accessibility.
- A string value containing `@{...}` is a binding expression.
- Everything else is a view attribute.

## Errors

Syntax errors throw `MorphoMlException` with a 1-based `line` and `column`. `MorphoLinter.lint(source)` reports them and also checks view types and attribute names.

## Writing

`MorphoMlWriter.write(node)` produces MorphoML that parses back to an equal tree. Not yet expressible: action options such as debounce, and focus-order accessibility fields. They are dropped when writing.

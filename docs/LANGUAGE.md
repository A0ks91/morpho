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

The engine detects the format from the first non-space character: `{` is JSON, anything else is MorphoML. Files use the extension `.morpho`.

## Grammar

```
document  := node
node      := Name [ "(" args ")" ] [ "{" node* "}" ]
args      := arg ( "," arg )*
arg       := [ name "=" ] value        -- only the first argument may omit the name (it is the text)
value     := "quoted string"           -- escapes: \" \\ \n \t
           | bare                      -- up to , ) ( whitespace; @{ ... } may contain anything
bare      := integer | decimal | true | false | word  (16dp, #333, match_parent ...)
comment   := "//" to end of line
```

Numbers, `true` and `false` become Int, Float and Boolean. Everything else is a string. A quoted value is always a string ("16" stays text).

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

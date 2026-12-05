# MRPH binary format (versions 2-5)

`MorphoBinary.encode(node)` and `MorphoBinary.decode(bytes)` convert a `LayoutNode` tree to and from a compact binary form. The engine's parser detects it by its magic bytes, so a binary layout can be passed anywhere JSON or MorphoML is accepted.

```
"MRPH" | version (1 byte)
attribute catalog id (varint, version 5 only) | view type catalog id (varint, version 5 only)
string table:  count | (byte length | UTF-8 bytes) ...      every distinct string once
data section (version 3 and up; always present from version 4 on, empty when the layout has none)
root count (version 5 only)
root node
```

Which version is written depends on what the document carries:

| version | what it adds |
| --- | --- |
| 2 | a plain single-root layout, everything by name |
| 3 | the data block: imports and variables |
| 4 | document names (a self-named layout) |
| 5 | id-based payload: node types travel as view type ids and attribute keys as attribute ids, and the header carries both catalog fingerprints so a reader with a different catalog refuses the payload instead of mapping an id to the wrong name. The root count lives here too, so a document with more than one root is always version 5 |

Versions 2 to 4 keep decoding by name exactly as before, so old bytes stay readable. A tree is only written as version 5 when every type and attribute name in it has an id in the installed catalogs (see `MorphoCatalog`); otherwise the writer falls back to names.

Node: `type (string index, or view type id in version 5) | flags (varint) | parts announced by the flags`.
Flag bits: id, attributes, layoutParams, children, interaction, accessibility, bindings, persistence, focusable, touchMode, document name.

Integers are LEB128 varints (zigzag for signed numbers). Values carry a one-byte tag: Int, Long, Float, Double, true, false, string index, list, map.

Decoding is one forward pass. Corrupt or truncated input throws `MorphoBinaryException` and never anything else; counts are bounded by the bytes left, so bad data cannot trigger huge allocations. `FormatFuzzTest` feeds random corruption in to check this.

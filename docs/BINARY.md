# MRPH binary format (versions 2-4)

`MorphoBinary.encode(node)` and `MorphoBinary.decode(bytes)` convert a `LayoutNode` tree to and from a compact binary form. The engine's parser detects it by its magic bytes, so a binary layout can be passed anywhere JSON or MorphoML is accepted.

```
"MRPH" | version (1 byte)
string table:  count | (byte length | UTF-8 bytes) ...      every distinct string once
data section (version 3 and up; empty on version 4 without a data block)
root node
```

Version 2 is a plain layout, 3 adds the data block (imports and variables), 4 adds document names.

Node: `type (string index) | flags (varint) | parts announced by the flags`.
Flag bits: id, attributes, layoutParams, children, interaction, accessibility, bindings, persistence, focusable, touchMode, document name.

Integers are LEB128 varints (zigzag for signed numbers). Values carry a one-byte tag: Int, Long, Float, Double, true, false, string index, list, map.

Decoding is one forward pass. Corrupt or truncated input throws `MorphoBinaryException` and never anything else; counts are bounded by the bytes left, so bad data cannot trigger huge allocations. A test feeds random corruption to check this.

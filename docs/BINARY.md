# MRPH binary format (version 2)

`MorphoBinary.encode(node)` and `MorphoBinary.decode(bytes)` convert a `LayoutNode` tree to and from a compact binary form. The engine's parser detects it by its magic bytes, so a binary layout can be passed anywhere JSON or MorphoML is accepted.

```
"MRPH" | version (1 byte)
string table:  count | (byte length | UTF-8 bytes) ...      every distinct string once
root node
```

Node: `type (string index) | flags (varint) | parts announced by the flags`.
Flag bits: id, attributes, layoutParams, children, interaction, accessibility, bindings, persistence, focusable, touchMode.

Integers are LEB128 varints (zigzag for signed numbers). Values carry a one-byte tag: Int, Long, Float, Double, true, false, string index, list, map.

Decoding is one forward pass. Corrupt or truncated input throws `MorphoBinaryException` and never anything else; counts are bounded by the bytes left, so bad data cannot trigger huge allocations. A test feeds random corruption to check this.

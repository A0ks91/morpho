# Proposals: language and formats

Status: proposals only. Nothing here is implemented, and no speed figure below is measured unless it says so. Each idea has to win a benchmark (same method as `docs/BENCHMARKS.md`) before it is kept. All numbers marked "measured" come from `docs/BENCHMARKS.md`, JVM on a shared single-core box, not a phone.

## Where the time goes today

Measured, 601 nodes: JSON 108,286 bytes, 611.6 us parse. MorphoML 68,900 bytes, 839 us parse (text, slower than JSON in that table's parser). MRPH binary 23,603 bytes, 143.9 us decode. A cache hit on an already parsed tree is 62.7 us. So binary decode is about 4x faster and about 4.6x smaller than JSON, and a cache hit is another 2x on top. Inflation of Views (not format work) is a separate, larger cost on a device and is not covered here.

Likely remaining costs in the binary path (a guess from the format layout, not profiled): turning string-table entries into strings, turning attribute names into ids by lookup, boxing values into `Any`, and building the whole tree even when a list shows only the first screen. Profile these first; the proposals below target them.

## 1. Binary format version 3

Aim: less work per node on decode, and the ability to skip work.

1. **Attribute ids instead of attribute-name strings.** The engine already has numeric attribute ids (`Attr`). Write the id as a varint for known attributes and a string-table index only for custom ones. Saves the name lookup per attribute. Tradeoff: the id table becomes part of the format contract, so ids must never be reused or renumbered (append-only, with a format version check). Expected: fewer string-table entries and a faster compile step; likely a double-digit percent on decode, to be measured.
2. **Lazy string table.** Keep the table as one byte range plus an offset index and decode a string only when first used. Tradeoff: a little more code in the decoder, and strings must be decoded on a thread that may be asked for them later. Expected gain is largest on big layouts where many strings are never shown.
3. **Subtree length prefix.** Write each child list with its byte length so a reader can skip a subtree without decoding it. This enables lazy list items and partial reads (only the visible rows). Tradeoff: about 1 to 3 extra bytes per container and a two-pass encoder (or back-patching). Expected: decode cost proportional to what is shown, not to the document size, for long lists.
4. **Typed attribute values packed by attribute kind.** The attribute id already says the type (color, dimension, int, bool, enum). Drop the per-value tag byte for known attributes and store a color as 4 bytes, a dimension as a varint of pixels-times-ten, an enum as one byte. Tradeoff: decoding a known attribute needs its kind table, and a wrong table silently misreads. Mitigation: version the kind table together with the ids. Expected: smaller files (maybe 10 to 20 percent, unmeasured) and no boxing for primitives.
5. **Shared dictionary per app release (optional).** Ship the common strings (type names, enum words) in the app and leave them out of each layout. Tradeoff: layouts become tied to an app version range, which hurts server-driven layouts that must work on older apps. Only worth it if size on the wire matters more than compatibility.
6. **Optional compression of the whole payload.** Skip for local layouts (decode time goes up). Consider only for network transfer, where HTTP already compresses.

Compatibility plan: decoder keeps reading version 2. Encoder writes 3 only when asked. A test round-trips every example in `examples/` through 2 and 3 and requires the identical `LayoutNode` tree, as today.

## 2. JSON form

JSON stays the readable, tool-friendly form, so the changes are small and avoid breaking existing layouts.

1. **Schema-checked canonical form.** Keep `docs/morpho-layout.schema.json` as the contract and add a canonical key order, so diffs and hashes are stable. No speed change; helps caching and review.
2. **Typed values without markers.** The schema knows each attribute's type, so `"width": "16dp"` and `"width": 16` could both be accepted and typed from the schema. Today a typed read needs the attribute's expected kind anyway. Tradeoff: two spellings for one thing. Keep one documented spelling and accept the other with a lint warning.
3. **Streaming parse.** Parse straight into the compiled blueprint without building the intermediate `LayoutNode`. Tradeoff: two code paths to keep identical (a test comparing both on every example is required). Expected: removes one allocation-heavy pass; measure before deciding, since the earlier attempt to save a pass in the MorphoML parser did not pay off (+1.1% against 0.4% noise).

## 3. Morpho language (MorphoML)

1. **Attribute shorthand for the common case.** `Text("Hi", size=18sp)` already works. Proposed: positional layout params for the most common pair (`Box(16, 8)` as padding) is rejected because it makes files harder to read for little gain.
2. **Include and style reuse in the language** (`style Card { ... }`, `use Card`). Reduces repeated attributes, which is exactly what makes MorphoML bigger than binary today. This changes size and author effort, not parse speed. Tradeoff: a resolver step and error messages that point into the style.
3. **Source maps from binary back to MorphoML lines** for debugging server-delivered binary layouts. Tradeoff: bigger dev builds only.

## Order I would try (each one only if it measures faster or smaller)

1. Subtree length prefix (enables lazy lists, easiest to measure).
2. Attribute ids in binary.
3. Typed value packing.
4. Lazy string table.
5. Streaming JSON parse.
Everything else only on request.

## Not covered

Device frame timings, View inflation cost, and R8 effects are unmeasured here: there is no device in this setup.

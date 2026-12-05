# Benchmarks

All numbers are JVM (Robolectric) medians on one dev machine. They compare changes to each other. They are not phone timings.

## Rerun

    MORPHO_BENCH=1 ./gradlew :app:testDebugUnitTest --tests "com.morpho.bench.*"

Every benchmark skips itself unless its environment variable is set, so the normal suite stays fast. `MORPHO_BENCH=1` covers most of them. Three use their own variable so they can be run without the rest: `MORPHO_INFLATE=1` (inflate head to head), `MORPHO_PARSER_CUTS=1` (parser cut variants), `MORPHO_XMLBIN=1` (Android XML against MRPH binary).

Each benchmark writes a Markdown file next to the module's build directory, under `app/build/`: `benchmark-results.md` (formats, import, compile, diff), `benchmark-results-runtime.md` (inflate, pool, ids, hashing), `parser-speedup.md`, `patch-benchmark.md`, `bindings-benchmark.md`, `compose-benchmark.md`, `pool-reuse-benchmark.md`, `viewpatch-benchmark.md`, `viewpatch-transport-benchmark.md`, `viewpatch-idlookup-benchmark.md`, `viewpatch-apply-profile.md`.

## Results (measured)

### Formats, import, compile, diff (`FormatBenchmark`)
| nodes | format | bytes | parse us | write us |
|---|---|---|---|---|
| 13 | JSON | 2330 | 15.9 | n/a |
| 13 | MorphoML | 1458 | 22.4 | 18.3 |
| 13 | MRPH binary | 641 | 3.6 | 8.7 |
| 121 | JSON | 21726 | 122.3 | n/a |
| 121 | MorphoML | 13780 | 210.9 | 172.9 |
| 121 | MRPH binary | 4723 | 27.3 | 64.6 |
| 601 | JSON | 108286 | 611.6 | n/a |
| 601 | MorphoML | 68900 | 930.1 | 801.2 |
| 601 | MRPH binary | 23603 | 143.9 | 323.6 |

### MorphoML parse: previous implementation against this one (`ParserSpeedupBenchmark`)

One JVM, both parsers warmed up together, rounds alternate which one goes first, and each figure is the minimum of 41 rounds of 20 parses (the minimum is the least disturbed round; this box has one CPU). The control row is the same parser against itself: anything of that size is noise.

| nodes | document | bytes before | bytes after | us before | us after | change |
|---|---|---|---|---|---|---|
| 121 | plain, bindings | 13780 | 13780 | 163.6 | 165.7 | +1.3% |
| 121 | plain vs marked | 13780 | 16015 | 166.3 | 157.4 | -5.4% |
| 121 | control, same parser twice | 13780 | 13780 | 165.9 | 165.2 | -0.4% |
| 121 | plain, no bindings | 11820 | 11820 | 148.4 | 150.8 | +1.6% |
| 121 | plain vs marked, no bindings | 11820 | 13815 | 150.8 | 151.0 | +0.2% |
| 121 | control, same parser twice | 11820 | 11820 | 150.6 | 150.7 | +0.1% |
| 601 | plain, bindings | 68900 | 68900 | 831.4 | 840.6 | +1.1% |
| 601 | plain vs marked | 68900 | 80015 | 842.2 | 795.7 | -5.5% |
| 601 | control, same parser twice | 68900 | 68900 | 839.2 | 839.7 | +0.1% |
| 601 | plain, no bindings | 58940 | 58940 | 752.3 | 763.8 | +1.5% |
| 601 | plain vs marked, no bindings | 58940 | 68855 | 777.0 | 773.9 | -0.4% |
| 601 | control, same parser twice | 58940 | 58940 | 774.6 | 771.9 | -0.3% |
| 601 | text parse vs cache hit (memory) | 80015 | 80015 | 1205.5 | 62.7 | -94.8% |

Reading it: reading each value once instead of twice did not pay off on its own (+1.1% and +1.5%, against a 0.4% noise floor). The second pass was already over bytes in cache, and folding the hash into the delimiter scan made the hot loop longer. What does pay off is the marked form the writer now emits: 5.5% faster with bindings, because a marked value skips both the type inference and the per-string `@{` search, and about level without bindings. The marked document is 80,015 bytes against 68,900 plain (+16%) and 108,286 for JSON (-26%).

Android layout XML import (602 nodes, 114538 bytes): 1333.7 us parse to LayoutNode
XML to MRPH, route XML to LayoutNode to binary: 1704.4 us total (import 1220.3 us, encode 406.3 us)

Compile (LayoutNode to ViewBlueprint, 601 nodes): 702.5 us (binding-aware path, the old compile: 2255.2 us)
Full-tree BlueprintDiffer walk (five views in one card changed, 601 nodes): 212.7 us

### Runtime (`RuntimeBenchmark`)

| area | case | median us/op |
|---|---|---|
| inflate | 13 views, Robolectric | 4108.2 |
| inflate | 121 views, Robolectric | 9033.3 |
| pool | acquire + release TextView | 79.5 |
| ids | stableViewId x1000 | 16.3 |
| modules | SHA-256 of 2 MB | 1150.9 |
| binding | parse one expression | 4.95 |
| binding | cached lookup (getOrParse hit) | 0.09 |
| binding | evaluate x100 | 12.8 |
| patch | LayoutDiff.diff, 32787 chars, one card changed | 236.3 |
| patch | LayoutPatcher.apply (hash checks included) | 276.0 |
| cache | DiskLayoutCache write (tiny entry, includes file IO) | 35.7 |
| cache | DiskLayoutCache read | 6.1 |

### Bindings (`BindingsBenchmark`)

| case | median us/op |
|---|---|
| 300 views, 2 expressions each, first bind | 85.0 |
| 300 views, first bind plus one 64-slot stack per view (what it did before) | 113.4 |
| 300 views, rebindAll | 104.7 |
| 100 views, 2 expressions each, first bind | 104.5 |
| 100 views, rebindAll | 36.7 |
| control, 300 cached expression lookups | 11.0 |

Reading it: the evaluation stack was the binder's own per-bind allocation, so removing it is worth 28.4 us on 300 views in the same process. The first case measured in a process runs hotter than the same work later on (JIT), so compare cases inside one run, not across runs.

### Layout patches (`PatchBenchmark`)

33,839 characters of MorphoML, one card changed: one edit carrying 7 characters.

| case | median us/op |
|---|---|
| LayoutPatcher.apply, one edit (splice path) | 659.8 |
| LayoutPatcher.apply, same change as two edits (line table path) | 890.9 |
| LayoutDiff.diff | 814.9 |
| sha256 of the text | 297.6 |
| sha256 with a digest reused across calls | 268.5 |
| toByteArray(UTF_8) of the text | 25.1 |
| MessageDigest.getInstance | 3.0 |

Reading it: a patch costs two SHA-256 passes over the text (the base it was made against, and the text it produces) and almost nothing else. Both checks stay, so the ceiling here is about 600 us and the work on the edit itself is the rest. The one-edit path is what a sender's patch looks like; the two-edit row is the same change through the general path, measured in the same run.

### Compose mapping (`ComposeBenchmark`)

| case | median us/op |
|---|---|
| map 601 nodes to native specs, no style object for plain nodes | 5862.5 |
| map 601 nodes to native specs, before | 6331.3 |
| walk 601 nodes, control | 21.0 |
| map 121 nodes, no style object for plain nodes | 1142.8 |
| map 121 nodes, before | 1279.8 |
| walk 121 nodes, control | 4.2 |
| map 601 nodes to native specs, earlier run on a slower machine state | 9238.0 |
| map 601 nodes, before the allocation work | 12044.4 |
| map 601 nodes, same session, before the key-string and set allocations were removed | 15595.5 |
| map 601 nodes, same session, after | 10927.9 |

Reading it: the last two rows are one session on a slower machine state than the rows above them (the 121-node case went 3037.9 to 2173.6 us). A sampling profile showed the per-state background key strings (`background` + capitalised state, built per node), the style-key scan and a `setOf` built per text node at the top; they are now built once. About 15 us per node earlier, and what it does per node is build a `NativeSpec.Style` with two insets, a corner-size list and a state-background map. Those were allocated whether or not the node used them; now only when it does. The control row (walking the same tree) moved 0.3% between the two runs, so the change is the mapping, not the machine.

### Module delta (one-off run, synthetic 2 MB file, no real dex)
Full 2,000,500 B, delta 61,437 B (about 33x smaller). Diff 10.6 ms, apply 0.76 ms.
Layout patches (text only, separate from modules): 140 B against 121,793 B for a full resend.
Bytes sent and end-to-end time are different numbers. Bytes were measured, not network time.

### View patches (`ViewPatchBenchmark`)

60 cards, 305 views, 33,319 chars of MorphoML; 3 ops (set + remove + replace), median us/op:

| case | us |
|---|---|
| MorphoMlParser.parse | 605.0 |
| ViewPatcher.apply | 23.2 |
| parse + apply (a patched layout's render load) | 630.5 |

Patching the parsed tree costs about 4% of parsing it, which is the order HOT_UPDATE.md describes as microseconds next to parsing. Writes `app/build/viewpatch-benchmark.md`.

### View patch transport: MVP binary against JSON (`ViewPatchBenchmark.transportComparison`)

46 ops (40 set, 5 remove, 1 replace), median us/op. The JSON read row is a lower bound for its side: it stops once the canonical ops text is hashed, before the per-op walk that still has to build the ops; the MVP row ends with the finished ops.

| case | JSON | MVP |
|---|---|---|
| bytes on the wire | 6,131 | 3,553 |
| write (canonical text / encode) | 158.9 | 37.6 |
| read (parse+hash / decode+hash) | 174.0 | 22.5 |
| ViewPatcher.apply (identical) | 9.2 | 9.2 |

Writes `app/build/viewpatch-transport-benchmark.md`.

### View patch id lookup (`ViewPatchBenchmark.idLookup`)

Deep, wide layout (depth 7 x branch 3, 3,280 views, 305,028 chars of MorphoML); 12 set ops aimed at the 12 last views in depth-first order (the worst case for a per-op tree walk), median us/op:

| applier | us |
|---|---|
| per-op tree walk (before) | 1505.2 |
| id index (after) | 244.9 |

The indexed applier walks the tree once to build the id map and keeps it exact across remove/replace (a duplicate id drops the index back to a fresh walk), so each later id lookup is a map read: about 6x faster for a 12-op patch on this tree, with the gap growing per op on bigger patches. Writes `app/build/viewpatch-idlookup-benchmark.md`.

## Not measurable here (device only)
- Real inflate and first-frame time on hardware (Robolectric does not draw or measure).
- Frame timing and jank, Compose recomposition cost on a device. No Compose timing is claimed: the JVM cannot capture it reliably (pixel capture times out under Robolectric).
- Dexloader loading a real dex file, and its startup cost.
- Cold start and the baseline profile gain. The profile rules are handwritten and unmeasured. A Macrobenchmark module is not added.

## Why MorphoML is bigger and slower than the binary form
MorphoML is about 36% smaller than JSON (68,900 against 108,286 bytes) because it drops quotes and braces, but it is still text and repeats every attribute name on every node. The MRPH binary form (23,603 bytes) stores names once. MorphoML parses slower than JSON because JSON has a single-pass scanner tuned over several rounds, while MorphoML decides per argument where it goes and what type its value is. Before and after (601 nodes, same machine): MorphoML parse 1057.6 to 930.1 us, write 900.9 to 801.2 us; JSON parse 655.5 to 611.6 us (noise is a few percent). For the fastest load use the binary form.

### Resource id lookup (JVM, Robolectric, 1000 names)

| path | us |
|---|---|
| Resources.getIdentifier | 386.8 |
| ResourceTable (from R.txt) | 44.4 |

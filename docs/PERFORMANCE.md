# Performance

**This file is a dated history of optimization rounds.** Each round was run on a different day on a shared VM, so numbers differ between rounds (the first table is older than the code in later rounds). For current numbers and how to rerun every benchmark, use `docs/BENCHMARKS.md`. Only compare rows inside one table.

These are measured numbers from a JVM microbenchmark, not estimates. Reproduce with:

```
MORPHO_BENCH=1 ./gradlew :app:testDebugUnitTest --tests '*FormatBenchmark'
```

(opt-in so normal CI stays fast; results are also written to `app/build/benchmark-results.md`.)

## Method

- Same layout tree (cards of 4 text views and a button) encoded as JSON, MorphoML and MRPH binary. The benchmark first asserts that all three decode to the identical tree.
- 80 warm-up rounds discarded, then 41 timed rounds of 20 iterations each; the value is the median round, in microseconds per operation.
- Machine: Intel Xeon Platinum 8375C @ 2.90 GHz, 1 vCPU, shared cloud VM, JDK on Linux, Robolectric test runner (hot loops are plain JVM code).
- This measures the JVM, not a phone. Absolute numbers on Android (ART) differ; the ratios between formats are the useful part. Expect noise of up to about 2x at the small sizes on a shared single core (see the 121-node JSON row). A device macrobenchmark and a baseline profile have not been run: they need a device.

## Results

| nodes | format | bytes | parse us | write us |
|---|---|---|---|---|
| 13 | JSON | 2330 | 12.1 | n/a |
| 13 | MorphoML | 1458 | 10.9 | 16.9 |
| 13 | MRPH binary | 641 | 1.9 | 3.7 |
| 121 | JSON | 21726 | 256.5 | n/a |
| 121 | MorphoML | 13780 | 103.2 | 48.6 |
| 121 | MRPH binary | 4723 | 14.8 | 27.6 |
| 601 | JSON | 108286 | 577.5 | n/a |
| 601 | MorphoML | 68900 | 519.4 | 255.3 |
| 601 | MRPH binary | 23603 | 72.8 | 140.5 |

Compile (LayoutNode to ViewBlueprint, 601 nodes): 908.1 us
Full-tree BlueprintDiffer walk (five views in one card changed, 601 nodes): 40.2 us

## Reading them

- Size: MorphoML is about 36% smaller than JSON, MRPH binary about 78% smaller (601 nodes: 108 KB, 69 KB, 24 KB).
- Parse: binary is the fastest at every size measured, about 8x faster than JSON at 601 nodes and 6x to 17x at the smaller sizes. MorphoML is faster than JSON at every size, by a small margin at 601 nodes.
- Compile to `ViewBlueprint` costs more than parsing the binary form, so the in-memory blueprint cache (reopen without parsing at all) and the incremental patch matter more than shaving more off parsing.
- Diff: walking a 601-node tree with `BlueprintDiffer` takes about 40 us, so deciding what changed is cheap next to rebuilding views.
- A bug found while measuring: `TypedAttributeArray` had no structural equality, so the differ reported every node as changed. Fixed since.

## Round 2: faster compile (same method, same run, 601 nodes)

| step | before | after |
|---|---|---|
| Compile LayoutNode to ViewBlueprint | 1150.6 us (binding-aware path, what `compile` used to do) | 280.9 us |

What changed: `compile` no longer collects binding declarations (they were thrown away anyway), resolves each attribute name once instead of three times, and builds the typed attribute arrays without boxed lists and Pair objects. `compileWithBindings` is unchanged and a test checks both paths give equal blueprints.

Also fixed: `PackedAttributeArray` compared by reference, so two equal blueprints were never `equals`. The machine was noisier in this run than in the first table (parse numbers are about 1.5x higher there), so only compare rows measured in the same run.

## Round 3: XML import and JSON keys (JVM, 601 nodes)

| step | before | after |
|---|---|---|
| Android XML import (602 nodes, 114 KB), android.util.Xml pull parser vs hand-written scanner | 3899.7 us (same run JSON 580.1 us, about 6.7x JSON) | 455.1 us (same run JSON 356.1 us, about 1.3x JSON) |
| JSON parse, `selectName` keys and integer fast path | 631.5 us | 600.0 us (about 5%, within noise) |

Run-to-run noise on this machine is up to 2x, so only the ratios inside one run are reliable. The JSON path is dominated by map and object construction, not key matching.

The XML numbers in this round were measured before the importer started verifying documents
(`docs/XML_IMPORT.md`): every attribute now also gets the namespace, reference, dimension and id checks,
which is a little more work per attribute in the same single pass. Not re-measured since; treat the
455.1 us row as the floor rather than the current cost.

## Round 4: XML to MRPH route (JVM, 602 nodes, same run)

Route used by `AndroidXmlImporter.toBinary`: XML to LayoutNode to MRPH.
Total about 620-640 us, of which import is about 430-440 us and encode about 156 us.

A direct XML to MRPH writer would skip the LayoutNode objects and attribute maps, so it can save at most part of the 156 us encode (about 25% of the route). It would also copy the importer's attribute typing and layoutParams routing into the writer, which breaks the single source of truth. I tried cheaper encoder tweaks first (header join without a second body copy, larger initial buffer, HashMap string table, one-byte varint fast path): no measurable change, so they were dropped. Decision: keep the node route until a device profile shows encode matters. Binary files should be produced at build time (the tooling API) and loaded as bytes, which is the 50-70 us path.

## Round 5: hand-written JSON scanner (JVM, 601 nodes, back-to-back runs)

JSON parse 365.8 us to 298.1 us (about 18% faster). The Moshi JsonReader and okio buffer are replaced by a single-pass scanner over the decoded String (`JsonLayoutScanner`): no token objects, substring for strings without escapes, a digit loop for small integers. Same tree as before. Whole numbers too big for Int now stay Long instead of becoming Float. MorphoML (320 to 331 us) and MRPH (50 us) are unchanged in the same runs. Machine noise is up to 2x, so read the ratio only.

## Round 6: allocation per op and an inflate profile (JVM, Robolectric, one JVM per row group)

Method: `ThreadMXBean.getThreadAllocatedBytes` around 300 iterations after 300 warmup runs (100 and 100 for inflate). A synthetic tree of N cards (LinearLayout with TextView, ImageView, Button), 41 and 161 nodes. A throwaway test did the measuring; it is not committed. Times vary up to 2x between runs, so read the bytes first.

| step | 41 nodes | 161 nodes |
|---|---|---|
| JSON parse to LayoutNode | 78.8 KB/op | 275.7 KB/op |
| compile to ViewBlueprint | 41.7 KB/op | 126-134 KB/op |
| inflate to real views | 544 KB/op | 2.14 MB/op |
| floor: build the same views by hand with plain Android calls | 528 KB/op | 2.09 MB/op |

- Inflate allocates about 2.5% more than building the same views by hand, so memory is at the floor for this tree. Parse and compile together are under 20% of inflate's bytes.
- A sampling profile of 161-node inflate (about 2400 samples): 81% of the time is inside `ViewPool.acquire`, which is the Android view constructor (the Button alone is 52%, mostly theme attribute resolution under Robolectric). Morpho's own `applyAttributes` work is about 15%, and no single Morpho function is above 3%.
- So there is no cheap hotspot left on this path. What helps is not constructing views at all: pooling, the blueprint cache and the incremental patch, which already exist.
- Not measured: a real device, where view construction costs differ from Robolectric.

## Round 7: reopen reuse

Released views are now kept up to 128 per type (was 5 unless the app sets a size), so reopening a big screen
reuses every view. JVM A/B on a 161-node layout, same JVM, median of 120 runs: inflate with an empty pool about 10 to 12 ms,
inflate with a warm pool about 0.3 ms (release/reset of the old tree costs about 3 ms). An app that sets `ViewPool.poolSize`
or `PoolConfig` keeps exactly that size. JVM numbers, not device numbers.

Measured and left alone (round 7): resetting a recycled view costs about 3 ms for 161 views on the JVM; the profile is dominated by
`TextView.setText` inside Robolectric, not by Morpho code, so guarding the setters did not change the number. Startup
(`MorphoInitializer`) only registers callbacks and hooks, nothing to remove.

Pool cap A/B (JVM only, same JVM, close then reopen the same screen, median of 150; heap numbers are GC-noisy, about +-1 MB, so
treat them as order of magnitude): uniform 161-node screen: cap 5 = 13.7 ms, cap 20 = 3.8 ms, cap 64 = 2.1 ms, cap 128 = 0.4 ms.
Mixed 40-view screen of 10 view types: cap 5 = 4.0 ms, cap 20 = 2.5 ms, cap 64 = 1.3 ms, cap 128 = 0.5 ms.
The pool only keeps views that were actually released, so what it retains is bounded by the biggest screen that was closed
(roughly 1 to 1.5 MB on the JVM for the 161-node screen) and `MemoryPressureManager` trims it. No device numbers yet.

## Cold inflate (JVM, Robolectric)

One run of a 91-view layout (30 rows of LinearLayout, TextView and MaterialButton) in a fresh test JVM, in microseconds of wall time: registerAll 423,000; first parse and compile 29,000, then 2,300 to 3,800 on later runs; first inflate 888,000, then 200,000 to 250,000 on the next four. So a cold first inflate costs about 680 ms more than a warm one here, and almost all of that is class loading and Robolectric's own setup, which is not Morpho code. These are JVM numbers from one run on a small machine, not device numbers; a real device needs a baseline profile and a real startup trace to say anything about cold start, and none was measured. Nothing was changed because of this run.

## Opt-in shimmer placeholder

`ShimmerDrawable` (View side, `com.morpho.view.placeholder`) and `MorphoShimmerPlaceholder` (Compose) show a sweeping highlight while a layout loads. They are not used anywhere by default, so they cost nothing unless called. The drawable animates only while started and visible and reuses one gradient across frames; the Compose version reads its animated value only while drawing, so it does not recompose its parent. Use it as the `placeholder` of `MorphoComposableLazy`, or set the drawable as a view's background and call `start()`. Its animation cost was not benchmarked.

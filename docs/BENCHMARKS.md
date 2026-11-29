# Benchmarks

All numbers are JVM (Robolectric) medians on one dev machine. They compare changes to each other. They are not phone timings.

## Rerun

    MORPHO_BENCH=1 gradle :app:testDebugUnitTest --tests "com.morpho.bench.*"

Both classes skip themselves unless `MORPHO_BENCH=1`, so the normal suite stays fast.
Results land in `app/build/benchmark-results.md` (formats, import, compile, diff) and `app/build/benchmark-results-runtime.md` (inflate, pool, ids, hashing).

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

### Module delta (one-off run, synthetic 2 MB file, no real dex)
Full 2,000,500 B, delta 61,437 B (about 33x smaller). Diff 10.6 ms, apply 0.76 ms.
Layout patches (text only, separate from modules): 140 B against 121,793 B for a full resend.
Bytes sent and end-to-end time are different numbers. Bytes were measured, not network time.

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

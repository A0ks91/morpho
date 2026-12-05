# Baseline profile

`morpho-core`, `morpho-xml`, `morpho-material` and `morpho-compose` each ship a `src/main/baseline-prof.txt`. The core one lists the
packages every layout load touches (parse, compile, inflate, pool, adapters); the others list their own view and adapter packages. An app that uses these libraries merges the rules into its own profile at build time, so ART can
precompile those methods at install and the first screen starts faster.

**What this is and is not.** These are hand-written wildcard rules. They were NOT measured on a device (no device was
available), so no start-up gain is claimed. The libraries build with the file in place and each AAR contains it (checked). `:app:assembleRelease` with R8 still succeeds. I did not confirm that the sample app's final APK contains the merged profile, because that needs a device-side check (`adb shell cmd package compile -f -m speed-profile` and `dumpsys package dexopt`).

## Make a real, measured profile (needs a device or emulator)

1. Add a `macrobenchmark` module (`com.android.test`) with `androidx.benchmark:benchmark-macro-junit4` and
   `androidx.profileinstaller` in the app.
2. Write a `BaselineProfileRule` test that starts the sample app and inflates a few Morpho screens (parse, inflate, patch).
3. Run it (`./gradlew :macrobenchmark:connectedAndroidTest`) and copy the generated `baseline-prof.txt` over these files.
4. Compare cold start with `StartupTimingMetric` and `CompilationMode.None()` against `CompilationMode.Partial()` before and
   after, and keep the profile only if it is faster.

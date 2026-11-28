# Tests on a real device

Two kinds of tests exist.

| Kind | Where it runs | Command |
| --- | --- | --- |
| Unit tests (about 3000, Robolectric) | Any computer, no phone needed | `./gradlew :app:testDebugUnitTest` |
| Device smoke tests (`app/src/androidTest`) | A real phone or an emulator, API 24 or newer | `./gradlew :app:connectedDebugAndroidTest` |

The device tests check that the guarded attrs (autoSize needs API 26, baseline attrs API 28, cursor colors API 29,
newer Material setters) never crash on that device, and that the key views inflate to their own classes.
Run them on one old phone (API 24 to 28) and one new phone to cover both sides of the guards.

What was checked on the development machine: the device test APK builds (`:app:assembleDebugAndroidTest`).
It was not run, because the machine has no `/dev/kvm` and no emulator system image, so no emulator can start there.

## Release build

`./gradlew :app:assembleRelease` runs R8 on the library and succeeds (48 s with `-Xmx1300m`; it does not finish
in reasonable time with a 400 MB heap on a 2 GB machine). The app keep rules keep all of `com.morpho.**`, so R8 does
not rename or remove Morpho classes. A real minified host app should use the per-module `consumer-rules.pro` files.

## Not done

Startup time, scrolling smoothness and baseline profiles can only be measured on a device. They are not
generated or measured here, and no speed claim is made for them.

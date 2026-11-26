# Runtime modules

Load new or changed code into a running app with `MorphoModules`.

1. Write a class that implements `MorphoModule` (public no-arg constructor). In `install(scope)` register view adapters (`scope.registerAdapter`) and layout actions (`scope.registerAction`).
2. Build it into a dex jar (d8) and ship the file (download, push, sdcard-free private dir).
3. Load it: `MorphoModules.load(context, "name", file, "com.x.MyModule", expectedSha256)`.
   Loading again with the same name replaces the module atomically; a failing new version rolls back to the old one.
4. `MorphoModules.unload("name")` removes everything the module registered.

Safety: the SHA-256 is mandatory and checked before the file is opened. The file is copied into the private code cache and made read-only (Android 14+ requirement). Only load code you trust and whose hash you got over a trusted channel.

Limits: views already inflated keep their old classes until re-inflated. Android does not unload classes; reloading many times grows memory until the process restarts. Not verified on a device (JVM tests use a pass-through class loader).

## Trust boundary

- Modules are loaded only by code the app developer writes. Nothing in Morpho (layouts, actions, the network layer, the SDUI engine) calls `MorphoModules.load`; a layout cannot ask for code to be loaded. Keep it that way: never wire a layout action or server response to `load`.
- The expected SHA-256 is the trust anchor. It must come from a source the attacker cannot change: a constant compiled into the app, or a value delivered inside a signed channel. A hash fetched from the same server and over the same path as the file proves nothing.
- The hash is checked on the source file, the copy is re-checked after copying, and an existing stored copy from an earlier load is re-hashed and replaced if it no longer matches.
- A module runs with the full permissions of the app. The hash says "this is the file I expected", not "this file is safe".
- Not covered by tests, needs a real device: loading through `DexClassLoader` (tests use a pass-through loader), the read-only requirement on Android 14+, behavior when a module's classes conflict with the app's, memory growth after many replacements.

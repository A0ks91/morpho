# Runtime modules

Load new or changed code into a running app with `MorphoModules`.

This is the low-level loader. For the managed end-to-end flow on top of it — a manifest endpoint, channels, staged rollout, patch chains, a server kill switch, crash-loop protection and metrics — use `MorphoUpdate` and read `docs/HOT_UPDATE.md`.

1. Write a class that implements `MorphoModule` (public no-arg constructor). In `install(scope)` register view adapters (`scope.registerAdapter`) and layout actions (`scope.registerAction`).
2. Build it into a dex jar (d8) and ship the file (download, push, sdcard-free private dir).
3. Load it: `MorphoModules.load(context, "name", file, "com.x.MyModule", expectedSha256)`.
   Loading again with the same name replaces the module atomically; a failing new version rolls back to the old one.
4. `MorphoModules.unload("name")` removes everything the module registered.

Signed alternative: `MorphoModules.loadSigned(context, name, file, entryClass, signature, verifier)` hashes the file, asks your `ModuleVerifier` to check the signature over that hash, then loads the same bytes.

Safety: the SHA-256 is mandatory (or the signature check for `loadSigned`) and checked before the file is opened. The file is copied into the private code cache and made read-only (Android 14+ requirement). Only load code you trust and whose hash you got over a trusted channel.

Limits: views already inflated keep their old classes until re-inflated. Android does not unload classes; reloading many times grows memory until the process restarts. Not verified on a device (JVM tests use a pass-through class loader).

## Trust boundary

- Modules are loaded only by code the app developer writes. Nothing in Morpho (layouts, actions, the network layer, the SDUI engine) calls `MorphoModules.load`; a layout cannot ask for code to be loaded. Keep it that way: never wire a layout action or server response to `load`.
- The expected SHA-256 is the trust anchor. It must come from a source the attacker cannot change: a constant compiled into the app, or a value delivered inside a signed channel. A hash fetched from the same server and over the same path as the file proves nothing.
- The hash is checked on the source file, the copy is re-checked after copying, and an existing stored copy from an earlier load is re-hashed and replaced if it no longer matches.
- A module runs with the full permissions of the app. The hash says "this is the file I expected", not "this file is safe".
- Not covered by tests, needs a real device: loading through `DexClassLoader` (tests use a pass-through loader), the read-only requirement on Android 14+, behavior when a module's classes conflict with the app's, memory growth after many replacements.

## Beyond views: services, classes and events

A module is not limited to view adapters and actions. Three more surfaces make it a
general runtime-update mechanism:

- **Services**: the host defines an interface and registers a default implementation
  (`MorphoModules.registerService("pricing", DefaultPricing())` at startup), then reads it
  at each use site with `MorphoModules.serviceAs<Pricing>("pricing")`. A module swaps the
  implementation with `scope.registerService("pricing", NewPricing())`; unloading or rolling
  back the module restores the previous one. This is how you "update specific code without an
  app update": Android cannot redefine a loaded class, so the indirection does it instead.
- **New classes**: `MorphoModules.loadClass(name, className)` / `newInstance(name, className)`
  reach any class in a loaded module, so a module can add classes the host never shipped.
- **Events**: `MorphoModules.addListener` reports `LOADED`, `REPLACED`, `ROLLED_BACK` and
  `UNLOADED`. Use it to re-inflate screens after a module swap, since views already inflated
  keep the classes they were created with.

What Android cannot do: patch an already-loaded class in place (no JVMTI-style redefinition
on ART), and unload a class once loaded (old versions stay in memory until process restart).

## Updating only what changed

Build side: `morpho-cli delta old.jar new.jar update.patch` writes a patch (`ByteDelta`). Device side:
`ModuleManager.applyPatch(context, name, patch, version, entryClass, sha256)` applies it to the stored copy of the
running module, then loads the result like any update, so the pinned SHA-256 of the full new file still decides.
A patch made for another file or a damaged patch gives a FAILED result and the running version stays. On a 2 MB
test file where 100 bytes changed, the patch is 126 bytes and applies in 0.17 ms (JVM; device not measured). A patch
is as small as the part of the file that survives: a rebuilt dex can shift a lot, so measure your own files. The same
`ByteDelta` works on layout text or binary layouts.
The patch is deflated when that makes it smaller (format marker `MPD2`; the older `MPD1` patches still apply). Measured on a real dex built with d8 (60 classes, 106 KB): changing one string gives a 694 B patch before and 599 B after; adding a method and a class, which shifts the id tables, gives 67,225 B before and 9,728 B after (full file 106,748 B). JVM numbers; a device was not used.

## Command line tool

`com.morpho.tooling.MorphoCli` (pure JVM) has: `import-xml`, `to-binary`, `to-text`, `delta`, `apply-delta`, `sha256` and `init`
(writes a small project: a layout, a module skeleton and notes; it never overwrites files). A delta is only bytes: after
`apply-delta` the result must still pass the pinned hash or signature check before it is loaded.

Build the runnable jar with `gradle :morpho-core:cliJar` (output `morpho-core/build/libs/morpho-cli.jar`, about 2 MB with the Kotlin runtime), then run `java -jar morpho-cli.jar <command> <files>`. Checked on a plain JVM: init, to-binary, to-text, sha256, delta, apply-delta and import-xml.

# Runtime modules

Load new or changed code into a running app with `MorphoModules`.

1. Write a class that implements `MorphoModule` (public no-arg constructor). In `install(scope)` register view adapters (`scope.registerAdapter`) and layout actions (`scope.registerAction`).
2. Build it into a dex jar (d8) and ship the file (download, push, sdcard-free private dir).
3. Load it: `MorphoModules.load(context, "name", file, "com.x.MyModule", expectedSha256)`.
   Loading again with the same name replaces the module atomically; a failing new version rolls back to the old one.
4. `MorphoModules.unload("name")` removes everything the module registered.

Safety: the SHA-256 is mandatory and checked before the file is opened. The file is copied into the private code cache and made read-only (Android 14+ requirement). Only load code you trust and whose hash you got over a trusted channel.

Limits: views already inflated keep their old classes until re-inflated. Android does not unload classes; reloading many times grows memory until the process restarts. Not verified on a device (JVM tests use a pass-through class loader).

# Morpho guidelines

The whole system in one place: what an app can do with Morpho, the exact structures it accepts, and the rules that keep updates safe. Each section ends with the doc that goes deeper. Install and first layout are in the top-level [README](../README.md).

## 1. The pieces

| Module | Holds | Add it when |
| --- | --- | --- |
| `morpho-core` | parsers, MorphoML, MRPH binary, compiler, differ, themes, linter, SDUI | always (comes with xml/compose) |
| `morpho-xml` | the View path: inflater, adapters, lists, control API | you inflate Views |
| `morpho-compose` | the Compose path: `MorphoLayout` host and the `MorphoNative` renderer | you render in Compose |
| `morpho-appcompat`, `morpho-material`, `morpho-extras` | AppCompat, Material3 and extra container views and attributes | you use those widgets |
| `morpho-update` | hot updates: `MorphoUpdate`, `MorphoModules`, signing | your app takes runtime code or patch updates (optional on purpose) |
| `morpho-ksp-processor`, `morpho-gradle-plugin` | build-time adapter generation, resource table, MRPH precompiling | you want the build-time tools |

One layout renders through both UI paths (Views and Compose), because every format parses into the same `LayoutNode` tree. Details: [README](../README.md), [API_REFERENCE.md](API_REFERENCE.md).

## 2. Layouts: one tree, four formats

Every layout is a tree of nodes. Write it as JSON, MorphoML, Android XML (imported) or MRPH binary; the format is auto-detected, and all four convert to each other.

A JSON document:

| field | required | meaning |
| --- | --- | --- |
| `root` | yes | the root node |
| `version` | no | document version (int) |
| `name` | no | the layout's update identity (see section 3) |
| `data` | no | imports and variables for bindings |

Each node:

| field | required | meaning |
| --- | --- | --- |
| `type` | yes | view type (`LinearLayout`, `TextView`, a registered custom type, ...) |
| `id` | no | string id; unique within the layout (section 3) |
| `attributes` | no | object of view attributes |
| `layoutParams` | no | object of layout params |
| `children` | no | array of nodes |
| `interaction` | no | event name to action binding |
| `accessibility` | no | content description and focus order |
| `bindings` | no | attribute name to `@{...}` expression |
| `persistence` | no | `PERSISTENT` or `TRANSIENT` (default) |
| `focusable` | no | boolean |
| `touchMode` | no | `CONSUME`, `PROPAGATE` or `INTERCEPT` |

MorphoML writes the same tree shorter, with optional typed markers (`ai:12`, `bs:@{x}`) that say where a value goes and what it is. Android XML is verified before import (well-formed, one root, known namespaces, unique ids, no DTD or entities) and becomes the same tree. MRPH is the pre-compiled binary form.

Deeper: [LANGUAGE.md](LANGUAGE.md), [XML_IMPORT.md](XML_IMPORT.md), [BINARY.md](BINARY.md), [FORMAT_REFERENCE.md](FORMAT_REFERENCE.md), [morpho-layout.schema.json](morpho-layout.schema.json) (editor completion, kept in step with the code by a test).

## 3. Naming and identity rules

Two different names matter, and they do different jobs.

**View ids.** A node's `id` (JSON `"id"`, MorphoML `id=...`, XML `android:id`) is the view's identity inside one layout. It is the only id: XML import refuses any other prefix's id attribute (`app:id`, `morpho:id`, a bare `id`), it does not silently treat it as the view id. Ids are unique per layout: the linter refuses duplicates and id-hash collisions ahead of time, and inflate refuses two different ids that would share one View id, naming both. There is one id per view and it is how patches and code find a view (`"id:title"`, `MorphoView.find`).

**Layout update identity.** This is the name a hot-update view patch uses to find the layout it edits. A patch applies to the first of these that has a registered patch:

1. the cache key the layout is inflated with,
2. its LayoutSources / include name,
3. the layout document's own name.

A document name makes a layout patchable however it is inflated, cache key or not. Each format carries it one way:

| format | document name |
| --- | --- |
| JSON | top-level `"name"`: `{"name": "home", "root": {...}}` |
| MorphoML | one `@name home` directive at the top of the file (quoted or bare word) |
| Android XML | `morpho:name="home"` on the root element, prefix bound to `http://schemas.android.com/apk/morpho` |

A second `@name`, an empty name, an unknown `@directive`, a `morpho:name` on a child, a second one, or an empty one is an error. `MorphoMlWriter` emits the directive when the tree is named. A self-named layout encodes as MRPH version 4 (older runtimes reject it cleanly); unnamed layouts keep versions 2 and 3, so nothing already shipped changes.

For patch storage a layout name must also be a safe file name: non-empty, at most 200 characters, no `/`, `\` or `..`. A manifest entry using an unsafe name fails the whole check.

## 4. View patches (`layoutPatches`)

A manifest's `layoutPatches` edit the views a layout already ships: set attributes, replace a view, remove a view. No new layout file and no code, so this path is Play-safe. One patch covers both renderers, because ops apply to the parsed tree.

**Ops format.** `ops` is a JSON array, applied in order, each op seeing the previous result:

```json
[
  {"op": "set", "target": "id:title", "attrs": {"text": "New headline", "oldKey": null}, "layoutParams": {"layout_height": "wrap_content"}},
  {"op": "replace", "target": "0/2", "view": {"type": "Button", "id": "cta", "attributes": {"text": "Try now"}}},
  {"op": "remove", "target": "#legacy_banner"}
]
```

| field | required | meaning |
| --- | --- | --- |
| `op` | yes | `set`, `remove` or `replace`; anything else is rejected at parse |
| `target` | yes | `"id:<viewId>"` (or `"#<viewId>"`), a child-index path `"0/2/1"` (`"path:0/2/1"` accepted), or `"root"` |
| `attrs` | `set` only, optional | merges into the view's attributes; a null value removes the key, keys not mentioned keep their values |
| `layoutParams` | `set` only, optional | same merge rule for layout params |
| `view` | `replace` only, required | one layout node object (same shape as a JSON node). The new view keeps what the op does not say: the old view's attributes carry over (the op's own values win), an op view without an id keeps the old view's id, and layout params are inherited when the op carries none (the `<include>` convention); children never carry over |

Semantics: `set` merges, `replace` swaps the whole view and its subtree at the old view's exact position, `remove` drops it (removing the root is refused). An op whose target is missing is skipped and logged (`ViewOpReport`), it never breaks rendering or stops the other ops. Attributes are applied per view type: each renderer reads only the attributes its view type supports, so a set or carried attribute the target type does not support is never applied.

**Delivery.** Ops arrive inline (`ops` array) or as an MVP binary payload by `url` (section 6). Both forms hash and sign the same way and can sit side by side in one manifest. A `"clear": true` entry retracts a layout's stored patch from the server (section 5).

Deeper: [HOT_UPDATE.md](HOT_UPDATE.md), runtime registry `com.morpho.core.inflate.ViewPatches`, applier `com.morpho.core.patch.ViewPatcher`.

## 5. The update manifest (exact structure)

Served at `Config.endpoint` as one JSON object. [morpho-update-manifest.schema.json](morpho-update-manifest.schema.json) is the machine-readable schema, kept in step with the parser by `UpdateManifestSchemaTest`.

Top level:

| field | required | meaning |
| --- | --- | --- |
| `version` | yes | manifest number, strictly increasing; a manifest at or below the last applied one is ignored |
| `channel` | no (default `"stable"`) | must match the configured channel or the manifest is skipped |
| `minAppVersion`, `maxAppVersion` | no | app `versionCode` window this manifest targets |
| `rollout` | no (default 100) | 0-100, a stable per-device percentage |
| `modules` | no | array of module entries (below) |
| `retract` | no | `true` rolls every installed module back, `["name", ...]` only those; the server-side kill switch |
| `layoutPatches` | no | array of view-patch entries (below) |

A module entry:

| field | required | meaning |
| --- | --- | --- |
| `name` | yes | module name |
| `version` | yes | int; ordering and patch hops key on it |
| `entryClass` | yes | class instantiated on load; must match `allowedEntryPackages` |
| `sha256` | yes | hash of the bytes that get loaded: the file for `url`, the patched result for `patchUrl`/`patches` |
| `url` | one of `url`/`patchUrl`/`patches` | full module file |
| `patchUrl` | one of the three | one ByteDelta patch against the stored running version; conflicts with `url` and with `patches` |
| `patches` | one of the three | base-versioned hops `[{"from": 3, "patchUrl": "..."}]`; `url` may sit beside them as the fallback |
| `signature` | yes when `Config.publicKey` is set | base64 over the signed text (section 7) |

A layout-patch entry:

| field | required | meaning |
| --- | --- | --- |
| `layout` | yes | the layout's update identity (section 3); unsafe names fail the whole check |
| `ops` | a patch: yes | inline ops array (section 4); conflicts with `url` |
| `url` | a patch: instead of `ops` | MVP binary payload (section 6); conflicts with `ops` |
| `sha256` | a patch: yes | of the canonical ops JSON for `ops`, of the exact payload bytes for `url` |
| `signature` | yes when `Config.publicKey` is set | base64 over the signed text (section 7) |
| `clear` | a retraction: `true` | retracts the layout's stored patch; carries no `ops`, `url` or `sha256` |

Rules that bite: a patch entry with both `ops` and `url`, or with neither, is rejected at parse. A clear entry with `ops` or `url` is rejected. A patch payload that cannot be fetched, fails its hash, or names a different layout fails the whole check, so the next check retries it. Entries apply in manifest order, so one manifest can clear a layout and re-patch it.

## 6. The MVP binary patch format

MVP (Morpho view-patch binary) is the library's own compact container for view-patch ops: what a `url` entry delivers, what gets persisted, and what restore decodes, with no JSON parsing on the device. The inline JSON ops form stays accepted everywhere; MVP is the fast path.

Build-side: `ViewPatchBinary.encode(layout, ops)` writes the payload; serve it at the entry's `url` with `sha256` over the exact bytes. Measured against the JSON path on a 46-op patch: about 40% smaller on the wire, several times faster to write and to read, identical apply cost ([BENCHMARKS.md](BENCHMARKS.md)). The byte layout is in [FORMAT_REFERENCE.md](FORMAT_REFERENCE.md) section 4b: magic `MVP` + version, layout name, then ops with typed values (null, int, long, double, boolean, string, nested maps and lists), replace views embedded as MRPH.

## 7. Signing and hashing (exact texts)

`sha256` is always checked, signed or not. When `Config.publicKey` is set, `signature` is required and verified over these exact texts (build-side, sign the same strings; `SignatureModuleVerifier` exposes them):

| what | signed text |
| --- | --- |
| manifest module entry | `morpho-update-entry:v2:<name>:<version>:<entryClass>:<sha256>` |
| `MorphoModules.loadSigned` (a file you already hold) | `morpho-module:<name>:<sha256>` |
| layout patch | `morpho-update-layoutpatch:v1:<layout>:<sha256>` |
| layout patch retraction | `morpho-update-layoutpatch-clear:v1:<layout>` |

A retraction signs a different text from a patch, so a patch signature can never be replayed as a retraction. Default algorithm `SHA256withRSA`. For inline `ops`, the hash covers the canonical JSON: object keys sorted, array order kept, no whitespace; `MorphoUpdate.canonicalJson` is public so build tooling canonicalizes with the client's exact rule.

## 8. The security model

The short version (the full threat model is [SECURITY.md](SECURITY.md)):

- Nothing runs unless the host configures and calls `MorphoUpdate`; an app without `morpho-update` cannot receive executable updates at all.
- Signatures are required by default (`allowUnsigned` is a deliberate opt-out), https only (`allowInsecureHttp` opts out), downloads restricted to the endpoint host plus `allowedHosts`, redirects never followed, optional certificate pinning, entry classes limited by `allowedEntryPackages`, stored modules re-hashed on every load, a download size cap, and every refusal a typed error.
- A stored module's signature binds name, version, entry class and hash, so editing update state cannot aim a rollback at different code.
- Persisted view patches are re-verified at restore (name, hash, seal, signature) and never trusted from disk.
- The `seal` is an HMAC-SHA256 under a key created per install: an AndroidKeyStore key when the device offers one (non-exportable, but Android Keystore does not guarantee hardware backing; that depends on the device and the key), otherwise a random key in the app's private files. It is a local tamper check that rejects hand-edited patches while the key stays protected, not a signature; the publisher signature is the strong guarantee.
- **Google Play boundary**: executable hot updates are for apps distributed outside Play. Data-only updates (server-driven layouts, `layoutPatches` view edits) are the Play-safe path. [HOT_UPDATE.md](HOT_UPDATE.md) has the policy links.

## 9. Persistence, restore and the update lifecycle

Applied view patches persist in one binary envelope per layout (`LayoutPatchStore`, `"MVP" 0x02`): the layout name, the patch's source bytes exactly as they arrived, the manifest `sha256`, the seal, and the signature when the app verifies. Call `MorphoUpdate.restoreLayoutPatches(context)` in `Application.onCreate` next to `configure`; anything that fails verification is dropped and the layout renders as shipped. `clearLayoutPatch(context, layout)` removes one by hand.

The rest of the lifecycle, each with its own section in [HOT_UPDATE.md](HOT_UPDATE.md): crash-loop protection (`enforceHealth` / `confirmHealthy`), the server kill switch (`"retract"`), rollback, patch chains, install metrics, Wi-Fi-only checks, download progress, ETag conditional checks and parallel downloads.

## 10. Errors

Every deliberate failure is a `MorphoException` with a stable `code`, an `area`, a `reason`, a fix `hint` and structured `context`. Catch `MorphoException` and switch on `code` or `area`; `MorphoUpdate.checkNow` reports through `Status` instead of throwing. Full hierarchy and code table: [ERRORS.md](ERRORS.md).

## 11. Where each topic lives

| topic | doc |
| --- | --- |
| Install, quick start, resources, events, lists | [README](../README.md) |
| This page: the whole system and its exact structures | GUIDELINES.md |
| Every public API by area | [API_REFERENCE.md](API_REFERENCE.md), [API_INDEX.md](API_INDEX.md) (generated) |
| MorphoML | [LANGUAGE.md](LANGUAGE.md) |
| Android XML import and typed XML | [XML_IMPORT.md](XML_IMPORT.md) |
| MRPH and MVP byte layouts, every marker and code | [FORMAT_REFERENCE.md](FORMAT_REFERENCE.md), [BINARY.md](BINARY.md) |
| Hot updates end to end | [HOT_UPDATE.md](HOT_UPDATE.md) |
| Runtime modules (low-level loader) | [RUNTIME_MODULES.md](RUNTIME_MODULES.md) |
| Threat model | [SECURITY.md](SECURITY.md) |
| Error hierarchy and codes | [ERRORS.md](ERRORS.md) |
| Supported views and attributes, known limits | [SUPPORTED.md](SUPPORTED.md), [COVERAGE.md](COVERAGE.md) |
| Measurements | [PERFORMANCE.md](PERFORMANCE.md), [BENCHMARKS.md](BENCHMARKS.md) |
| Schemas | [morpho-layout.schema.json](morpho-layout.schema.json), [morpho-update-manifest.schema.json](morpho-update-manifest.schema.json) |

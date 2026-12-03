# Security

This is the threat model and the layers Morpho puts between an attacker and your app's code or screens. It says what is built and tested today, and what is not built yet.

## Threat model

| Asset | Attacker | Goal |
| --- | --- | --- |
| App code at runtime (modules, patches) | Anyone who controls the network, the update server, a CDN, or the manifest | Make the app run code the developer never shipped |
| Screens (server-delivered layouts) | Same | Show a different UI, phish, hide or add actions |
| Stored modules and update state | Another app or a rooted user with file access | Swap a module file on disk |
| Payload-named classes | A manifest or layout that names a class | Reach a class the app never meant to expose |
| Resources | A very large or deeply nested payload | Crash or exhaust the app |

Out of scope: a compromised signing key, a compromised developer machine, a rooted device running a hostile debugger. Those defeat any client-side check.

## Layers for executable updates (`morpho-update`)

Built and covered by tests (`UpdateSecurityTest`, `MorphoUpdateTest`, `ModuleVerifierTest`, `MorphoModulesTest`):

1. **Locked by default.** Nothing runs unless the host app configures and calls `MorphoUpdate`. The module is optional, so an app without `morpho-update` cannot receive executable updates at all.
2. **Signature required.** `MorphoUpdate.configure` refuses a config with no `publicKey`. Unsigned operation needs `allowUnsigned = true`, a deliberate and visible opt-out. Every module needs a valid signature or nothing in the manifest is applied (`SIGNATURE_INVALID`).
3. **HTTPS only.** The built-in downloader refuses any non-https URL unless `allowInsecureHttp = true` (`UPDATE_POLICY`).
4. **Host allowlist.** The endpoint and every download must come from the endpoint's own host, or from hosts you list in `allowedHosts`. Redirects are never followed, so a redirect cannot leave the list.
5. **Certificate pinning (optional).** `pinnedKeySha256` pins server public keys (hex or base64 SHA-256). A chain with no match is refused.
6. **Class allowlist.** A manifest's entry class must start with a prefix in `allowedEntryPackages`, by default only the app's own package. A refusal happens before any download (`POLICY_VIOLATION`).
7. **Integrity on every load.** A stored module is re-hashed each time it loads, and a file that no longer matches its pinned SHA-256 is replaced or refused (`MODULE_HASH_MISMATCH`). The bytes that are hashed are the bytes that are stored and loaded. Modules are stored read-only.
8. **Download size cap.** `maxDownloadBytes` (default 64 MB) stops a huge response.
9. **Typed rejections.** Every refusal is a `MorphoException` with a code, context and fix hint (see [ERRORS.md](ERRORS.md)).

## Layers for layouts and parsing

Already in place: depth limits on the JSON, MorphoML, binary and XML parsers, size limits on layout downloads, a string-table cap on binding expressions, a nesting cap on expressions, and "clear errors over silent partial loads" (a malformed layout fails with a typed error, it does not half load). Layouts are data: nothing in a layout can load code.

10. **Signature covers name, version, entry class and hash.** A manifest entry's signature is over `morpho-update-entry:v2:<name>:<version>:<entryClass>:<sha256>`, so a tampered manifest cannot change the version or class under a valid name and hash. The class allowlist stays as a second layer.
11. **State edits cannot redirect a rollback.** Each saved record keeps the signature it was installed under. Before a rollback loads an old version, that signature is re-verified against the pinned key for exactly the saved name, version, class and hash. Editing `state.json` to point a rollback at another class or file is refused (`UPDATE_STATE`). This does not stop replaying a version that was genuinely signed earlier, and it does not authenticate fields that carry no code (such as the last manifest number); that part needs a Keystore seal and a device.

## Layers for server-delivered layouts (`SduiEngine`)

Built and covered by `LayoutSecurityTest`:

1. **HTTPS only** in the built-in downloader, unless `SduiConfig.allowInsecureHttp` is set (`NETWORK_POLICY`). The HotReload dev tool opts in because it talks to your dev machine.
2. **Host allowlist** (`SduiConfig.allowedHosts`): when set, other hosts are refused before any request and redirects are not followed. When empty, the host is whatever `baseUrl` you built the engine with.
3. **Optional payload signing** (`SduiConfig.layoutVerifier`, ready-made `SignatureLayoutVerifier`): the server sends the base64 signature of the layout body in `X-Morpho-Signature`. A missing or wrong signature rejects the layout and it is never cached (`PAYLOAD_SIGNATURE`). Off by default, because signing needs your server to sign.
4. Size cap (8 MB) on every layout response.

A custom `LayoutHttpClient` is your own transport: the https and host rules above do not apply to it, but the signature check does.

## Not built, and why

- **Authenticated update state file.** `state.json` lives in the app's private directory, which the Android sandbox protects from other apps. A seal key stored beside the file would not stop anyone who can already write the file, so it would be decoration. What bounds the damage today: module files are hash-checked on every load, signatures bind each module to your key, and entry classes are limited by the allowlist. A Keystore-backed seal (Android Keystore; hardware backing depends on the device and key) is possible and needs a device to verify.
- **Layout signing by default.** Needs server-side signing, so it is opt-in.

## What a signature does not do

A valid signature proves the file came from whoever holds your private key. It does not make the code safe, and it does not make executable downloads allowed on Google Play (see [HOT_UPDATE.md](HOT_UPDATE.md)). Keep the private key off the server that serves updates.

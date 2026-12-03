# Errors

Every failure Morpho raises on purpose is a `MorphoException`. Catch that one type and switch on `code`, or catch the subtype for the area you care about. A raw platform exception never crosses the public API by itself: when one is the real cause, it is wrapped and available as `cause`.

Codes are stable and safe to compare or log. Messages are written for people and may change.

## Hierarchy

```
MorphoException (code)
├─ MorphoParseException        PARSE, BINARY_FORMAT   (layout text and MRPH binary)
│    ├─ MorphoMlException      MorphoML syntax
│    └─ MorphoBinaryException  MRPH binary decoding
├─ MorphoInflateException      INFLATE                (view creation, duplicate ids)
├─ MorphoPatchException        PATCH                  (ByteDelta and layout patches)
├─ MorphoModuleException       MODULE_LOAD, MODULE_DEPENDENCY
│    └─ MorphoSignatureException  MODULE_SIGNATURE
├─ MorphoUpdateException       UPDATE_MANIFEST, UPDATE_DOWNLOAD, UPDATE_STATE, CONFIG
├─ MorphoNetworkException      NETWORK                (server-driven UI fetches)
└─ MorphoConfigException       CONFIG
```

Other codes on the base type: `COMPILE`, `BIND` (expression and binding errors), `RESOURCE`, `STATE`, `UNKNOWN`.

## Catching

```kotlin
try {
    Morpho.parseBlueprint(json).getOrThrow()
} catch (e: MorphoSignatureException) {
    // refuse the module, report e.message
} catch (e: MorphoException) {
    when (e.code) {
        MorphoException.Code.PARSE -> showLayoutError(e.message)
        else -> log(e.code, e)
    }
}
```

APIs that return `Result` (for example `Morpho.parseBlueprint`) carry a `MorphoException` as the failure. `MorphoUpdate.checkNow` reports problems through its `Status` and `message` instead of throwing.

## Argument and state errors

These use the same type, with their own codes: `ARGUMENT` for a call with a value that is not allowed (a bad backoff range, a negative attribute id, a view type out of range), `STATE` for persisted view state that is corrupt or an adapter used after its header or footer was removed, and `CACHE` for a corrupt layout cache entry. They are `MorphoException`, not `IllegalArgumentException` or `IllegalStateException`, so catch `MorphoException`.

## What is not wrapped

- Exceptions thrown by your own callbacks or module code pass through unchanged. They are your code's errors, not the library's.
- One internal signal stays a JVM `NoClassDefFoundError`: the optional-views registry uses it to mean "this optional widget library is not on the classpath", and the view registry catches it before it can reach you.
- Android framework errors inside a view you supply are not intercepted.

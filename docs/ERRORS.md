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

## What an error carries

Beyond the message, every `MorphoException` has structured fields:

- `code`: the exact situation (for example `PATCH_WRONG_BASE`). Safe to compare and log.
- `area`: the broad part of the library (`PARSE`, `INFLATE`, `BIND`, `PATCH`, `MODULE`, `UPDATE`, `NETWORK`, `STATE`, `ARGUMENT`, `CACHE`, `CONFIG`). Switch on this when you do not care about the exact code.
- `reason`: the short sentence. `message` is the reason plus the context and a fix line.
- `hint`: how to fix it. Each code has a default; a throw site can give a more specific one.
- `context` (`ErrorContext`, all fields optional): `source` (format, file or URL), `line`, `column`, `offset` (bytes), `viewType`, `viewId`, `attribute`, `expected`, `actual`, `className`, `methodName`, `module`, `url`.

Example, before and after (a patch made for a different file):

```
before: Patch is for a file of 100 bytes, this one has 50
after:  Patch is for a file of a different size
          at: ByteDelta patch
          expected: 50 bytes, found: 100 bytes
          fix: The patch was made for a different version of the file. Rebuild it against the version the device runs.
```

## Codes

| Area | Codes |
| --- | --- |
| PARSE | PARSE, PARSE_SYNTAX, PARSE_LIMIT, PARSE_MISSING_FIELD, XML_INVALID, BINARY_FORMAT, BINARY_BAD_MAGIC, BINARY_TRUNCATED, BINARY_CORRUPT, BINARY_UNSUPPORTED_VALUE |
| INFLATE | INFLATE, INFLATE_NO_ADAPTER, INFLATE_DUPLICATE_ID |
| BIND | BIND, BIND_LIMIT |
| PATCH | PATCH, PATCH_NOT_A_PATCH, PATCH_WRONG_BASE, PATCH_TRUNCATED, PATCH_CORRUPT |
| MODULE | MODULE_LOAD, MODULE_NAME, MODULE_HASH_MISMATCH, MODULE_BAD_ENTRY, MODULE_SIGNATURE, MODULE_DEPENDENCY |
| UPDATE | UPDATE_MANIFEST, UPDATE_DOWNLOAD, UPDATE_HTTP, UPDATE_STATE |
| Other | COMPILE, RESOURCE, STATE, NETWORK, ARGUMENT, CACHE, CONFIG, UNKNOWN |

## Catching

```kotlin
try {
    Morpho.parseBlueprint(json).getOrThrow()
} catch (e: MorphoSignatureException) {
    // refuse the module, report e.message
} catch (e: MorphoException) {
    when (e.area) {
        MorphoException.Area.PARSE -> showLayoutError(e.message)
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

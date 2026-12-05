package com.morpho.core.error

/**
 * Every error Morpho raises on purpose. A developer can catch this one type and switch on [code]
 * (exact situation) or [area] (the broad part of the library), or catch the area subtype they care about.
 * Raw platform exceptions never cross the public API on their own: where one causes a failure it is
 * wrapped as the [cause] of the typed error.
 *
 * Besides the message, an error carries structured [context]: where it happened (source, line, column or
 * byte offset), what was involved (view, attribute, class, method, module, url), what was expected and what
 * was found, and a short [hint] on how to fix it. [message] contains all of it, formatted; [reason] is the
 * short sentence on its own.
 *
 * Codes are stable API: they are safe to compare and log. Message wording may change.
 */
public open class MorphoException(
    public val code: Code,
    reason: String,
    cause: Throwable? = null,
    public val context: ErrorContext = ErrorContext.EMPTY,
) : RuntimeException(format(code, reason, context), cause) {
    /** The short sentence describing what went wrong, without the formatted context. */
    public val reason: String = reason

    /** The broad part of the library this error belongs to. */
    public val area: Area get() = code.area

    /** How to fix it: the context's own hint, or the code's default. */
    public val hint: String get() = context.hint ?: code.hint

    /** The broad part of the library an error comes from. */
    public enum class Area { PARSE, COMPILE, INFLATE, BIND, RESOURCE, STATE, PATCH, MODULE, UPDATE, NETWORK, ARGUMENT, CACHE, CONFIG, UNKNOWN }

    /** Stable machine-readable category of a failure. Each code belongs to one [Area]. */
    public enum class Code(
        public val area: Area,
        public val hint: String,
    ) {
        /** Parse */
        PARSE(Area.PARSE, "Check the layout text against docs/LANGUAGE.md or docs/FORMAT_REFERENCE.md."),

        /** Parse syntax */
        PARSE_SYNTAX(Area.PARSE, "Fix the syntax at the reported line and column, then parse again."),

        /** Parse limit */
        PARSE_LIMIT(Area.PARSE, "The layout is nested or sized beyond the safety limit. Split it into includes or flatten it."),

        MISSING_ROOT(Area.PARSE, "This layout has no root with that id. Check the id against the roots the document declares."),
        /** Parse missing field */
        PARSE_MISSING_FIELD(Area.PARSE, "Add the required field named in the message to the layout."),

        /** Xml invalid */
        XML_INVALID(Area.PARSE, "Fix the Android XML at the reported line. The import reports every problem it found."),

        /** Binary format */
        BINARY_FORMAT(Area.PARSE, "Re-export the layout with MorphoBufferWriter, or load it as text instead."),

        /** Binary bad magic */
        BINARY_BAD_MAGIC(Area.PARSE, "The bytes are not an MRPH file or come from an incompatible version. Check the file you are loading."),
        BINARY_CATALOG_MISMATCH(Area.PARSE, "This layout was built against a different attribute or view-type catalog. Ship the layout and the app that reads it from the same build, or load the layout as text."),

        /** Binary truncated */
        BINARY_TRUNCATED(Area.PARSE, "The file ended early. Re-download or re-export it."),

        /** Binary corrupt */
        BINARY_CORRUPT(Area.PARSE, "The binary is damaged. Re-export it from the source layout."),

        /** Binary unsupported value */
        BINARY_UNSUPPORTED_VALUE(Area.PARSE, "MRPH stores Int, Long, Float, Double, Boolean, String and lists of those. Convert the value first."),

        /** Compile */
        COMPILE(Area.COMPILE, "Check the blueprint being compiled."),
        UNKNOWN_ATTRIBUTE(Area.COMPILE, "Use an attribute name a catalog knows, or declare it and commit the attribute catalog."),

        /** Inflate */
        INFLATE(Area.INFLATE, "Check the view type and attributes named in the message."),

        /** Inflate no adapter */
        INFLATE_NO_ADAPTER(Area.INFLATE, "Register an adapter for this view type, or use a type Morpho supports (docs/SUPPORTED.md)."),

        /** Inflate duplicate id */
        INFLATE_DUPLICATE_ID(Area.INFLATE, "Rename one of the two ids so they differ."),

        /** Bind */
        BIND(Area.BIND, "Check the binding expression against docs/LANGUAGE.md."),

        /** Bind limit */
        BIND_LIMIT(Area.BIND, "The expression is too deep or uses too many distinct strings. Simplify it or move logic into state."),

        /** Resource */
        RESOURCE(Area.RESOURCE, "Check the resource name and its limits."),

        /** State */
        STATE(Area.STATE, "Clear the saved state and let the view start fresh."),

        /** Patch */
        PATCH(Area.PATCH, "Rebuild the patch against the exact file the device has."),

        /** Patch not a patch */
        PATCH_NOT_A_PATCH(Area.PATCH, "The bytes are not a Morpho patch. Check the patchUrl serves the file made by ByteDelta.diff."),

        /** Patch wrong base */
        PATCH_WRONG_BASE(Area.PATCH, "The patch was made for a different version of the file. Rebuild it against the version the device runs."),

        /** Patch truncated */
        PATCH_TRUNCATED(Area.PATCH, "The patch is cut short. Re-download it."),

        /** Patch corrupt */
        PATCH_CORRUPT(Area.PATCH, "The patch is damaged. Rebuild and re-upload it."),

        /** Module load */
        MODULE_LOAD(Area.MODULE, "Check the module file, entry class and name."),

        /** Module name */
        MODULE_NAME(Area.MODULE, "Use only letters, digits, dot, underscore and dash in a module name."),

        /** Module hash mismatch */
        MODULE_HASH_MISMATCH(Area.MODULE, "The file does not match the pinned SHA-256. Re-upload the module or update the pinned hash."),

        /** Module bad entry */
        MODULE_BAD_ENTRY(Area.MODULE, "The entry class must implement MorphoModule and have a public no-argument constructor."),

        /** Module signature */
        MODULE_SIGNATURE(Area.MODULE, "Sign the module hash with the private key that matches the verifier's public key."),

        /** Module dependency */
        MODULE_DEPENDENCY(Area.MODULE, "Remove the circular dependency between the listed modules."),

        /** Update manifest */
        UPDATE_MANIFEST(Area.UPDATE, "Fix the manifest JSON on your server (see docs/HOT_UPDATE.md)."),

        /** Update download */
        UPDATE_DOWNLOAD(Area.UPDATE, "Check the URL is reachable and serves the file."),

        /** Update http */
        PAYLOAD_SIGNATURE(Area.NETWORK, "Sign the layout body with the private key that matches the verifier public key and send it in the X-Morpho-Signature header."),

        /** Update policy. */
        UPDATE_POLICY(Area.UPDATE, "Open the rule in MorphoUpdate.Config (allowedHosts, allowedEntryPackages, allowInsecureHttp) only if you mean to, or fix the manifest or server."),

        /** Update http. */
        UPDATE_HTTP(Area.UPDATE, "The server answered with an error status. Check the URL and your server logs."),

        /** Update state */
        UPDATE_STATE(Area.UPDATE, "Check the app can write to its own files directory."),

        /** Network */
        NETWORK_POLICY(Area.NETWORK, "Use https, or open the rule (allowInsecureHttp, allowedHosts) only if you mean to."),

        /** Network. */
        NETWORK(Area.NETWORK, "Check connectivity and the server response."),

        /** Argument */
        ARGUMENT(Area.ARGUMENT, "Pass a value inside the allowed range given in the message."),

        /** Cache */
        CACHE(Area.CACHE, "Delete the layout cache; it is rebuilt on the next fetch."),

        /** Config */
        CONFIG(Area.CONFIG, "Fix the configuration value named in the message."),

        /** Unknown */
        UNKNOWN(Area.UNKNOWN, "Report this with the cause attached."),
    }

    override fun toString(): String = "${javaClass.simpleName}($code): $message"

    private companion object {
        fun format(
            code: Code,
            reason: String,
            c: ErrorContext,
        ): String {
            val sb = StringBuilder(reason)
            val where =
                buildList {
                    c.source?.let { add(it) }
                    c.line?.let { add("line $it" + (c.column?.let { col -> ", column $col" } ?: "")) }
                    c.offset?.let { add("byte offset $it") }
                }
            if (where.isNotEmpty()) sb.append("\n  at: ").append(where.joinToString(", "))
            c.module?.let { sb.append("\n  module: ").append(it) }
            c.viewType?.let { t -> sb.append("\n  view: ").append(t).append(c.viewId?.let { " (id $it)" } ?: "") }
                ?: c.viewId?.let { sb.append("\n  view id: ").append(it) }
            c.attribute?.let { sb.append("\n  attribute: ").append(it) }
            c.className?.let { sb.append("\n  in: ").append(it).append(c.methodName?.let { m -> ".$m" } ?: "") }
            c.url?.let { sb.append("\n  url: ").append(it) }
            if (c.expected != null || c.actual != null) {
                sb.append("\n  expected: ").append(c.expected ?: "-").append(", found: ").append(c.actual ?: "-")
            }
            sb.append("\n  fix: ").append(c.hint ?: code.hint)
            return sb.toString()
        }
    }
}

/** Structured detail attached to a [MorphoException]. Every field is optional. */
public class ErrorContext(
    /** File name, resource name, URL or format the input came from. */
    public val source: String? = null,
    public val line: Int? = null,
    public val column: Int? = null,
    /** Byte offset into binary or JSON input. */
    public val offset: Long? = null,
    public val viewType: String? = null,
    public val viewId: String? = null,
    public val attribute: String? = null,
    public val expected: String? = null,
    public val actual: String? = null,
    public val className: String? = null,
    public val methodName: String? = null,
    public val module: String? = null,
    public val url: String? = null,
    /** Overrides the code's default fix hint. */
    public val hint: String? = null,
) {
    public companion object {
        public val EMPTY: ErrorContext = ErrorContext()
    }
}

/** Text layout could not be parsed. */
public open class MorphoParseException(
    code: Code = Code.PARSE,
    message: String,
    cause: Throwable? = null,
    context: ErrorContext = ErrorContext.EMPTY,
) : MorphoException(code, message, cause, context)

/** A view tree could not be built or patched. */
public open class MorphoInflateException(
    message: String,
    cause: Throwable? = null,
    context: ErrorContext = ErrorContext.EMPTY,
    code: Code = Code.INFLATE,
) : MorphoException(code, message, cause, context)

/** A patch does not fit its input or is damaged. */
public open class MorphoPatchException(
    message: String,
    cause: Throwable? = null,
    context: ErrorContext = ErrorContext.EMPTY,
    code: Code = Code.PATCH,
) : MorphoException(code, message, cause, context)

/** A module could not be loaded, verified or ordered. */
public open class MorphoModuleException(
    code: Code = Code.MODULE_LOAD,
    message: String,
    cause: Throwable? = null,
    context: ErrorContext = ErrorContext.EMPTY,
) : MorphoException(code, message, cause, context)

/** A module's signature is missing or invalid. */
public class MorphoSignatureException(
    message: String,
    cause: Throwable? = null,
    context: ErrorContext = ErrorContext.EMPTY,
) : MorphoModuleException(Code.MODULE_SIGNATURE, message, cause, context)

/** An update check, manifest, download or rollback failed. */
public open class MorphoUpdateException(
    code: Code,
    message: String,
    cause: Throwable? = null,
    context: ErrorContext = ErrorContext.EMPTY,
) : MorphoException(code, message, cause, context)

/** A network fetch failed (server-driven UI and update downloads). */
public open class MorphoNetworkException(
    message: String,
    cause: Throwable? = null,
    context: ErrorContext = ErrorContext.EMPTY,
    code: Code = Code.NETWORK,
) : MorphoException(code, message, cause, context)

/** The library was configured with values that cannot work. */
public open class MorphoConfigException(
    message: String,
    cause: Throwable? = null,
    context: ErrorContext = ErrorContext.EMPTY,
) : MorphoException(Code.CONFIG, message, cause, context)

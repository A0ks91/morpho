package com.morpho.core.error

/**
 * Every error Morpho raises on purpose. A developer can catch this one type and switch on [code],
 * or catch the area subtype they care about. Raw platform exceptions never cross the public API
 * on their own: where one causes a failure it is wrapped as the [cause] of the typed error.
 *
 * Codes are stable API: they are safe to compare and log. Messages are for people and may change.
 */
public open class MorphoException(
    public val code: Code,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause) {
    /** Stable machine-readable category of a failure, one per area of the library. */
    public enum class Code {
        /** Text layout parsing (JSON or MorphoML). */
        PARSE,

        /** MRPH binary decoding or encoding. */
        BINARY_FORMAT,

        /** Blueprint compilation. */
        COMPILE,

        /** View inflation and patching. */
        INFLATE,

        /** Data binding and interactions. */
        BIND,

        /** Resource and theme resolution. */
        RESOURCE,

        /** View state persistence. */
        STATE,

        /** ByteDelta and layout patches. */
        PATCH,

        /** Module loading and version checks. */
        MODULE_LOAD,

        /** Module signature verification. */
        MODULE_SIGNATURE,

        /** Module dependency cycles and ordering. */
        MODULE_DEPENDENCY,

        /** Update manifest shape or version rules. */
        UPDATE_MANIFEST,

        /** Update downloads and HTTP. */
        UPDATE_DOWNLOAD,

        /** Persisted update state. */
        UPDATE_STATE,

        /** Plain network fetches (server-driven UI). */
        NETWORK,

        /** A call was made with an argument that is not allowed. */
        ARGUMENT,

        /** The on-disk layout cache or persisted state is corrupt. */
        CACHE,

        /** Library configuration. */
        CONFIG,

        /** Anything that does not fit an area above. */
        UNKNOWN,
    }

    override fun toString(): String = "${javaClass.simpleName}($code): $message"
}

/** Text layout could not be parsed. */
public open class MorphoParseException(
    code: Code = Code.PARSE,
    message: String,
    cause: Throwable? = null,
) : MorphoException(code, message, cause)

/** A view tree could not be built or patched. */
public open class MorphoInflateException(
    message: String,
    cause: Throwable? = null,
) : MorphoException(Code.INFLATE, message, cause)

/** A patch does not fit its input or is damaged. */
public open class MorphoPatchException(
    message: String,
    cause: Throwable? = null,
) : MorphoException(Code.PATCH, message, cause)

/** A module could not be loaded, verified or ordered. */
public open class MorphoModuleException(
    code: Code = Code.MODULE_LOAD,
    message: String,
    cause: Throwable? = null,
) : MorphoException(code, message, cause)

/** A module's signature is missing or invalid. */
public class MorphoSignatureException(
    message: String,
    cause: Throwable? = null,
) : MorphoModuleException(Code.MODULE_SIGNATURE, message, cause)

/** An update check, manifest, download or rollback failed. */
public open class MorphoUpdateException(
    code: Code,
    message: String,
    cause: Throwable? = null,
) : MorphoException(code, message, cause)

/** A network fetch failed (server-driven UI and update downloads). */
public open class MorphoNetworkException(
    message: String,
    cause: Throwable? = null,
) : MorphoException(Code.NETWORK, message, cause)

/** The library was configured with values that cannot work. */
public open class MorphoConfigException(
    message: String,
    cause: Throwable? = null,
) : MorphoException(Code.CONFIG, message, cause)

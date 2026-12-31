package io.github.kakilangit.hausmeister.core

/** The most bytes of a reply's body that are read. */
public const val MAX_BODY_BYTES: Int = 4 * 1024 * 1024

/** The methods the client interface takes. */
public enum class Method {
    Get,
    Post,
}

/** One HTTP request. [headers] hold the token. */
public data class Request(
    val method: Method,
    val url: String,
    val headers: Map<String, String>,
    val body: String? = null,
    /** As [Link.pin]: the only certificate to trust, or null for the system's trust. */
    val pin: String? = null,
) {
    // Neither headers (the token) nor the body (a pairing code, a signature) is for a log.
    override fun toString(): String = "Request($method $url)"
}

/** What came of a [Request]. */
public sealed interface Reply {
    public data class Answered(
        val status: Int,
        val body: String,
    ) : Reply

    /** No answer: the request may or may not have arrived. */
    public data object Unreachable : Reply

    /** The body is over [MAX_BODY_BYTES]. */
    public data object TooLarge : Reply
}

/** A platform's HTTP engine. */
public fun interface Transport {
    /**
     * Sends [request] once: no retry. It does not throw but for cancellation, stops when cancelled, and
     * stops reading a body at [MAX_BODY_BYTES].
     */
    public suspend fun send(request: Request): Reply
}

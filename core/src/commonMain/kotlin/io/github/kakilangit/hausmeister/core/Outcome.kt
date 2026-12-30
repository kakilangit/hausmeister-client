package io.github.kakilangit.hausmeister.core

/** What a call of the client interface came to. */
public sealed interface Outcome<out T> {
    public data class Done<out T>(
        val value: T,
    ) : Outcome<T>

    /** No answer in time. A command may still have been carried out. */
    public data object Unreachable : Outcome<Nothing>

    /** 401: the token is not the one. */
    public data object Token : Outcome<Nothing>

    /** 403: this device or code may not. */
    public data object Forbidden : Outcome<Nothing>

    /** 409: the plan changed since it was read, or the daemon refuses. */
    public data object Changed : Outcome<Nothing>

    /** 503 or 504. A command may still have been carried out. */
    public data object Unavailable : Outcome<Nothing>

    /** The answer is too large or not what was asked for. */
    public data object Malformed : Outcome<Nothing>

    /** Any other status; [said] is the server's raw text. */
    public data class Failed(
        val status: Int,
        val said: String,
    ) : Outcome<Nothing>
}

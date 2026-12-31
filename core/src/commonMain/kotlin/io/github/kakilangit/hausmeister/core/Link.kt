package io.github.kakilangit.hausmeister.core

private const val MAX_LINK = 2048
private const val MAX_PORT = 65_535
private const val PIN_GROUP = 4

/**
 * `https://<host>[:port]/#<token>[~<pin>]`; the token is visible ASCII, so it is safe in a header, and holds no `~`,
 * which starts the pin.
 */
private val syntax =
    Regex(
        """(https://(?:\[[0-9A-Fa-f:.]+]|[A-Za-z0-9][A-Za-z0-9.-]*)(?::([0-9]{1,5}))?)/#([!-}]+)(?:~([0-9a-f]{64}))?""",
    )

/** Where the dashboard is and the token for it, both secrets, and the certificate it must show. */
public class Link private constructor(
    /** `https://<host>[:port]`: the start of every address, and the `Origin` of a post. */
    public val base: String,
    public val token: String,
    /** SHA-256 of the machine's certificate, 64 lowercase hex; null when the system decides. */
    public val pin: String?,
) {
    /** `<base>/#<token>` or `<base>/#<token>~<pin>`: what is kept. */
    public fun address(): String = if (pin == null) "$base/#$token" else "$base/#$token~$pin"

    override fun toString(): String = "Link($base)"

    public companion object {
        /** The link in the address `hausmeister web link` prints, or null. White space around it is dropped. */
        public fun parse(text: String): Link? {
            val trimmed = text.trim()
            val parts = if (trimmed.length <= MAX_LINK) syntax.matchEntire(trimmed) else null
            return parts?.let { match ->
                val (base, port, token) = match.destructured
                // Empty when the link has none.
                val pin = match.groupValues[PIN_GROUP].ifEmpty { null }
                if (port.isEmpty() || port.toInt() in 1..MAX_PORT) Link(base, token, pin) else null
            }
        }
    }
}

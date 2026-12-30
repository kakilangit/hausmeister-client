package io.github.kakilangit.hausmeister.core

private const val MAX_LINK = 2048
private const val MAX_PORT = 65_535

/** `https://<host>[:port]/#<token>`; the token is visible ASCII, so it is safe in a header. */
private val address = Regex("""(https://(?:\[[0-9A-Fa-f:.]+]|[A-Za-z0-9][A-Za-z0-9.-]*)(?::([0-9]{1,5}))?)/#([!-~]+)""")

/** Where the dashboard is and the token for it, both secrets. */
public class Link private constructor(
    /** `https://<host>[:port]`: the start of every address, and the `Origin` of a post. */
    public val base: String,
    public val token: String,
) {
    override fun toString(): String = "Link($base)"

    public companion object {
        /** The link in the address `hausmeister web link` prints, or null. White space around it is dropped. */
        public fun parse(text: String): Link? {
            val trimmed = text.trim()
            val parts = if (trimmed.length <= MAX_LINK) address.matchEntire(trimmed) else null
            return parts?.destructured?.let { (base, port, token) ->
                if (port.isEmpty() || port.toInt() in 1..MAX_PORT) Link(base, token) else null
            }
        }
    }
}

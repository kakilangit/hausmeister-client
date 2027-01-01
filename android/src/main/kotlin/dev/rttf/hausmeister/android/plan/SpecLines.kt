package dev.rttf.hausmeister.android.plan

/** One line of a spec block. */
internal sealed interface SpecLine {
    data class Group(
        val name: String,
    ) : SpecLine

    data class Entry(
        val key: String,
        val value: SpecValue,
    ) : SpecLine

    data class Raw(
        val text: String,
    ) : SpecLine
}

internal sealed interface SpecValue {
    data class Words(
        val text: String,
    ) : SpecValue

    data class Chips(
        val items: List<String>,
    ) : SpecValue
}

private const val MAX_SPEC_LINES = 500

private val GROUP = Regex("\\[\\[([A-Za-z0-9_.-]+)]]|\\[([A-Za-z0-9_.-]+)]")

private val ENTRY = Regex("([A-Za-z0-9_-]+)\\s*=\\s*(.*)")

/** A string without a backslash or a quote inside, so that it is shown as it reads. */
private val STRING = Regex("\\s*\"([^\"\\\\]*)\"\\s*")

/** Lines of a `toml spec` fence, or null when it has more than [MAX_SPEC_LINES]: then it is shown as code. */
internal fun specLines(fence: String): List<SpecLine>? {
    val lines = fence.lineSequence().take(MAX_SPEC_LINES + 1).toList()
    if (lines.size > MAX_SPEC_LINES) return null
    return lines.map { it.trim() }.filter { it.isNotEmpty() }.map(::specLine)
}

private fun specLine(line: String): SpecLine {
    val group = GROUP.matchEntire(line)
    val entry = ENTRY.matchEntire(line)
    return when {
        group != null -> SpecLine.Group(group.groupValues[1].ifEmpty { group.groupValues[2] })
        entry != null -> entry(entry.groupValues[1], entry.groupValues[2])
        else -> SpecLine.Raw(line)
    }
}

private fun entry(
    key: String,
    value: String,
): SpecLine.Entry {
    val string = STRING.matchEntire(value)
    val shown =
        when {
            key == "check" -> SpecValue.Words(value)
            string != null -> SpecValue.Words(string.groupValues[1])
            else -> strings(value)?.let { SpecValue.Chips(it) } ?: SpecValue.Words(value)
        }
    return SpecLine.Entry(key, shown)
}

/** The items of a list of one or more [STRING]s, or null. Read item by item: one pattern for all overflows. */
private fun strings(value: String): List<String>? {
    if (!value.startsWith('[') || !value.endsWith(']')) return null
    val inner = value.substring(1, value.length - 1)
    val items =
        generateSequence(STRING.matchAt(inner, 0)) {
            if (inner.getOrNull(it.range.last + 1) == ',') STRING.matchAt(inner, it.range.last + 2) else null
        }.toList()
    return items.takeIf { it.lastOrNull()?.range?.last == inner.lastIndex }?.map { it.groupValues[1] }
}

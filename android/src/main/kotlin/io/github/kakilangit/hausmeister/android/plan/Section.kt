package io.github.kakilangit.hausmeister.android.plan

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.mikepenz.markdown.compose.components.MarkdownComponents
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownTable
import com.mikepenz.markdown.compose.elements.MarkdownTableHeader
import com.mikepenz.markdown.compose.elements.MarkdownTableRow
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.model.rememberMarkdownState
import io.github.kakilangit.hausmeister.core.visible
import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.CancellationToken
import org.intellij.markdown.parser.MarkdownParser

/** A fence line: its indent, its marks and what follows them. */
private val FENCE = Regex("^( *)(`{3,}|~{3,})(.*)$")

/** Backticks, and everything up to as many of them again. An escaped backtick opens nothing. */
private val CODE_SPAN = Regex("(?<![`\\\\])(`+)(?!`).+?(?<!`)\\1(?!`)")

/** A table's line between its header and its rows. */
private val TABLE_RULE = Regex("(?m)^(?=.*\\|)[ \\t|:-]*-[ \\t|:-]*$")

private val DROPPED =
    listOf(
        // HTML or a comment.
        Regex("<[!/?A-Za-z]"),
        // An image.
        Regex("!\\["),
        // A titled link.
        Regex("]\\([^)]*\\s+[\"'(]"),
        // A reference definition, also in a quote or a list.
        Regex("(?m)^[\\s>*+\\-\\d.)]*\\[[^]]+]:"),
    )

/** An indent from which a line is no fence of the top level. */
private const val CODE_INDENT = 4

/** A fence that may open a block of code. */
private data class Fence(
    val indent: Int,
    val marks: String,
)

private fun opening(line: String): Fence? {
    val (space, marks, info) = FENCE.matchEntire(line)?.destructured ?: return null
    val opens = space.length < CODE_INDENT && !(marks.startsWith('`') && '`' in info)
    return if (opens) Fence(space.length, marks) else null
}

private fun Fence.isClosedBy(line: String): Boolean {
    val (space, closer, rest) = FENCE.matchEntire(line)?.destructured ?: return false
    return space.length < indent + CODE_INDENT && closer.startsWith(marks) && rest.isBlank()
}

/** A line indented less than its fence could end a list, and the fence with it. */
private fun Fence.mayEndAt(line: String): Boolean = line.isNotBlank() && line.takeWhile { it == ' ' }.length < indent

/** The line that closes [fence], opened at [start], or null when it is not surely closed. */
private fun closing(
    lines: List<String>,
    start: Int,
    fence: Fence,
): Int? {
    val end = (start + 1 until lines.size).firstOrNull { fence.mayEndAt(lines[it]) || fence.isClosedBy(lines[it]) }
    return end?.takeIf { !fence.mayEndAt(lines[it]) }
}

/** [markdown] without what is surely code. Whatever is in doubt stays, which at worst shows a section as plain. */
private fun withoutCode(markdown: String): String {
    val lines = markdown.split('\n')
    val table = TABLE_RULE.containsMatchIn(markdown)
    val left = mutableListOf<String>()
    var at = 0
    // After a fence that is not surely closed, no later line is surely outside it.
    var fences = true
    // After a backtick without a partner, a span of a later line of the paragraph may pair differently.
    var spans = true
    while (at < lines.size) {
        val line = lines[at]
        val fence = if (fences) opening(line) else null
        val end = fence?.let { closing(lines, at, it) }
        if (end != null) {
            at = end + 1
            continue
        }
        if (fence != null) fences = false
        if (line.isBlank()) spans = true
        // In a table a `|` ends the cell, and the span with it.
        val rest = if (spans) CODE_SPAN.replace(line) { if (table && '|' in it.value) it.value else " " } else line
        if ('`' in rest) spans = false
        left += rest
        at++
    }
    return left.joinToString("\n")
}

/**
 * True when the renderer is known to lose something of this node: the last line of a fence that is not closed, what
 * follows a fence's language, a row's cells beyond the header's, the address of a link without words.
 */
private fun cuts(
    node: ASTNode,
    text: String,
): Boolean {
    fun ASTNode.child(type: IElementType) = children.firstOrNull { it.type == type }

    val here =
        when (node.type) {
            MarkdownElementTypes.CODE_FENCE -> {
                val info = node.child(MarkdownTokenTypes.FENCE_LANG)?.getTextInNode(text)
                val language = info?.toString().orEmpty().trim()
                node.child(MarkdownTokenTypes.CODE_FENCE_END) == null || language.any { it.isWhitespace() }
            }

            // The parser takes what is beyond the last column for one long separator.
            GFMElementTypes.ROW -> {
                node.children.any {
                    it.type == GFMTokenTypes.TABLE_SEPARATOR &&
                        it.getTextInNode(text).trim().any { mark -> mark != '|' }
                }
            }

            MarkdownElementTypes.INLINE_LINK -> {
                val words = node.child(MarkdownElementTypes.LINK_TEXT)?.getTextInNode(text)
                words?.removeSurrounding("[", "]").isNullOrBlank()
            }

            else -> {
                false
            }
        }
    return here || node.children.any { cuts(it, text) }
}

/** True when the renderer could leave out part of [markdown], asked of the raw text: then it is shown as plain text. */
internal fun mustBePlain(markdown: String): Boolean {
    val text = withoutCode(markdown)
    if (DROPPED.any { it.containsMatchIn(text) }) return true
    // The text and the parser that the renderer gets.
    val shown = visible(markdown)
    val parser = MarkdownParser(GFMFlavourDescriptor(), cancellationToken = CancellationToken.NonCancellable)
    return cuts(parser.buildMarkdownTreeFromString(shown as CharSequence), shown)
}

/** The library cuts a table's cell after one line; here every cell wraps as far as it needs. */
private fun components(): MarkdownComponents =
    markdownComponents(
        table = { table ->
            MarkdownTable(
                content = table.content,
                node = table.node,
                style = table.typography.table,
                headerBlock = { content, header, width, style ->
                    MarkdownTableHeader(content, header, width, style, maxLines = Int.MAX_VALUE)
                },
                rowBlock = { content, row, width, style ->
                    MarkdownTableRow(content, row, width, style, maxLines = Int.MAX_VALUE)
                },
            )
        },
    )

/** [markdown] as formatted text. Only for what [mustBePlain] lets through. */
@Composable
internal fun FormattedSection(markdown: String) {
    val shown = visible(markdown)
    // A new text gets a new state, which is parsed at once: a section is never blank.
    key(shown) {
        val state = rememberMarkdownState(shown, immediate = true)
        Markdown(markdownState = state, modifier = Modifier.fillMaxWidth(), components = components())
    }
}

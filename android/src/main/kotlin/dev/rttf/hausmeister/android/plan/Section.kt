package dev.rttf.hausmeister.android.plan

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import com.mikepenz.markdown.compose.LocalOrderedListHandler
import com.mikepenz.markdown.compose.components.MarkdownComponents
import com.mikepenz.markdown.compose.components.markdownComponents
import com.mikepenz.markdown.compose.elements.MarkdownBulletList
import com.mikepenz.markdown.compose.elements.MarkdownCodeBlock
import com.mikepenz.markdown.compose.elements.MarkdownOrderedList
import com.mikepenz.markdown.compose.elements.listDepth
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.model.BulletHandler
import com.mikepenz.markdown.model.MarkdownAnnotator
import com.mikepenz.markdown.model.markdownAnnotator
import com.mikepenz.markdown.model.markdownPadding
import com.mikepenz.markdown.model.rememberMarkdownState
import dev.rttf.hausmeister.android.ui.theme.CONTROL_FILL
import dev.rttf.hausmeister.android.ui.theme.LocalPalette
import dev.rttf.hausmeister.android.ui.theme.Sizes
import dev.rttf.hausmeister.android.ui.theme.monoInline
import dev.rttf.hausmeister.core.visible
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
 * True when the renderer is known to lose something of this node: the last line of a fence that is not closed, a row's
 * cells beyond the header's, the address of a link without words.
 */
private fun cuts(
    node: ASTNode,
    text: String,
): Boolean {
    fun ASTNode.child(type: IElementType) = children.firstOrNull { it.type == type }

    val here =
        when (node.type) {
            MarkdownElementTypes.CODE_FENCE -> {
                node.child(MarkdownTokenTypes.CODE_FENCE_END) == null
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

/** A marker in a column of its own. */
private val markerColumn: RowScope.() -> Modifier = {
    Modifier.widthIn(min = Sizes.marker).padding(end = Sizes.gapSmall)
}

/** Blocks, tables and lists as the app draws them; the library's table would scroll sideways. */
private fun components(muted: Color): MarkdownComponents =
    markdownComponents(
        codeFence = { Fence(it.content, it.node, it.typography.code) },
        codeBlock = {
            MarkdownCodeBlock(it.content, it.node, it.typography.code) { code, _, _ -> CodeBlock(code, "") }
        },
        table = { PlanTable(it.content, it.node, it.typography.table) },
        unorderedList = {
            val style = it.typography.bullet.copy(color = muted)
            MarkdownBulletList(it.content, it.node, style, it.listDepth, markerModifier = markerColumn)
        },
        orderedList = {
            val style = it.typography.ordered.copy(color = muted)
            MarkdownOrderedList(it.content, it.node, style, it.listDepth, markerModifier = markerColumn)
        },
    )

/** A code span without the spaces the library puts around it. Line ends within it are spaces. */
private fun inlineCodeAs(code: SpanStyle): MarkdownAnnotator =
    markdownAnnotator { content, child ->
        val isSpan = child.type == MarkdownElementTypes.CODE_SPAN
        if (isSpan) {
            val words =
                child.children
                    .drop(1)
                    .dropLast(1)
                    // The mark of a quote at the start of a later line.
                    .filter { it.type != MarkdownTokenTypes.BLOCK_QUOTE }
                    .joinToString("") { it.getTextInNode(content) }
                    .replace('\n', ' ')
            withStyle(code) { append(words) }
        }
        isSpan
    }

/** [markdown] as formatted text. Only for what [mustBePlain] lets through. */
@Composable
internal fun FormattedSection(markdown: String) {
    val shown = visible(markdown)
    val palette = LocalPalette.current
    val code = monoInline.copy(background = palette.control.copy(alpha = CONTROL_FILL)).toSpanStyle()
    // A new text gets a new state, which is parsed at once: a section is never blank.
    key(shown) {
        val state = rememberMarkdownState(shown, immediate = true)
        // A number is the one that is written, not one counted from the first.
        val numbers = BulletHandler { _, marker, _, _, _ -> marker?.trim().toString() }
        CompositionLocalProvider(LocalOrderedListHandler provides numbers) {
            Markdown(
                markdownState = state,
                modifier = Modifier.fillMaxWidth(),
                padding = markdownPadding(listItemTop = Sizes.listItemGap, listItemBottom = Sizes.none),
                annotator = inlineCodeAs(code),
                components = components(palette.textMuted),
            )
        }
    }
}

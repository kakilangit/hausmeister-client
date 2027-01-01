package dev.rttf.hausmeister.android.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import com.mikepenz.markdown.annotator.annotatorSettings
import com.mikepenz.markdown.annotator.buildMarkdownAnnotatedString
import dev.rttf.hausmeister.android.ui.theme.LocalPalette
import dev.rttf.hausmeister.android.ui.theme.Sizes
import dev.rttf.hausmeister.android.ui.theme.fieldLabel
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.flavours.gfm.GFMTokenTypes

private const val FIRST_WEIGHT = 0.7f
private const val NO_CELL = "—"

/** No language's rules for upper case, as the labels of a spec block have none. */
private val AS_WRITTEN = Locale("und")

/** The cells of a header or a row, null where two bars have nothing between them. */
internal fun cells(
    row: ASTNode,
    content: String,
): List<ASTNode?> {
    val found = mutableListOf<ASTNode?>(null)
    row.children.forEach { child ->
        if (child.type == GFMTokenTypes.TABLE_SEPARATOR) {
            repeat(child.getTextInNode(content).count { it == '|' }) { found += null }
        } else if (child.type == GFMTokenTypes.CELL) {
            found[found.lastIndex] = child
        }
    }
    // A bar at either end closes no cell.
    val text = row.getTextInNode(content).trim()
    val closed = text.endsWith('|') && !text.endsWith("\\|")
    return found.subList(if (text.startsWith('|')) 1 else 0, if (closed) found.lastIndex else found.size)
}

/** The cells' words, formatted and without the spaces around them. The style of a column is part of the words. */
@Composable
internal fun formatted(
    content: String,
    row: ASTNode,
    style: (column: Int) -> TextStyle,
): List<AnnotatedString> {
    val settings = annotatorSettings()
    return cells(row, content).mapIndexed { column, cell ->
        val text =
            cell?.let { content.buildMarkdownAnnotatedString(it, style(column), settings) } ?: AnnotatedString("")
        val end = text.trimEnd().length
        text.subSequence(minOf(text.length - text.trimStart().length, end), end)
    }
}

/** An empty or missing cell shows a dash. */
private fun List<AnnotatedString>.at(column: Int): AnnotatedString {
    val cell = getOrNull(column)?.takeIf { it.isNotEmpty() }
    return cell ?: AnnotatedString(NO_CELL)
}

@Composable
internal fun Grid(
    names: List<AnnotatedString>,
    rows: List<List<AnnotatedString>>,
    style: TextStyle,
) {
    val palette = LocalPalette.current
    val shape = MaterialTheme.shapes.medium
    Column(Modifier.fillMaxWidth().border(Sizes.hairline, palette.border, shape).clip(shape)) {
        (listOf(names) + rows).forEachIndexed { index, cells ->
            if (index > 0) HorizontalDivider(thickness = Sizes.hairline, color = palette.border)
            val fill = if (index == 0) Modifier.background(palette.codeBackground) else Modifier
            Row(fill.fillMaxWidth().height(IntrinsicSize.Min)) {
                names.indices.forEach { column ->
                    if (column > 0) VerticalDivider(thickness = Sizes.hairline, color = palette.border)
                    val weight = if (column == 0 && names.size > 1) FIRST_WEIGHT else 1f
                    val side = Modifier.weight(weight).fillMaxHeight()
                    val padded = side.padding(horizontal = Sizes.gap, vertical = Sizes.gapMedium)
                    Text(cells.at(column), padded, style = style)
                }
            }
        }
    }
}

@Composable
internal fun RowCards(
    names: List<AnnotatedString>,
    rows: List<List<AnnotatedString>>,
    style: TextStyle,
) {
    val muted = LocalPalette.current.textMuted
    val border = Modifier.border(Sizes.hairline, LocalPalette.current.border, MaterialTheme.shapes.medium)
    val card = Modifier.fillMaxWidth().then(border).padding(Sizes.gap)
    val apart = Arrangement.spacedBy(Sizes.gapMedium)
    Column(verticalArrangement = apart) {
        if (rows.isEmpty()) {
            Column(card, apart) {
                names.forEach { Text(it.toUpperCase(AS_WRITTEN), color = muted, style = fieldLabel) }
            }
        }
        rows.forEach { cells ->
            Column(card, apart) {
                Text(cells.at(0), style = style)
                names.drop(1).forEachIndexed { index, name ->
                    Column {
                        Text(name.toUpperCase(AS_WRITTEN), color = muted, style = fieldLabel)
                        Text(cells.at(index + 1), style = style)
                    }
                }
            }
        }
    }
}

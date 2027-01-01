package dev.rttf.hausmeister.android.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import com.mikepenz.markdown.compose.elements.MarkdownCodeFence
import dev.rttf.hausmeister.android.items.Muted
import dev.rttf.hausmeister.android.ui.theme.CONTROL_FILL
import dev.rttf.hausmeister.android.ui.theme.LocalPalette
import dev.rttf.hausmeister.android.ui.theme.Sizes
import dev.rttf.hausmeister.android.ui.theme.codeIndent
import dev.rttf.hausmeister.android.ui.theme.fieldLabel
import dev.rttf.hausmeister.android.ui.theme.monoBlock
import dev.rttf.hausmeister.android.ui.theme.monoSmall
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes

private const val CRITERIA = "criteria"
private const val GRID_COLUMNS = 2

@Composable
private fun Modifier.block(): Modifier {
    val fill = LocalPalette.current.codeBackground
    return fillMaxWidth().background(fill, MaterialTheme.shapes.medium)
}

/** [label] is the fence's whole info line. Lines wrap, continuation indented 2 characters. */
@Composable
internal fun CodeBlock(
    code: String,
    label: String,
) {
    Column(Modifier.block().padding(Sizes.gap), Arrangement.spacedBy(Sizes.gapSmall)) {
        if (label.isNotEmpty()) Muted(label)
        Text(code, style = monoBlock.copy(textIndent = TextIndent(restLine = codeIndent)))
    }
}

/** Keys in a 76 dp column, chips for lists; `[[criteria]]` is a field label. */
@Composable
internal fun SpecBlock(lines: List<SpecLine>) {
    val starts = lines.indices.filter { lines[it] is SpecLine.Group }
    Column(verticalArrangement = Arrangement.spacedBy(Sizes.gap)) {
        Rows(lines.take(starts.firstOrNull() ?: lines.size), "toml spec")
        starts.forEachIndexed { index, start ->
            SpecGroup(lines.subList(start, starts.getOrElse(index + 1) { lines.size }))
        }
    }
}

/** The words of this line when it is the entry of [key]. */
private fun SpecLine.words(key: String): String? {
    val entry = this as? SpecLine.Entry
    return (entry?.value as? SpecValue.Words)?.text?.takeIf { entry.key == key }
}

/** A group's label and its lines. A criterion's id is in the label, its text and check stand on their own. */
@Composable
private fun SpecGroup(group: List<SpecLine>) {
    val name = (group.first() as? SpecLine.Group)?.name.orEmpty()
    val lines = group.drop(1)
    val criterion = name == CRITERIA
    val id = if (criterion) lines.indexOfFirst { it.words("id") != null } else -1
    val label = listOfNotNull(name, lines.getOrNull(id)?.words("id")).joinToString(" · ")
    Column(verticalArrangement = Arrangement.spacedBy(Sizes.gapMedium)) {
        Text(label.uppercase(), color = LocalPalette.current.textMuted, style = fieldLabel)
        val rows = mutableListOf<SpecLine>()
        lines.forEachIndexed { index, line ->
            val text = line.words("text").takeIf { criterion }
            val check = line.words("check").takeIf { criterion }
            if (text != null || check != null) {
                Rows(rows.toList())
                rows.clear()
                val semibold = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                text?.let { Text(it, style = semibold) }
                check?.let { CodeBlock(it, "check") }
            } else if (index != id) {
                rows += line
            }
        }
        Rows(rows)
    }
}

/** A block of [lines] under [title]; nothing when there is neither. */
@Composable
private fun Rows(
    lines: List<SpecLine>,
    title: String? = null,
) {
    if (lines.isEmpty() && title == null) return
    val muted = LocalPalette.current.textMuted
    Column(Modifier.block().padding(horizontal = Sizes.gap, vertical = Sizes.gapSmall)) {
        title?.let { Muted(it, Modifier.padding(vertical = Sizes.gapSmall)) }
        lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(thickness = Sizes.hairline, color = LocalPalette.current.border)
            val row = Modifier.fillMaxWidth().padding(vertical = Sizes.rowPad)
            when (line) {
                is SpecLine.Entry -> {
                    Row(row, Arrangement.spacedBy(Sizes.gapMedium)) {
                        Text(line.key, Modifier.width(Sizes.keyColumn), muted, style = monoSmall)
                        Value(line.value)
                    }
                }

                is SpecLine.Raw -> {
                    Text(line.text, row, style = monoBlock)
                }

                // Groups start blocks of their own and do not come here; shown all the same.
                is SpecLine.Group -> {
                    Text(line.name, row, style = fieldLabel)
                }
            }
        }
    }
}

@Composable
private fun Value(value: SpecValue) {
    when (value) {
        is SpecValue.Words -> {
            Text(value.text, style = MaterialTheme.typography.bodyMedium)
        }

        is SpecValue.Chips -> {
            val fill = LocalPalette.current.control.copy(alpha = CONTROL_FILL)
            val gap = Arrangement.spacedBy(Sizes.chipGap)
            FlowRow(horizontalArrangement = gap, verticalArrangement = gap) {
                value.items.forEach {
                    val chip = Modifier.background(fill, MaterialTheme.shapes.small)
                    Text(it, chip.padding(horizontal = Sizes.gapMedium, vertical = Sizes.chipPad), style = monoSmall)
                }
            }
        }
    }
}

@Composable
internal fun Fence(
    content: String,
    node: ASTNode,
    style: TextStyle,
) {
    // The whole first line after the fence's marks.
    val marks = node.children.firstOrNull { it.type == MarkdownTokenTypes.CODE_FENCE_START }
    val label = marks?.let { content.substring(it.endOffset, node.endOffset).substringBefore('\n').trim() }.orEmpty()
    // The parser ends an unclosed fence without this mark; such a section is shown as plain text anyway.
    val closed = node.children.any { it.type == MarkdownTokenTypes.CODE_FENCE_END }
    MarkdownCodeFence(content, node, style) { code, _, _ ->
        val spec = if (label == "toml spec" && closed) specLines(code) else null
        if (spec == null) CodeBlock(code, label) else SpecBlock(spec)
    }
}

/** Up to two columns a grid, else one card for each row. */
@Composable
internal fun PlanTable(
    content: String,
    table: ASTNode,
    style: TextStyle,
) {
    val header = table.children.firstOrNull { it.type == GFMElementTypes.HEADER } ?: return
    val found = table.children.filter { it.type == GFMElementTypes.ROW }
    if (cells(header, content).size <= GRID_COLUMNS) {
        val names = formatted(content, header) { style }
        Grid(names, found.map { row -> formatted(content, row) { style } }, style)
    } else {
        val label = fieldLabel.copy(color = LocalPalette.current.textMuted)
        val title = style.copy(fontWeight = FontWeight.SemiBold)
        val names = formatted(content, header) { label }
        RowCards(names, found.map { row -> formatted(content, row) { if (it == 0) title else style } }, style)
    }
}

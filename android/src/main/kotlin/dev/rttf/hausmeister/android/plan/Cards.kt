package dev.rttf.hausmeister.android.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.withStyle
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.android.items.Muted
import dev.rttf.hausmeister.android.ui.theme.LocalPalette
import dev.rttf.hausmeister.android.ui.theme.NOTE_FILL
import dev.rttf.hausmeister.android.ui.theme.PILL_FILL
import dev.rttf.hausmeister.android.ui.theme.Sizes
import dev.rttf.hausmeister.android.ui.theme.Tone
import dev.rttf.hausmeister.android.ui.theme.colourOf
import dev.rttf.hausmeister.android.ui.theme.monoInline
import dev.rttf.hausmeister.core.PlanTask
import dev.rttf.hausmeister.core.visible

private const val CHEVRON_SIDE = 0.22f
private const val CHEVRON_LOW = 0.62f

/** Raised in light, surface in dark; 1 dp border, radius 16, no shadow. */
@Composable
internal fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalPalette.current
    val fill = if (isSystemInDarkTheme()) palette.surface else palette.raised
    val border = BorderStroke(Sizes.hairline, palette.border)
    Surface(modifier.fillMaxWidth(), RoundedCornerShape(Sizes.cardRadius), fill, palette.text, border = border) {
        Column(content = content)
    }
}

/** 26 dp high: an 8 dp dot of the tone, the word; the fill is the tone at 14 % alpha. */
@Composable
internal fun Pill(
    text: String,
    tone: Tone,
) {
    val colour = LocalPalette.current.colourOf(tone)
    val fill = Modifier.background(colour.copy(alpha = PILL_FILL), CircleShape)
    Row(
        fill.heightIn(min = Sizes.pillHeight).padding(horizontal = Sizes.pillSide),
        Arrangement.spacedBy(Sizes.gapMedium),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Sizes.dot).background(colour, CircleShape))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

/** A filled block without a border, for what was found about the plan. */
@Composable
internal fun NoteCard(
    tone: Tone,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fill = LocalPalette.current.colourOf(tone).copy(alpha = NOTE_FILL)
    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
        val filled = Modifier.fillMaxWidth().background(fill, MaterialTheme.shapes.medium)
        Column(filled.padding(Sizes.gap), content = content)
    }
}

@Composable
internal fun TasksCard(tasks: List<PlanTask>) {
    val palette = LocalPalette.current
    val done = tasks.count { it.done }
    SectionCard {
        Column(Modifier.padding(horizontal = Sizes.gapLarge, vertical = Sizes.gapMedium)) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = Sizes.gapMedium),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.plan_tasks), style = MaterialTheme.typography.titleMedium)
                Muted(stringResource(R.string.plan_tasks_done, done, tasks.size))
            }
            LinearProgressIndicator(
                progress = { if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size },
                modifier = Modifier.fillMaxWidth().padding(bottom = Sizes.gapMedium).height(Sizes.progress),
                color = palette.ok,
                trackColor = palette.control,
                strokeCap = StrokeCap.Butt,
                gapSize = Sizes.none,
                drawStopIndicator = {},
            )
            tasks.forEach { task ->
                HorizontalDivider(thickness = Sizes.hairline, color = palette.border)
                TaskRow(task)
            }
        }
    }
}

@Composable
private fun TaskRow(task: PlanTask) {
    val palette = LocalPalette.current
    val checked = Modifier.semantics(mergeDescendants = true) { toggleableState = ToggleableState(task.done) }
    Row(checked.fillMaxWidth().padding(vertical = Sizes.gapMedium), Arrangement.spacedBy(Sizes.gap)) {
        val tick = Modifier.size(Sizes.tick).clearAndSetSemantics {}
        if (task.done) {
            Box(tick.background(palette.ok, CircleShape), Alignment.Center) {
                Text("✓", color = palette.background, style = MaterialTheme.typography.labelMedium)
            }
        } else {
            Box(tick.border(Sizes.ring, palette.textMuted, CircleShape))
        }
        val (repo, words) = taskText(task.text)
        val code = SpanStyle(fontFamily = monoInline.fontFamily, fontSize = monoInline.fontSize)
        val shown = inlineCode(visible(words), code.copy(background = palette.codeBackground))
        if (repo == null) {
            Text(shown, style = MaterialTheme.typography.bodyMedium)
        } else {
            Tagged(visible(repo), shown)
        }
    }
}

/** The tag before the first line of [words]; above them when it would leave that line less than half. */
@Composable
private fun Tagged(
    repo: String,
    words: AnnotatedString,
) {
    val measured = rememberTextMeasurer().measure(repo, MaterialTheme.typography.bodySmall).size.width
    val outline = Modifier.border(Sizes.hairline, LocalPalette.current.border, MaterialTheme.shapes.small)
    val tag = @Composable {
        Muted(repo, outline.padding(horizontal = Sizes.tagSide + Sizes.hairline, vertical = Sizes.hairline))
    }
    BoxWithConstraints {
        with(LocalDensity.current) {
            val indent = measured + ((Sizes.tagSide + Sizes.hairline) * 2 + Sizes.gapMedium).roundToPx()
            val above = indent > constraints.maxWidth / 2
            val first = TextIndent(firstLine = (if (above) 0 else indent).toSp())
            Column(verticalArrangement = Arrangement.spacedBy(Sizes.gapSmall)) {
                if (above) tag()
                Box {
                    Text(words, style = MaterialTheme.typography.bodyMedium.copy(textIndent = first))
                    if (!above) tag()
                }
            }
        }
    }
}

/** Points up when [open], down when not. */
@Composable
internal fun Chevron(open: Boolean) {
    val colour = LocalPalette.current.textMuted
    Canvas(Modifier.size(Sizes.chevron)) {
        val ends = size.height * if (open) CHEVRON_LOW else 1 - CHEVRON_LOW
        val point = Offset(center.x, size.height - ends)
        listOf(CHEVRON_SIDE, 1 - CHEVRON_SIDE).forEach {
            drawLine(colour, Offset(size.width * it, ends), point, Sizes.chevronStroke.toPx(), StrokeCap.Round)
        }
    }
}

/** A task's words, and the repository named in brackets before them. */
internal data class TaskText(
    val repo: String?,
    val words: String,
)

private val TAGGED = Regex("^\\[([A-Za-z0-9._-]{1,64})] +(.*)$", RegexOption.DOT_MATCHES_ALL)

/** A single backtick, what is not one, and a single backtick. */
private val INLINE_CODE = Regex("(?<!`)`([^`]+)`(?!`)")

internal fun taskText(raw: String): TaskText {
    val found = TAGGED.matchEntire(raw) ?: return TaskText(null, raw)
    val (repo, words) = found.destructured
    return TaskText(repo, words)
}

/** [text] with each pair of single backticks shown as inline code; a lone backtick stays as written. */
internal fun inlineCode(
    text: String,
    code: SpanStyle,
): AnnotatedString =
    buildAnnotatedString {
        var at = 0
        INLINE_CODE.findAll(text).forEach {
            append(text.substring(at, it.range.first))
            withStyle(code) { append(it.groupValues[1]) }
            at = it.range.last + 1
        }
        append(text.substring(at))
    }

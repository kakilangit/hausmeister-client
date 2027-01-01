package io.github.kakilangit.hausmeister.android.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.android.items.Muted
import io.github.kakilangit.hausmeister.android.items.ReadScreen
import io.github.kakilangit.hausmeister.android.items.ReadState
import io.github.kakilangit.hausmeister.android.items.ReadViewModel
import io.github.kakilangit.hausmeister.android.items.Warning
import io.github.kakilangit.hausmeister.android.sign.Answerable
import io.github.kakilangit.hausmeister.android.ui.theme.LocalPalette
import io.github.kakilangit.hausmeister.android.ui.theme.Sizes
import io.github.kakilangit.hausmeister.android.ui.theme.Tone
import io.github.kakilangit.hausmeister.android.ui.theme.colourOf
import io.github.kakilangit.hausmeister.android.ui.theme.toneOfStatus
import io.github.kakilangit.hausmeister.core.HausmeisterApi
import io.github.kakilangit.hausmeister.core.PlanDocument
import io.github.kakilangit.hausmeister.core.PlanSection
import io.github.kakilangit.hausmeister.core.PlanTask
import io.github.kakilangit.hausmeister.core.visible

/** The one section that is open before it is tapped. */
private const val OPEN_BY_ITSELF = "Goal"

internal class PlanViewModel(
    api: HausmeisterApi,
    id: String,
) : ReadViewModel<PlanDocument>({ api.document(id) })

/** What an answer to this plan would name, or null when it is not one to answer: as the web page decides. */
internal fun PlanDocument.answerable(): Answerable? {
    val closed = epic || approved == "yes" || status == "done"
    return if (closed) null else Answerable(id, title, digest)
}

/**
 * A plan as a page: its head, what was checked, its tasks and its sections, or instead of the last two the whole
 * file, which is what an approval covers. A line is an item of its own, so that a long plan is cheap.
 */
@Composable
internal fun PlanScreen(
    state: ReadState<PlanDocument>,
    refreshing: Boolean,
    refresh: () -> Unit,
    answer: @Composable (Answerable) -> Unit = {},
) {
    var whole by rememberSaveable { mutableStateOf(false) }
    // The sections tapped an odd number of times, by name.
    var tapped by rememberSaveable { mutableStateOf(emptyList<String>()) }
    AskingFirst {
        ReadScreen(state, refreshing, refresh) { shown ->
            val plan = shown.read
            item { Head(plan) }
            if (plan.checked.isNotEmpty()) items(plan.checked.split('\n')) { Text(visible(it)) }
            if (plan.missing.isNotEmpty()) {
                item { Warning(stringResource(R.string.plan_missing, visible(plan.missing.joinToString()))) }
            }
            item {
                TextButton({ whole = !whole }, Modifier.heightIn(min = Sizes.controlHeight)) {
                    Text(stringResource(if (whole) R.string.plan_formatted else R.string.plan_whole))
                }
            }
            if (whole) {
                items(plan.text.split('\n')) { Text(visible(it)) }
            } else {
                tasks(plan.tasks)
                plan.sections.forEach { section ->
                    val open = (section.name == OPEN_BY_ITSELF) != (section.name in tapped)
                    section(section, open) {
                        tapped = if (section.name in tapped) tapped - section.name else tapped + section.name
                    }
                }
            }
            plan.answerable()?.let { item { answer(it) } }
        }
    }
}

@Composable
private fun Head(plan: PlanDocument) {
    Column(verticalArrangement = Arrangement.spacedBy(Sizes.gapSmall)) {
        Text(visible(plan.title), style = MaterialTheme.typography.titleLarge)
        val place = listOf(plan.project, plan.repos.joinToString()).filter { it.isNotEmpty() }
        Muted(visible(place.joinToString(" / ")))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Sizes.gapMedium)) {
            if (plan.epic) Chip(stringResource(R.string.plan_epic))
            Chip(visible(plan.status), toneOfStatus(plan.status))
            Chip(stringResource(R.string.plan_approved, visible(plan.approved)))
        }
    }
}

@Composable
private fun Chip(
    text: String,
    tone: Tone? = null,
) {
    val border = tone?.let { BorderStroke(Sizes.chipBorder, LocalPalette.current.colourOf(it)) }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        border = border,
    ) {
        Text(
            text,
            Modifier.padding(horizontal = Sizes.gapMedium, vertical = Sizes.gapSmall),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

private fun LazyListScope.tasks(tasks: List<PlanTask>) {
    if (tasks.isEmpty()) return
    item {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.plan_tasks), style = MaterialTheme.typography.titleMedium)
            Muted(stringResource(R.string.plan_tasks_done, tasks.count { it.done }, tasks.size))
        }
    }
    items(tasks) { task ->
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                toggleableState = ToggleableState(task.done)
            },
            Arrangement.spacedBy(Sizes.gapMedium),
        ) {
            Checkbox(checked = task.done, onCheckedChange = null)
            Text(visible(task.text))
        }
    }
}

private fun LazyListScope.section(
    section: PlanSection,
    open: Boolean,
    fold: () -> Unit,
) {
    item {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = fold).heightIn(min = Sizes.rowHeight),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically,
        ) {
            Text(visible(section.name), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Muted(if (open) "▾" else "▸")
        }
    }
    if (!open) return
    if (mustBePlain(section.markdown)) {
        items(section.markdown.trim('\n').split('\n')) { Text(visible(it)) }
    } else {
        item { FormattedSection(section.markdown) }
    }
}

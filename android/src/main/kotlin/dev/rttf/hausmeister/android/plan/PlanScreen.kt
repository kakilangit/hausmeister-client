package dev.rttf.hausmeister.android.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.android.items.Muted
import dev.rttf.hausmeister.android.items.ReadScreen
import dev.rttf.hausmeister.android.items.ReadState
import dev.rttf.hausmeister.android.items.ReadViewModel
import dev.rttf.hausmeister.android.items.Warning
import dev.rttf.hausmeister.android.items.rememberOpenUrl
import dev.rttf.hausmeister.android.sign.Answerable
import dev.rttf.hausmeister.android.ui.theme.LocalPalette
import dev.rttf.hausmeister.android.ui.theme.Sizes
import dev.rttf.hausmeister.android.ui.theme.Tone
import dev.rttf.hausmeister.android.ui.theme.toneOfStatus
import dev.rttf.hausmeister.core.HausmeisterApi
import dev.rttf.hausmeister.core.PlanDocument
import dev.rttf.hausmeister.core.PlanSection
import dev.rttf.hausmeister.core.visible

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
            item {
                Box(Modifier.fillMaxWidth(), Alignment.CenterEnd) {
                    val colors = ButtonDefaults.textButtonColors(contentColor = LocalPalette.current.accentInk)
                    TextButton({ whole = !whole }, Modifier.heightIn(min = Sizes.rowHeight), colors = colors) {
                        Text(stringResource(if (whole) R.string.plan_formatted else R.string.plan_whole))
                    }
                }
            }
            item { Head(plan) }
            if (plan.checked.isNotEmpty()) {
                val found = plan.checked.trimEnd('\n').split('\n')
                item {
                    NoteCard(Tone.Done) {
                        found.forEach {
                            Row(horizontalArrangement = Arrangement.spacedBy(Sizes.gapMedium)) {
                                Text("✓")
                                Text(visible(it))
                            }
                        }
                    }
                }
            }
            if (plan.missing.isNotEmpty()) {
                val missing = visible(plan.missing.joinToString())
                item { NoteCard(Tone.Trouble) { Warning(stringResource(R.string.plan_missing, missing)) } }
            }
            if (whole) {
                items(plan.text.split('\n')) { Text(visible(it)) }
            } else {
                if (plan.tasks.isNotEmpty()) item { TasksCard(plan.tasks) }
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
    val openUrl = rememberOpenUrl()
    Column(verticalArrangement = Arrangement.spacedBy(Sizes.gapMedium)) {
        Text(visible(plan.title), style = MaterialTheme.typography.titleLarge)
        val place = listOf(plan.project, plan.repos.joinToString()).filter { it.isNotEmpty() }
        Muted(visible(place.joinToString(" / ")))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Sizes.gapMedium),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (plan.epic) Pill(stringResource(R.string.plan_epic), Tone.Quiet)
            Pill(visible(plan.status), toneOfStatus(plan.status))
            val approval = if (plan.approved == "yes") Tone.Done else Tone.Quiet
            Pill(stringResource(R.string.plan_approved, visible(plan.approved)), approval)
            if (plan.pr.startsWith("https://")) {
                Box(Modifier.clickable { openUrl(plan.pr) }.heightIn(min = Sizes.rowHeight), Alignment.Center) {
                    Pill(stringResource(R.string.plan_pull_request), Tone.Quiet)
                }
            }
        }
    }
}

private fun LazyListScope.section(
    section: PlanSection,
    open: Boolean,
    fold: () -> Unit,
) {
    // Asked only of an open section, and once for both the card and the lines under it.
    val plain = open && mustBePlain(section.markdown)
    item {
        SectionCard {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = fold)
                    .heightIn(min = Sizes.rowHeight)
                    .padding(horizontal = Sizes.gapLarge),
                Arrangement.spacedBy(Sizes.gapMedium),
                Alignment.CenterVertically,
            ) {
                Text(visible(section.name), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Chevron(open)
            }
            if (open && !plain) {
                Box(Modifier.padding(start = Sizes.gapLarge, end = Sizes.gapLarge, bottom = Sizes.gapLarge)) {
                    FormattedSection(section.markdown)
                }
            }
        }
    }
    if (!plain) return
    item { Muted(stringResource(R.string.plan_plain)) }
    items(section.markdown.trim('\n').split('\n')) { Text(visible(it)) }
}

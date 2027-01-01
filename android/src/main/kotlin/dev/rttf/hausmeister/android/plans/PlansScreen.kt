package dev.rttf.hausmeister.android.plans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.android.items.Muted
import dev.rttf.hausmeister.android.items.ReadScreen
import dev.rttf.hausmeister.android.items.ReadState
import dev.rttf.hausmeister.android.items.Warning
import dev.rttf.hausmeister.android.sign.QueueState
import dev.rttf.hausmeister.android.ui.theme.LocalPalette
import dev.rttf.hausmeister.android.ui.theme.Sizes
import dev.rttf.hausmeister.android.ui.theme.colourOf
import dev.rttf.hausmeister.android.ui.theme.toneOfStatus
import dev.rttf.hausmeister.core.CommandAction
import dev.rttf.hausmeister.core.PlanRow
import dev.rttf.hausmeister.core.QueueRow
import dev.rttf.hausmeister.core.visible

/** A refusal longer than this is cut, so that it never takes the screen from the lists. */
private const val TOLD_LINES = 8

/** Where ordering the queue stands, and how to [move] a plan in it. */
internal class Ordering(
    val moving: QueueState,
    val move: (QueueRow, CommandAction) -> Unit,
)

/** The build queue, in the server's order, then every plan with the done ones folded. */
@Composable
internal fun PlansScreen(
    state: ReadState<PlansPage>,
    refreshing: Boolean,
    refresh: () -> Unit,
    ordering: Ordering,
    openPlan: (String) -> Unit,
    tabs: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {},
) {
    var doneOpen by rememberSaveable { mutableStateOf(false) }
    val moving = ordering.moving
    val header = @Composable {
        Column {
            tabs()
            if (moving is QueueState.Answered) Told(moving)
        }
    }
    ReadScreen(state, refreshing, refresh, footer, header) { shown ->
        val (queue, plans) = shown.read
        items(plans.broken) { Warning(visible(it)) }
        item { Heading(stringResource(R.string.queue_title, queue.rows.size)) }
        if (queue.rows.isEmpty()) item { Muted(stringResource(R.string.section_empty)) }
        items(queue.rows) { QueueCard(it, moving != QueueState.Sending, ordering.move, openPlan) }
        item { Heading(stringResource(R.string.plans_all)) }
        allPlans(plans.plans, doneOpen, { doneOpen = !doneOpen }, openPlan)
    }
}

private fun LazyListScope.allPlans(
    plans: List<PlanRow>,
    doneOpen: Boolean,
    fold: () -> Unit,
    openPlan: (String) -> Unit,
) {
    if (plans.isEmpty()) item { Muted(stringResource(R.string.section_empty)) }
    val (done, open) = plans.partition { it.status == "done" }
    items(open) { PlanCard(it, openPlan) }
    if (done.isEmpty()) return
    item {
        TextButton(fold, Modifier.heightIn(min = Sizes.controlHeight)) {
            Text(stringResource(R.string.plans_done, done.size))
        }
    }
    if (doneOpen) items(done) { PlanCard(it, openPlan) }
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun QueueCard(
    row: QueueRow,
    free: Boolean,
    move: (QueueRow, CommandAction) -> Unit,
    openPlan: (String) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.clickable { openPlan(row.plan) }.fillMaxWidth().padding(Sizes.gapLarge),
            Arrangement.spacedBy(Sizes.gapSmall),
        ) {
            Text(visible(row.title), style = MaterialTheme.typography.titleMedium)
            val place = listOf(row.project, row.repos.joinToString()).filter { it.isNotEmpty() }
            Muted(visible(place.joinToString(" / ")))
            if (row.held) Text(stringResource(R.string.queue_held))
            row.waits?.let { Text(visible(it)) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Sizes.gapMedium)) {
                Move(R.string.queue_build_next, free) { move(row, CommandAction.First) }
                if (row.held) {
                    Move(R.string.queue_release, free) { move(row, CommandAction.Release) }
                } else {
                    Move(R.string.queue_hold, free) { move(row, CommandAction.Hold) }
                }
            }
        }
    }
}

@Composable
private fun Move(
    words: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(onClick, Modifier.heightIn(min = Sizes.controlHeight), enabled) { Text(stringResource(words)) }
}

@Composable
private fun PlanCard(
    plan: PlanRow,
    openPlan: (String) -> Unit,
) {
    val stripe = LocalPalette.current.colourOf(toneOfStatus(plan.status))
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .clickable { openPlan(plan.id) }
                .fillMaxWidth()
                .heightIn(min = Sizes.rowHeight)
                .drawBehind { drawRect(stripe, size = size.copy(width = Sizes.gapSmall.toPx())) }
                .padding(Sizes.gapLarge),
            Arrangement.spacedBy(Sizes.gapSmall),
        ) {
            Text(visible(plan.title), style = MaterialTheme.typography.titleMedium)
            Muted(visible(plan.project))
            val approved = stringResource(R.string.plan_approved, visible(plan.approved))
            Muted("${visible(plan.status)} · $approved")
        }
    }
}

/** The app's own words for what came of a move. The machine's are shown only when it did not work. */
@Composable
private fun Told(answered: QueueState.Answered) {
    val verdict = answered.verdict
    val refused = verdict.words
    val text =
        if (refused == null) {
            stringResource(answered.done, answered.title)
        } else {
            // The machine's words come after the title, so not inside these.
            val words = if (refused == R.string.sign_failed) R.string.queue_failed else refused
            listOf(stringResource(words, verdict.status), "“${answered.title}”", verdict.said)
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        }
    val colour = if (refused == null) LocalPalette.current.ok else MaterialTheme.colorScheme.error
    Text(
        text,
        Modifier.fillMaxWidth().padding(horizontal = Sizes.gapLarge, vertical = Sizes.gapMedium),
        color = colour,
        maxLines = TOLD_LINES,
        overflow = TextOverflow.Ellipsis,
    )
}

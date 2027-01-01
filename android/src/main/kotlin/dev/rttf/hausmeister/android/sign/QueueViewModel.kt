package dev.rttf.hausmeister.android.sign

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.core.CommandAction
import dev.rttf.hausmeister.core.QueueRow
import dev.rttf.hausmeister.core.visible
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where ordering the queue stands. */
internal sealed interface QueueState {
    data object Idle : QueueState

    data object Sending : QueueState

    /** What came of the last move of the plan called [title]; [done] is said when it worked. */
    data class Answered(
        val title: String,
        @param:StringRes val done: Int,
        val verdict: Verdict,
    ) : QueueState
}

/** Puts a plan first, holds or releases it. One command at a time; [reread] reads the lists after each answer. */
internal class QueueViewModel(
    private val signing: Signing,
    private val reread: () -> Unit,
) : ViewModel() {
    private val current = MutableStateFlow<QueueState>(QueueState.Idle)
    val state = current.asStateFlow()

    fun move(
        row: QueueRow,
        action: CommandAction,
    ) {
        val done = doneWords(action) ?: return
        if (current.value == QueueState.Sending) return
        current.value = QueueState.Sending
        viewModelScope.launch {
            val verdict = carry(signing, action, row.plan, NO_DIGEST, "")
            current.value = QueueState.Answered(visible(row.title), done, verdict)
            reread()
        }
    }
}

private const val NO_DIGEST = "-"

/** What is said of a move that worked, or null for a command that is none of the queue's. */
@StringRes
private fun doneWords(action: CommandAction): Int? =
    when (action) {
        CommandAction.First -> R.string.queue_is_next

        CommandAction.Hold -> R.string.queue_is_held

        CommandAction.Release -> R.string.queue_is_released

        CommandAction.Approve,
        CommandAction.Changes,
        CommandAction.Deny,
        CommandAction.Idea,
        -> null
    }

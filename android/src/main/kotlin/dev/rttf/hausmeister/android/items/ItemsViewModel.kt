package dev.rttf.hausmeister.android.items

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.core.HausmeisterApi
import dev.rttf.hausmeister.core.Items
import dev.rttf.hausmeister.core.Outcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeParseException

internal sealed interface ReadState<out T> {
    data object Loading : ReadState<Nothing>

    /** What was read [at] that time; [stale] once a later read failed. */
    data class Shown<T>(
        val read: T,
        val at: Instant = Instant.now(),
        val stale: Boolean = false,
    ) : ReadState<T>

    data class Failed(
        val why: Outcome<*>,
    ) : ReadState<Nothing>
}

/** One read of the machine, repeated on demand, one at a time. A failure never replaces what was read. */
internal open class ReadViewModel<T>(
    private val read: suspend () -> Outcome<T>,
) : ViewModel() {
    private val current = MutableStateFlow<ReadState<T>>(ReadState.Loading)
    val state = current.asStateFlow()
    private val busy = MutableStateFlow(false)
    val refreshing = busy.asStateFlow()
    private var again = false

    /** As [refresh], but a read already under way, which may be too old, is followed by another. */
    fun reread() {
        if (busy.value) again = true else refresh()
    }

    fun refresh() {
        if (!busy.compareAndSet(false, true)) return
        if (current.value is ReadState.Failed) current.value = ReadState.Loading
        viewModelScope.launch {
            do {
                again = false
                val outcome = read()
                val last = current.value as? ReadState.Shown
                current.value =
                    if (outcome is Outcome.Done) {
                        ReadState.Shown(outcome.value)
                    } else {
                        last?.copy(stale = true) ?: ReadState.Failed(outcome)
                    }
            } while (again)
            busy.value = false
        }
    }
}

internal class ItemsViewModel(
    api: HausmeisterApi,
) : ReadViewModel<Items>(api::items)

/** Why nothing could be read. [R.string.failure_server] takes the status. */
@StringRes
internal fun wordsOf(why: Outcome<*>): Int =
    when (why) {
        is Outcome.Done -> R.string.failure_malformed
        is Outcome.Failed -> R.string.failure_server
        Outcome.Unreachable -> R.string.failure_unreachable
        Outcome.Token -> R.string.load_token_refused
        Outcome.Forbidden -> R.string.load_forbidden
        Outcome.Changed -> R.string.load_refused
        Outcome.Unavailable -> R.string.load_unavailable
        Outcome.Malformed -> R.string.failure_malformed
    }

/** The words for how long ago [since] was, and the number in them, in the largest unit that fits. */
internal fun age(
    since: String,
    now: Instant,
): Pair<Int, Long> {
    val passed =
        try {
            Duration.between(Instant.parse(since), now)
        } catch (_: DateTimeParseException) {
            return R.string.age_unknown to 0L
        }
    return when {
        passed.toMinutes() < 1 -> R.string.age_now to 0L
        passed.toHours() < 1 -> R.string.age_minutes to passed.toMinutes()
        passed.toDays() < 1 -> R.string.age_hours to passed.toHours()
        else -> R.string.age_days to passed.toDays()
    }
}

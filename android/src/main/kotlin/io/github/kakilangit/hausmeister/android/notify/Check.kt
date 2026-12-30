package io.github.kakilangit.hausmeister.android.notify

import io.github.kakilangit.hausmeister.core.HausmeisterApi
import io.github.kakilangit.hausmeister.core.Item
import io.github.kakilangit.hausmeister.core.Outcome

private const val MAX_TOLD = 5

/** What the owner has been told: the keys of the items, and that the token was [refused]. */
internal data class Told(
    val seen: Set<String> = emptySet(),
    val refused: Boolean = false,
)

internal interface Memory {
    fun read(): Told

    fun write(told: Told)
}

internal interface Notifier {
    /** False when nothing posted would be shown. */
    fun allowed(): Boolean

    /** False when it was not posted. */
    fun item(item: Item): Boolean

    /** [count] items are new beyond those posted one by one. False when it was not posted. */
    fun more(count: Int): Boolean

    /** False when it was not posted. */
    fun pairAgain(): Boolean
}

/** Reads once and tells what is new. What could not be posted does not count as told. */
internal suspend fun check(
    api: HausmeisterApi,
    memory: Memory,
    notifier: Notifier,
) {
    if (!notifier.allowed()) return
    val outcome = api.items()
    val told = memory.read()
    when (outcome) {
        is Outcome.Done -> {
            val news = news(told.seen, outcome.value.needs)
            val missed =
                news.tell
                    .take(MAX_TOLD)
                    .filterNot(notifier::item)
                    .toMutableList()
            val rest = news.tell.drop(MAX_TOLD)
            if (rest.isNotEmpty() && !notifier.more(rest.size)) missed += rest
            memory.write(Told(news.seen - missed.map(::keyOf).toSet()))
        }

        Outcome.Token -> {
            if (!told.refused && notifier.pairAgain()) {
                memory.write(told.copy(refused = true))
            }
        }

        Outcome.Unreachable, Outcome.Forbidden, Outcome.Changed, Outcome.Unavailable, Outcome.Malformed,
        is Outcome.Failed,
        -> {
            // A failed check is quiet: the next one is in a quarter of an hour.
        }
    }
}

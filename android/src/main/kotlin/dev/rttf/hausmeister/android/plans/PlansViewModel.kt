package dev.rttf.hausmeister.android.plans

import dev.rttf.hausmeister.android.items.ReadViewModel
import dev.rttf.hausmeister.core.HausmeisterApi
import dev.rttf.hausmeister.core.Outcome
import dev.rttf.hausmeister.core.Plans
import dev.rttf.hausmeister.core.Queue

/** The build queue and every plan, as one read. */
internal data class PlansPage(
    val queue: Queue,
    val plans: Plans,
)

internal class PlansViewModel(
    api: HausmeisterApi,
) : ReadViewModel<PlansPage>({ api.queue().then { queue -> api.plans().then { Outcome.Done(PlansPage(queue, it)) } } })

/** [next] of what was read; a failure stays the failure it is. */
private inline fun <A, B> Outcome<A>.then(next: (A) -> Outcome<B>): Outcome<B> =
    when (this) {
        is Outcome.Done -> next(value)
        is Outcome.Failed -> this
        Outcome.Unreachable -> Outcome.Unreachable
        Outcome.Token -> Outcome.Token
        Outcome.Forbidden -> Outcome.Forbidden
        Outcome.Changed -> Outcome.Changed
        Outcome.Unavailable -> Outcome.Unavailable
        Outcome.Malformed -> Outcome.Malformed
    }

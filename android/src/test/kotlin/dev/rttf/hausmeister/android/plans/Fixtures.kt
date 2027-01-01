package dev.rttf.hausmeister.android.plans

import dev.rttf.hausmeister.core.InterfaceJson
import dev.rttf.hausmeister.core.PlanRow
import dev.rttf.hausmeister.core.Plans
import dev.rttf.hausmeister.core.Queue
import dev.rttf.hausmeister.core.QueueRow
import dev.rttf.hausmeister.core.Reply

internal fun queueRow(
    title: String,
    plan: String = "p1",
    held: Boolean = false,
    waits: String? = null,
): QueueRow = QueueRow(plan, title, "garden", listOf("app", "site"), held, waits)

internal fun planRow(
    title: String,
    status: String = "ready",
    id: String = "p1",
): PlanRow = PlanRow(id, title, "garden", status, "yes", "")

internal fun queueAnswer(vararg rows: QueueRow): Reply {
    val queue = Queue(1u, rows.toList())
    return Reply.Answered(200, InterfaceJson.encodeToString(queue))
}

internal fun plansAnswer(
    vararg plans: PlanRow,
    broken: List<String> = emptyList(),
): Reply = Reply.Answered(200, InterfaceJson.encodeToString(Plans(1u, plans.toList(), broken)))

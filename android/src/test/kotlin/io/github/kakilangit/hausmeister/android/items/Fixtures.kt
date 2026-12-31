package io.github.kakilangit.hausmeister.android.items

import io.github.kakilangit.hausmeister.core.HausmeisterApi
import io.github.kakilangit.hausmeister.core.InterfaceJson
import io.github.kakilangit.hausmeister.core.Item
import io.github.kakilangit.hausmeister.core.ItemKind
import io.github.kakilangit.hausmeister.core.Items
import io.github.kakilangit.hausmeister.core.Link
import io.github.kakilangit.hausmeister.core.PlanDocument
import io.github.kakilangit.hausmeister.core.PlanSection
import io.github.kakilangit.hausmeister.core.Reply
import io.github.kakilangit.hausmeister.core.Request
import io.github.kakilangit.hausmeister.core.Transport
import kotlinx.coroutines.CompletableDeferred
import java.time.Instant

internal val NOW: Instant = Instant.parse("2030-01-02T12:00:00Z")

internal class FakeTransport(
    var reply: Reply = Reply.Unreachable,
) : Transport {
    val sent = mutableListOf<Request>()

    /** When set, an answer waits for it. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun send(request: Request): Reply {
        sent += request
        gate?.await()
        return reply
    }
}

internal fun api(transport: Transport): HausmeisterApi {
    val link = checkNotNull(Link.parse("https://machine.example/#s3cret"))
    return HausmeisterApi(link, transport)
}

internal fun item(
    title: String,
    kind: ItemKind = ItemKind.ReviewPlan,
    plan: String? = "p1",
    url: String? = null,
    since: String? = "2030-01-02T09:00:00Z",
    repos: List<String> = listOf("app", "site"),
): Item = Item("plan:p1", kind, "Review the plan", title, "garden", "waiting", plan, since, url, repos)

internal fun answer(
    needs: List<Item> = emptyList(),
    now: List<Item> = emptyList(),
    recent: List<Item> = emptyList(),
    older: ULong = 0u,
    warnings: List<String> = emptyList(),
): Reply = Reply.Answered(200, InterfaceJson.encodeToString(Items(1u, needs, now, recent, older, warnings)))

internal val PLAN =
    PlanDocument(
        version = 1u,
        id = "p1",
        title = "Water the plants",
        project = "garden",
        repos = listOf("app", "site"),
        status = "ready",
        approved = "no",
        pr = "",
        digest = "d",
        epic = false,
        tasks = emptyList(),
        sections = emptyList(),
        missing = emptyList(),
        text = "",
        checked = "Checked: nothing found",
    )

internal fun documentAnswer(document: PlanDocument): Reply = Reply.Answered(200, InterfaceJson.encodeToString(document))

/** A plan whose only section is a Goal that says [text]. */
internal fun planAnswer(
    text: String,
    checked: String = PLAN.checked,
    title: String = PLAN.title,
): Reply {
    val goal = PlanSection("Goal", text, "")
    return documentAnswer(PLAN.copy(title = title, checked = checked, sections = listOf(goal), text = "## Goal\n$text"))
}

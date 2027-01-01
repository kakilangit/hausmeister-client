package io.github.kakilangit.hausmeister.android.items

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.android.plan.PlanScreen
import io.github.kakilangit.hausmeister.android.plan.PlanViewModel
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme
import io.github.kakilangit.hausmeister.core.Item
import io.github.kakilangit.hausmeister.core.ItemKind
import io.github.kakilangit.hausmeister.core.Items
import io.github.kakilangit.hausmeister.core.Outcome
import io.github.kakilangit.hausmeister.core.PlanDocument
import io.github.kakilangit.hausmeister.core.Reply
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A right-to-left override and an isolate, which can make text read as something else. */
private const val HOSTILE = "a\u202Eb\u2066c"
private const val SHOWN = "a<U+202E>b<U+2066>c"

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2000dp")
public class ItemsTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private val transport = FakeTransport()
    private val opened = mutableListOf<String>()

    @Before
    public fun runOnTheTestThread() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    public fun giveTheThreadBack() {
        Dispatchers.resetMain()
    }

    private fun items() = ItemsViewModel(api(transport))

    private fun plan(id: String = "p1") = PlanViewModel(api(transport), id)

    private fun <T> ReadViewModel<T>.read(reply: Reply): ReadState<T> {
        transport.reply = reply
        refresh()
        return state.value
    }

    private fun <T> shown(state: ReadState<T>) = state as ReadState.Shown<T>

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { HausmeisterTheme { content() } }
        compose.waitForIdle()
    }

    private fun list(
        vararg needs: Item,
        warnings: List<String> = emptyList(),
        older: ULong = 0u,
        tab: Tab = Tab.Home,
    ) {
        val read = Items(1u, needs.toList(), emptyList(), emptyList(), older, warnings)
        val state = ReadState.Shown(read, NOW)
        show { ItemsScreen(state, false, {}, { opened += it.plan.orEmpty() }, { opened += it }, tab = tab) }
    }

    private fun assertShown(
        text: String,
        times: Int = 1,
    ) {
        compose.onAllNodesWithText(text, useUnmergedTree = true).assertCountEquals(times)
    }

    @Test
    public fun theThreeListsKeepWhatTheMachineSaid() {
        val reply = answer(listOf(item("one")), listOf(item("two")), listOf(item("three")), older = 4u)
        val read = shown(items().read(reply)).read

        assertEquals(listOf("one", "two", "three"), (read.needs + read.now + read.recent).map { it.title })
        assertEquals(4uL, read.older)
    }

    @Test
    public fun everyStringFromTheMachineIsShownWithItsHiddenCharactersEscaped() {
        val card = item(HOSTILE, repos = listOf(HOSTILE, "site"))
        val hostile = card.copy(what = HOSTILE, project = HOSTILE, detail = HOSTILE)

        list(hostile, warnings = listOf("w$HOSTILE"))

        assertShown(SHOWN, times = 3)
        assertShown("$SHOWN / $SHOWN, site")
        assertShown("w$SHOWN")
        assertShown("Nothing")
    }

    @Test
    public fun theOlderItemsAreCountedInHistory() {
        list(older = 2u, tab = Tab.History)

        assertShown("2 older items are not shown")
    }

    @Test
    public fun aCardNamesTheProjectAloneWhenThereAreNoRepositories() {
        list(item("one", repos = emptyList()))

        assertShown("garden")
        assertShown("3 h ago")
    }

    @Test
    public fun theAgeIsCountedInTheLargestUnitThatFits() {
        val since =
            listOf("2030-01-02T11:59:30Z", "2030-01-02T11:15:00Z", "2030-01-01T13:00:00Z", "2029-12-30T12:00:00Z") +
                "soon"

        assertEquals(
            listOf(
                R.string.age_now to 0L,
                R.string.age_minutes to 45L,
                R.string.age_hours to 23L,
                R.string.age_days to 3L,
                R.string.age_unknown to 0L,
            ),
            since.map { age(it, NOW) },
        )
    }

    @Test
    public fun onlyAnHttpsAddressCanBeOpened() {
        list(
            item("safe", plan = null, url = "https://example.org/1"),
            item("plain", plan = null, url = "http://example.org"),
            item("intent", plan = null, url = "intent://x"),
        )

        compose.onNodeWithText("plain").assertHasNoClickAction()
        compose.onNodeWithText("intent").assertHasNoClickAction()
        compose.onNodeWithText("safe").assertHasClickAction().performClick()

        assertEquals(listOf("https://example.org/1"), opened)
    }

    @Test
    public fun aCardWithAPlanOpensItAndKeepsItsLink() {
        list(item("one", url = "https://example.org/1"))

        compose.onNodeWithText("one").performClick()
        compose.onNodeWithText("Open link").performClick()

        assertEquals(listOf("p1", "https://example.org/1"), opened)
    }

    @Test
    public fun aKindThisClientDoesNotKnowIsShownFromWhatAndTitle() {
        list(item("one", kind = ItemKind.Unknown))

        assertShown("Review the plan")
        assertShown("one")
    }

    @Test
    public fun aFirstLoadThatFailsSaysWhyAndNeverShowsAnEmptyList() {
        val failures =
            mapOf(
                Reply.Unreachable to R.string.failure_unreachable,
                Reply.Answered(401, "") to R.string.load_token_refused,
                Reply.Answered(403, "") to R.string.load_forbidden,
                Reply.Answered(409, "") to R.string.load_refused,
                Reply.Answered(503, "") to R.string.load_unavailable,
                Reply.Answered(200, "{}") to R.string.failure_malformed,
                Reply.Answered(500, "") to R.string.failure_server,
            )
        failures.forEach { (reply, words) ->
            val state = items().read(reply)

            assertEquals(words, wordsOf((state as ReadState.Failed).why))
        }
    }

    @Test
    public fun aFailureIsSaidWithItsStatusAndCanBeTriedAgain() {
        var tries = 0
        val state = ReadState.Failed(Outcome.Failed(500, ""))
        show { ItemsScreen(state, false, { tries++ }, {}, {}) }

        assertShown("The machine answered with error 500")
        compose.onNodeWithText("Try again").performClick()

        assertEquals(1, tries)
        assertShown("Needs you", times = 0)
    }

    @Test
    public fun aRefreshThatFailsKeepsTheLastListAndSaysItIsStale() {
        val model = items()
        model.read(answer(needs = listOf(item("one"))))

        val stale = shown(model.read(Reply.Unreachable))

        assertTrue(stale.stale)
        assertEquals(listOf("one"), stale.read.needs.map { it.title })
        assertEquals(false, shown(model.read(answer())).stale)
    }

    @Test
    public fun oneLoadRunsAtATime() {
        transport.gate = CompletableDeferred()
        transport.reply = answer()
        val model = items()

        model.refresh()
        model.refresh()

        assertTrue(model.refreshing.value)
        assertEquals(1, transport.sent.size)
        transport.gate?.complete(Unit)
        assertEquals(false, model.refreshing.value)
    }

    @Test
    public fun aPlanIsShownCheckedThenSectionsWithHiddenCharactersEscaped() {
        val reply = planAnswer("# One\nt$HOSTILE", checked = "c$HOSTILE", title = HOSTILE)
        val state: ReadState<PlanDocument> = plan().read(reply)
        show { PlanScreen(state, false, {}) }

        assertEquals("https://machine.example/api/v1/plans/p1/document", transport.sent.single().url)
        val tops =
            listOf(SHOWN, "c$SHOWN", "One", "t$SHOWN").map {
                compose
                    .onNodeWithText(it)
                    .fetchSemanticsNode()
                    .positionInRoot.y
            }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    public fun aPlanThatCannotBeReadSaysWhyAndARefreshThatFailsKeepsIt() {
        val model = plan()
        assertTrue(model.read(Reply.Unreachable) is ReadState.Failed)
        model.read(planAnswer("body"))

        val stale = shown(model.read(Reply.Unreachable))

        assertTrue(stale.stale)
        assertEquals(
            "body",
            stale.read.sections
                .single()
                .markdown,
        )
    }

    @Test
    public fun aPlanIdThatIsNotOneSendsNothing() {
        val state = plan("../items").read(Reply.Unreachable)

        assertEquals(Outcome.Malformed, (state as ReadState.Failed).why)
        assertTrue(transport.sent.isEmpty())
    }
}

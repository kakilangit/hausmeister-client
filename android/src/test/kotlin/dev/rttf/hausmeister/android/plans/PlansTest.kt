package dev.rttf.hausmeister.android.plans

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.rttf.hausmeister.android.items.MachineScreens
import dev.rttf.hausmeister.android.items.ReadState
import dev.rttf.hausmeister.android.items.answer
import dev.rttf.hausmeister.android.items.api
import dev.rttf.hausmeister.android.items.planAnswer
import dev.rttf.hausmeister.android.sign.Signed
import dev.rttf.hausmeister.android.sign.Signing
import dev.rttf.hausmeister.android.ui.theme.HausmeisterTheme
import dev.rttf.hausmeister.core.Link
import dev.rttf.hausmeister.core.Reply
import dev.rttf.hausmeister.core.Request
import dev.rttf.hausmeister.core.Transport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config

private const val WAIT_MILLIS = 5_000L

private class Machine : Transport {
    val sent = mutableListOf<Request>()
    var queue: Reply = queueAnswer()
    var plans: Reply = plansAnswer()
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun send(request: Request): Reply {
        sent += request
        gate?.await()
        return when {
            request.url.endsWith("/queue") -> queue
            request.url.endsWith("/plans") -> plans
            request.url.endsWith("/items") -> answer()
            else -> planAnswer("The body of the plan")
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2000dp")
public class PlansTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private val machine = Machine()

    private fun open(first: String): ActivityController<ComponentActivity> {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val link = checkNotNull(Link.parse("https://machine.example/#s3cret"))
        val signing = Signing(link, machine, "d1") { Signed.Cancelled }
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        controller.get().setContent { HausmeisterTheme { MachineScreens(api(machine), signing) {} } }
        waitFor("Plans")
        compose.onNodeWithText("Plans").performClick()
        waitFor(first)
        return controller
    }

    private fun waitFor(text: String) {
        compose.waitUntil(WAIT_MILLIS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun top(text: String) =
        compose
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .boundsInRoot.top

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    @Test
    public fun queueKeepsTheServersOrder() {
        machine.queue = queueAnswer(queueRow("Charlie", "c"), queueRow("Alpha", "a"), queueRow("Bravo", "b"))
        open("Charlie").use {
            compose.onNodeWithText("Queue (3)").assertExists()
            assertTrue(top("Charlie") < top("Alpha"))
            assertTrue(top("Alpha") < top("Bravo"))
        }
    }

    @Test
    public fun aQueueRowSaysWhereItIsAndWhyItWaitsWithHiddenCharactersShown() {
        machine.queue = queueAnswer(queueRow("Water\u202E", held = true, waits = "waits for\u202E rain"))
        open("Water<U+202E>").use {
            compose.onNodeWithText("garden / app, site").assertExists()
            compose.onNodeWithText("Held").assertExists()
            compose.onNodeWithText("waits for<U+202E> rain").assertExists()
            compose.onNodeWithText("Release").assertExists()
            compose.onNodeWithText("Hold").assertDoesNotExist()
        }
    }

    @Test
    public fun doneIsFolded() {
        machine.plans = plansAnswer(planRow("Old gate", "done", "a"), planRow("New fence", "ready", "b"))
        open("New fence").use {
            compose.onNodeWithText("Old gate").assertDoesNotExist()
            compose.onNodeWithText("ready · Approved: yes").assertExists()
            compose.onNodeWithText("Build next").assertDoesNotExist()

            tap("Done (1)")

            compose.onNodeWithText("Old gate").assertExists()
            assertTrue(top("New fence") < top("Old gate"))
        }
    }

    @Test
    public fun brokenLinesAreWarnings() {
        machine.plans = plansAnswer(broken = listOf("plan.md cannot be read\u202E"))
        open("plan.md cannot be read<U+202E>").use {
            compose.onNodeWithText("Queue (0)").assertExists()
        }
    }

    @Test
    public fun aTapOnARowOpensThePlanPage() {
        machine.plans = plansAnswer(planRow("New fence"))
        open("New fence").use {
            tap("New fence")

            waitFor("The body of the plan")
        }
    }

    @Test
    public fun aTapOnAQueueRowOpensThePlanPage() {
        machine.queue = queueAnswer(queueRow("New fence"))
        open("New fence").use {
            tap("New fence")

            waitFor("The body of the plan")
        }
    }

    @Test
    public fun oneFailedReadIsNotAnEmptyList() {
        listOf(true, false).forEach { queueFails ->
            val failing = Machine()
            if (queueFails) failing.queue = Reply.Answered(500, "") else failing.plans = Reply.Answered(500, "")
            val model = onTheTestThread { PlansViewModel(api(failing)).apply { refresh() } }

            assertTrue(model.state.value is ReadState.Failed)
        }
        machine.queue = Reply.Answered(500, "")
        open("The machine answered with error 500").use {
            compose.onNodeWithText("Queue (0)").assertDoesNotExist()
            compose.onNodeWithText("All plans").assertDoesNotExist()
        }
    }

    @Test
    public fun aRereadAskedForDuringAReadIsNotLost() {
        machine.gate = CompletableDeferred()
        onTheTestThread {
            val model = PlansViewModel(api(machine))
            model.refresh()

            model.reread()
            machine.gate?.complete(Unit)

            assertEquals(2, machine.sent.count { it.url.endsWith("/queue") })
            assertEquals(false, model.refreshing.value)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> onTheTestThread(act: () -> T): T {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        return try {
            act()
        } finally {
            Dispatchers.resetMain()
        }
    }
}

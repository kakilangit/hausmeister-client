package io.github.kakilangit.hausmeister.android.items

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.kakilangit.hausmeister.android.sign.Signed
import io.github.kakilangit.hausmeister.android.sign.Signing
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme
import io.github.kakilangit.hausmeister.core.Link
import io.github.kakilangit.hausmeister.core.Reply
import org.junit.Assert.assertEquals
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

private val all =
    answer(
        needs = listOf(item("Water the plants")),
        now = listOf(item("Paint the fence")),
        recent = listOf(item("Fix the gate")),
        older = 3u,
        warnings = listOf("One project could not be read"),
    )

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2000dp")
public class HomeTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private val transport = FakeTransport(all)

    private fun open(first: String): ActivityController<ComponentActivity> {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val link = checkNotNull(Link.parse("https://machine.example/#s3cret"))
        val signing = Signing(link, transport, "d1") { Signed.Cancelled }
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        controller.get().setContent { HausmeisterTheme { MachineScreens(api(transport), signing) {} } }
        compose.waitUntil(WAIT_MILLIS) { compose.onAllNodes(hasText(first)).fetchSemanticsNodes().isNotEmpty() }
        return controller
    }

    private fun assertShown(vararg texts: String) {
        texts.forEach { compose.onNodeWithText(it).assertExists() }
    }

    private fun assertGone(vararg texts: String) {
        texts.forEach { compose.onNodeWithText(it).assertDoesNotExist() }
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    @Test
    public fun homeHoldsNoHistory() {
        open("Water the plants").use {
            assertShown("Needs you", "Now", "Paint the fence", "One project could not be read")
            assertGone("Fix the gate", "3 older items are not shown", "Nothing needs you")
        }
    }

    @Test
    public fun historyShowsWhatHappened() {
        open("Water the plants").use {
            tap("History")

            assertShown("Fix the gate", "3 older items are not shown", "One project could not be read")
            assertGone("Water the plants", "Paint the fence", "Needs you")
            assertEquals(1, transport.sent.size)
        }
    }

    @Test
    public fun backFromHistoryGoesHome() {
        open("Water the plants").use { controller ->
            tap("History")

            controller.get().onBackPressedDispatcher.onBackPressed()
            compose.waitForIdle()

            compose.onNodeWithText("Home").assertIsSelected()
            assertShown("Water the plants")
            assertGone("Fix the gate")
        }
    }

    @Test
    public fun nothingToDoAndNothingDoneAreSaidEachOnItsTab() {
        transport.reply = answer()
        open("Nothing needs you").use {
            assertGone("Needs you", "Now", "Nothing in the last day")

            tap("History")

            assertShown("Nothing in the last day")
            assertGone("Nothing needs you")
        }
    }

    @Test
    public fun aFailedReadIsNotAnEmptyHome() {
        transport.reply = Reply.Unreachable
        open("Try again").use {
            assertShown("Cannot reach the machine. Is the VPN on?")
            assertGone("Nothing needs you")

            tap("History")

            assertShown("Cannot reach the machine. Is the VPN on?")
            assertGone("Nothing in the last day")
        }
    }
}

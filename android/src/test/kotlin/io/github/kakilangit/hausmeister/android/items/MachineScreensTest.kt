package io.github.kakilangit.hausmeister.android.items

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.kakilangit.hausmeister.android.notify.Tap
import io.github.kakilangit.hausmeister.android.sign.Signed
import io.github.kakilangit.hausmeister.android.sign.Signing
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme
import io.github.kakilangit.hausmeister.core.Link
import io.github.kakilangit.hausmeister.core.Reply
import io.github.kakilangit.hausmeister.core.Request
import io.github.kakilangit.hausmeister.core.Transport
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
import org.robolectric.shadows.ShadowToast

private const val TITLE = "Water the plants"
private const val BODY = "No plant is dry."
private const val WAIT_MILLIS = 5_000L

/** No test here signs anything. */
private fun signing(transport: Transport): Signing {
    val link = checkNotNull(Link.parse("https://machine.example/#s3cret"))
    return Signing(link, transport, "d1") { Signed.Cancelled }
}

private class Dashboard(
    private val url: String? = null,
) : Transport {
    private fun card() = item(TITLE, plan = "p1".takeIf { url == null }, url = url)

    override suspend fun send(request: Request): Reply {
        val items = request.url.endsWith("/items")
        return if (items) answer(needs = listOf(card())) else planAnswer(BODY)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xhdpi")
public class MachineScreensTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private fun open(dashboard: Dashboard = Dashboard()): ActivityController<ComponentActivity> {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        controller.get().setContent {
            HausmeisterTheme { MachineScreens(api(dashboard), signing(dashboard)) {} }
        }
        waitFor(TITLE)
        return controller
    }

    private fun waitFor(text: String) {
        compose.waitUntil(WAIT_MILLIS) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    public fun aCardOpensItsPlanAndBackReturnsToTheList() {
        open().use { controller ->
            compose.onNodeWithText(TITLE).performClick()
            waitFor(BODY)
            compose.onNodeWithText("Needs you").assertDoesNotExist()

            controller.get().onBackPressedDispatcher.onBackPressed()

            waitFor("Needs you")
            compose.onNodeWithText(BODY).assertDoesNotExist()
        }
    }

    @Test
    public fun aTappedNotificationOpensItsPlan() {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        var taken = false
        Robolectric.buildActivity(ComponentActivity::class.java).use { controller ->
            val notices = Notices(tapped = Tap("p1", review = false)) { taken = true }
            controller.setup().get().setContent {
                HausmeisterTheme { MachineScreens(api(Dashboard()), signing(Dashboard()), notices) {} }
            }

            waitFor(BODY)
            assertEquals(true, taken)
        }
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    public fun aWideScreenShowsTheListAndThePlanSideBySide() {
        open().use {
            compose.onNodeWithText("Choose a plan to read it").assertIsDisplayed()

            compose.onNodeWithText(TITLE).performClick()

            waitFor(BODY)
            compose.onNodeWithText(BODY).assertIsDisplayed()
            compose.onNodeWithText("Needs you").assertIsDisplayed()
        }
    }

    @Test
    public fun aLinkNothingCanOpenIsSaidAndTheListStays() {
        shadowOf(RuntimeEnvironment.getApplication()).checkActivities(true)
        open(Dashboard("https://machine.example/change/1")).use {
            compose.onNodeWithText(TITLE).performClick()
            compose.waitForIdle()

            assertEquals("Nothing on this phone can open the link", ShadowToast.getTextOfLatestToast())
            compose.onNodeWithText(TITLE).assertIsDisplayed()
        }
    }
}

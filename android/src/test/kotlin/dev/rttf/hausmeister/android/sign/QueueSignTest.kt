package dev.rttf.hausmeister.android.sign

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.rttf.hausmeister.android.items.MachineScreens
import dev.rttf.hausmeister.android.items.answer
import dev.rttf.hausmeister.android.items.api
import dev.rttf.hausmeister.android.plans.plansAnswer
import dev.rttf.hausmeister.android.plans.queueAnswer
import dev.rttf.hausmeister.android.plans.queueRow
import dev.rttf.hausmeister.android.ui.theme.HausmeisterTheme
import dev.rttf.hausmeister.core.InterfaceJson
import dev.rttf.hausmeister.core.Link
import dev.rttf.hausmeister.core.Reply
import dev.rttf.hausmeister.core.Request
import dev.rttf.hausmeister.core.Transport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
import java.io.File

private const val WAIT_MILLIS = 5_000L
private const val TITLE = "Water the plants"

private fun vector(action: String): JsonObject =
    InterfaceJson
        .parseToJsonElement(File("../contract/vectors.json").readText())
        .jsonObject
        .getValue("message")
        .jsonArray
        .map { it.jsonObject }
        .single { it.getValue("action").jsonPrimitive.content == action }

private fun JsonObject.field(name: String) = getValue(name).jsonPrimitive.content

private val first = vector("first")
private val id = first.field("target")

private class Dashboard : Transport {
    val sent = mutableListOf<Request>()
    var held = false
    var command: Reply = Reply.Answered(200, """{"version":1,"said":"$id is first"}""")
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun send(request: Request): Reply {
        sent += request
        return when {
            request.url.endsWith("/queue") -> {
                queueAnswer(queueRow(TITLE, id, held))
            }

            request.url.endsWith("/plans") -> {
                plansAnswer()
            }

            request.url.endsWith("/items") -> {
                answer()
            }

            request.url.endsWith("/challenge") -> {
                Reply.Answered(
                    200,
                    """{"version":1,"nonce":"${first.field("nonce")}","expires":${first.field("expires")}}""",
                )
            }

            else -> {
                gate?.await()
                command
            }
        }
    }

    fun commands() = sent.filter { it.url.endsWith("/command") }

    fun queueReads() = sent.count { it.url.endsWith("/queue") }
}

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2000dp")
public class QueueSignTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private val dashboard = Dashboard()
    private val messages = mutableListOf<String>()
    private var unlock: Signed = Signed.Signature(byteArrayOf(0x30, 6, 2, 1, 1, 2, 1, 2))

    private fun open(): ActivityController<ComponentActivity> {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val link = checkNotNull(Link.parse("https://machine.example/#s3cret"))
        val signing =
            Signing(link, dashboard, first.field("device")) {
                messages += it.decodeToString()
                unlock
            }
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        controller.get().setContent { HausmeisterTheme { MachineScreens(api(dashboard), signing) {} } }
        waitFor("Plans")
        compose.onNodeWithText("Plans").performClick()
        waitFor(TITLE)
        return controller
    }

    private fun waitFor(text: String) {
        compose.waitUntil(WAIT_MILLIS) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    @Test
    public fun firstHoldReleaseSignNoDigest() {
        open().use {
            tap("Build next")
            waitFor("“$TITLE” is next")
            tap("Hold")
            dashboard.held = true
            waitFor("“$TITLE” is held")
            // The read after the hold has to show the row as held.
            tap("Build next")
            waitFor("Release")
            tap("Release")
            waitFor("“$TITLE” is released")

            val expected = listOf("first", "hold", "first", "release").map { vector(it).field("expected") }
            assertEquals(expected, messages)
            val bodies = dashboard.commands().map { InterfaceJson.parseToJsonElement(checkNotNull(it.body)).jsonObject }
            assertEquals(listOf("first", "hold", "first", "release"), bodies.map { it.field("action") })
            bodies.forEach {
                assertEquals(id, it.field("target"))
                assertEquals("-", it.field("digest"))
                assertEquals("", it.field("text"))
            }
        }
    }

    @Test
    public fun aRefusedMoveSaysSoAndRereads() {
        dashboard.command = Reply.Answered(409, "not in the queue\u202E")
        open().use {
            val reads = dashboard.queueReads()

            tap("Hold")

            waitFor("The plan changed or was refused.\n“$TITLE”\nnot in the queue<U+202E>")
            assertEquals(reads + 1, dashboard.queueReads())
            assertEquals(1, dashboard.commands().size)
        }
    }

    @Test
    public fun aFailedMoveSaysTheServersWordsOnce() {
        dashboard.command = Reply.Answered(500, "disk full")
        open().use {
            tap("Hold")

            waitFor("Failed (500)\n“$TITLE”\ndisk full")
        }
    }

    @Test
    public fun aMoveNamesTheTitleNotTheId() {
        open().use {
            tap("Build next")

            waitFor("“$TITLE” is next")
            compose.onNodeWithText(id, substring = true).assertDoesNotExist()
        }
    }

    @Test
    public fun aCancelledUnlockSendsNothing() {
        unlock = Signed.Cancelled
        open().use {
            tap("Hold")

            waitFor("Not unlocked. Nothing was sent.")
            assertTrue(dashboard.commands().isEmpty())
        }
    }

    @Test
    public fun noSecondMoveWhileOneIsBeingSent() {
        dashboard.gate = CompletableDeferred()
        open().use {
            tap("Hold")

            compose.onNodeWithText("Hold").assertIsNotEnabled()
            compose.onNodeWithText("Build next").assertIsNotEnabled()
            dashboard.gate?.complete(Unit)
            waitFor("“$TITLE” is held")
            assertEquals(1, dashboard.commands().size)
        }
    }
}

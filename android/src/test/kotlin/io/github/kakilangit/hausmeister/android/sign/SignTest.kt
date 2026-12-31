package io.github.kakilangit.hausmeister.android.sign

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.android.items.MachineScreens
import io.github.kakilangit.hausmeister.android.items.answer
import io.github.kakilangit.hausmeister.android.items.item
import io.github.kakilangit.hausmeister.android.items.planAnswer
import io.github.kakilangit.hausmeister.android.ui.theme.HausmeisterTheme
import io.github.kakilangit.hausmeister.core.CommandAction
import io.github.kakilangit.hausmeister.core.InterfaceJson
import io.github.kakilangit.hausmeister.core.ItemKind
import io.github.kakilangit.hausmeister.core.Link
import io.github.kakilangit.hausmeister.core.Plan
import io.github.kakilangit.hausmeister.core.Reply
import io.github.kakilangit.hausmeister.core.Request
import io.github.kakilangit.hausmeister.core.Transport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertArrayEquals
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
import java.io.File

private const val WAIT_MILLIS = 5_000L

/** The DER form of r = 1, s = 2. */
private val DER = byteArrayOf(0x30, 6, 2, 1, 1, 2, 1, 2)

private fun vector(action: String): JsonObject =
    InterfaceJson
        .parseToJsonElement(File("../contract/vectors.json").readText())
        .jsonObject
        .getValue("message")
        .jsonArray
        .map { it.jsonObject }
        .single { it.getValue("action").jsonPrimitive.content == action }

private fun JsonObject.field(name: String) = getValue(name).jsonPrimitive.content

private val approval = vector("approve")

internal val SHOWN_PLAN =
    Plan(
        1u,
        approval.field("target"),
        "Water the plants",
        "garden",
        "ready",
        "no",
        "",
        approval.field("digest"),
        "No plant is dry.",
        "Checked: nothing found",
    )

private class FakeSigner(
    var signed: Signed = Signed.Signature(DER),
) : Signer {
    val messages = mutableListOf<ByteArray>()

    override suspend fun sign(message: ByteArray): Signed {
        messages += message
        return signed
    }
}

private class Machine : Transport {
    val sent = mutableListOf<Request>()
    var challenge: Reply =
        Reply.Answered(
            200,
            """{"version":1,"nonce":"${approval.field("nonce")}","expires":${approval.field("expires")}}""",
        )
    var command: Reply = Reply.Answered(200, """{"version":1,"said":"approved"}""")
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun send(request: Request): Reply {
        sent += request
        gate?.await()
        return if (request.url.endsWith("/challenge")) challenge else command
    }

    fun commands() = sent.filter { it.url.endsWith("/command") }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2000dp")
public class SignTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private val machine = Machine()
    private val signer = FakeSigner()
    private var reread = 0
    private val link = checkNotNull(Link.parse("https://machine.example/#s3cret"))
    private val signing = Signing(link, machine, approval.field("device"), signer)

    @Before
    public fun runOnTheTestThread() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    public fun giveTheThreadBack() {
        Dispatchers.resetMain()
    }

    private fun model() = SignViewModel(signing) { reread++ }

    private fun SignViewModel.approve(): SignState {
        ask(SHOWN_PLAN, CommandAction.Approve)
        send()
        return state.value
    }

    @Test
    public fun anApprovalSignsTheContractsBytesAndSendsThemOnce() {
        assertEquals(Verdict(null, "approved"), model().approve())

        assertArrayEquals(approval.field("expected").encodeToByteArray(), signer.messages.single())
        val body = InterfaceJson.parseToJsonElement(checkNotNull(machine.commands().single().body)).jsonObject
        assertEquals("approve", body.field("action"))
        assertEquals(SHOWN_PLAN.digest, body.field("digest"))
        assertEquals("", body.field("text"))
        assertEquals("0".repeat(63) + "1" + "0".repeat(63) + "2", body.field("signature"))
    }

    @Test
    public fun changesAreSignedAndSentWithTheirText() {
        val changes = vector("changes")
        val model = model()

        model.ask(SHOWN_PLAN, CommandAction.Changes)
        model.write(changes.field("text"))
        model.send()

        assertArrayEquals(changes.field("expected").encodeToByteArray(), signer.messages.single())
        assertEquals(1, machine.commands().size)
    }

    @Test
    public fun changesNeedATextThatIsNotBlankNorTooLong() {
        val model = model()
        model.ask(SHOWN_PLAN, CommandAction.Changes)

        listOf("", " \n\t", "a".repeat(MAX_TEXT_BYTES + 1), "é".repeat(MAX_TEXT_BYTES / 2 + 1)).forEach {
            model.write(it)
            model.send()
        }

        assertTrue(machine.sent.isEmpty())
        model.write("é".repeat(MAX_TEXT_BYTES / 2))
        model.send()
        assertEquals(1, machine.commands().size)
    }

    @Test
    public fun nothingIsSentWithoutTheConfirmStep() {
        model().send()

        assertTrue(machine.sent.isEmpty())
    }

    @Test
    public fun everyAnswerIsToldAndNothingIsResent() {
        val rows =
            mapOf(
                Reply.Answered(409, "") to Verdict(R.string.sign_changed),
                Reply.Answered(401, "") to Verdict(R.string.failure_token_refused),
                Reply.Answered(403, "") to Verdict(R.string.sign_refused),
                Reply.Answered(503, "") to Verdict(R.string.sign_busy),
                Reply.Answered(500, "bad\u202E") to Verdict(R.string.sign_failed, "bad<U+202E>", 500),
                Reply.Answered(504, "") to Verdict(R.string.sign_unsure),
                Reply.Unreachable to Verdict(R.string.sign_unsure),
                Reply.Answered(200, "{}") to Verdict(R.string.sign_unsure),
                Reply.TooLarge to Verdict(R.string.sign_unsure),
            )
        rows.forEach { (reply, verdict) ->
            machine.sent.clear()
            machine.command = reply
            reread = 0

            assertEquals(verdict, model().approve())
            assertEquals(1, machine.commands().size)
            assertEquals(if (reply == Reply.Answered(409, "")) 1 else 0, reread)
        }
    }

    @Test
    public fun aGoneDeviceSaysPairAgain() {
        machine.command = Reply.Answered(410, "gone")

        assertEquals(Verdict(R.string.sign_gone), model().approve())
        assertEquals(1, machine.commands().size)
    }

    @Test
    public fun theMachinesWordsAreShownWithHiddenCharactersEscaped() {
        machine.command = Reply.Answered(200, """{"version":1,"said":"ok\u202E"}""")

        assertEquals(Verdict(null, "ok<U+202E>"), model().approve())
    }

    @Test
    public fun aChallengeThatFailsSignsAndSendsNothing() {
        val rows =
            mapOf(
                Reply.Answered(401, "") to Verdict(R.string.failure_token_refused),
                Reply.Answered(403, "") to Verdict(R.string.sign_refused),
                Reply.Answered(503, "") to Verdict(R.string.sign_busy),
                Reply.Answered(504, "") to Verdict(R.string.sign_not_sent),
                Reply.Unreachable to Verdict(R.string.sign_not_sent),
            )
        rows.forEach { (reply, verdict) ->
            machine.challenge = reply

            assertEquals(verdict, model().approve())
        }

        assertTrue(signer.messages.isEmpty())
        assertTrue(machine.commands().isEmpty())
    }

    @Test
    public fun anUnlockThatIsCancelledOrAKeyThatIsGoneSendsNothing() {
        val rows =
            mapOf(
                Signed.Cancelled to Verdict(R.string.sign_cancelled),
                Signed.NoKey to Verdict(R.string.sign_no_key),
            )
        rows.forEach { (signed, verdict) ->
            signer.signed = signed

            assertEquals(verdict, model().approve())
        }

        assertTrue(machine.commands().isEmpty())
    }

    @Test
    public fun aSecondPressWhileSendingDoesNothing() {
        machine.gate = CompletableDeferred()
        val model = model()
        model.approve()

        model.ask(SHOWN_PLAN, CommandAction.Approve)
        model.send()

        assertEquals(SignState.Sending, model.state.value)
        machine.gate?.complete(Unit)
        assertEquals(1, machine.commands().size)
    }

    private fun show(kind: ItemKind) {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val dashboard =
            Transport { request ->
                when {
                    request.url.endsWith("/items") -> answer(needs = listOf(item("card", kind = kind)))
                    else -> planAnswer("body", title = "Water\u202E")
                }
            }
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            HausmeisterTheme {
                MachineScreens(
                    io.github.kakilangit.hausmeister.android.items
                        .api(dashboard),
                    signing,
                ) {}
            }
        }
        waitFor("card")
        compose.onNodeWithText("card").performClick()
        waitFor("body")
    }

    private fun waitFor(text: String) {
        compose.waitUntil(WAIT_MILLIS) {
            compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    public fun aPlanOpenedForReviewCanBeAnsweredByButtonsThatNameIt() {
        show(ItemKind.ReviewPlan)

        compose.onNodeWithText("Ask for changes to “Water<U+202E>”").assertIsEnabled()
        compose.onNodeWithText("Approve “Water<U+202E>”").performScrollTo().performClick()

        assertTrue(machine.sent.isEmpty())
        compose.onNodeWithText("Yes, approve").assertIsEnabled()
    }

    @Test
    public fun theSendButtonWaitsForAText() {
        show(ItemKind.ReviewPlan)

        compose.onNodeWithText("Ask for changes to “Water<U+202E>”").performClick()

        compose.onNodeWithText("Send changes").assertIsNotEnabled()
    }

    @Test
    public fun aPlanOpenedFromAnyOtherItemHasNoButtons() {
        show(ItemKind.Blocked)

        compose.onNodeWithText("Approve “Water<U+202E>”").assertDoesNotExist()
        compose.onNodeWithText("Ask for changes to “Water<U+202E>”").assertDoesNotExist()
    }
}

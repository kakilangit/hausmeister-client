package dev.rttf.hausmeister.android.sign

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import dev.rttf.hausmeister.android.ui.theme.HausmeisterTheme
import dev.rttf.hausmeister.core.CommandAction
import dev.rttf.hausmeister.core.InterfaceJson
import dev.rttf.hausmeister.core.Link
import dev.rttf.hausmeister.core.Reply
import dev.rttf.hausmeister.core.Request
import dev.rttf.hausmeister.core.Transport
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

private fun JsonObject.field(name: String) = getValue(name).jsonPrimitive.content

private val denial: JsonObject =
    InterfaceJson
        .parseToJsonElement(File("../contract/vectors.json").readText())
        .jsonObject
        .getValue("message")
        .jsonArray
        .map { it.jsonObject }
        .single { it.field("action") == "deny" }

private class DenyMachine : Transport {
    val sent = mutableListOf<Request>()

    override suspend fun send(request: Request): Reply {
        sent += request
        val challenge = """{"version":1,"nonce":"${denial.field("nonce")}","expires":${denial.field("expires")}}"""
        val said = """{"version":1,"said":"denied"}"""
        return Reply.Answered(200, if (request.url.endsWith("/challenge")) challenge else said)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2000dp")
public class DenyTest {
    @get:Rule
    public val compose: ComposeTestRule = createEmptyComposeRule()

    private val machine = DenyMachine()
    private val messages = mutableListOf<ByteArray>()
    private val signing =
        Signing(
            checkNotNull(Link.parse("https://machine.example/#s3cret")),
            machine,
            denial.field("device"),
        ) {
            messages += it
            // The DER form of r = 1, s = 2.
            Signed.Signature(byteArrayOf(0x30, 6, 2, 1, 1, 2, 1, 2))
        }
    private val plan = Answerable(denial.field("target"), "Water the plants", denial.field("digest"))

    @Before
    public fun runOnTheTestThread() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    public fun giveTheThreadBack() {
        Dispatchers.resetMain()
    }

    private fun model() = SignViewModel(signing) {}

    private fun show(model: SignViewModel) {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            HausmeisterTheme {
                val state by model.state.collectAsState()
                SignPanel(plan, state, model)
            }
        }
    }

    @Test
    public fun aDenialNeedsAReason() {
        val model = model()
        show(model)

        compose.onNodeWithText("Deny “Water the plants”").performClick()
        compose.onNodeWithText("Why deny “Water the plants”").assertExists()
        compose.onNodeWithText("Deny this plan").assertIsNotEnabled()
        listOf("", " \n\t", "a".repeat(MAX_TEXT_BYTES + 1)).forEach {
            model.write(it)
            model.send()
        }
        compose.onNodeWithText("Deny this plan").assertIsNotEnabled()

        assertTrue(machine.sent.isEmpty())
        model.write("")
        compose.onNodeWithText("Why deny “Water the plants”").performTextInput("Not wanted.")
        compose.onNodeWithText("Deny this plan").assertIsEnabled()
        assertTrue(machine.sent.isEmpty())
    }

    @Test
    public fun aDenialSignsItsReasonAndDigest() {
        val model = model()

        model.ask(plan, CommandAction.Deny)
        model.write(denial.field("text"))
        model.send()

        assertArrayEquals(denial.field("expected").encodeToByteArray(), messages.single())
        val sent = machine.sent.single { it.url.endsWith("/command") }
        val body = InterfaceJson.parseToJsonElement(checkNotNull(sent.body)).jsonObject
        assertEquals("deny", body.field("action"))
        assertEquals(plan.id, body.field("target"))
        assertEquals(plan.digest, body.field("digest"))
        assertEquals(denial.field("text"), body.field("text"))
    }

    @Test
    public fun aReasonIsNotSentAsChanges() {
        val model = model()
        model.ask(plan, CommandAction.Deny)
        model.write("Not wanted.")
        model.back()

        model.ask(plan, CommandAction.Changes)

        assertEquals(SignState.Step(plan, CommandAction.Changes), model.state.value)
        model.write("Add a test.")
        model.back()
        model.ask(plan, CommandAction.Deny)
        assertEquals(SignState.Step(plan, CommandAction.Deny, "Not wanted."), model.state.value)
    }

    @Test
    public fun onlyAStepWithABoxWaitsForText() {
        val model = model()
        val boxed = setOf(CommandAction.Changes, CommandAction.Deny)

        CommandAction.entries.forEach {
            model.ask(plan, it)

            assertEquals(it.name, it !in boxed, (model.state.value as SignState.Step).ready)
        }
    }
}

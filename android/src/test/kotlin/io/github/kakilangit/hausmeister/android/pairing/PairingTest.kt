package io.github.kakilangit.hausmeister.android.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.kakilangit.hausmeister.android.keep.DeviceKeyStore
import io.github.kakilangit.hausmeister.android.keep.FakeSealer
import io.github.kakilangit.hausmeister.android.keep.FakeVault
import io.github.kakilangit.hausmeister.android.keep.Kept
import io.github.kakilangit.hausmeister.android.keep.SecretStore
import io.github.kakilangit.hausmeister.core.Reply
import io.github.kakilangit.hausmeister.core.Request
import io.github.kakilangit.hausmeister.core.Transport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

private const val LINK = "https://machine.example/#s3cret"
private const val PAIRED = """{"version":1,"device":"d1","name":"Phone"}"""

private class FakeTransport : Transport {
    val sent = mutableListOf<Request>()
    var reply: Reply = Reply.Answered(200, PAIRED)

    /** When set, an answer waits for it. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun send(request: Request): Reply {
        sent += request
        gate?.await()
        return reply
    }
}

/** What a screen of the machine holds. */
private class Held : ViewModel() {
    var cleared = false

    override fun onCleared() {
        cleared = true
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
public class PairingTest {
    @get:Rule
    public val folder: TemporaryFolder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private val sealer = FakeSealer()
    private val vault = FakeVault()
    private val transport = FakeTransport()
    private val file: File by lazy { File(folder.root, "pairing") }
    private val secrets by lazy { SecretStore(file, sealer) }

    @Before
    public fun runOnTheTestThread() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    public fun giveTheThreadBack() {
        Dispatchers.resetMain()
    }

    private val watched = mutableListOf<Boolean>()

    private fun model() = PairingViewModel(secrets, DeviceKeyStore(vault), transport, dispatcher) { watched += it }

    private fun PairingViewModel.pairWith(
        code: String = "ABCD-EFGH",
        granted: Boolean = true,
    ): PairingState {
        useLink(LINK)
        enterCode(code)
        pair(granted)
        return state.value
    }

    private fun assertNothingIsLeft() {
        assertFalse(vault.held)
        assertEquals(Kept.Empty, secrets.read())
    }

    @Test
    public fun aFreshPhoneAsksForTheLinkThenForTheCode() {
        val model = model()
        assertEquals(PairingState.NeedsLink(), model.state.value)

        model.useLink(" $LINK\n")

        assertEquals(PairingState.NeedsCode(), model.state.value)
        assertTrue(transport.sent.isEmpty())
    }

    @Test
    public fun whatIsNotADashboardLinkIsRefused() {
        val model = model()

        model.useLink("http://machine.example/#s3cret")

        assertEquals(PairingState.NeedsLink(PairingFailure.NotALink), model.state.value)
    }

    @Test
    public fun withoutLocalNetworkAccessNothingIsMadeOrSent() {
        val state = model().pairWith(granted = false)

        assertEquals(PairingState.NeedsCode(PairingFailure.NoLocalNetwork), state)
        assertTrue(transport.sent.isEmpty())
        assertNothingIsLeft()
    }

    @Test
    public fun withoutAScreenLockNothingIsSent() {
        vault.screenLock = false

        assertEquals(PairingState.NeedsCode(PairingFailure.NoScreenLock), model().pairWith())
        assertTrue(transport.sent.isEmpty())
    }

    @Test
    public fun aKeyThatCannotBeMadeIsSaid() {
        vault.point = null

        assertEquals(PairingState.NeedsCode(PairingFailure.NoKey), model().pairWith())
        assertTrue(transport.sent.isEmpty())
    }

    @Test
    public fun everyRefusalIsItsOwnAndLeavesNoKeyBehind() {
        val answers =
            mapOf(
                Reply.Answered(403, "no") to PairingFailure.CodeRefused,
                Reply.Unreachable to PairingFailure.Unreachable,
                Reply.Answered(409, "no") to PairingFailure.Refused,
                Reply.Answered(503, "no") to PairingFailure.Unavailable,
                Reply.Answered(200, "not json") to PairingFailure.Malformed,
                Reply.TooLarge to PairingFailure.Malformed,
                Reply.Answered(500, "no") to PairingFailure.Server(500),
            )
        answers.forEach { (reply, failure) ->
            transport.reply = reply

            assertEquals(PairingState.NeedsCode(failure), model().pairWith())
            assertNothingIsLeft()
        }
    }

    @Test
    public fun aRefusedTokenAsksForTheLinkAgain() {
        transport.reply = Reply.Answered(401, "no")

        assertEquals(PairingState.NeedsLink(PairingFailure.TokenRefused), model().pairWith())
        assertNothingIsLeft()
    }

    @Test
    public fun theCodeAndThePublicKeyPairThePhoneAndItStaysPaired() {
        assertEquals(PairingState.Paired("Phone"), model().pairWith("abcd efgh"))

        val request = transport.sent.single()
        assertEquals("https://machine.example/api/v1/pair", request.url)
        assertTrue(checkNotNull(request.body).contains("\"code\":\"abcd efgh\""))
        assertTrue(checkNotNull(request.body).contains("\"key\":\"04"))
        assertTrue(vault.held)
        assertEquals("d1", (secrets.read() as Kept.Found).pairing.device)
        assertEquals(PairingState.Paired("Phone"), model().state.value)
    }

    @Test
    public fun aPairingThatCannotBeKeptIsNotShownAsPaired() {
        sealer.broken = true

        assertEquals(PairingState.NeedsCode(PairingFailure.NotKept), model().pairWith())
        assertFalse(vault.held)
    }

    @Test
    public fun aStoredPairingThatCannotBeReadIsSaid() {
        file.writeBytes(byteArrayOf(1, 2, 3))

        assertEquals(PairingState.NeedsLink(PairingFailure.Unreadable), model().state.value)
    }

    @Test
    public fun aSecondPressWhilePairingSendsNothingMore() {
        transport.gate = CompletableDeferred()
        val model = model()
        assertEquals(PairingState.Pairing, model.pairWith())

        model.enterCode("other")
        model.pair(localNetworkGranted = true)
        model.useOtherLink()

        assertEquals(PairingState.Pairing, model.state.value)
        assertEquals(1, transport.sent.size)
        transport.gate?.complete(Unit)
        assertEquals(PairingState.Paired("Phone"), model.state.value)
    }

    @Test
    public fun theLinkCanBeChangedBeforePairing() {
        val model = model()
        model.useLink(LINK)

        model.useOtherLink()

        assertEquals(PairingState.NeedsLink(), model.state.value)
    }

    @Test
    public fun forgetRemovesEverything() {
        val model = model()
        model.pairWith()

        model.forget()

        assertEquals(PairingState.NeedsLink(), model.state.value)
        assertNothingIsLeft()
        assertFalse(file.exists())
        assertFalse(sealer.keyed)
    }

    @Test
    public fun theMachineIsThereWhilePairedAndItsScreensAreDroppedWithIt() {
        val model = model()
        assertNull(model.machine)
        model.pairWith()
        val machine = checkNotNull(model.machine)
        val held = ViewModelProvider.create(machine, viewModelFactory { initializer { Held() } })[Held::class]

        model.forget()

        assertNull(model.machine)
        assertTrue(held.cleared)
    }

    @Test
    public fun theCheckIsWatchedOnlyWhilePaired() {
        val model = model()
        model.pairWith()
        model.forget()

        assertEquals(listOf(false, true, false), watched)
    }

    @Test
    public fun aForgetThatLeavesSomethingSaysSo() {
        val model = model()
        model.pairWith()
        sealer.broken = true

        model.forget()

        assertEquals(PairingState.Paired("Phone", PairingFailure.NotForgotten), model.state.value)
    }
}

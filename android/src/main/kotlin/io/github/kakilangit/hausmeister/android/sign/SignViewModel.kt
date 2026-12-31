package io.github.kakilangit.hausmeister.android.sign

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.core.Command
import io.github.kakilangit.hausmeister.core.CommandAction
import io.github.kakilangit.hausmeister.core.HausmeisterApi
import io.github.kakilangit.hausmeister.core.Link
import io.github.kakilangit.hausmeister.core.Order
import io.github.kakilangit.hausmeister.core.Outcome
import io.github.kakilangit.hausmeister.core.Reply
import io.github.kakilangit.hausmeister.core.Transport
import io.github.kakilangit.hausmeister.core.message
import io.github.kakilangit.hausmeister.core.rawSignatureHex
import io.github.kakilangit.hausmeister.core.visible
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The most UTF-8 bytes the contract takes as the text of a command. */
internal const val MAX_TEXT_BYTES = 16 * 1024

private const val OK = 200
private const val UNAUTHORIZED = 401
private const val FORBIDDEN = 403
private const val CONFLICT = 409
private const val GONE = 410
private const val UNAVAILABLE = 503
private const val GATEWAY_TIMEOUT = 504

internal fun canBeSent(text: String): Boolean = text.isNotBlank() && text.encodeToByteArray().size <= MAX_TEXT_BYTES

internal sealed interface Signed {
    /** A DER ECDSA signature, as the platform gives it. */
    class Signature(
        val der: ByteArray,
    ) : Signed

    /** The owner did not unlock the key, or the phone could not: nothing was signed. */
    data object Cancelled : Signed

    /** There is no key, or the platform dropped it: pair again. */
    data object NoKey : Signed
}

/** Signs with the phone's key, after the owner unlocks it. */
internal fun interface Signer {
    suspend fun sign(message: ByteArray): Signed
}

/** What a command to the paired machine is made and sent with. */
internal class Signing(
    val link: Link,
    val transport: Transport,
    val device: String,
    val signer: Signer,
)

/** The plan a command is about, as the screen shows it: [digest] is what gets signed. */
internal data class Answerable(
    val id: String,
    val title: String,
    val digest: String,
)

/** What came of asking: the app's own [words], or when there are none what the machine [said], made visible. */
internal data class Verdict(
    @param:StringRes val words: Int?,
    val said: String = "",
    val status: Int = 0,
) : SignState

/** Where the answering of one plan stands. */
internal sealed interface SignState {
    data object Idle : SignState

    /** Holds the plan it was taken on, and signs no other. */
    data class Step(
        val plan: Answerable,
        val action: CommandAction,
        val text: String = "",
    ) : SignState {
        val ready: Boolean get() = action != CommandAction.Changes || canBeSent(text)
    }

    data object Sending : SignState
}

/** Approves a plan or asks for changes. Each command is signed and sent once; [reread] reads the plan again. */
internal class SignViewModel(
    private val signing: Signing,
    private val reread: () -> Unit,
) : ViewModel() {
    private val current = MutableStateFlow<SignState>(SignState.Idle)
    val state = current.asStateFlow()

    // Kept when the step is left, so that what was typed is not lost with a changed plan.
    private var draft = ""

    fun ask(
        plan: Answerable,
        action: CommandAction,
    ) {
        val text = if (action == CommandAction.Changes) draft else ""
        if (current.value != SignState.Sending) current.value = SignState.Step(plan, action, text)
    }

    fun write(text: String) {
        val step = current.value as? SignState.Step ?: return
        // A character is at least a byte, so one more than the limit is enough to say it is too long.
        draft = text.take(MAX_TEXT_BYTES + 1)
        current.value = step.copy(text = draft)
    }

    fun back() {
        if (current.value != SignState.Sending) current.value = SignState.Idle
    }

    /** Sends what the step the owner is on says; does nothing on any other. */
    fun send() {
        val step = current.value as? SignState.Step ?: return
        if (!step.ready) return
        current.value = SignState.Sending
        viewModelScope.launch {
            val verdict = carryOut(step)
            if (verdict.words == null) draft = ""
            current.value = verdict
            if (verdict.words == R.string.sign_changed) reread()
        }
    }

    private suspend fun carryOut(step: SignState.Step): Verdict {
        // The last status is kept, because core's [Outcome] does not tell a 503 from a 504.
        var status: Int? = null
        val api =
            HausmeisterApi(signing.link) { request ->
                status = null
                signing.transport.send(request).also { status = (it as? Reply.Answered)?.status }
            }
        val asked = api.challenge()
        if (asked !is Outcome.Done) return refusal(status, asked, R.string.sign_not_sent)
        val (plan, action, text) = step
        val challenge = asked.value
        val order = Order(signing.device, action, plan.id, plan.digest, challenge.nonce, challenge.expires, text)
        val signed = signing.signer.sign(message(order).encodeToByteArray())
        val signature = (signed as? Signed.Signature)?.let { rawSignatureHex(it.der) }
        val outcome = signature?.let { api.command(order.signed(it)) }
        return if (outcome == null) {
            Verdict(if (signed == Signed.NoKey) R.string.sign_no_key else R.string.sign_cancelled)
        } else if (outcome is Outcome.Done) {
            Verdict(null, visible(outcome.value.said))
        } else {
            // A 200 that cannot be read, like no answer, leaves open whether it was carried out.
            refusal(status.takeUnless { it == OK }, outcome, R.string.sign_unsure)
        }
    }
}

private fun Order.signed(signature: String) = Command(device, action, target, digest, nonce, expires, text, signature)

/** What an answer that is not the one asked for means; [lost] when none came. */
private fun refusal(
    status: Int?,
    outcome: Outcome<*>,
    @StringRes lost: Int,
): Verdict =
    when (status) {
        CONFLICT -> Verdict(R.string.sign_changed)
        UNAUTHORIZED -> Verdict(R.string.failure_token_refused)
        FORBIDDEN -> Verdict(R.string.sign_refused)
        GONE -> Verdict(R.string.sign_gone)
        UNAVAILABLE -> Verdict(R.string.sign_busy)
        null, GATEWAY_TIMEOUT -> Verdict(lost)
        else -> Verdict(R.string.sign_failed, visible((outcome as? Outcome.Failed)?.said.orEmpty()), status)
    }

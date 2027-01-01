package dev.rttf.hausmeister.android.sign

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.core.CommandAction
import dev.rttf.hausmeister.core.Link
import dev.rttf.hausmeister.core.Transport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The most UTF-8 bytes the contract takes as the text of a command. */
internal const val MAX_TEXT_BYTES = 16 * 1024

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
            val (plan, action, text) = step
            val verdict = carry(signing, action, plan.id, plan.digest, text)
            if (verdict.words == null) draft = ""
            current.value = verdict
            if (verdict.words == R.string.sign_changed) reread()
        }
    }
}

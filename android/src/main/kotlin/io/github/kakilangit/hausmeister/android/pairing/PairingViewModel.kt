package io.github.kakilangit.hausmeister.android.pairing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import io.github.kakilangit.hausmeister.android.keep.DeviceKeyStore
import io.github.kakilangit.hausmeister.android.keep.Kept
import io.github.kakilangit.hausmeister.android.keep.KeyCreation
import io.github.kakilangit.hausmeister.android.keep.Pairing
import io.github.kakilangit.hausmeister.android.keep.SecretStore
import io.github.kakilangit.hausmeister.android.keep.forget
import io.github.kakilangit.hausmeister.core.HausmeisterApi
import io.github.kakilangit.hausmeister.core.Link
import io.github.kakilangit.hausmeister.core.Outcome
import io.github.kakilangit.hausmeister.core.Paired
import io.github.kakilangit.hausmeister.core.Transport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Takes the phone from nothing to paired, and back. A call that the current state has no use for does
 * nothing, so a second press never sends twice.
 */
internal class PairingViewModel(
    private val secrets: SecretStore,
    private val keys: DeviceKeyStore,
    private val transport: Transport,
    private val blocking: CoroutineDispatcher = Dispatchers.IO,
    /** Told whether there is a machine to check, once it is known and at each change. */
    private val watch: (Boolean) -> Unit = {},
) : ViewModel() {
    private val current = MutableStateFlow<PairingState>(PairingState.Loading)
    val state: StateFlow<PairingState> = current.asStateFlow()

    // Secrets, so neither is part of the state, which is what gets shown and compared.
    private var link: Link? = null
    private var code = ""

    /** Set while the state is [PairingState.Paired]. */
    var machine: Machine? = null
        private set

    init {
        viewModelScope.launch {
            current.value =
                when (val kept = withContext(blocking) { secrets.read() }) {
                    is Kept.Found -> PairingState.Paired(kept.pairing.name).also { use(kept.pairing) }
                    Kept.Empty -> PairingState.NeedsLink()
                    Kept.Unreadable -> PairingState.NeedsLink(PairingFailure.Unreadable)
                }
            watch(machine != null)
        }
    }

    fun useLink(text: String) {
        if (current.value !is PairingState.NeedsLink) return
        val parsed = Link.parse(text)
        link = parsed
        current.value =
            if (parsed == null) {
                PairingState.NeedsLink(PairingFailure.NotALink)
            } else {
                PairingState.NeedsCode()
            }
    }

    fun useOtherLink() {
        if (current.value !is PairingState.NeedsCode) return
        link = null
        current.value = PairingState.NeedsLink()
    }

    /** Holds the code while the owner is asked for local network access; [pair] goes on. */
    fun enterCode(text: String) {
        if (current.value is PairingState.NeedsCode) code = text
    }

    fun pair(localNetworkGranted: Boolean) {
        val to = link
        if (current.value !is PairingState.NeedsCode || to == null) return
        if (!localNetworkGranted) {
            current.value = PairingState.NeedsCode(PairingFailure.NoLocalNetwork)
            return
        }
        current.value = PairingState.Pairing
        val typed = code
        code = ""
        viewModelScope.launch { current.value = pairWith(to, typed) }
    }

    fun forget() {
        val paired = current.value as? PairingState.Paired ?: return
        current.value = PairingState.Loading
        viewModelScope.launch {
            val gone = withContext(blocking) { forget(secrets, keys) }
            link = null
            current.value =
                if (gone) {
                    use(null)
                    watch(false)
                    PairingState.NeedsLink()
                } else {
                    paired.copy(failure = PairingFailure.NotForgotten)
                }
        }
    }

    override fun onCleared() {
        use(null)
    }

    /** Drops what the last machine's screens held, and takes the one behind [link]. */
    private fun use(pairing: Pairing?) {
        machine?.viewModelStore?.clear()
        machine = pairing?.let { Machine(HausmeisterApi(it.link, transport), it.link, transport, it.device) }
    }

    private suspend fun pairWith(
        to: Link,
        typed: String,
    ): PairingState =
        when (val made = withContext(blocking) { keys.create() }) {
            KeyCreation.NoScreenLock -> {
                PairingState.NeedsCode(PairingFailure.NoScreenLock)
            }

            KeyCreation.Failed -> {
                PairingState.NeedsCode(PairingFailure.NoKey)
            }

            is KeyCreation.Created -> {
                // The transport does its own network work off this thread.
                val next = answered(to, HausmeisterApi(to, transport).pair(typed, made.publicKey))
                // A key that paired nothing is not left behind; the next try writes over one that stays.
                if (next !is PairingState.Paired) withContext(blocking) { keys.delete() }
                next
            }
        }

    private suspend fun answered(
        to: Link,
        outcome: Outcome<Paired>,
    ): PairingState =
        when (outcome) {
            is Outcome.Done -> keep(to, outcome.value)
            Outcome.Token -> PairingState.NeedsLink(PairingFailure.TokenRefused)
            Outcome.Forbidden -> PairingState.NeedsCode(PairingFailure.CodeRefused)
            Outcome.Unreachable -> PairingState.NeedsCode(PairingFailure.Unreachable)
            Outcome.Changed -> PairingState.NeedsCode(PairingFailure.Refused)
            Outcome.Unavailable -> PairingState.NeedsCode(PairingFailure.Unavailable)
            Outcome.Malformed -> PairingState.NeedsCode(PairingFailure.Malformed)
            is Outcome.Failed -> PairingState.NeedsCode(PairingFailure.Server(outcome.status))
        }

    private suspend fun keep(
        to: Link,
        paired: Paired,
    ): PairingState {
        val pairing = Pairing(to, paired.device, paired.name)
        val kept = withContext(blocking) { secrets.keep(pairing) }
        if (kept) {
            use(pairing)
            watch(true)
        }
        return if (kept) PairingState.Paired(paired.name) else PairingState.NeedsCode(PairingFailure.NotKept)
    }
}

/** The paired machine and what its screens hold, dropped with it so that the next one shows none of it. */
internal class Machine(
    val api: HausmeisterApi,
    val link: Link,
    val transport: Transport,
    val device: String,
    override val viewModelStore: ViewModelStore = ViewModelStore(),
) : ViewModelStoreOwner

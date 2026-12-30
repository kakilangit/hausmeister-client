package io.github.kakilangit.hausmeister.android.pairing

import androidx.annotation.StringRes
import io.github.kakilangit.hausmeister.android.R

/** Why the last step did not work, and the words for it. */
internal sealed class PairingFailure(
    @param:StringRes val words: Int,
) {
    data object NotALink : PairingFailure(R.string.failure_not_a_link)

    /** Something was kept of an earlier pairing and cannot be read back. */
    data object Unreadable : PairingFailure(R.string.failure_unreadable)

    data object NoLocalNetwork : PairingFailure(R.string.failure_no_local_network)

    data object NoScreenLock : PairingFailure(R.string.failure_no_screen_lock)

    data object NoKey : PairingFailure(R.string.failure_no_key)

    data object CodeRefused : PairingFailure(R.string.failure_code_refused)

    data object TokenRefused : PairingFailure(R.string.failure_token_refused)

    data object Unreachable : PairingFailure(R.string.failure_unreachable)

    /** 409: the daemon refuses. */
    data object Refused : PairingFailure(R.string.failure_refused)

    data object Unavailable : PairingFailure(R.string.failure_unavailable)

    data object Malformed : PairingFailure(R.string.failure_malformed)

    data class Server(
        val status: Int,
    ) : PairingFailure(R.string.failure_server)

    /** The machine paired the phone and the phone could not keep it. */
    data object NotKept : PairingFailure(R.string.failure_not_kept)

    data object NotForgotten : PairingFailure(R.string.failure_not_forgotten)
}

internal sealed interface PairingState {
    /** What was kept is being read. */
    data object Loading : PairingState

    data class NeedsLink(
        val failure: PairingFailure? = null,
    ) : PairingState

    data class NeedsCode(
        val failure: PairingFailure? = null,
    ) : PairingState

    data object Pairing : PairingState

    data class Paired(
        val name: String,
        val failure: PairingFailure? = null,
    ) : PairingState
}

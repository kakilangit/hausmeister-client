package dev.rttf.hausmeister.android.sign

import androidx.annotation.StringRes
import dev.rttf.hausmeister.android.R
import dev.rttf.hausmeister.core.Command
import dev.rttf.hausmeister.core.CommandAction
import dev.rttf.hausmeister.core.HausmeisterApi
import dev.rttf.hausmeister.core.Order
import dev.rttf.hausmeister.core.Outcome
import dev.rttf.hausmeister.core.Reply
import dev.rttf.hausmeister.core.message
import dev.rttf.hausmeister.core.rawSignatureHex
import dev.rttf.hausmeister.core.visible

private const val OK = 200
private const val UNAUTHORIZED = 401
private const val FORBIDDEN = 403
private const val CONFLICT = 409
private const val GONE = 410
private const val UNAVAILABLE = 503
private const val GATEWAY_TIMEOUT = 504

/** Takes a challenge, has the owner sign the command and sends it, once. */
internal suspend fun carry(
    signing: Signing,
    action: CommandAction,
    target: String,
    digest: String,
    text: String,
): Verdict {
    // The last reply is kept, because core's [Outcome] tells neither a 503 from a 504 nor why a 409.
    var last: Reply.Answered? = null
    val api =
        HausmeisterApi(signing.link) { request ->
            last = null
            signing.transport.send(request).also { last = it as? Reply.Answered }
        }
    val asked = api.challenge()
    if (asked !is Outcome.Done) return refusal(last?.status, last?.body, R.string.sign_not_sent)
    val challenge = asked.value
    val order = Order(signing.device, action, target, digest, challenge.nonce, challenge.expires, text)
    val signed = signing.signer.sign(message(order).encodeToByteArray())
    val signature = (signed as? Signed.Signature)?.let { rawSignatureHex(it.der) }
    val outcome = signature?.let { api.command(order.signed(it)) }
    return if (outcome == null) {
        Verdict(if (signed == Signed.NoKey) R.string.sign_no_key else R.string.sign_cancelled)
    } else if (outcome is Outcome.Done) {
        Verdict(null, visible(outcome.value.said))
    } else {
        // A 200 that cannot be read, like no answer, leaves open whether it was carried out.
        refusal(last?.status.takeUnless { it == OK }, last?.body, R.string.sign_unsure)
    }
}

private fun Order.signed(signature: String) = Command(device, action, target, digest, nonce, expires, text, signature)

/** What an answer that is not the one asked for means; [lost] when none came. */
private fun refusal(
    status: Int?,
    body: String?,
    @StringRes lost: Int,
): Verdict {
    val said = visible(body.orEmpty())
    return when (status) {
        CONFLICT -> Verdict(R.string.sign_changed, said)
        UNAUTHORIZED -> Verdict(R.string.failure_token_refused)
        FORBIDDEN -> Verdict(R.string.sign_refused)
        GONE -> Verdict(R.string.sign_gone)
        UNAVAILABLE -> Verdict(R.string.sign_busy)
        null, GATEWAY_TIMEOUT -> Verdict(lost)
        else -> Verdict(R.string.sign_failed, said, status)
    }
}

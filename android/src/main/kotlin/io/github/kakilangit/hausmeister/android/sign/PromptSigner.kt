package io.github.kakilangit.hausmeister.android.sign

import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import io.github.kakilangit.hausmeister.android.R
import io.github.kakilangit.hausmeister.android.keep.DeviceKeyStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.security.GeneralSecurityException
import java.security.ProviderException
import java.security.Signature
import kotlin.coroutines.resume
import io.github.kakilangit.hausmeister.android.keep.Signer as KeyState

/** As long as a challenge lasts: a later signature would be refused. */
private const val UNLOCK_MILLIS = 120_000L

/** The [Signer] of this phone: `BiometricPrompt` around one signature of the Keystore key. */
internal class PromptSigner(
    private val keys: DeviceKeyStore,
    private val context: Context,
    private val blocking: CoroutineDispatcher = Dispatchers.IO,
) : Signer {
    override suspend fun sign(message: ByteArray): Signed {
        val key = withContext(blocking) { keys.signer() }
        if (key !is KeyState.Ready) return if (key == KeyState.Gone) Signed.NoKey else Signed.Cancelled
        val unlocked = withTimeoutOrNull(UNLOCK_MILLIS) { unlock(key.signature) }
        return unlocked?.let { withContext(blocking) { signed(it, message) } } ?: Signed.Cancelled
    }

    /** [signature], ready to sign once, or null when the owner did not unlock it. */
    private suspend fun unlock(signature: Signature): Signature? =
        suspendCancellableCoroutine { waiting ->
            val cancel = CancellationSignal()
            waiting.invokeOnCancellation { cancel.cancel() }
            val callback =
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        waiting.resume(result.cryptoObject?.signature)
                    }

                    override fun onAuthenticationError(
                        errorCode: Int,
                        errString: CharSequence,
                    ) {
                        waiting.resume(null)
                    }
                }
            BiometricPrompt
                .Builder(context)
                .setTitle(context.getString(R.string.sign_unlock))
                .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
                .build()
                .authenticate(BiometricPrompt.CryptoObject(signature), cancel, context.mainExecutor, callback)
        }

    private fun signed(
        signature: Signature,
        message: ByteArray,
    ): Signed =
        try {
            signature.update(message)
            Signed.Signature(signature.sign())
        } catch (expected: GeneralSecurityException) {
            Signed.Cancelled
        } catch (expected: ProviderException) {
            Signed.Cancelled
        }
}

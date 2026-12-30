package io.github.kakilangit.hausmeister.android.keep

import io.github.kakilangit.hausmeister.core.publicKeyHex
import java.security.Signature
import java.security.spec.ECPoint

/** The platform's holder of the signing key. The private key never leaves it. */
internal interface KeyVault {
    fun hasScreenLock(): Boolean

    /** Makes a key, over any there was, and gives its public point; null when it cannot. */
    fun generate(): ECPoint?

    fun signer(): Signer

    /** False when the key is still there. */
    fun delete(): Boolean
}

internal sealed interface KeyCreation {
    /** [publicKey] as pairing takes it. */
    data class Created(
        val publicKey: String,
    ) : KeyCreation

    data object NoScreenLock : KeyCreation

    data object Failed : KeyCreation
}

internal sealed interface Signer {
    /** To be unlocked by the owner, with a `BiometricPrompt.CryptoObject`, before it signs one message. */
    class Ready(
        val signature: Signature,
    ) : Signer

    /** There is no key, or the platform dropped it: pair again. */
    data object Gone : Signer

    data object Failed : Signer
}

/** The phone's signing key. It blocks: call it off the main thread. */
internal class DeviceKeyStore(
    private val vault: KeyVault,
) {
    fun create(): KeyCreation {
        if (!vault.hasScreenLock()) return KeyCreation.NoScreenLock
        val point = vault.generate()
        val publicKey = point?.let { publicKeyHex(it.affineX.toByteArray(), it.affineY.toByteArray()) }
        return if (publicKey != null) {
            KeyCreation.Created(publicKey)
        } else {
            // A key nobody can pair with is not left behind; there may be none to delete.
            vault.delete()
            KeyCreation.Failed
        }
    }

    fun signer(): Signer = vault.signer()

    fun delete(): Boolean = vault.delete()
}

/** "Forget": the link, the device and the key. Each is tried; false when anything is left. */
internal fun forget(
    secrets: SecretStore,
    keys: DeviceKeyStore,
): Boolean {
    val secretsGone = secrets.forget()
    val keyGone = keys.delete()
    return secretsGone && keyGone
}

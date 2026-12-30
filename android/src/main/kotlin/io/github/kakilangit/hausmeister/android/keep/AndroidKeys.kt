package io.github.kakilangit.hausmeister.android.keep

import android.app.KeyguardManager
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.ProviderException
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val KEYSTORE = "AndroidKeyStore"
private const val STORE_ALIAS = "hausmeister.store"
private const val SIGNING_ALIAS = "hausmeister.signing"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val AES_BITS = 256
private const val IV_BYTES = 12
private const val TAG_BITS = 128

/** The store of this phone, in a folder that no backup reads. */
internal fun secretStore(context: Context): SecretStore {
    val file = File(context.noBackupFilesDir, "pairing")
    return SecretStore(file, KeystoreSealer())
}

internal fun deviceKeyStore(context: Context): DeviceKeyStore = DeviceKeyStore(KeystoreVault(context))

/** A P-256 key that signs only, after the owner proves themselves, for each use. */
internal fun signingKeySpec(alias: String): KeyGenParameterSpec =
    KeyGenParameterSpec
        .Builder(alias, KeyProperties.PURPOSE_SIGN)
        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
        .setDigests(KeyProperties.DIGEST_SHA256)
        .setUserAuthenticationRequired(true)
        .setUserAuthenticationParameters(
            0,
            KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
        ).build()

/** The Keystore's failures, checked and unchecked, as null. It does not run on the JVM. */
private fun <T> keystore(use: (KeyStore) -> T): T? =
    try {
        use(KeyStore.getInstance(KEYSTORE).apply { load(null) })
    } catch (expected: GeneralSecurityException) {
        null
    } catch (expected: IOException) {
        null
    } catch (expected: ProviderException) {
        null
    }

private fun remove(alias: String): Boolean =
    keystore { store ->
        store.deleteEntry(alias)
        !store.containsAlias(alias)
    } == true

private class KeystoreSealer : Sealer {
    override fun seal(plain: ByteArray): ByteArray? =
        keystore { store ->
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, store.getKey(STORE_ALIAS, null) as? SecretKey ?: newKey())
            cipher.iv + cipher.doFinal(plain)
        }

    override fun open(sealed: ByteArray): ByteArray? =
        keystore { store ->
            val key = store.getKey(STORE_ALIAS, null) as? SecretKey
            if (key == null || sealed.size <= IV_BYTES) {
                null
            } else {
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
                cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
            }
        }

    override fun forget(): Boolean = remove(STORE_ALIAS)

    private fun newKey(): SecretKey {
        val spec =
            KeyGenParameterSpec
                .Builder(STORE_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(AES_BITS)
                .build()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(spec)
        return generator.generateKey()
    }
}

private class KeystoreVault(
    private val context: Context,
) : KeyVault {
    override fun hasScreenLock(): Boolean {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        return keyguard?.isDeviceSecure == true
    }

    override fun generate(): ECPoint? =
        keystore {
            val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE)
            generator.initialize(signingKeySpec(SIGNING_ALIAS))
            (generator.generateKeyPair().public as? ECPublicKey)?.w
        }

    override fun signer(): Signer =
        keystore { store ->
            val key = store.getKey(SIGNING_ALIAS, null) as? PrivateKey
            if (key == null) Signer.Gone else ready(key)
        } ?: Signer.Failed

    override fun delete(): Boolean = remove(SIGNING_ALIAS)

    private fun ready(key: PrivateKey): Signer =
        try {
            Signer.Ready(Signature.getInstance("SHA256withECDSA").apply { initSign(key) })
        } catch (expected: KeyPermanentlyInvalidatedException) {
            // The screen lock was removed: this key never signs again.
            Signer.Gone
        }
}

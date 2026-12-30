package io.github.kakilangit.hausmeister.android.keep

import android.security.keystore.KeyProperties
import io.github.kakilangit.hausmeister.core.Link
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.math.BigInteger
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint

/** Not a cipher: it only has to make the stored bytes differ and to be droppable. */
private class FakeSealer : Sealer {
    var keyed = false
    var broken = false

    override fun seal(plain: ByteArray): ByteArray? {
        if (broken) return null
        keyed = true
        return flip(plain)
    }

    override fun open(sealed: ByteArray): ByteArray? = if (keyed && !broken) flip(sealed) else null

    override fun forget(): Boolean {
        if (!broken) keyed = false
        return !broken
    }

    private fun flip(bytes: ByteArray) = ByteArray(bytes.size) { (bytes[it].toInt() xor 0x5a).toByte() }
}

private class FakeVault(
    var screenLock: Boolean = true,
    var point: ECPoint? = ECPoint(BigInteger.ONE, BigInteger.TWO),
) : KeyVault {
    var held = false

    override fun hasScreenLock() = screenLock

    override fun generate(): ECPoint? = point.also { held = it != null }

    override fun signer(): Signer = if (held) Signer.Failed else Signer.Gone

    override fun delete(): Boolean {
        held = false
        return true
    }
}

@RunWith(RobolectricTestRunner::class)
public class StoresTest {
    @get:Rule
    public val folder: TemporaryFolder = TemporaryFolder()

    private val sealer = FakeSealer()
    private val file: File by lazy { File(folder.root, "pairing") }
    private val store by lazy { SecretStore(file, sealer) }

    private val link = checkNotNull(Link.parse("https://machine.example:8443/#s3cret"))

    private fun pairing() = Pairing(link, "d1", "Phone\n\"one\"")

    @Test
    public fun whatIsKeptIsReadBackByAnotherStoreAndIsNotPlainOnDisk() {
        assertTrue(store.keep(pairing()))

        val read = SecretStore(file, sealer).read() as Kept.Found

        assertEquals("https://machine.example:8443", read.pairing.link.base)
        assertEquals("s3cret", read.pairing.link.token)
        assertEquals("d1", read.pairing.device)
        assertEquals("Phone\n\"one\"", read.pairing.name)
        val disk = file.readText()
        listOf("s3cret", "machine.example", "d1", "Phone").forEach { assertFalse(disk.contains(it)) }
        assertFalse(read.pairing.toString().contains("machine"))
    }

    @Test
    public fun nothingKeptIsNotTheSameAsUnreadable() {
        assertEquals(Kept.Empty, store.read())

        file.writeBytes(byteArrayOf(1, 2, 3))
        assertEquals(Kept.Unreadable, store.read())

        assertTrue(store.keep(pairing()))
        sealer.broken = true
        assertEquals(Kept.Unreadable, store.read())
    }

    @Test
    public fun aFailedKeepSaysSoAndLeavesWhatWasThere() {
        assertTrue(store.keep(pairing()))
        val before = file.readBytes()
        sealer.broken = true

        assertFalse(store.keep(pairing()))
        assertArrayEquals(before, file.readBytes())
    }

    @Test
    public fun forgetRemovesTheLinkTheDeviceAndBothKeys() {
        val vault = FakeVault()
        val keys = DeviceKeyStore(vault)
        keys.create()
        store.keep(pairing())

        assertTrue(forget(store, keys))

        assertEquals(Kept.Empty, store.read())
        assertFalse(file.exists())
        assertFalse(sealer.keyed)
        assertFalse(vault.held)
    }

    @Test
    public fun aForgetThatFailsSaysSoAndStillRemovesTheKey() {
        val vault = FakeVault()
        val keys = DeviceKeyStore(vault)
        keys.create()
        store.keep(pairing())
        sealer.broken = true

        assertFalse(forget(store, keys))
        assertFalse(vault.held)
    }

    @Test
    public fun aPhoneWithoutAScreenLockGetsNoKey() {
        val vault = FakeVault(screenLock = false)

        assertEquals(KeyCreation.NoScreenLock, DeviceKeyStore(vault).create())
        assertFalse(vault.held)
    }

    @Test
    public fun aNewKeyAnswersItsPublicPointAsPairingTakesIt() {
        val created = DeviceKeyStore(FakeVault()).create()

        assertEquals(KeyCreation.Created("04" + "0".repeat(63) + "1" + "0".repeat(63) + "2"), created)
    }

    @Test
    public fun aKeyThatCannotBeMadeOrReadIsAFailureAndIsNotLeftBehind() {
        assertEquals(KeyCreation.Failed, DeviceKeyStore(FakeVault(point = null)).create())

        val vault = FakeVault(point = ECPoint(BigInteger.ONE.shiftLeft(256), BigInteger.ONE))
        assertEquals(KeyCreation.Failed, DeviceKeyStore(vault).create())
        assertFalse(vault.held)
    }

    @Test
    public fun theSigningKeyNeedsTheOwnerForEveryUse() {
        val spec = signingKeySpec("alias")

        assertEquals(KeyProperties.PURPOSE_SIGN, spec.purposes)
        assertEquals("secp256r1", (spec.algorithmParameterSpec as ECGenParameterSpec).name)
        assertArrayEquals(arrayOf(KeyProperties.DIGEST_SHA256), spec.digests)
        assertTrue(spec.isUserAuthenticationRequired)
        assertEquals(0, spec.userAuthenticationValidityDurationSeconds)
        assertEquals(
            KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
            spec.userAuthenticationType,
        )
        assertNotNull(spec.keystoreAlias)
        assertNull(spec.attestationChallenge)
    }
}

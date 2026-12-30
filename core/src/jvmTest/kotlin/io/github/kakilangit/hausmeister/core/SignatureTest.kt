package io.github.kakilangit.hausmeister.core

import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun bytes(vararg values: Int): ByteArray = ByteArray(values.size) { values[it].toByte() }

private fun integer(value: ByteArray): ByteArray = bytes(0x02, value.size) + value

private fun sequence(content: ByteArray): ByteArray = bytes(0x30, content.size) + content

/** The DER form of r||s, written by `java.math`, to check the way back. */
private fun der(raw: String): ByteArray =
    sequence(raw.chunked(64).fold(byteArrayOf()) { all, half -> all + integer(BigInteger(half, 16).toByteArray()) })

class SignatureTest {
    @Test
    fun aSignatureOfTheJdkVerifiesAfterTheRawFormAndBack() {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        val pair = generator.generateKeyPair()
        val message = "message".toByteArray()
        // Enough rounds to meet r and s with and without a leading zero byte.
        repeat(200) {
            val signer = Signature.getInstance("SHA256withECDSA")
            signer.initSign(pair.private)
            signer.update(message)
            val signed = signer.sign()
            val raw = assertNotNull(rawSignatureHex(signed))
            assertEquals(128, raw.length)
            val verifier = Signature.getInstance("SHA256withECDSA")
            verifier.initVerify(pair.public)
            verifier.update(message)
            assertTrue(verifier.verify(der(raw)))
        }
        val point = (pair.public as ECPublicKey).w
        val hex = assertNotNull(publicKeyHex(point.affineX.toByteArray(), point.affineY.toByteArray()))
        assertEquals(130, hex.length)
        assertEquals("04", hex.take(2))
        assertEquals(point.affineX, BigInteger(hex.substring(2, 66), 16))
        assertEquals(point.affineY, BigInteger(hex.substring(66), 16))
    }

    @Test
    fun shortHalvesArePaddedToThirtyTwoBytes() {
        val signature = sequence(integer(bytes(1)) + integer(bytes(0, 0xAB)))
        assertEquals("01".padStart(64, '0') + "ab".padStart(64, '0'), rawSignatureHex(signature))
    }

    @Test
    fun aCoordinateIsMadeThirtyTwoBytes() {
        val long = bytes(0) + ByteArray(32) { 0xFF.toByte() }
        assertEquals("04" + "ff".repeat(32) + "0a".padStart(64, '0'), publicKeyHex(long, bytes(10)))
    }

    @Test
    fun anOverLongCoordinateIsRefused() {
        val good = ByteArray(32) { 1 }
        listOf(ByteArray(33) { 1 }, ByteArray(34), bytes(0) + ByteArray(33) { 1 }).forEach {
            assertNull(publicKeyHex(it, good))
            assertNull(publicKeyHex(good, it))
        }
    }

    @Test
    fun whatIsNotASignatureIsRefused() {
        val one = integer(bytes(1))
        val good = sequence(one + one)
        assertNotNull(rawSignatureHex(good))
        (0 until good.size).forEach { assertNull(rawSignatureHex(good.copyOf(it)), "cut at $it") }
        mapOf(
            "trailing byte" to good + bytes(0),
            "one integer" to sequence(one),
            "three integers" to sequence(one + one + one),
            "not a sequence" to bytes(0x31) + good.copyOfRange(1, good.size),
            "not an integer" to sequence(bytes(0x03, 1, 1) + one),
            "empty integer" to sequence(integer(byteArrayOf()) + one),
            "negative" to sequence(integer(bytes(0x80)) + one),
            "over-long integer" to sequence(integer(ByteArray(33) { 1 }) + one),
            "length past the end" to sequence(one + bytes(0x02, 5, 1)),
        ).forEach { (name, value) -> assertNull(rawSignatureHex(value), name) }
    }
}

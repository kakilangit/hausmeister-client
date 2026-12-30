package io.github.kakilangit.hausmeister.android.keep

import java.math.BigInteger
import java.security.spec.ECPoint

/** Not a cipher: it only has to make the stored bytes differ and to be droppable. */
internal class FakeSealer : Sealer {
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

internal class FakeVault(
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

package io.github.kakilangit.hausmeister.core

import okio.ByteString.Companion.toByteString

private const val SIZE = 32
private const val SEQUENCE: Byte = 0x30
private const val INTEGER: Byte = 0x02
private const val HEADER = 2
private const val SHORT_LENGTH = 0x80

/** The `key` of a pairing: `04`, X, Y as 130 lowercase hex, or null when a coordinate is over 32 bytes. */
public fun publicKeyHex(
    x: ByteArray,
    y: ByteArray,
): String? = joined(x, y)?.let { "04$it" }

/** A DER ECDSA P-256 signature as the `signature` of a command: r then s, 128 hex; null when it is not one. */
public fun rawSignatureHex(der: ByteArray): String? {
    // A P-256 signature is short enough that every length is one byte.
    val framed =
        der.size in HEADER until SHORT_LENGTH + HEADER &&
            der[0] == SEQUENCE &&
            der[1].toInt() == der.size - HEADER
    val r = if (framed) integerAt(der, HEADER) else null
    val s = r?.let { integerAt(der, 2 * HEADER + it.size) }
    val whole = r != null && s != null && 2 * HEADER + r.size + HEADER + s.size == der.size
    return if (whole) joined(r, s) else null
}

/** Two unsigned numbers as 32 bytes each, in hex. */
private fun joined(
    first: ByteArray,
    second: ByteArray,
): String? = fixed(first)?.let { a -> fixed(second)?.let { b -> hex(a) + hex(b) } }

/** The content of the positive INTEGER that starts at [at], or null. */
private fun integerAt(
    der: ByteArray,
    at: Int,
): ByteArray? {
    if (at + HEADER > der.size || der[at] != INTEGER) return null
    val length = der[at + 1].toInt()
    val end = at + HEADER + length
    val inside = length > 0 && end <= der.size
    // A first byte with the high bit set is a negative number.
    return if (inside && der[at + HEADER] >= 0) der.copyOfRange(at + HEADER, end) else null
}

/** [value], an unsigned number, in exactly 32 bytes. */
private fun fixed(value: ByteArray): ByteArray? {
    val number = if (value.size == SIZE + 1 && value[0] == 0.toByte()) value.copyOfRange(1, value.size) else value
    return if (number.size > SIZE) null else ByteArray(SIZE - number.size) + number
}

private fun hex(bytes: ByteArray): String = bytes.toByteString().hex()

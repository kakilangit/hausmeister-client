package io.github.kakilangit.hausmeister.core

/** The contract's hidden characters: control characters but `\n` and `\t`, and direction and format marks. */
@Suppress("MagicNumber") // These are the code points as the contract lists them.
private val hidden =
    listOf(
        0x00..0x08,
        0x0B..0x1F,
        0x7F..0x9F,
        0xAD..0xAD,
        0x061C..0x061C,
        0x180E..0x180E,
        0x200B..0x200F,
        0x2028..0x202E,
        0x2060..0x2064,
        0x2066..0x206F,
        0xFEFF..0xFEFF,
        0xFFF9..0xFFFB,
        0xE0000..0xE007F,
    )

private const val SUPPLEMENTARY = 0x10000
private const val SURROGATE_BITS = 10
private const val HEX = 16
private const val MIN_DIGITS = 4

/** [text] with every hidden character shown as `<U+XXXX>`. Nothing is removed. */
public fun visible(text: String): String =
    buildString {
        var at = 0
        while (at < text.length) {
            val first = text[at]
            val second = text.getOrNull(at + 1)
            val paired = first.isHighSurrogate() && second != null && second.isLowSurrogate()
            val length = if (paired) 2 else 1
            val point =
                if (paired) {
                    val high = first - Char.MIN_HIGH_SURROGATE
                    SUPPLEMENTARY + (high shl SURROGATE_BITS) + (text[at + 1] - Char.MIN_LOW_SURROGATE)
                } else {
                    first.code
                }
            if (hidden.any { point in it }) {
                append("<U+").append(point.toString(HEX).uppercase().padStart(MIN_DIGITS, '0')).append('>')
            } else {
                append(text, at, at + length)
            }
            at += length
        }
    }

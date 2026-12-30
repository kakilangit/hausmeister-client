package io.github.kakilangit.hausmeister.android.keep

import io.github.kakilangit.hausmeister.core.InterfaceJson
import io.github.kakilangit.hausmeister.core.Link
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Far over a link of 2048 characters with a device's id and name. */
private const val MAX_STORED_BYTES = 64 * 1024

/** Encrypts with a key that stays in the platform. */
internal interface Sealer {
    /** Null when it cannot encrypt. */
    fun seal(plain: ByteArray): ByteArray?

    /** Null when [sealed] cannot be read with the key there is. */
    fun open(sealed: ByteArray): ByteArray?

    /** Removes the key; false when it is still there. */
    fun forget(): Boolean
}

/** What pairing left the app with. It is not a data class, so that no field gets into a log. */
internal class Pairing(
    val link: Link,
    val device: String,
    val name: String,
)

internal sealed interface Kept {
    class Found(
        val pairing: Pairing,
    ) : Kept

    /** Nothing was kept. */
    data object Empty : Kept

    /** Something was kept and cannot be read back: not the same as [Empty]. */
    data object Unreadable : Kept
}

/** The pairing, encrypted by [sealer] in [file]. It blocks: call it off the main thread. */
internal class SecretStore(
    private val file: File,
    private val sealer: Sealer,
) {
    private val next = File(file.path + ".next")

    /** False when it was not kept; what was there before then stays. */
    fun keep(pairing: Pairing): Boolean {
        val sealed = sealer.seal(encode(pairing))
        if (sealed == null || sealed.size > MAX_STORED_BYTES) return false
        return try {
            next.writeBytes(sealed)
            Files.move(
                next.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            true
        } catch (expected: IOException) {
            false
        }
    }

    fun read(): Kept {
        if (!file.exists()) return Kept.Empty
        val sealed =
            try {
                if (file.length() <= MAX_STORED_BYTES) file.readBytes() else null
            } catch (expected: IOException) {
                null
            }
        val pairing = sealed?.let(sealer::open)?.let(::decode)
        return if (pairing == null) Kept.Unreadable else Kept.Found(pairing)
    }

    /** Removes what was kept and the key it was encrypted with; false when one of them is still there. */
    fun forget(): Boolean {
        val removed = listOf(file, next).map { it.delete() || !it.exists() }.all { it }
        val unkeyed = sealer.forget()
        return removed && unkeyed
    }
}

private fun encode(pairing: Pairing): ByteArray {
    val fields =
        mapOf(
            "link" to "${pairing.link.base}/#${pairing.link.token}",
            "device" to pairing.device,
            "name" to pairing.name,
        )
    return JsonObject(fields.mapValues { JsonPrimitive(it.value) }).toString().encodeToByteArray()
}

private fun decode(plain: ByteArray): Pairing? {
    val fields =
        try {
            InterfaceJson.parseToJsonElement(plain.decodeToString()) as? JsonObject
        } catch (expected: IllegalArgumentException) {
            // A SerializationException is one.
            null
        }

    fun text(name: String): String? = (fields?.get(name) as? JsonPrimitive)?.takeIf { it.isString }?.content
    val link = text("link")?.let(Link::parse)
    val device = text("device")
    val name = text("name")
    return if (link != null && device != null && name != null) Pairing(link, device, name) else null
}

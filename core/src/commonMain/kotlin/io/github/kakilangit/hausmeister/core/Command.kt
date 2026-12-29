package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a paired device sends to be carried out. The server refuses a field it does not know. */
@Serializable
@SerialName("Command")
public data class Command(
    val device: String,
    val action: CommandAction,
    /** The plan id; the project key for an idea. */
    val target: String,
    /** The `digest` of the [Plan] the device was given; `-` for an idea. */
    val digest: String,
    val nonce: String,
    val expires: ULong,
    /** Empty for an approval; the changes asked for, or the idea, at most 16 KiB. */
    val text: String,
    /** 128 lowercase hex: r then s. */
    val signature: String,
)

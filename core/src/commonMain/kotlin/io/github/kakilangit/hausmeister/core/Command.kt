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
    /** The `digest` of the [Plan] the device was given; `-` for an idea and for the queue's actions. */
    val digest: String,
    val nonce: String,
    val expires: ULong,
    /** The changes asked for, the reason of a denial or the idea, at most 16 KiB; else empty. */
    val text: String,
    /** 128 lowercase hex: r then s. */
    val signature: String,
)

package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A nonce a command is signed over, used once. */
@Serializable
@SerialName("Challenge")
public data class Challenge(
    val version: UInt,
    /** 64 lowercase hex. */
    val nonce: String,
    /** Seconds since the Unix epoch; a command signs it as given. */
    val expires: ULong,
)

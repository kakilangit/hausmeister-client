package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The device a pairing code made. */
@Serializable
@SerialName("Paired")
public data class Paired(
    val version: UInt,
    val device: String,
    val name: String,
)

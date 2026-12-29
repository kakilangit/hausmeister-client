package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a command that was carried out says. */
@Serializable
@SerialName("Answer")
public data class Answer(
    val version: UInt,
    val said: String,
)

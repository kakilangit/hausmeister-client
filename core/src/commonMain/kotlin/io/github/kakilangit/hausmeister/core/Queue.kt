package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The plans not yet done, in the order they would start. */
@Serializable
@SerialName("Queue")
public data class Queue(
    val version: UInt,
    val rows: List<QueueRow>,
)

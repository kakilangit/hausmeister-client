package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One plan of the build queue. Every string is raw: pass it through [visible] before showing it. */
@Serializable
@SerialName("Row")
public data class QueueRow(
    val plan: String,
    val title: String,
    val project: String,
    val repos: List<String>,
    val held: Boolean,
    /** Why it does not start now. */
    val waits: String? = null,
)

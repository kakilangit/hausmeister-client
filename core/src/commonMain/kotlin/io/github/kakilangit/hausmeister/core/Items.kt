package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What needs the owner, what runs now and what happened. */
@Serializable
@SerialName("Items")
public data class Items(
    val version: UInt,
    val needs: List<Item>,
    val now: List<Item>,
    /** The last 24 hours, newest first, one per thing. */
    val recent: List<Item>,
    /** Rows left out as stale. */
    val older: ULong,
    /** What may be missing from this answer. */
    val warnings: List<String>,
)

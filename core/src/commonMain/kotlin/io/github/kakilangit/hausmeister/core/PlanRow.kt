package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One plan of the list, as its file's header says it. */
@Serializable
@SerialName("PlanRow")
public data class PlanRow(
    val id: String,
    val title: String,
    val project: String,
    val status: String,
    val approved: String,
    val pr: String,
)

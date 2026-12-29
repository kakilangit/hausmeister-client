package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The plans, newest id first, and a line for each file that could not be read. */
@Serializable
@SerialName("Plans")
public data class Plans(
    val version: UInt,
    val plans: List<PlanRow>,
    val broken: List<String>,
)

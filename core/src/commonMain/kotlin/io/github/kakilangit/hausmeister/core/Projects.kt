package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The projects an idea may name, sorted. */
@Serializable
@SerialName("Projects")
public data class Projects(
    val version: UInt,
    val projects: List<String>,
)

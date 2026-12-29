package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One plan's text and what was checked of it. [text] and [checked] are raw: make control and
 * direction characters visible before showing them.
 */
@Serializable
@SerialName("Plan")
public data class Plan(
    val version: UInt,
    val id: String,
    val title: String,
    val project: String,
    val status: String,
    val approved: String,
    val pr: String,
    /** The revision digest an approval names; signed as given, not the sha256 of [text]. */
    val digest: String,
    val text: String,
    val checked: String,
)

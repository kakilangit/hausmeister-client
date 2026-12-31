package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One H2 section of a plan. Every string is raw: pass it through [visible] before showing it,
 * [html] included.
 */
@Serializable
@SerialName("PlanSection")
public data class PlanSection(
    val name: String,
    /** The text from after the heading to the next H2. */
    val markdown: String,
    /** [markdown] as HTML that runs and loads nothing. */
    val html: String,
)

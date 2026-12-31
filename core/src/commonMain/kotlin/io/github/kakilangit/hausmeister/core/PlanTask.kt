package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One task list item of a plan. [text] is raw: pass it through [visible] before showing it. */
@Serializable
@SerialName("PlanTask")
public data class PlanTask(
    val done: Boolean,
    val text: String,
)

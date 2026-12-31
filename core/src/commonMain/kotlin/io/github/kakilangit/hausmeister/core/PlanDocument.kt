package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One plan ready to be shown. Every string is raw: pass it through [visible] before showing it,
 * the `html` of the [sections] included.
 */
@Serializable
@SerialName("PlanDocument")
public data class PlanDocument(
    val version: UInt,
    val id: String,
    val title: String,
    val project: String,
    val repos: List<String>,
    val status: String,
    val approved: String,
    val pr: String,
    /** As [Plan.digest]: what a command about this text names. */
    val digest: String,
    val epic: Boolean,
    val tasks: List<PlanTask>,
    /** The H2 sections, in the order written. Text before the first one is only in [text]. */
    val sections: List<PlanSection>,
    /** The required sections the file does not have. */
    val missing: List<String>,
    /** The whole file as read: what the digest and an approval cover. */
    val text: String,
    val checked: String,
)

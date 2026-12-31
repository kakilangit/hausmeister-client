package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One thing that needs the owner, runs now or happened. */
@Serializable
@SerialName("Item")
public data class Item(
    /** `plan:<id>`, `run:<id>`, `release:<project>:<repository>:<number>`, `deploy:<digest>` or `file:<name>`. */
    val id: String,
    val kind: ItemKind,
    val what: String,
    val title: String,
    val project: String,
    val detail: String,
    /** The plan this is about. */
    val plan: String? = null,
    val since: String? = null,
    val url: String? = null,
    /** The plan's repositories; absent when there are none. */
    val repos: List<String> = emptyList(),
    /** The release lines a release pull request releases. Raw: pass each through [visible] before showing it. */
    val lines: List<String> = emptyList(),
)

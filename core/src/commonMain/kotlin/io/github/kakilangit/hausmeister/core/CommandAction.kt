package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a command may ask for. Only ever sent, so it has no unknown value. */
@Serializable
@SerialName("CommandAction")
public enum class CommandAction {
    @SerialName("approve")
    Approve,

    @SerialName("changes")
    Changes,

    @SerialName("deny")
    Deny,

    @SerialName("idea")
    Idea,

    @SerialName("first")
    First,

    @SerialName("hold")
    Hold,

    @SerialName("release")
    Release,
}

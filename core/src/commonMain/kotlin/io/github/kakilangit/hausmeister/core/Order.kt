package io.github.kakilangit.hausmeister.core

import okio.ByteString.Companion.encodeUtf8

/** What a command signs: a [Command] before it has a signature. */
public data class Order(
    val device: String,
    val action: CommandAction,
    val target: String,
    val digest: String,
    val nonce: String,
    val expires: ULong,
    val text: String,
)

/** The text a device signs for [order]: eight lines, each ended by `\n`. */
public fun message(order: Order): String =
    listOf(
        "hausmeister-command-v1",
        order.device,
        word(order.action),
        order.target,
        order.digest,
        order.nonce,
        order.expires.toString(),
        order.text
            .encodeUtf8()
            .sha256()
            .hex(),
    ).joinToString(separator = "") { "$it\n" }

private fun word(action: CommandAction): String =
    when (action) {
        CommandAction.Approve -> "approve"
        CommandAction.Changes -> "changes"
        CommandAction.Deny -> "deny"
        CommandAction.Idea -> "idea"
        CommandAction.First -> "first"
        CommandAction.Hold -> "hold"
        CommandAction.Release -> "release"
    }

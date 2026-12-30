package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What a client sends to be paired. */
@Serializable
@SerialName("PairAsk")
public data class PairAsk(
    /** The pairing code, as typed. */
    val code: String,
    /** 130 lowercase hex: an uncompressed P-256 point. */
    val key: String,
)

package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.json.Json

/**
 * The one JSON setup of the client interface. A field may be added within version 1, so an unknown
 * one is ignored; everything else is strict.
 */
public val InterfaceJson: Json =
    Json {
        ignoreUnknownKeys = true
        isLenient = false
        coerceInputValues = false
        explicitNulls = true
        encodeDefaults = true
    }

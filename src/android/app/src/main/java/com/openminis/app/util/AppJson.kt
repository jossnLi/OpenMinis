package com.openminis.app.util

import kotlinx.serialization.json.Json

internal object AppJson {
    val relaxed = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
}

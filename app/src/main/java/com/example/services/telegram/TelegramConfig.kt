package com.example.services.telegram

import com.example.BuildConfig

data class TelegramDcEndpoint(
    val id: Int,
    val host: String,
    val port: Int = 443,
    val region: String,
)

object TelegramConfig {
    const val API_LAYER = 181
    const val DEFAULT_DC_ID = 2
    const val APP_VERSION = "1.0.0"

    val productionDcs: Map<Int, TelegramDcEndpoint> = mapOf(
        1 to TelegramDcEndpoint(1, "149.154.175.53", 443, "Miami"),
        2 to TelegramDcEndpoint(2, "149.154.167.51", 443, "Amsterdam"),
        3 to TelegramDcEndpoint(3, "149.154.175.100", 443, "Miami"),
        4 to TelegramDcEndpoint(4, "149.154.167.91", 443, "Amsterdam"),
        5 to TelegramDcEndpoint(5, "91.108.56.130", 443, "Singapore"),
    )

    val apiId: Int
        get() = BuildConfig.TELEGRAM_API_ID.trim().toIntOrNull() ?: 0

    val apiHash: String
        get() = BuildConfig.TELEGRAM_API_HASH.trim()

    val isConfigured: Boolean
        get() = apiId > 0 &&
            apiHash.isNotEmpty() &&
            apiHash != "MY_TELEGRAM_API_HASH" &&
            apiHash.length >= 16

    fun endpointFor(dcId: Int): TelegramDcEndpoint =
        productionDcs[dcId] ?: productionDcs.getValue(DEFAULT_DC_ID)
}

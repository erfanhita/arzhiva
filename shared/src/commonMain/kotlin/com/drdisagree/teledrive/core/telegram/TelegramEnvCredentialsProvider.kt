package com.drdisagree.teledrive.core.telegram

/**
 * Provides optional Telegram API credentials loaded from local `.env` configuration or environment
 * variables at runtime, without embedding secrets in source code.
 */
fun interface TelegramEnvCredentialsProvider {
    fun load(): TelegramCredentials?

    companion object {
        val Empty: TelegramEnvCredentialsProvider = TelegramEnvCredentialsProvider { null }
    }
}

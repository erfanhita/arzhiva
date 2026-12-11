package com.drdisagree.teledrive.core.telegram

/**
 * Enforces BYOK (Bring Your Own Keys) on Android: no developer API ID or API Hash is bundled in
 * [BuildConfig]; each user provides their own `my.telegram.org` credentials during onboarding,
 * stored encrypted on-device.
 */
class AndroidEnvCredentialsProvider : TelegramEnvCredentialsProvider {
    override fun load(): TelegramCredentials? = null
}

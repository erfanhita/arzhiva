package com.drdisagree.teledrive.presentation.platform

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import com.drdisagree.teledrive.presentation.platform.system.TelegramLinkOpener

/** On Android 11+ tg: handlers are only visible through the manifest's queries block. */
class AndroidTelegramLinkOpener(
    private val context: Context
) : TelegramLinkOpener {

    override val canOpenTelegram: Boolean
        get() = resolveTelegramPackage() != null || probe().resolveActivity(context.packageManager) != null

    override fun open(link: String): Boolean {
        val uri = link.toUri()
        val preferredPkg = resolveTelegramPackage()
        if (preferredPkg != null) {
            val targeted = runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, uri)
                        .setPackage(preferredPkg)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            }.getOrDefault(false)
            if (targeted) return true
        }
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }

    private fun resolveTelegramPackage(): String? {
        val pm = context.packageManager
        for (pkg in TELEGRAM_PACKAGES) {
            val intent = Intent(Intent.ACTION_VIEW, "tg://login".toUri()).setPackage(pkg)
            if (intent.resolveActivity(pm) != null) return pkg
        }
        return null
    }

    private fun probe() = Intent(Intent.ACTION_VIEW, "tg://login".toUri())

    private companion object {
        val TELEGRAM_PACKAGES = listOf(
            "org.telegram.messenger",
            "org.telegram.messenger.web",
            "org.thunderdog.challegram",
            "org.telegram.plus",
            "tw.nekomimi.nekogram"
        )
    }
}

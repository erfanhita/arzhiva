package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.presentation.platform.system.TelegramLinkOpener
import java.awt.Desktop
import java.net.URI

/**
 * Telegram Desktop does not support confirming `tg://login?token=...` QR authentication links
 * ("Your current app version is outdated and does not support entering code via a link"), so on
 * desktop we always show the scannable QR code for the mobile Telegram app directly.
 */
class DesktopTelegramLinkOpener : TelegramLinkOpener {

    override val canOpenTelegram: Boolean = false

    override fun open(link: String): Boolean = runCatching {
        Desktop.getDesktop().browse(URI(link))
        true
    }.getOrDefault(false)
}

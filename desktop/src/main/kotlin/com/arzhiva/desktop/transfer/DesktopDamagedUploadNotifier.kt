package com.arzhiva.desktop.transfer

import com.arzhiva.core.transfer.DamagedUploadNotifier
import com.arzhiva.core.transfer.DamagedUploads

class DesktopDamagedUploadNotifier(
    private val damagedUploads: DamagedUploads
) : DamagedUploadNotifier {

    override fun report(fileName: String) = damagedUploads.add(fileName)
}

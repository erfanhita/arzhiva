package com.arzhiva.core.transfer

fun interface DamagedUploadNotifier {
    fun report(fileName: String)
}

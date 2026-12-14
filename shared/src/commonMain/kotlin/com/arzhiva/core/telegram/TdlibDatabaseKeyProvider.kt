package com.arzhiva.core.telegram

interface TdlibDatabaseKeyProvider {
    fun databaseKey(): ByteArray
}

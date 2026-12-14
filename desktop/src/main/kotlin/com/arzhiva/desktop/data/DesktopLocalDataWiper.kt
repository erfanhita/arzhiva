package com.arzhiva.desktop.data

import androidx.room.execSQL
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.data.local.database.TeleDriveDatabase
import com.arzhiva.domain.repository.LocalDataWiper
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DesktopLocalDataWiper(
    private val database: TeleDriveDatabase,
    private val storagePaths: AppStoragePaths
) : LocalDataWiper {

    override suspend fun wipe() = withContext(Dispatchers.IO) {
        runCatching { clearTables() }
        val files = storagePaths.filesDir
        for (name in WIPED_DIRS) {
            runCatching { File(files, name).deleteRecursively() }
        }
        runCatching { storagePaths.cacheDir.deleteRecursively() }
        Unit
    }

    private suspend fun clearTables() {
        database.useWriterConnection { connection ->
            connection.immediateTransaction {
                val tables = usePrepared(
                    "SELECT name FROM sqlite_master WHERE type = 'table' " +
                        "AND name NOT LIKE 'sqlite_%' AND name != 'room_master_table'"
                ) { statement ->
                    buildList { while (statement.step()) add(statement.getText(0)) }
                }
                execSQL("PRAGMA defer_foreign_keys = TRUE")
                tables.forEach { execSQL("DELETE FROM `$it`") }
            }
        }
    }

    private companion object {
        val WIPED_DIRS = listOf("tdlib", "keys", "datastore", "notes", "import")
    }
}

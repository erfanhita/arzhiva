package com.drdisagree.teledrive.core.media

import android.database.sqlite.SQLiteDatabase
import com.drdisagree.teledrive.core.files.ExtractedRichDocument
import com.drdisagree.teledrive.presentation.preview.PlatformSqliteInspector
import java.io.File

class AndroidSqliteInspector : PlatformSqliteInspector {
    override fun inspect(file: File): ExtractedRichDocument? = runCatching {
        if (!file.isFile || file.length() < 16L) return null
        val db = SQLiteDatabase.openDatabase(
            file.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        )
        db.use { sqlite ->
            val tables = mutableListOf<String>()
            val views = mutableListOf<String>()
            sqlite.rawQuery(
                "SELECT type, name FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' ORDER BY type, name LIMIT 200",
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val type = cursor.getString(0)
                    val name = cursor.getString(1)
                    if (type == "table") tables += name else if (type == "view") views += name
                }
            }
            val md = buildString {
                if (tables.isNotEmpty()) {
                    append("## Tables (${tables.size})\n\n")
                    tables.forEach { tbl ->
                        val count = runCatching {
                            sqlite.rawQuery(
                                "SELECT COUNT(*) FROM \"${tbl.replace("\"", "\"\"")}\"",
                                null
                            ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
                        }.getOrNull()
                        if (count != null) append("- `$tbl` — $count rows\n") else append("- `$tbl`\n")
                    }
                    append("\n")
                }
                if (views.isNotEmpty()) {
                    append("## Views (${views.size})\n\n")
                    views.forEach { v -> append("- `$v`\n") }
                }
            }.trim().ifBlank { "Empty SQLite database (no user tables yet)." }
            ExtractedRichDocument(
                title = file.name,
                markdown = md,
                metadata = listOf("Format" to "SQLite", "Tables" to tables.size.toString())
            )
        }
    }.getOrNull()
}

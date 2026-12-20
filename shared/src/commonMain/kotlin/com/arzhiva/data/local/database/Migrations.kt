package com.arzhiva.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.arzhiva.core.files.MimeTypes
import com.arzhiva.domain.model.FileCategory

val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """CREATE TABLE IF NOT EXISTS `media_downloads` (
                `id` TEXT NOT NULL,
                `url` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `uploader` TEXT,
                `thumbnailUrl` TEXT,
                `extractorName` TEXT NOT NULL,
                `sourceKind` TEXT NOT NULL,
                `formatId` TEXT NOT NULL,
                `formatLabel` TEXT NOT NULL,
                `outputExt` TEXT NOT NULL,
                `totalBytes` INTEGER NOT NULL,
                `downloadedBytes` INTEGER NOT NULL,
                `progressPercent` REAL NOT NULL,
                `speedBytesPerSecond` INTEGER NOT NULL,
                `etaSeconds` INTEGER,
                `status` TEXT NOT NULL,
                `localPath` TEXT,
                `destinationSourceId` TEXT,
                `destinationFolderPath` TEXT NOT NULL,
                `autoUploadToCloud` INTEGER NOT NULL,
                `uploadErrorMessage` TEXT,
                `errorMessage` TEXT,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `completedAt` INTEGER,
                PRIMARY KEY(`id`)
            )"""
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_media_downloads_status` ON `media_downloads` (`status`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_media_downloads_createdAt` ON `media_downloads` (`createdAt`)"
        )
    }
}

val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE `transfers` ADD COLUMN `deleteAfterUpload` INTEGER NOT NULL DEFAULT 0"
        )
    }
}

val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `latitude` REAL")
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `longitude` REAL")
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `cameraModel` TEXT")
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `sourceId` TEXT")
        connection.execSQL(
            "UPDATE `files` SET `sourceId` = 'tg:' || `chatId` WHERE `chatId` IS NOT NULL"
        )

        connection.execSQL(
            """CREATE TABLE IF NOT EXISTS `storage_sources` (
                `id` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `displayName` TEXT NOT NULL,
                `rootPath` TEXT,
                `endpoint` TEXT,
                `credentialsKey` TEXT,
                `legacyChatId` INTEGER,
                `isEnabled` INTEGER NOT NULL,
                `isDefault` INTEGER NOT NULL,
                `lastIndexedAt` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )"""
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_storage_sources_type` ON `storage_sources` (`type`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_storage_sources_legacyChatId` ON `storage_sources` (`legacyChatId`)"
        )
        connection.execSQL(
            """INSERT OR IGNORE INTO `storage_sources` (
                `id`, `type`, `displayName`, `rootPath`, `endpoint`, `credentialsKey`,
                `legacyChatId`, `isEnabled`, `isDefault`, `lastIndexedAt`, `createdAt`
            )
            SELECT 'tg:' || `chatId`, 'TELEGRAM', `title`, NULL, NULL, NULL,
                   `chatId`, 1, 0, `lastOpenedAt`, `addedAt`
            FROM `storage_channels`"""
        )

        connection.execSQL(
            """CREATE TABLE IF NOT EXISTS `content_objects` (
                `contentId` TEXT NOT NULL,
                `sha256` TEXT,
                `sizeBytes` INTEGER NOT NULL,
                `mimeType` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `width` INTEGER,
                `height` INTEGER,
                `durationMs` INTEGER,
                `capturedAt` INTEGER,
                `latitude` REAL,
                `longitude` REAL,
                `cameraModel` TEXT,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`contentId`)
            )"""
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_content_objects_sha256` ON `content_objects` (`sha256`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_content_objects_category` ON `content_objects` (`category`)"
        )

        connection.execSQL(
            """CREATE TABLE IF NOT EXISTS `file_locations` (
                `locationId` TEXT NOT NULL,
                `contentId` TEXT NOT NULL,
                `sourceId` TEXT NOT NULL,
                `containerId` TEXT NOT NULL,
                `remoteObjectId` TEXT NOT NULL,
                `relativePath` TEXT,
                `displayName` TEXT NOT NULL,
                `isEncrypted` INTEGER NOT NULL,
                `partCount` INTEGER NOT NULL,
                `verifiedAt` INTEGER,
                `syncStatus` TEXT NOT NULL,
                `modifiedAt` INTEGER NOT NULL,
                PRIMARY KEY(`locationId`)
            )"""
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_file_locations_contentId` ON `file_locations` (`contentId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_file_locations_sourceId` ON `file_locations` (`sourceId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_file_locations_sourceId_remoteObjectId` ON `file_locations` (`sourceId`, `remoteObjectId`)"
        )

        connection.execSQL(
            """CREATE TABLE IF NOT EXISTS `file_versions` (
                `versionId` TEXT NOT NULL,
                `fileId` TEXT NOT NULL,
                `sourceId` TEXT NOT NULL,
                `remoteObjectId` TEXT NOT NULL,
                `versionNumber` INTEGER NOT NULL,
                `sizeBytes` INTEGER NOT NULL,
                `sha256` TEXT,
                `retentionTag` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`versionId`)
            )"""
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_file_versions_fileId` ON `file_versions` (`fileId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_file_versions_sourceId` ON `file_versions` (`sourceId`)"
        )

        connection.execSQL(
            """CREATE TABLE IF NOT EXISTS `tags` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )"""
        )
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)"
        )

        connection.execSQL(
            """CREATE TABLE IF NOT EXISTS `file_tags` (
                `fileId` TEXT NOT NULL,
                `tagId` TEXT NOT NULL,
                PRIMARY KEY(`fileId`, `tagId`)
            )"""
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_file_tags_tagId` ON `file_tags` (`tagId`)"
        )

        connection.execSQL(
            """CREATE VIRTUAL TABLE IF NOT EXISTS `unified_search_fts` USING FTS4(
                `entryId` TEXT NOT NULL,
                `sourceId` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `relativePath` TEXT NOT NULL,
                `tagsText` TEXT NOT NULL,
                `noteText` TEXT NOT NULL
            )"""
        )
    }
}

val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(connection: SQLiteConnection) {
        MimeTypes.byExtension.forEach { (extension, mimeType) ->
            connection.execSQL(
                "UPDATE `files` SET `mimeType` = '$mimeType', " +
                        "`category` = '${FileCategory.fromMimeType(mimeType).name}' " +
                        "WHERE `mimeType` IN ('${MimeTypes.GENERIC}', " +
                        "'application/x-troff-msvideo') " +
                        "AND LOWER(`name`) LIKE '%.$extension'"
            )
        }
    }
}

val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE `storage_channels` ADD COLUMN `pausedBackupFolders` TEXT NOT NULL DEFAULT ''"
        )
    }
}

val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `remoteBase` TEXT")
    }
}

val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `manifestExtra` TEXT")
        connection.execSQL("ALTER TABLE `folders` ADD COLUMN `extra` TEXT")
    }
}

val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `backup_records` ADD COLUMN `chatId` INTEGER")
        connection.execSQL(
            "UPDATE `backup_records` SET `chatId` = " +
                    "(SELECT `chatId` FROM `files` WHERE `files`.`id` = `backup_records`.`fileId`)"
        )
        connection.execSQL("DROP INDEX IF EXISTS `index_backup_records_sourcePath`")
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_backup_records_sourcePath_chatId` " +
                    "ON `backup_records` (`sourcePath`, `chatId`)"
        )
    }
}

/**
 * Rebuilds the tables since SQLite has RENAME COLUMN only from 3.25 (API 30). Room turns
 * foreign keys on after migrating, so dropping the old tables cascades nothing.
 */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `folders_new` (`id` TEXT NOT NULL, `chatId` " +
                    "INTEGER, `parentId` TEXT, `name` TEXT NOT NULL, `isHidden` INTEGER NOT " +
                    "NULL, `isArchived` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, " +
                    "`isAvailableOffline` INTEGER NOT NULL, `trashedAt` INTEGER, " +
                    "`preTrashParentId` TEXT, `pendingPublish` INTEGER NOT NULL, `createdAt` " +
                    "INTEGER NOT NULL, `modifiedAt` INTEGER NOT NULL, `changedAt` INTEGER NOT " +
                    "NULL, PRIMARY KEY(`id`), FOREIGN KEY(`parentId`) REFERENCES " +
                    "`folders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        connection.execSQL(
            "INSERT INTO `folders_new` (`id`, `chatId`, `parentId`, `name`, " +
                    "`isHidden`, `isArchived`, `isFavorite`, `isAvailableOffline`, " +
                    "`trashedAt`, `preTrashParentId`, `pendingPublish`, `createdAt`, " +
                    "`modifiedAt`, `changedAt`) SELECT `id`, `chatId`, `parentId`, `name`, " +
                    "`isHidden`, `isArchived`, `isFavorite`, `isPinned`, `trashedAt`, " +
                    "`preTrashParentId`, `pendingPublish`, `createdAt`, `modifiedAt`, " +
                    "`changedAt` FROM `folders`"
        )
        connection.execSQL("DROP TABLE `folders`")
        connection.execSQL("ALTER TABLE `folders_new` RENAME TO `folders`")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_folders_parentId` ON `folders` " +
                    "(`parentId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_folders_name` ON `folders` (`name`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_folders_chatId` ON `folders` " +
                    "(`chatId`)"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `files_new` (`id` TEXT NOT NULL, `folderId` " +
                    "TEXT, `name` TEXT NOT NULL, `sizeBytes` INTEGER NOT NULL, `mimeType` " +
                    "TEXT NOT NULL, `category` TEXT NOT NULL, `localPath` TEXT, `contentHash` " +
                    "TEXT, `chatId` INTEGER, `messageId` INTEGER, `remoteFileId` TEXT, " +
                    "`remoteUniqueId` TEXT, `backupState` TEXT NOT NULL, `isHidden` INTEGER " +
                    "NOT NULL, `isArchived` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, " +
                    "`isAvailableOffline` INTEGER NOT NULL, `isEncrypted` INTEGER NOT NULL, " +
                    "`width` INTEGER, `height` INTEGER, `durationMs` INTEGER, `trashedAt` " +
                    "INTEGER, `preTrashFolderId` TEXT, `pendingPublish` INTEGER NOT NULL, " +
                    "`partCount` INTEGER NOT NULL, `iconFileId` TEXT, `createdAt` INTEGER NOT " +
                    "NULL, `modifiedAt` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY " +
                    "KEY(`id`), FOREIGN KEY(`folderId`) REFERENCES `folders`(`id`) ON UPDATE " +
                    "NO ACTION ON DELETE SET NULL )"
        )
        connection.execSQL(
            "INSERT INTO `files_new` (`id`, `folderId`, `name`, `sizeBytes`, " +
                    "`mimeType`, `category`, `localPath`, `contentHash`, `chatId`, " +
                    "`messageId`, `remoteFileId`, `remoteUniqueId`, `backupState`, " +
                    "`isHidden`, `isArchived`, `isFavorite`, `isAvailableOffline`, " +
                    "`isEncrypted`, `width`, `height`, `durationMs`, `trashedAt`, " +
                    "`preTrashFolderId`, `pendingPublish`, `partCount`, `iconFileId`, " +
                    "`createdAt`, `modifiedAt`, `addedAt`) SELECT `id`, `folderId`, `name`, " +
                    "`sizeBytes`, `mimeType`, `category`, `localPath`, `contentHash`, " +
                    "`chatId`, `messageId`, `remoteFileId`, `remoteUniqueId`, `backupState`, " +
                    "`isHidden`, `isArchived`, `isFavorite`, `isPinned`, `isEncrypted`, " +
                    "`width`, `height`, `durationMs`, `trashedAt`, `preTrashFolderId`, " +
                    "`pendingPublish`, `partCount`, `iconFileId`, `createdAt`, `modifiedAt`, " +
                    "`addedAt` FROM `files`"
        )
        connection.execSQL("DROP TABLE `files`")
        connection.execSQL("ALTER TABLE `files_new` RENAME TO `files`")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_folderId` ON `files` " +
                    "(`folderId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_name` ON `files` (`name`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_category` ON `files` " +
                    "(`category`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_backupState` ON `files` " +
                    "(`backupState`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_trashedAt` ON `files` " +
                    "(`trashedAt`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_remoteUniqueId` ON `files` " +
                    "(`remoteUniqueId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_localPath` ON `files` " +
                    "(`localPath`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_contentHash` ON `files` " +
                    "(`contentHash`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_pendingPublish` ON `files` " +
                    "(`pendingPublish`)"
        )
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `folder_tombstones` (`id` TEXT NOT NULL, " +
                    "`chatId` INTEGER, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

/** modifiedAt only moves on a rename or a move, so it cannot order flag and trash changes. */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE folders ADD COLUMN changedAt INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("UPDATE folders SET changedAt = modifiedAt")
    }
}

val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE files ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE folders ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE files ADD COLUMN iconFileId TEXT")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS proxies (" +
                    "id TEXT NOT NULL PRIMARY KEY, " +
                    "label TEXT NOT NULL, " +
                    "type TEXT NOT NULL, " +
                    "host TEXT NOT NULL, " +
                    "port INTEGER NOT NULL, " +
                    "username TEXT, " +
                    "password TEXT, " +
                    "secret TEXT, " +
                    "addedAt INTEGER NOT NULL)"
        )
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE transfers ADD COLUMN stage TEXT")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS file_parts (" +
                    "fileId TEXT NOT NULL, " +
                    "partIndex INTEGER NOT NULL, " +
                    "chatId INTEGER, " +
                    "messageId INTEGER, " +
                    "remoteFileId TEXT, " +
                    "remoteUniqueId TEXT, " +
                    "plainOffset INTEGER NOT NULL, " +
                    "plainSize INTEGER NOT NULL, " +
                    "storedSize INTEGER NOT NULL, " +
                    "uploadedAt INTEGER NOT NULL, " +
                    "PRIMARY KEY(fileId, partIndex))"
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS index_file_parts_fileId ON file_parts(fileId)")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS index_file_parts_remoteUniqueId " +
                    "ON file_parts(remoteUniqueId)"
        )
        connection.execSQL("ALTER TABLE files ADD COLUMN partCount INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS pending_deletes (" +
                    "chatId INTEGER NOT NULL, " +
                    "messageId INTEGER NOT NULL, " +
                    "fileId TEXT NOT NULL, " +
                    "PRIMARY KEY(chatId, messageId))"
        )
    }
}

/** Rows start clean: the captions and folder document already describe what is in Telegram. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE files ADD COLUMN pendingPublish INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE folders ADD COLUMN pendingPublish INTEGER NOT NULL DEFAULT 0")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS index_files_pendingPublish " +
                    "ON files(pendingPublish)"
        )
    }
}

/**
 * Existing rows get no owner and are adopted by the first channel that opens, keeping a wiped index
 * in step.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE storage_channels " +
                    "ADD COLUMN defaultsSeeded INTEGER NOT NULL DEFAULT 0"
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE storage_channels " +
                    "ADD COLUMN remoteFileCount INTEGER NOT NULL DEFAULT 0"
        )
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE folders ADD COLUMN chatId INTEGER")
        connection.execSQL("CREATE INDEX IF NOT EXISTS index_folders_chatId ON folders(chatId)")

        connection.execSQL("ALTER TABLE exclusions ADD COLUMN chatId INTEGER")
        connection.execSQL("DROP INDEX IF EXISTS index_exclusions_type_value")
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_exclusions_chatId_type_value " +
                    "ON exclusions(chatId, type, value)"
        )

        connection.execSQL(
            """CREATE TABLE IF NOT EXISTS storage_channels (
                   chatId INTEGER NOT NULL PRIMARY KEY,
                   title TEXT NOT NULL,
                   backupFolders TEXT NOT NULL DEFAULT '',
                   photoPath TEXT,
                   defaultsSeeded INTEGER NOT NULL DEFAULT 0,
                   remoteFileCount INTEGER NOT NULL DEFAULT 0,
                   addedAt INTEGER NOT NULL,
                   lastOpenedAt INTEGER NOT NULL
               )"""
        )
    }
}

val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `media_downloads` ADD COLUMN `canonicalUrl` TEXT NOT NULL DEFAULT ''")
        connection.execSQL("UPDATE `media_downloads` SET `canonicalUrl` = `url` WHERE `canonicalUrl` = ''")
        connection.execSQL("ALTER TABLE `media_downloads` ADD COLUMN `connectionCount` INTEGER NOT NULL DEFAULT 8")
        connection.execSQL("ALTER TABLE `media_downloads` ADD COLUMN `activeConnections` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `media_downloads` ADD COLUMN `segmentsJson` TEXT")
        connection.execSQL("ALTER TABLE `media_downloads` ADD COLUMN `etag` TEXT")
        connection.execSQL("ALTER TABLE `media_downloads` ADD COLUMN `actualSha256` TEXT")
        connection.execSQL("ALTER TABLE `media_downloads` ADD COLUMN `replaceExisting` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_media_downloads_canonicalUrl` ON `media_downloads` (`canonicalUrl`)"
        )
    }
}

val ALL_MIGRATIONS: Array<Migration> = arrayOf(
    MIGRATION_1_2,
    MIGRATION_2_3,
    MIGRATION_3_4,
    MIGRATION_4_5,
    MIGRATION_5_6,
    MIGRATION_6_7,
    MIGRATION_7_8,
    MIGRATION_8_9,
    MIGRATION_9_10,
    MIGRATION_10_11,
    MIGRATION_11_12,
    MIGRATION_12_13,
    MIGRATION_13_14,
    MIGRATION_14_15,
    MIGRATION_15_16,
    MIGRATION_16_17,
    MIGRATION_17_18,
    MIGRATION_18_19,
    MIGRATION_19_20,
    MIGRATION_20_21,
    MIGRATION_21_22,
    MIGRATION_22_23
)

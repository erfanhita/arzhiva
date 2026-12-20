package com.arzhiva.data.local.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import com.arzhiva.data.local.dao.BackupDao
import com.arzhiva.data.local.dao.CacheDao
import com.arzhiva.data.local.dao.ContentLocationDao
import com.arzhiva.data.local.dao.ExclusionDao
import com.arzhiva.data.local.dao.FileDao
import com.arzhiva.data.local.dao.FilePartDao
import com.arzhiva.data.local.dao.FileVersionDao
import com.arzhiva.data.local.dao.ProxyDao
import com.arzhiva.data.local.dao.FolderDao
import com.arzhiva.data.local.dao.FolderTombstoneDao
import com.arzhiva.data.local.dao.MediaDownloadDao
import com.arzhiva.data.local.dao.PendingDeleteDao
import com.arzhiva.data.local.dao.StorageChannelDao
import com.arzhiva.data.local.dao.StorageSourceDao
import com.arzhiva.data.local.dao.TagDao
import com.arzhiva.data.local.dao.ThumbnailDao
import com.arzhiva.data.local.dao.TransferDao
import com.arzhiva.data.local.dao.UnifiedSearchFtsDao
import com.arzhiva.data.local.entity.BackupRecordEntity
import com.arzhiva.data.local.entity.BackupSessionEntity
import com.arzhiva.data.local.entity.CacheEntryEntity
import com.arzhiva.data.local.entity.ContentObjectEntity
import com.arzhiva.data.local.entity.ExclusionEntity
import com.arzhiva.data.local.entity.FileEntity
import com.arzhiva.data.local.entity.FileLocationEntity
import com.arzhiva.data.local.entity.FilePartEntity
import com.arzhiva.data.local.entity.FileTagEntity
import com.arzhiva.data.local.entity.FileVersionEntity
import com.arzhiva.data.local.entity.ProxyEntity
import com.arzhiva.data.local.entity.FolderEntity
import com.arzhiva.data.local.entity.FolderTombstoneEntity
import com.arzhiva.data.local.entity.MediaDownloadEntity
import com.arzhiva.data.local.entity.PendingDeleteEntity
import com.arzhiva.data.local.entity.StorageChannelEntity
import com.arzhiva.data.local.entity.StorageSourceEntity
import com.arzhiva.data.local.entity.TagEntity
import com.arzhiva.data.local.entity.ThumbnailEntity
import com.arzhiva.data.local.entity.TransferEntity
import com.arzhiva.data.local.entity.UnifiedSearchFtsEntity

@Database(
    entities = [
        FileEntity::class,
        FolderEntity::class,
        TransferEntity::class,
        BackupSessionEntity::class,
        BackupRecordEntity::class,
        ExclusionEntity::class,
        ThumbnailEntity::class,
        CacheEntryEntity::class,
        StorageChannelEntity::class,
        PendingDeleteEntity::class,
        FilePartEntity::class,
        ProxyEntity::class,
        FolderTombstoneEntity::class,
        StorageSourceEntity::class,
        ContentObjectEntity::class,
        FileLocationEntity::class,
        FileVersionEntity::class,
        TagEntity::class,
        FileTagEntity::class,
        UnifiedSearchFtsEntity::class,
        MediaDownloadEntity::class
    ],
    version = 23,
    exportSchema = true
)
@ConstructedBy(TeleDriveDatabaseConstructor::class)
abstract class TeleDriveDatabase : RoomDatabase() {
    abstract fun fileDao(): FileDao
    abstract fun folderDao(): FolderDao
    abstract fun transferDao(): TransferDao
    abstract fun backupDao(): BackupDao
    abstract fun exclusionDao(): ExclusionDao
    abstract fun thumbnailDao(): ThumbnailDao
    abstract fun cacheDao(): CacheDao
    abstract fun storageChannelDao(): StorageChannelDao
    abstract fun pendingDeleteDao(): PendingDeleteDao
    abstract fun filePartDao(): FilePartDao
    abstract fun proxyDao(): ProxyDao
    abstract fun folderTombstoneDao(): FolderTombstoneDao
    abstract fun storageSourceDao(): StorageSourceDao
    abstract fun contentLocationDao(): ContentLocationDao
    abstract fun fileVersionDao(): FileVersionDao
    abstract fun tagDao(): TagDao
    abstract fun unifiedSearchFtsDao(): UnifiedSearchFtsDao
    abstract fun mediaDownloadDao(): MediaDownloadDao

    companion object {
        const val NAME = "teledrive.db"
    }
}

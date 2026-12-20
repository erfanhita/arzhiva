package com.arzhiva.desktop.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.arzhiva.core.crypto.CredentialCipher
import com.arzhiva.core.crypto.FileWrappedKeyRepository
import com.arzhiva.core.crypto.KeyBackupCodec
import com.arzhiva.core.crypto.PassphraseKdf
import com.arzhiva.core.crypto.SecureFileDeleter
import com.arzhiva.core.crypto.StreamCrypto
import com.arzhiva.core.crypto.TdlibDatabaseKeyProviderImpl
import com.arzhiva.core.crypto.WrappedKeyRepository
import com.arzhiva.core.dispatchers.DefaultDispatcherProvider
import com.arzhiva.core.dispatchers.DispatcherProvider
import com.arzhiva.core.files.AppStoragePaths
import com.arzhiva.core.files.DownloadWriter
import com.arzhiva.core.files.FileImporter
import com.arzhiva.core.files.LocalCopyDeleter
import com.arzhiva.core.files.PendingShare
import com.arzhiva.core.files.SpaceCleanupScheduler
import com.arzhiva.core.media.ChannelPhotoPreparer
import com.arzhiva.core.media.MediaMetadataExtractor
import com.arzhiva.core.media.ThumbnailMemoryCache
import com.arzhiva.core.media.ThumbnailStore
import com.arzhiva.core.network.NetworkMonitor
import com.arzhiva.presentation.permissions.PermissionChecker
import com.arzhiva.core.power.PowerMonitor
import com.arzhiva.core.proxy.ProxyProbe
import com.arzhiva.core.publish.PublishOutboxDrainer
import com.arzhiva.core.publish.PublishScheduler
import com.arzhiva.core.security.AppLockManager
import com.arzhiva.core.telegram.DesktopTelegramClient
import com.arzhiva.core.telegram.TdlibDatabaseKeyProvider
import com.arzhiva.core.telegram.TelegramClient
import com.arzhiva.core.telegram.TelegramEnvCredentialsProvider
import com.arzhiva.core.telegram.TelegramPacer
import com.arzhiva.core.transfer.BackupResumeScheduler
import com.arzhiva.core.transfer.BackupSessionTracker
import com.arzhiva.core.transfer.CountingBackupSessionTracker
import com.arzhiva.core.transfer.DamagedUploadNotifier
import com.arzhiva.core.transfer.MaintenanceScheduler
import com.arzhiva.core.transfer.TransferErrorMessages
import com.arzhiva.core.transfer.TransferScheduler
import com.arzhiva.core.update.AnnouncementChecker
import com.arzhiva.core.update.UpdateChecker
import com.arzhiva.data.local.database.ALL_MIGRATIONS
import com.arzhiva.data.local.database.TeleDriveDatabase
import com.arzhiva.di.sharedModules
import com.arzhiva.desktop.BuildInfo
import com.arzhiva.desktop.DesktopPlatformCapabilities
import com.arzhiva.desktop.crypto.DpapiCredentialCipher
import com.arzhiva.desktop.crypto.LocalKeyCredentialCipher
import com.arzhiva.desktop.data.DesktopLocalDataWiper
import com.arzhiva.desktop.downloader.DesktopMediaDownloadScheduler
import com.arzhiva.desktop.downloader.DesktopMediaDownloaderEngine
import com.arzhiva.desktop.files.DesktopDownloadWriter
import com.arzhiva.desktop.files.DesktopFileImporter
import com.arzhiva.desktop.files.DesktopLocalCopyDeleter
import com.arzhiva.desktop.files.DesktopLocalFileSystemBridge
import com.arzhiva.desktop.files.DesktopPendingShare
import com.arzhiva.desktop.files.DesktopSpaceCleanupScheduler
import com.arzhiva.desktop.files.DesktopStandardFolderPaths
import com.arzhiva.desktop.files.DesktopStoragePaths
import com.arzhiva.desktop.media.DesktopChannelPhotoPreparer
import com.arzhiva.desktop.media.DesktopImageTranscoder
import com.arzhiva.desktop.media.DesktopMediaMetadataExtractor
import com.arzhiva.desktop.media.DesktopPdfRenderer
import com.arzhiva.desktop.media.DesktopSqliteInspector
import com.arzhiva.desktop.media.DesktopThumbnailStore
import com.arzhiva.desktop.media.DesktopVideoThumbnailer
import com.arzhiva.desktop.media.ExternalMediaPlayer
import com.arzhiva.desktop.media.MediaStreamServer
import com.arzhiva.desktop.media.NoopThumbnailMemoryCache
import com.arzhiva.desktop.network.DesktopNetworkMonitor
import com.arzhiva.desktop.permissions.DesktopPermissionChecker
import com.arzhiva.desktop.power.DesktopPowerMonitor
import com.arzhiva.desktop.publish.DesktopPublishScheduler
import com.arzhiva.desktop.startup.DesktopAutoStart
import com.arzhiva.desktop.transfer.DesktopBackupResumeScheduler
import com.arzhiva.desktop.transfer.DesktopDamagedUploadNotifier
import com.arzhiva.desktop.transfer.DesktopFolderWatcher
import com.arzhiva.desktop.transfer.DesktopMaintenanceScheduler
import com.arzhiva.desktop.transfer.DesktopTransferErrorMessages
import com.arzhiva.desktop.transfer.DesktopTransferScheduler
import com.arzhiva.desktop.tray.DesktopBackgroundPolicy
import com.arzhiva.desktop.telegram.DesktopEnvCredentialsProvider
import com.arzhiva.domain.downloader.MediaDownloadScheduler
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import com.arzhiva.domain.repository.LocalDataWiper
import com.arzhiva.domain.storage.GoogleDriveOAuthClientConfig
import com.arzhiva.presentation.di.sharedUiModule
import com.arzhiva.presentation.platform.system.PlatformCapabilities
import com.arzhiva.presentation.platform.system.StandardFolderPaths
import com.arzhiva.presentation.preview.PlatformImageTranscoder
import com.arzhiva.presentation.preview.PlatformPdfRenderer
import com.arzhiva.presentation.preview.PlatformSqliteInspector
import com.arzhiva.presentation.preview.PlatformVideoThumbnailer
import com.arzhiva.providers.local.LocalFileSystemBridge
import java.io.File
import kotlinx.coroutines.Dispatchers
import okio.Path.Companion.toOkioPath
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val desktopModule = module {
    includes(sharedModules + sharedUiModule)

    singleOf(::DesktopStoragePaths) bind AppStoragePaths::class
    single<LocalFileSystemBridge> { DesktopLocalFileSystemBridge(get()) }
    single<CredentialCipher> {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        if (os.contains("win")) DpapiCredentialCipher() else LocalKeyCredentialCipher(get())
    }
    singleOf(::FileWrappedKeyRepository) bind WrappedKeyRepository::class
    singleOf(::TdlibDatabaseKeyProviderImpl) bind TdlibDatabaseKeyProvider::class
    singleOf(::DefaultDispatcherProvider) bind DispatcherProvider::class
    singleOf(::StreamCrypto)
    singleOf(::SecureFileDeleter)
    singleOf(::PassphraseKdf)
    singleOf(::KeyBackupCodec)
    singleOf(::TelegramPacer)
    singleOf(::ProxyProbe)
    singleOf(::AppLockManager)
    single {
        UpdateChecker(
            currentVersion = BuildInfo.VERSION,
            currentVersionCode = BuildInfo.VERSION_CODE
        )
    }
    single {
        AnnouncementChecker(
            currentVersion = BuildInfo.VERSION,
            storeChannel = "desktop"
        )
    }
    singleOf(::DesktopPermissionChecker) bind PermissionChecker::class
    singleOf(::DesktopStandardFolderPaths) bind StandardFolderPaths::class
    singleOf(::DesktopPlatformCapabilities) bind PlatformCapabilities::class
    singleOf(::PublishOutboxDrainer)
    singleOf(::DesktopNetworkMonitor) bind NetworkMonitor::class
    singleOf(::DesktopPowerMonitor) bind PowerMonitor::class
    singleOf(::DesktopTransferErrorMessages) bind TransferErrorMessages::class
    singleOf(::DesktopDamagedUploadNotifier) bind DamagedUploadNotifier::class
    singleOf(::DesktopDownloadWriter) bind DownloadWriter::class
    singleOf(::MediaStreamServer)
    singleOf(::ExternalMediaPlayer)
    singleOf(::DesktopFileImporter) bind FileImporter::class
    singleOf(::DesktopPendingShare) bind PendingShare::class
    singleOf(::DesktopLocalCopyDeleter) bind LocalCopyDeleter::class
    singleOf(::DesktopSpaceCleanupScheduler) bind SpaceCleanupScheduler::class
    singleOf(::DesktopMediaMetadataExtractor) bind MediaMetadataExtractor::class
    singleOf(::DesktopImageTranscoder) bind PlatformImageTranscoder::class
    singleOf(::DesktopPdfRenderer) bind PlatformPdfRenderer::class
    singleOf(::DesktopSqliteInspector) bind PlatformSqliteInspector::class
    singleOf(::DesktopVideoThumbnailer) bind PlatformVideoThumbnailer::class
    singleOf(::DesktopThumbnailStore) bind ThumbnailStore::class
    singleOf(::DesktopChannelPhotoPreparer) bind ChannelPhotoPreparer::class
    singleOf(::NoopThumbnailMemoryCache) bind ThumbnailMemoryCache::class
    singleOf(::CountingBackupSessionTracker) bind BackupSessionTracker::class
    singleOf(::DesktopTransferScheduler) bind TransferScheduler::class
    singleOf(::DesktopBackupResumeScheduler) bind BackupResumeScheduler::class
    singleOf(::DesktopMaintenanceScheduler) bind MaintenanceScheduler::class
    singleOf(::DesktopFolderWatcher)
    singleOf(::DesktopAutoStart)
    singleOf(::DesktopBackgroundPolicy)
    singleOf(::DesktopLocalDataWiper) bind LocalDataWiper::class
    singleOf(::DesktopPublishScheduler) bind PublishScheduler::class
    singleOf(::DesktopMediaDownloaderEngine) bind MediaDownloaderEngine::class
    singleOf(::DesktopMediaDownloadScheduler) bind MediaDownloadScheduler::class
    single<TelegramEnvCredentialsProvider> { TelegramEnvCredentialsProvider.Empty }
    single<GoogleDriveOAuthClientConfig> {
        DesktopEnvCredentialsProvider(get()).loadGoogleDriveClientConfig()
    }
    single<TelegramClient> {
        DesktopTelegramClient(get(), get(), get(), BuildInfo.VERSION)
    }
    single<DataStore<Preferences>> {
        val storagePaths = get<AppStoragePaths>()
        PreferenceDataStoreFactory.createWithPath {
            File(File(storagePaths.filesDir, "datastore"), "settings.preferences_pb")
                .apply { parentFile?.mkdirs() }
                .toOkioPath()
        }
    }
    single<TeleDriveDatabase> {
        val storagePaths = get<AppStoragePaths>()
        Room.databaseBuilder<TeleDriveDatabase>(
            name = File(storagePaths.filesDir, "teledrive.db").absolutePath
        )
            .addMigrations(*ALL_MIGRATIONS)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    }
}

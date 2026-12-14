package com.drdisagree.teledrive.desktop.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.crypto.CredentialCipher
import com.drdisagree.teledrive.core.crypto.FileWrappedKeyRepository
import com.drdisagree.teledrive.core.crypto.KeyBackupCodec
import com.drdisagree.teledrive.core.crypto.PassphraseKdf
import com.drdisagree.teledrive.core.crypto.SecureFileDeleter
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.TdlibDatabaseKeyProviderImpl
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.dispatchers.DefaultDispatcherProvider
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.DownloadWriter
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.LocalCopyDeleter
import com.drdisagree.teledrive.core.files.PendingShare
import com.drdisagree.teledrive.core.files.SpaceCleanupScheduler
import com.drdisagree.teledrive.core.media.ChannelPhotoPreparer
import com.drdisagree.teledrive.core.media.MediaMetadataExtractor
import com.drdisagree.teledrive.core.media.ThumbnailMemoryCache
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.network.NetworkMonitor
import com.drdisagree.teledrive.presentation.permissions.PermissionChecker
import com.drdisagree.teledrive.core.power.PowerMonitor
import com.drdisagree.teledrive.core.proxy.ProxyProbe
import com.drdisagree.teledrive.core.publish.PublishOutboxDrainer
import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.core.security.AppLockManager
import com.drdisagree.teledrive.core.telegram.DesktopTelegramClient
import com.drdisagree.teledrive.core.telegram.TdlibDatabaseKeyProvider
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramEnvCredentialsProvider
import com.drdisagree.teledrive.core.telegram.TelegramPacer
import com.drdisagree.teledrive.core.transfer.BackupResumeScheduler
import com.drdisagree.teledrive.core.transfer.BackupSessionTracker
import com.drdisagree.teledrive.core.transfer.CountingBackupSessionTracker
import com.drdisagree.teledrive.core.transfer.DamagedUploadNotifier
import com.drdisagree.teledrive.core.transfer.MaintenanceScheduler
import com.drdisagree.teledrive.core.transfer.TransferErrorMessages
import com.drdisagree.teledrive.core.transfer.TransferScheduler
import com.drdisagree.teledrive.core.update.UpdateChecker
import com.drdisagree.teledrive.data.local.database.ALL_MIGRATIONS
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.di.sharedModules
import com.drdisagree.teledrive.desktop.BuildInfo
import com.drdisagree.teledrive.desktop.DesktopPlatformCapabilities
import com.drdisagree.teledrive.desktop.crypto.DpapiCredentialCipher
import com.drdisagree.teledrive.desktop.crypto.LocalKeyCredentialCipher
import com.drdisagree.teledrive.desktop.data.DesktopLocalDataWiper
import com.drdisagree.teledrive.desktop.files.DesktopDownloadWriter
import com.drdisagree.teledrive.desktop.files.DesktopFileImporter
import com.drdisagree.teledrive.desktop.files.DesktopLocalCopyDeleter
import com.drdisagree.teledrive.desktop.files.DesktopLocalFileSystemBridge
import com.drdisagree.teledrive.desktop.files.DesktopPendingShare
import com.drdisagree.teledrive.desktop.files.DesktopSpaceCleanupScheduler
import com.drdisagree.teledrive.desktop.files.DesktopStandardFolderPaths
import com.drdisagree.teledrive.desktop.files.DesktopStoragePaths
import com.drdisagree.teledrive.desktop.media.DesktopChannelPhotoPreparer
import com.drdisagree.teledrive.desktop.media.DesktopImageTranscoder
import com.drdisagree.teledrive.desktop.media.DesktopMediaMetadataExtractor
import com.drdisagree.teledrive.desktop.media.DesktopPdfRenderer
import com.drdisagree.teledrive.desktop.media.DesktopSqliteInspector
import com.drdisagree.teledrive.desktop.media.DesktopThumbnailStore
import com.drdisagree.teledrive.desktop.media.DesktopVideoThumbnailer
import com.drdisagree.teledrive.desktop.media.ExternalMediaPlayer
import com.drdisagree.teledrive.desktop.media.MediaStreamServer
import com.drdisagree.teledrive.desktop.media.NoopThumbnailMemoryCache
import com.drdisagree.teledrive.desktop.network.DesktopNetworkMonitor
import com.drdisagree.teledrive.desktop.permissions.DesktopPermissionChecker
import com.drdisagree.teledrive.desktop.power.DesktopPowerMonitor
import com.drdisagree.teledrive.desktop.publish.DesktopPublishScheduler
import com.drdisagree.teledrive.desktop.startup.DesktopAutoStart
import com.drdisagree.teledrive.desktop.transfer.DesktopBackupResumeScheduler
import com.drdisagree.teledrive.desktop.transfer.DesktopDamagedUploadNotifier
import com.drdisagree.teledrive.desktop.transfer.DesktopFolderWatcher
import com.drdisagree.teledrive.desktop.transfer.DesktopMaintenanceScheduler
import com.drdisagree.teledrive.desktop.transfer.DesktopTransferErrorMessages
import com.drdisagree.teledrive.desktop.transfer.DesktopTransferScheduler
import com.drdisagree.teledrive.desktop.tray.DesktopBackgroundPolicy
import com.drdisagree.teledrive.desktop.webdav.DesktopLocalWebDavServer
import com.drdisagree.teledrive.domain.repository.LocalDataWiper
import com.drdisagree.teledrive.domain.webdav.LocalWebDavController
import com.drdisagree.teledrive.presentation.di.sharedUiModule
import com.drdisagree.teledrive.presentation.platform.system.PlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.system.StandardFolderPaths
import com.drdisagree.teledrive.presentation.preview.PlatformImageTranscoder
import com.drdisagree.teledrive.presentation.preview.PlatformPdfRenderer
import com.drdisagree.teledrive.presentation.preview.PlatformSqliteInspector
import com.drdisagree.teledrive.presentation.preview.PlatformVideoThumbnailer
import com.drdisagree.teledrive.providers.local.LocalFileSystemBridge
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
    single { UpdateChecker(BuildInfo.VERSION) }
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
    single<TelegramEnvCredentialsProvider> { TelegramEnvCredentialsProvider.Empty }
    singleOf(::DesktopLocalWebDavServer) bind LocalWebDavController::class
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

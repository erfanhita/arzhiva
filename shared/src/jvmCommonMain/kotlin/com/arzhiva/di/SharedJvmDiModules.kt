package com.arzhiva.di

import com.arzhiva.core.downloader.DirectHttpDownloadEngine
import com.arzhiva.core.downloader.MediaDownloadCoordinator
import com.arzhiva.core.files.NoteStore
import com.arzhiva.core.files.StorageInspector
import com.arzhiva.core.localsend.JvmLocalLanNetworkBinding
import com.arzhiva.core.localsend.LocalLanNetworkBinding
import com.arzhiva.core.localsend.LocalSendClient
import com.arzhiva.core.localsend.LocalSendDiscovery
import com.arzhiva.core.localsend.LocalSendRepositoryImpl
import com.arzhiva.core.localsend.LocalSendServer
import com.arzhiva.core.localsend.MulticastLockController
import com.arzhiva.core.logging.DebugLogController
import com.arzhiva.core.logging.DebugLogRecorder
import com.arzhiva.core.media.LocalStreamServer
import com.arzhiva.core.media.MediaSourceFactory
import com.arzhiva.core.pairing.DevicePairingCodec
import com.arzhiva.core.pairing.LanPairingService
import com.arzhiva.core.telegram.TelegramSession
import com.arzhiva.core.transfer.ApkIconUploader
import com.arzhiva.core.transfer.CrossSourceTransferCoordinator
import com.arzhiva.core.transfer.DamagedUploads
import com.arzhiva.core.transfer.PartDownloader
import com.arzhiva.core.transfer.PartUploader
import com.arzhiva.core.transfer.TransferExecutor
import com.arzhiva.core.transfer.TransferQueueDrainer
import com.arzhiva.core.transfer.UploadVerifier
import com.arzhiva.core.webdav.SharedLocalWebDavServer
import com.arzhiva.data.remote.telegram.ManifestCodec
import com.arzhiva.data.sync.ActiveChannel
import com.arzhiva.data.repository.BackupRepositoryImpl
import com.arzhiva.data.repository.CacheRepositoryImpl
import com.arzhiva.data.repository.EncryptedSourceCredentialStore
import com.arzhiva.data.sync.ChannelOwnership
import com.arzhiva.data.repository.ChannelRepositoryImpl
import com.arzhiva.data.repository.DeviceSyncRepositoryImpl
import com.arzhiva.data.repository.ExclusionRepositoryImpl
import com.arzhiva.data.repository.FileVersionRepositoryImpl
import com.arzhiva.data.sync.FileManifestPublisher
import com.arzhiva.data.repository.FileRepositoryImpl
import com.arzhiva.data.sync.FolderMerger
import com.arzhiva.data.sync.FolderOwnershipRepair
import com.arzhiva.data.sync.FolderPathResolver
import com.arzhiva.data.sync.FolderStateSynchronizer
import com.arzhiva.data.sync.IndexSnapshot
import com.arzhiva.data.repository.KeyBackupRepositoryImpl
import com.arzhiva.data.repository.MediaDownloadRepositoryImpl
import com.arzhiva.data.repository.ProxyRepositoryImpl
import com.arzhiva.data.repository.SettingsRepositoryImpl
import com.arzhiva.data.repository.StorageSourceRepositoryImpl
import com.arzhiva.data.repository.SyncRepositoryImpl
import com.arzhiva.data.repository.TagRepositoryImpl
import com.arzhiva.data.repository.TelegramAuthRepositoryImpl
import com.arzhiva.data.repository.TransferRepositoryImpl
import com.arzhiva.data.repository.TrashRepositoryImpl
import com.arzhiva.data.repository.UnifiedSearchRepositoryImpl
import com.arzhiva.domain.localsend.LocalSendRepository
import com.arzhiva.domain.downloader.MediaDownloadRepository
import com.arzhiva.domain.model.AppLanguage
import com.arzhiva.domain.model.DefaultAppLanguage
import com.arzhiva.domain.pairing.DeviceSyncRepository
import com.arzhiva.domain.repository.BackupRepository
import com.arzhiva.domain.repository.CacheRepository
import com.arzhiva.domain.repository.ChannelRepository
import com.arzhiva.domain.repository.DriveMaintenance
import com.arzhiva.domain.repository.ExclusionRepository
import com.arzhiva.domain.repository.FileRepository
import com.arzhiva.domain.repository.FileVersionRepository
import com.arzhiva.domain.repository.KeyBackupRepository
import com.arzhiva.domain.repository.ProxyRepository
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.repository.SyncRepository
import com.arzhiva.domain.repository.TagRepository
import com.arzhiva.domain.repository.TelegramAuthRepository
import com.arzhiva.domain.repository.TransferRepository
import com.arzhiva.domain.repository.TrashRepository
import com.arzhiva.domain.repository.UnifiedSearchRepository
import com.arzhiva.domain.storage.GoogleDriveOAuthClientConfig
import com.arzhiva.domain.storage.SourceCredentialResolver
import com.arzhiva.domain.storage.StorageProvider
import com.arzhiva.domain.storage.StorageProviderRegistry
import com.arzhiva.domain.usecase.RunStartupMaintenanceUseCase
import com.arzhiva.domain.webdav.LocalWebDavController
import com.arzhiva.providers.googledrive.GoogleDriveOAuthCallbackBus
import com.arzhiva.providers.googledrive.GoogleDriveOAuthFlow
import com.arzhiva.providers.googledrive.GoogleDriveStorageProvider
import com.arzhiva.providers.local.JvmLocalFileSystemBridge
import com.arzhiva.providers.local.LocalFileSystemBridge
import com.arzhiva.providers.local.LocalStorageProvider
import com.arzhiva.providers.s3.S3StorageProvider
import com.arzhiva.providers.sftp.SftpStorageProvider
import com.arzhiva.providers.smb.SmbStorageProvider
import com.arzhiva.providers.telegram.TelegramStorageProviderAdapter
import com.arzhiva.providers.webdav.WebDavStorageProvider
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val sharedFilesModule = module {
    singleOf(::NoteStore)
    singleOf(::StorageInspector)
}

val debugLogModule = module {
    singleOf(::DebugLogRecorder)
    singleOf(::DebugLogController)
}

val transferEngineModule = module {
    singleOf(::ApkIconUploader)
    singleOf(::PartUploader)
    singleOf(::PartDownloader)
    single { UploadVerifier(get(), get(), get()) }
    singleOf(::DamagedUploads)
    singleOf(::LocalStreamServer)
    singleOf(::MediaSourceFactory)
    singleOf(::TransferExecutor)
    singleOf(::TransferQueueDrainer)
    singleOf(::DirectHttpDownloadEngine)
    singleOf(::MediaDownloadCoordinator)
}

val repositoryModule = module {
    singleOf(::ManifestCodec)
    singleOf(::ActiveChannel)
    singleOf(::ChannelOwnership)
    singleOf(::FolderOwnershipRepair) bind DriveMaintenance::class
    singleOf(::FileManifestPublisher)
    singleOf(::FolderPathResolver)
    singleOf(::FolderMerger)
    singleOf(::IndexSnapshot)
    singleOf(::FolderStateSynchronizer)
    single { DefaultAppLanguage(AppLanguage.ENGLISH) }
    single { GoogleDriveOAuthClientConfig() }
    single { GoogleDriveOAuthCallbackBus() }
    single { GoogleDriveOAuthFlow() }
    singleOf(::SettingsRepositoryImpl) bind SettingsRepository::class
    singleOf(::FileRepositoryImpl) bind FileRepository::class
    singleOf(::TrashRepositoryImpl) bind TrashRepository::class
    singleOf(::TransferRepositoryImpl) bind TransferRepository::class
    singleOf(::BackupRepositoryImpl) bind BackupRepository::class
    singleOf(::ExclusionRepositoryImpl) bind ExclusionRepository::class
    singleOf(::TelegramAuthRepositoryImpl) bind TelegramAuthRepository::class
    singleOf(::TelegramSession)
    singleOf(::ProxyRepositoryImpl) bind ProxyRepository::class
    singleOf(::SyncRepositoryImpl) bind SyncRepository::class
    singleOf(::ChannelRepositoryImpl) bind ChannelRepository::class
    singleOf(::CacheRepositoryImpl) bind CacheRepository::class
    singleOf(::KeyBackupRepositoryImpl) bind KeyBackupRepository::class
    single<MulticastLockController> { MulticastLockController.Noop }
    single<LocalLanNetworkBinding> { JvmLocalLanNetworkBinding() }
    singleOf(::LocalSendDiscovery)
    singleOf(::LocalSendServer)
    singleOf(::LocalSendClient)
    singleOf(::LocalSendRepositoryImpl) bind LocalSendRepository::class
    singleOf(::DevicePairingCodec)
    single { LanPairingService(get()) }
    single<DeviceSyncRepository> {
        DeviceSyncRepositoryImpl(
            settingsRepository = get(),
            wrappedKeyRepository = get(),
            telegramAuthRepository = get(),
            storageSourceRepository = get(),
            pairingCodec = get(),
            lanPairingService = get(),
            downloaderEngine = getOrNull()
        )
    }
    singleOf(::EncryptedSourceCredentialStore) bind SourceCredentialResolver::class
    single<LocalFileSystemBridge> { JvmLocalFileSystemBridge(get()) }
    singleOf(::LocalStorageProvider) bind StorageProvider::class
    singleOf(::TelegramStorageProviderAdapter) bind StorageProvider::class
    singleOf(::S3StorageProvider) bind StorageProvider::class
    singleOf(::WebDavStorageProvider) bind StorageProvider::class
    singleOf(::SmbStorageProvider) bind StorageProvider::class
    singleOf(::SftpStorageProvider) bind StorageProvider::class
    single { GoogleDriveStorageProvider(credentialResolver = get(), oauthFlow = get()) } bind StorageProvider::class
    single { StorageProviderRegistry(getAll()) }
    singleOf(::StorageSourceRepositoryImpl) bind StorageSourceRepository::class
    singleOf(::UnifiedSearchRepositoryImpl) bind UnifiedSearchRepository::class
    singleOf(::TagRepositoryImpl) bind TagRepository::class
    singleOf(::FileVersionRepositoryImpl) bind FileVersionRepository::class
    singleOf(::MediaDownloadRepositoryImpl) bind MediaDownloadRepository::class
    singleOf(::CrossSourceTransferCoordinator)
    single {
        SharedLocalWebDavServer(
            fileDao = get(),
            folderDao = get(),
            settingsRepository = get(),
            storageSourceRepository = get(),
            providerRegistry = get(),
            lanBinding = get()
        )
    } bind LocalWebDavController::class
    factoryOf(::RunStartupMaintenanceUseCase)
}

val sharedModules = listOf(
    daosModule,
    useCaseModule,
    sharedFilesModule,
    debugLogModule,
    transferEngineModule,
    repositoryModule
)

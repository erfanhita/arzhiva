package com.drdisagree.teledrive.di

import com.drdisagree.teledrive.core.files.NoteStore
import com.drdisagree.teledrive.core.files.StorageInspector
import com.drdisagree.teledrive.core.logging.DebugLogController
import com.drdisagree.teledrive.core.logging.DebugLogRecorder
import com.drdisagree.teledrive.core.media.LocalStreamServer
import com.drdisagree.teledrive.core.media.MediaSourceFactory
import com.drdisagree.teledrive.core.pairing.DevicePairingCodec
import com.drdisagree.teledrive.core.pairing.LanPairingService
import com.drdisagree.teledrive.core.telegram.TelegramSession
import com.drdisagree.teledrive.core.transfer.ApkIconUploader
import com.drdisagree.teledrive.core.transfer.DamagedUploads
import com.drdisagree.teledrive.core.transfer.PartDownloader
import com.drdisagree.teledrive.core.transfer.PartUploader
import com.drdisagree.teledrive.core.transfer.TransferExecutor
import com.drdisagree.teledrive.core.transfer.TransferQueueDrainer
import com.drdisagree.teledrive.core.transfer.UploadVerifier
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.sync.ActiveChannel
import com.drdisagree.teledrive.data.repository.BackupRepositoryImpl
import com.drdisagree.teledrive.data.repository.CacheRepositoryImpl
import com.drdisagree.teledrive.data.sync.ChannelOwnership
import com.drdisagree.teledrive.data.repository.ChannelRepositoryImpl
import com.drdisagree.teledrive.data.repository.DeviceSyncRepositoryImpl
import com.drdisagree.teledrive.data.repository.ExclusionRepositoryImpl
import com.drdisagree.teledrive.data.sync.FileManifestPublisher
import com.drdisagree.teledrive.data.repository.FileRepositoryImpl
import com.drdisagree.teledrive.data.sync.FolderMerger
import com.drdisagree.teledrive.data.sync.FolderOwnershipRepair
import com.drdisagree.teledrive.data.sync.FolderPathResolver
import com.drdisagree.teledrive.data.sync.FolderStateSynchronizer
import com.drdisagree.teledrive.data.sync.IndexSnapshot
import com.drdisagree.teledrive.data.repository.KeyBackupRepositoryImpl
import com.drdisagree.teledrive.data.repository.ProxyRepositoryImpl
import com.drdisagree.teledrive.data.repository.SettingsRepositoryImpl
import com.drdisagree.teledrive.data.repository.SyncRepositoryImpl
import com.drdisagree.teledrive.data.repository.TelegramAuthRepositoryImpl
import com.drdisagree.teledrive.data.repository.TransferRepositoryImpl
import com.drdisagree.teledrive.data.repository.TrashRepositoryImpl
import com.drdisagree.teledrive.domain.pairing.DeviceSyncRepository
import com.drdisagree.teledrive.domain.repository.BackupRepository
import com.drdisagree.teledrive.domain.repository.CacheRepository
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.DriveMaintenance
import com.drdisagree.teledrive.domain.repository.ExclusionRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.KeyBackupRepository
import com.drdisagree.teledrive.domain.repository.ProxyRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TelegramAuthRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.domain.storage.StorageProvider
import com.drdisagree.teledrive.domain.storage.StorageProviderRegistry
import com.drdisagree.teledrive.domain.usecase.RunStartupMaintenanceUseCase
import com.drdisagree.teledrive.providers.telegram.TelegramStorageProviderAdapter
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
    singleOf(::DevicePairingCodec)
    singleOf(::LanPairingService)
    singleOf(::DeviceSyncRepositoryImpl) bind DeviceSyncRepository::class
    singleOf(::TelegramStorageProviderAdapter) bind StorageProvider::class
    single { StorageProviderRegistry(listOf(get<StorageProvider>())) }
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

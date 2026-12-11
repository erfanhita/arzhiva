package com.drdisagree.teledrive.di

import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.domain.usecase.DecideBackupActionUseCase
import com.drdisagree.teledrive.domain.usecase.EvaluateExclusionsUseCase
import com.drdisagree.teledrive.domain.usecase.MakeAvailableOfflineUseCase
import com.drdisagree.teledrive.domain.usecase.ObserveStorageInsightsUseCase
import com.drdisagree.teledrive.domain.usecase.TrashExpiryCalculator
import com.drdisagree.teledrive.domain.usecase.ValidateUploadUseCase
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

val daosModule = module {
    single { get<TeleDriveDatabase>().storageChannelDao() }
    single { get<TeleDriveDatabase>().fileDao() }
    single { get<TeleDriveDatabase>().folderDao() }
    single { get<TeleDriveDatabase>().transferDao() }
    single { get<TeleDriveDatabase>().backupDao() }
    single { get<TeleDriveDatabase>().exclusionDao() }
    single { get<TeleDriveDatabase>().thumbnailDao() }
    single { get<TeleDriveDatabase>().cacheDao() }
    single { get<TeleDriveDatabase>().pendingDeleteDao() }
    single { get<TeleDriveDatabase>().filePartDao() }
    single { get<TeleDriveDatabase>().proxyDao() }
    single { get<TeleDriveDatabase>().folderTombstoneDao() }
}

val useCaseModule = module {
    factoryOf(::DecideBackupActionUseCase)
    factoryOf(::EvaluateExclusionsUseCase)
    factoryOf(::MakeAvailableOfflineUseCase)
    factoryOf(::ObserveStorageInsightsUseCase)
    factoryOf(::TrashExpiryCalculator)
    factoryOf(::ValidateUploadUseCase)
}

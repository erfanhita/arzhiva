package com.arzhiva.di

import com.arzhiva.core.common.commonModule
import com.arzhiva.core.crypto.cryptoModule
import com.arzhiva.core.dispatchers.dispatchersModule
import com.arzhiva.core.downloader.downloaderModule
import com.arzhiva.core.files.filesModule
import com.arzhiva.core.media.mediaModule
import com.arzhiva.core.network.networkModule
import com.arzhiva.core.permissions.permissionsModule
import com.arzhiva.core.power.powerModule
import com.arzhiva.core.proxy.proxyModule
import com.arzhiva.core.publish.publishModule
import com.arzhiva.core.security.securityModule
import com.arzhiva.core.telegram.telegramModule
import com.arzhiva.core.transfer.transferModule
import com.arzhiva.core.update.updateModule
import com.arzhiva.data.local.database.databaseModule
import com.arzhiva.data.local.preferences.preferencesModule
import com.arzhiva.data.repository.localDataModule
import com.arzhiva.presentation.presentationModule

val appModules = sharedModules + listOf(
    commonModule,
    cryptoModule,
    dispatchersModule,
    downloaderModule,
    filesModule,
    mediaModule,
    networkModule,
    powerModule,
    permissionsModule,
    proxyModule,
    publishModule,
    securityModule,
    telegramModule,
    transferModule,
    updateModule,
    databaseModule,
    preferencesModule,
    localDataModule,
    presentationModule
)

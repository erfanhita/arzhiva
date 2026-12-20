package com.arzhiva.core.downloader

import com.arzhiva.domain.downloader.MediaDownloadScheduler
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val downloaderModule = module {
    singleOf(::AndroidMediaDownloaderEngine) bind MediaDownloaderEngine::class
    singleOf(::WorkMediaDownloadScheduler) bind MediaDownloadScheduler::class
    workerOf(::MediaDownloadWorker)
}

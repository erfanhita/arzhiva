package com.arzhiva.presentation.di

import com.arzhiva.presentation.AppViewModel
import com.arzhiva.presentation.channels.ChannelsViewModel
import com.arzhiva.presentation.collection.CollectionViewModel
import com.arzhiva.presentation.downloader.DownloaderViewModel
import com.arzhiva.presentation.files.FileClipboard
import com.arzhiva.presentation.files.FilesViewModel
import com.arzhiva.presentation.home.HomeViewModel
import com.arzhiva.presentation.nearby.NearbyViewModel
import com.arzhiva.presentation.onboarding.OnboardingViewModel
import com.arzhiva.presentation.pairing.DevicePairingViewModel
import com.arzhiva.presentation.note.NoteEditorViewModel
import com.arzhiva.presentation.preview.NoopPlatformImageTranscoder
import com.arzhiva.presentation.preview.NoopPlatformPdfRenderer
import com.arzhiva.presentation.preview.NoopPlatformSqliteInspector
import com.arzhiva.presentation.preview.PlatformImageTranscoder
import com.arzhiva.presentation.preview.PlatformPdfRenderer
import com.arzhiva.presentation.preview.PlatformSqliteInspector
import com.arzhiva.presentation.preview.PreviewContentResolver
import com.arzhiva.presentation.preview.PreviewViewModel
import com.arzhiva.presentation.proxy.ProxyViewModel
import com.arzhiva.presentation.search.SearchViewModel
import com.arzhiva.presentation.settings.ExclusionsViewModel
import com.arzhiva.presentation.settings.SettingsViewModel
import com.arzhiva.presentation.transfers.TransfersViewModel
import com.arzhiva.presentation.trash.TrashViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val sharedUiModule = module {
    single<PlatformImageTranscoder> { NoopPlatformImageTranscoder }
    single<PlatformPdfRenderer> { NoopPlatformPdfRenderer }
    single<PlatformSqliteInspector> { NoopPlatformSqliteInspector }
    singleOf(::PreviewContentResolver)
    singleOf(::FileClipboard)
    viewModelOf(::AppViewModel)
    viewModelOf(::PreviewViewModel)
    viewModelOf(::ChannelsViewModel)
    viewModelOf(::CollectionViewModel)
    viewModelOf(::FilesViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::NearbyViewModel)
    viewModelOf(::OnboardingViewModel)
    viewModelOf(::DevicePairingViewModel)
    viewModelOf(::NoteEditorViewModel)
    viewModelOf(::ProxyViewModel)
    viewModelOf(::SearchViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::ExclusionsViewModel)
    viewModelOf(::TransfersViewModel)
    viewModelOf(::TrashViewModel)
    viewModelOf(::DownloaderViewModel)
}

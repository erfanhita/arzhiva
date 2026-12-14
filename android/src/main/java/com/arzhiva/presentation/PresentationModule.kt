package com.arzhiva.presentation

import com.arzhiva.presentation.di.sharedUiModule
import com.arzhiva.presentation.platform.AndroidPlatformCapabilities
import com.arzhiva.presentation.platform.AndroidStandardFolderPaths
import com.arzhiva.presentation.platform.system.PlatformCapabilities
import com.arzhiva.presentation.platform.system.StandardFolderPaths
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val presentationModule = module {
    singleOf(::AndroidStandardFolderPaths) bind StandardFolderPaths::class
    singleOf(::AndroidPlatformCapabilities) bind PlatformCapabilities::class
    includes(sharedUiModule)
}

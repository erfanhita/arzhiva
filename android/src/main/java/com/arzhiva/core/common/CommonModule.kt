package com.arzhiva.core.common

import com.arzhiva.BuildConfig
import com.arzhiva.domain.model.AppLanguage
import com.arzhiva.domain.model.DefaultAppLanguage
import com.arzhiva.domain.storage.GoogleDriveOAuthClientConfig
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

val commonModule = module {
    singleOf(::AppNotifications)
    single {
        DefaultAppLanguage(
            if (BuildConfig.DEFAULT_LANGUAGE_CODE == "fa") AppLanguage.PERSIAN
            else AppLanguage.ENGLISH
        )
    }
    single {
        GoogleDriveOAuthClientConfig(
            clientId = BuildConfig.GOOGLE_DRIVE_CLIENT_ID
        )
    }
}

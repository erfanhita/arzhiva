package com.drdisagree.teledrive.core.common

import com.drdisagree.teledrive.domain.webdav.LocalWebDavController
import com.drdisagree.teledrive.domain.webdav.UnsupportedLocalWebDavController
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val commonModule = module {
    singleOf(::AppNotifications)
    singleOf(::UnsupportedLocalWebDavController) bind LocalWebDavController::class
}

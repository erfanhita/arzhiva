package com.drdisagree.teledrive.core.update

import com.drdisagree.teledrive.BuildConfig
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.dsl.module

val updateModule = module {
    single { UpdateChecker(BuildConfig.VERSION_NAME) }
    workerOf(::UpdateCheckWorker)
}

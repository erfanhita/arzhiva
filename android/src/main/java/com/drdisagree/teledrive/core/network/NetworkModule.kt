package com.drdisagree.teledrive.core.network

import com.drdisagree.teledrive.core.localsend.LocalLanNetworkBinding
import com.drdisagree.teledrive.core.localsend.MulticastLockController
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val networkModule = module {
    singleOf(::ConnectivityNetworkMonitor) bind NetworkMonitor::class
    singleOf(::AndroidMulticastLockController) bind MulticastLockController::class
    singleOf(::AndroidLocalLanNetworkBinding) bind LocalLanNetworkBinding::class
}

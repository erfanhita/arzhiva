package com.arzhiva.core.network

import com.arzhiva.core.localsend.LocalLanNetworkBinding
import com.arzhiva.core.localsend.MulticastLockController
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val networkModule = module {
    singleOf(::ConnectivityNetworkMonitor) bind NetworkMonitor::class
    singleOf(::AndroidMulticastLockController) bind MulticastLockController::class
    singleOf(::AndroidLocalLanNetworkBinding) bind LocalLanNetworkBinding::class
}

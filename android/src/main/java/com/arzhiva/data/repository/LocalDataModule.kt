package com.arzhiva.data.repository

import com.arzhiva.domain.repository.LocalDataWiper
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val localDataModule = module {
    singleOf(::AndroidLocalDataWiper) bind LocalDataWiper::class
}

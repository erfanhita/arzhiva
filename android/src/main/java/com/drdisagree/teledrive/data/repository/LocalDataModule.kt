package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.domain.repository.LocalDataWiper
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val localDataModule = module {
    singleOf(::AndroidLocalDataWiper) bind LocalDataWiper::class
}

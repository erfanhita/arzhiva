package com.arzhiva.core.permissions

import com.arzhiva.presentation.permissions.PermissionChecker

import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val permissionsModule = module {
    singleOf(::AndroidPermissionChecker) bind PermissionChecker::class
}

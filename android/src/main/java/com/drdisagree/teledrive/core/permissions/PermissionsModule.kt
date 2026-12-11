package com.drdisagree.teledrive.core.permissions

import com.drdisagree.teledrive.presentation.permissions.PermissionChecker

import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

val permissionsModule = module {
    singleOf(::AndroidPermissionChecker) bind PermissionChecker::class
}

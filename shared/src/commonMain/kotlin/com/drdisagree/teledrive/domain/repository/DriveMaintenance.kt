package com.drdisagree.teledrive.domain.repository

/** Repairs cross-drive folder ownership and stray file placement during startup. */
interface DriveMaintenance {

    suspend fun repairOwnershipOnce()

    suspend fun refileStrayFiles()
}

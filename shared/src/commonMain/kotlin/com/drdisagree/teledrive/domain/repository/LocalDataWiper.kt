package com.drdisagree.teledrive.domain.repository

interface LocalDataWiper {

    suspend fun wipe()
}

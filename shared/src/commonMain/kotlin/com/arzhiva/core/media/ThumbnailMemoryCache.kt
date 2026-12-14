package com.arzhiva.core.media

interface ThumbnailMemoryCache {

    fun remove(fileId: String)

    fun clear()
}

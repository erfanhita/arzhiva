package com.arzhiva.core.media

import com.arzhiva.presentation.media.LocalThumbnailFetcherFactory
import com.arzhiva.presentation.media.ThumbnailFetcherFactory
import com.arzhiva.presentation.preview.PlatformImageTranscoder
import com.arzhiva.presentation.preview.PlatformPdfRenderer
import com.arzhiva.presentation.preview.PlatformSqliteInspector

import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.key.Keyer
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.Options
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import coil3.video.VideoFrameDecoder
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

@UnstableApi
val mediaModule = module {
    single {
        ImageLoader.Builder(androidContext())
            .components {
                add(KtorNetworkFetcherFactory())
                add(SvgDecoder.Factory())
                add(VideoFrameDecoder.Factory())
                add(ThumbnailFetcherFactory(get<ThumbnailStore>()))
                add(Keyer<ThumbnailModel> { data, _: Options -> thumbnailCacheKey(data.fileId) })
                add(
                    LocalThumbnailFetcherFactory(
                        imageTranscoder = get<PlatformImageTranscoder>(),
                        pdfRenderer = get<PlatformPdfRenderer>(),
                        allowRawVideoDecode = true
                    )
                )
                add(Keyer<LocalEntryThumbnailModel> { data, _: Options -> "local:${data.path}:${data.modifiedAt}" })
            }
            .crossfade(true)
            .build()
    }
    singleOf(::AndroidSqliteInspector) bind PlatformSqliteInspector::class
    singleOf(::AndroidThumbnailStore) bind ThumbnailStore::class
    singleOf(::AndroidChannelPhotoPreparer) bind ChannelPhotoPreparer::class
    singleOf(::AndroidMediaMetadataExtractor) bind MediaMetadataExtractor::class
    factoryOf(::TelegramDataSourceFactory)
    single<ThumbnailMemoryCache> { CoilThumbnailMemoryCache(get()) }
    single { PipController(androidContext()) }
}

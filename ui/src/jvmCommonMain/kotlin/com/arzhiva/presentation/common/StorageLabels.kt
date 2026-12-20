package com.arzhiva.presentation.common

import androidx.compose.runtime.Composable
import com.arzhiva.domain.repository.StorageSourceRepository
import com.arzhiva.domain.storage.DeviceFileCategory
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.resources.Res
import com.arzhiva.resources.device_cat_archives
import com.arzhiva.resources.device_cat_audio
import com.arzhiva.resources.device_cat_documents
import com.arzhiva.resources.device_cat_folders
import com.arzhiva.resources.device_cat_pdfs
import com.arzhiva.resources.device_cat_photos
import com.arzhiva.resources.device_cat_videos
import com.arzhiva.resources.provider_dropbox
import com.arzhiva.resources.provider_google_drive
import com.arzhiva.resources.provider_local
import com.arzhiva.resources.provider_onedrive
import com.arzhiva.resources.provider_s3
import com.arzhiva.resources.provider_sftp
import com.arzhiva.resources.provider_smb
import com.arzhiva.resources.provider_telegram
import com.arzhiva.resources.provider_webdav
import com.arzhiva.resources.source_downloads
import com.arzhiva.resources.source_this_device
import org.jetbrains.compose.resources.stringResource

@Composable
fun StorageProviderType.localizedLabel(): String = stringResource(
    when (this) {
        StorageProviderType.LOCAL -> Res.string.provider_local
        StorageProviderType.TELEGRAM -> Res.string.provider_telegram
        StorageProviderType.S3 -> Res.string.provider_s3
        StorageProviderType.WEBDAV -> Res.string.provider_webdav
        StorageProviderType.SMB -> Res.string.provider_smb
        StorageProviderType.SFTP -> Res.string.provider_sftp
        StorageProviderType.GOOGLE_DRIVE -> Res.string.provider_google_drive
        StorageProviderType.ONEDRIVE -> Res.string.provider_onedrive
        StorageProviderType.DROPBOX -> Res.string.provider_dropbox
    }
)

@Composable
fun StorageSource.localizedDisplayName(): String = when (id) {
    StorageSourceRepository.LOCAL_DEVICE_SOURCE_ID -> stringResource(Res.string.source_this_device)
    StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID -> stringResource(Res.string.source_downloads)
    else -> displayName
}

/**
 * Concise label for tight chrome (top bar titles, source switcher chips, breadcrumb roots) so
 * mixed-script email addresses never flip parentheses or clip tabs across phone screens.
 */
@Composable
fun StorageSource.localizedShortName(): String = when {
    id == StorageSourceRepository.LOCAL_DEVICE_SOURCE_ID -> stringResource(Res.string.source_this_device)
    id == StorageSourceRepository.LOCAL_DOWNLOADS_SOURCE_ID -> stringResource(Res.string.source_downloads)
    type == StorageProviderType.GOOGLE_DRIVE -> stringResource(Res.string.provider_google_drive)
    else -> displayName
}

/** Extracts an embedded account email (e.g. from "Google Drive (user@gmail.com)") for subtitles. */
fun StorageSource.extractedAccountEmail(): String? =
    Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
        .find(displayName)
        ?.value

@Composable
fun DeviceFileCategory.localizedLabel(): String = stringResource(
    when (this) {
        DeviceFileCategory.FOLDERS -> Res.string.device_cat_folders
        DeviceFileCategory.PHOTOS -> Res.string.device_cat_photos
        DeviceFileCategory.VIDEOS -> Res.string.device_cat_videos
        DeviceFileCategory.PDFS -> Res.string.device_cat_pdfs
        DeviceFileCategory.DOCUMENTS -> Res.string.device_cat_documents
        DeviceFileCategory.AUDIO -> Res.string.device_cat_audio
        DeviceFileCategory.ARCHIVES -> Res.string.device_cat_archives
    }
)

package com.arzhiva.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.arzhiva.desktop.BuildInfo
import com.arzhiva.desktop.files.DesktopFileRevealer
import com.arzhiva.desktop.files.DesktopStandardFolderPaths
import com.arzhiva.presentation.platform.system.DeleteConsentLauncher
import com.arzhiva.presentation.platform.system.DeviceOwnerGate
import com.arzhiva.presentation.platform.picker.FilePicker
import com.arzhiva.presentation.platform.system.FileSharer
import com.arzhiva.presentation.platform.picker.FolderPicker
import com.arzhiva.presentation.platform.picker.ImagePicker
import com.arzhiva.presentation.platform.system.LocalAppIcon
import com.arzhiva.presentation.platform.system.LocalAppVersion
import com.arzhiva.presentation.platform.system.LocalDeleteConsentLauncher
import com.arzhiva.presentation.platform.system.LocalDeviceOwnerGate
import com.arzhiva.presentation.platform.system.LocalDownloadLocationConfigurable
import com.arzhiva.presentation.platform.picker.LocalFilePicker
import com.arzhiva.presentation.platform.system.LocalFileRevealer
import com.arzhiva.presentation.platform.system.LocalFileSharer
import com.arzhiva.presentation.platform.picker.LocalFolderPicker
import com.arzhiva.presentation.platform.picker.LocalImagePicker
import com.arzhiva.presentation.platform.picker.LocalMultiFilePicker
import com.arzhiva.presentation.platform.system.LocalPermissionRequester
import com.arzhiva.presentation.platform.system.LocalPlatformCapabilities
import com.arzhiva.presentation.platform.system.LocalPlatformScreens
import com.arzhiva.presentation.platform.qr.LocalQrScanner
import com.arzhiva.presentation.platform.system.LocalStandardFolders
import com.arzhiva.presentation.platform.system.LocalSystemScreens
import com.arzhiva.presentation.platform.system.LocalTelegramLinkOpener
import com.arzhiva.presentation.platform.system.LocalUrlOpener
import com.arzhiva.presentation.platform.picker.MultiFilePicker
import com.arzhiva.presentation.platform.system.PermissionRequester
import com.arzhiva.presentation.platform.picker.PickResult
import com.arzhiva.presentation.platform.system.PlatformCapabilities
import com.arzhiva.presentation.platform.qr.QrScanResult
import com.arzhiva.presentation.platform.qr.QrScanner
import com.arzhiva.presentation.platform.system.StandardFolderOption
import com.arzhiva.presentation.platform.system.SystemScreens
import com.arzhiva.presentation.platform.system.UrlOpener
import com.arzhiva.resources.Res
import com.arzhiva.resources.backup_folder_documents
import com.arzhiva.resources.backup_folder_downloads
import com.arzhiva.resources.backup_folder_pictures
import com.arzhiva.resources.common_category_videos
import com.arzhiva.resources.ic_launcher
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URI
import javax.swing.JFileChooser
import kotlin.concurrent.thread
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject

@Composable
fun ProvideDesktopPlatformActions(content: @Composable () -> Unit) {
    val capabilities = koinInject<PlatformCapabilities>()
    val folderPaths = koinInject<DesktopStandardFolderPaths>()
    val standardFolders = remember(folderPaths) {
        listOfNotNull(
            folderPaths.pictures?.let { StandardFolderOption(Res.string.backup_folder_pictures, it) },
            folderPaths.movies?.let { StandardFolderOption(Res.string.common_category_videos, it) },
            folderPaths.documents?.let {
                StandardFolderOption(Res.string.backup_folder_documents, it)
            },
            folderPaths.downloads?.let {
                StandardFolderOption(Res.string.backup_folder_downloads, it)
            }
        )
    }
    val urlOpener = remember {
        UrlOpener { url ->
            runCatching { Desktop.getDesktop().browse(URI(url)) }
        }
    }
    val folderPicker = remember {
        FolderPicker { onPicked ->
            thread {
                val chooser = JFileChooser().apply {
                    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                }
                val result = if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                    PickResult.Picked(chooser.selectedFile.absolutePath)
                } else {
                    PickResult.Canceled
                }
                onPicked(result)
            }
        }
    }
    val filePicker = remember {
        FilePicker { onPicked ->
            thread {
                val dialog = FileDialog(null as Frame?, "", FileDialog.LOAD)
                dialog.isVisible = true
                val file = dialog.file
                val result = if (file == null) {
                    PickResult.Canceled
                } else {
                    PickResult.Picked(File(dialog.directory, file).absolutePath)
                }
                onPicked(result)
            }
        }
    }
    val imagePicker = remember {
        ImagePicker { onPicked ->
            thread {
                val dialog = FileDialog(null as Frame?, "", FileDialog.LOAD)
                dialog.file = IMAGE_EXTENSIONS.joinToString(";") { "*.$it" }
                dialog.setFilenameFilter { _, name ->
                    name.substringAfterLast('.', "").lowercase() in IMAGE_EXTENSIONS
                }
                dialog.isVisible = true
                val file = dialog.file
                val result = if (file == null) {
                    PickResult.Canceled
                } else {
                    PickResult.Picked(File(dialog.directory, file).absolutePath)
                }
                onPicked(result)
            }
        }
    }
    val multiFilePicker = remember {
        MultiFilePicker { onPicked ->
            thread {
                val dialog = FileDialog(null as Frame?, "", FileDialog.LOAD)
                dialog.isMultipleMode = true
                dialog.isVisible = true
                onPicked(dialog.files.orEmpty().map { it.absolutePath })
            }
        }
    }
    val fileSharer = remember {
        FileSharer { paths, _, _ ->
            paths.firstOrNull()?.let { path ->
                runCatching {
                    Desktop.getDesktop().open(File(path).parentFile)
                }
            }
        }
    }
    val deleteConsentLauncher = remember {
        DeleteConsentLauncher { _, onResult -> onResult(true) }
    }
    val fileRevealer = remember { DesktopFileRevealer() }
    val telegramLinkOpener = remember { DesktopTelegramLinkOpener() }
    val permissionRequester = remember {
        PermissionRequester { _, onDone -> onDone() }
    }
    val systemScreens = remember {
        object : SystemScreens {
            override fun openAppSettings() = Unit
            override fun openAllFilesAccess() = Unit
            override fun openBatteryOptimization() = Unit
            override fun openWebDavInFileManager(endpointUrl: String): Boolean =
                launchDesktopFileManagerForWebDav(endpointUrl)
        }
    }
    val deviceOwnerGate = remember {
        DeviceOwnerGate { _, _, _, onConfirmed -> onConfirmed() }
    }
    val qrScanner = remember {
        object : QrScanner {
            override val supportsCameraScan: Boolean = false
            override fun scan(onResult: (QrScanResult) -> Unit) {
                onResult(QrScanResult.Canceled)
            }
        }
    }

    val appIcon: @Composable (Modifier) -> Unit = { modifier ->
        Image(
            painter = painterResource(Res.drawable.ic_launcher),
            contentDescription = null,
            modifier = modifier
        )
    }

    CompositionLocalProvider(
        LocalAppIcon provides appIcon,
        LocalStandardFolders provides standardFolders,
        LocalUrlOpener provides urlOpener,
        LocalTelegramLinkOpener provides telegramLinkOpener,
        LocalFolderPicker provides folderPicker,
        LocalFilePicker provides filePicker,
        LocalImagePicker provides imagePicker,
        LocalMultiFilePicker provides multiFilePicker,
        LocalFileSharer provides fileSharer,
        LocalQrScanner provides qrScanner,
        LocalDeleteConsentLauncher provides deleteConsentLauncher,
        LocalPermissionRequester provides permissionRequester,
        LocalSystemScreens provides systemScreens,
        LocalDeviceOwnerGate provides deviceOwnerGate,
        LocalAppVersion provides BuildInfo.VERSION,
        LocalDownloadLocationConfigurable provides true,
        LocalPlatformScreens provides DesktopPlatformScreens,
        LocalFileRevealer provides fileRevealer,
        LocalPlatformCapabilities provides capabilities,
        content = content
    )
}

private val IMAGE_EXTENSIONS = listOf("jpg", "jpeg", "png", "gif", "bmp")

private fun launchDesktopFileManagerForWebDav(endpointUrl: String): Boolean {
    val uri = runCatching { URI(endpointUrl) }.getOrNull() ?: return false
    val host = uri.host ?: return false
    val port = if (uri.port > 0) uri.port else 80
    val path = uri.rawPath.orEmpty().trimEnd('/')
    val os = System.getProperty("os.name").orEmpty().lowercase()
    return runCatching {
        when {
            os.contains("win") -> {
                val unc = "\\\\${host}@${port}\\DavWWWRoot${path.replace('/', '\\')}"
                ProcessBuilder("explorer.exe", unc).start()
                true
            }
            os.contains("mac") -> {
                val davUrl = endpointUrl.replaceFirst("http://", "dav://")
                ProcessBuilder("open", davUrl).start()
                true
            }
            else -> {
                val davUrl = endpointUrl.replaceFirst("http://", "dav://")
                val launchedGio = runCatching {
                    ProcessBuilder("gio", "open", davUrl).start()
                    true
                }.getOrDefault(false)
                if (launchedGio) {
                    true
                } else {
                    runCatching {
                        ProcessBuilder("xdg-open", davUrl).start()
                        true
                    }.getOrElse {
                        Desktop.getDesktop().browse(URI(davUrl))
                        true
                    }
                }
            }
        }
    }.getOrDefault(false)
}

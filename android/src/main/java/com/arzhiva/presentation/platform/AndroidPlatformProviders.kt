package com.arzhiva.presentation.platform

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import android.provider.DocumentsContract
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.arzhiva.BuildConfig
import com.arzhiva.R
import com.arzhiva.core.files.DocumentTreePaths
import com.arzhiva.core.files.StandardBackupFolder
import com.arzhiva.core.permissions.manifestPermission
import com.arzhiva.core.permissions.openAllFilesAccess
import com.arzhiva.core.permissions.openAppSettings
import com.arzhiva.core.permissions.openBatteryOptimization
import com.arzhiva.domain.model.AppTheme
import com.arzhiva.domain.model.UserPreferences
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.presentation.applock.requireDeviceOwner
import com.arzhiva.presentation.common.openLink
import com.arzhiva.presentation.common.shareLocalFiles
import com.arzhiva.presentation.components.dialog.FileSystemFolderPickerDialog
import com.arzhiva.presentation.components.collection.FolderListResult
import com.arzhiva.presentation.components.file.LocalFolderItem
import com.arzhiva.presentation.pairing.AndroidQrScannerDialog
import com.arzhiva.presentation.theme.ArzhivaTheme
import java.io.File
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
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
import com.arzhiva.presentation.platform.picker.LocalFilePicker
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

@Composable
fun ProvidePlatformActions(content: @Composable () -> Unit) {
    val capabilities = koinInject<PlatformCapabilities>()
    val settingsRepository = koinInject<SettingsRepository>()
    val context = LocalContext.current
    val activity = LocalActivity.current

    val prefs by settingsRepository.preferences.collectAsStateWithLifecycle(UserPreferences())
    val darkTheme = when (prefs.theme) {
        AppTheme.LIGHT -> false
        AppTheme.DARK -> true
        AppTheme.SYSTEM -> isSystemInDarkTheme()
    }

    val urlOpener = remember(context) { UrlOpener { url -> openLink(context, url) } }
    val telegramLinkOpener = remember(context) { AndroidTelegramLinkOpener(context) }

    var activeFolderPickerCallback by remember { mutableStateOf<((PickResult) -> Unit)?>(null) }
    var activeQrScanCallback by remember { mutableStateOf<((QrScanResult) -> Unit)?>(null) }

    val cameraPermissionCallback = remember { CallbackHolder<Boolean>() }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> cameraPermissionCallback.fire(granted) }
    val qrScanner = remember(context) {
        object : QrScanner {
            override val supportsCameraScan: Boolean = true
            override fun scan(onResult: (QrScanResult) -> Unit) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    activeQrScanCallback = onResult
                } else {
                    cameraPermissionCallback.arm { allow ->
                        if (allow) {
                            activeQrScanCallback = onResult
                        } else {
                            onResult(
                                QrScanResult.Error(
                                    "Camera permission is required to scan the QR code. You can also use 'Pick QR Image'."
                                )
                            )
                        }
                    }
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }
        }
    }

    val folderCallback = remember { CallbackHolder<PickResult>() }
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val path = uri?.let { DocumentTreePaths.treeToFilePath(context, it) }
        folderCallback.fire(
            when {
                uri == null -> PickResult.Canceled
                path == null -> PickResult.Unreadable
                else -> PickResult.Picked(path)
            }
        )
    }
    val folderPicker = remember {
        FolderPicker { onPicked ->
            activeFolderPickerCallback = onPicked
        }
    }

    val fileCallback = remember { CallbackHolder<PickResult>() }
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val path = uri?.let { DocumentTreePaths.documentToFilePath(context, it) }
        fileCallback.fire(
            when {
                uri == null -> PickResult.Canceled
                path == null -> PickResult.Unreadable
                else -> PickResult.Picked(path)
            }
        )
    }
    val filePicker = remember {
        FilePicker { onPicked ->
            fileCallback.arm(onPicked)
            fileLauncher.launch(arrayOf("*/*"))
        }
    }

    val imageCallback = remember { CallbackHolder<PickResult>() }
    val imageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) {
            imageCallback.fire(PickResult.Canceled)
        } else {
            thread {
                val copy = File(context.cacheDir, "$PICKED_IMAGES_DIR/${System.currentTimeMillis()}")
                val copied = runCatching {
                    copy.parentFile?.mkdirs()
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        copy.outputStream().use { output -> input.copyTo(output) }
                    } != null
                }.getOrDefault(false)
                imageCallback.fire(
                    if (copied) PickResult.Picked(copy.absolutePath) else PickResult.Unreadable
                )
            }
        }
    }
    val imagePicker = remember {
        ImagePicker { onPicked ->
            imageCallback.arm(onPicked)
            imageLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    val multiCallback = remember { CallbackHolder<List<String>>() }
    val multiLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> multiCallback.fire(uris.map { it.toString() }) }
    val multiFilePicker = remember {
        MultiFilePicker { onPicked ->
            multiCallback.arm(onPicked)
            multiLauncher.launch(arrayOf("*/*"))
        }
    }

    val fileSharer = remember(context) {
        FileSharer { paths, mimeType, chooserTitle ->
            shareLocalFiles(context, paths, mimeType, chooserTitle)
        }
    }

    val consentCallback = remember { CallbackHolder<Boolean>() }
    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        consentCallback.fire(result.resultCode == Activity.RESULT_OK)
    }
    val deleteConsentLauncher = remember {
        DeleteConsentLauncher { request, onResult ->
            consentCallback.arm(onResult)
            consentLauncher.launch(IntentSenderRequest.Builder(request).build())
        }
    }

    val permissionCallback = remember { CallbackHolder<Unit>() }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissionCallback.fire(Unit) }
    val permissionRequester = remember {
        PermissionRequester { permissions, onDone ->
            val manifest = permissions.mapNotNull { it.manifestPermission }
            if (manifest.isEmpty()) {
                onDone()
            } else {
                permissionCallback.arm { onDone() }
                permissionLauncher.launch(manifest.toTypedArray())
            }
        }
    }

    val systemScreens = remember(context) {
        object : SystemScreens {
            override fun openAppSettings() = openAppSettings(context)
            override fun openAllFilesAccess() = openAllFilesAccess(context)
            override fun openBatteryOptimization() = openBatteryOptimization(context)
            override fun openSystemFilesApp(): Boolean = launchSystemFilesApp(context)
        }
    }

    val deviceOwnerGate = remember(activity) {
        DeviceOwnerGate { title, subtitle, onDenied, onConfirmed ->
            requireDeviceOwner(
                activity = activity as? FragmentActivity,
                title = title,
                subtitle = subtitle,
                onDenied = onDenied,
                onConfirmed = onConfirmed
            )
        }
    }

    val standardFolders = remember {
        StandardBackupFolder.entries.map { StandardFolderOption(it.labelRes, it.path) }
    }
    val appIcon: @Composable (Modifier) -> Unit = { modifier ->
        AsyncImage(
            model = R.mipmap.ic_launcher,
            contentDescription = null,
            modifier = modifier
        )
    }

    val externalStorageRoot = remember {
        Environment.getExternalStorageDirectory().absolutePath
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
        LocalAppVersion provides BuildConfig.VERSION_NAME,
        LocalPlatformScreens provides AndroidPlatformScreens,
        LocalPlatformCapabilities provides capabilities
    ) {
        content()

        activeQrScanCallback?.let { scanCallback ->
            ArzhivaTheme(darkTheme = darkTheme, dynamicColor = prefs.dynamicColor) {
                AndroidQrScannerDialog(
                    onResult = { result ->
                        activeQrScanCallback = null
                        scanCallback(result)
                    }
                )
            }
        }

        activeFolderPickerCallback?.let { callback ->
            ArzhivaTheme(darkTheme = darkTheme, dynamicColor = prefs.dynamicColor) {
                FileSystemFolderPickerDialog(
                    rootPath = externalStorageRoot,
                    listSubfolders = { path ->
                        withContext(Dispatchers.IO) {
                            val dir = File(path)
                            val javaFiles = runCatching { dir.listFiles() }.getOrNull()
                            if (javaFiles == null) {
                                FolderListResult.Unreadable
                            } else {
                                val items = javaFiles.filter { it.isDirectory }
                                    .sortedBy { it.name.lowercase() }
                                    .map { LocalFolderItem(it.name, it.absolutePath) }
                                FolderListResult.Success(items)
                            }
                        }
                    },
                    createSubfolder = { parentPath, name ->
                        withContext(Dispatchers.IO) {
                            runCatching { File(parentPath, name).mkdir() }.getOrDefault(false)
                        }
                    },
                    onUseSaf = {
                        val cb = callback
                        activeFolderPickerCallback = null
                        folderCallback.arm(cb)
                        folderLauncher.launch(null)
                    },
                    onConfirm = { path ->
                        activeFolderPickerCallback = null
                        callback(PickResult.Picked(path))
                    },
                    onDismiss = {
                        activeFolderPickerCallback = null
                        callback(PickResult.Canceled)
                    }
                )
            }
        }
    }
}

private const val PICKED_IMAGES_DIR = "picked-images"

private fun launchSystemFilesApp(context: Context): Boolean {
    val authority = "${context.packageName}.documents"
    val rootUri = DocumentsContract.buildRootUri(authority, "root:local:device")
    val directIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(rootUri, DocumentsContract.Root.MIME_TYPE_ITEM)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(directIntent); true }.getOrDefault(false)) {
        return true
    }
    val rootsIntent = Intent(
        Intent.ACTION_VIEW,
        DocumentsContract.buildRootsUri(authority)
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(rootsIntent); true }.getOrDefault(false)) {
        return true
    }
    val fallbackPkgs = listOf(
        "com.google.android.documentsui",
        "com.android.documentsui"
    )
    fallbackPkgs.forEach { pkg ->
        val pkgIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (pkgIntent != null && runCatching { context.startActivity(pkgIntent); true }.getOrDefault(false)) {
            return true
        }
    }
    return false
}

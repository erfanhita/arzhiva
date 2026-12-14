package com.arzhiva.presentation.channels

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.storage.S3CredentialsConfig
import com.arzhiva.domain.storage.SftpCredentialsConfig
import com.arzhiva.domain.storage.SmbCredentialsConfig
import com.arzhiva.domain.storage.S3EndpointNormalizer
import com.arzhiva.domain.storage.StorageProviderType
import com.arzhiva.domain.storage.StorageSource
import com.arzhiva.domain.storage.WebDavCredentialsConfig
import com.arzhiva.presentation.common.UiText
import com.arzhiva.presentation.common.toUiText
import com.arzhiva.presentation.designsystem.ArzhivaBadgeChip
import com.arzhiva.presentation.designsystem.ArzhivaFilterChip
import com.arzhiva.presentation.designsystem.ArzhivaGlassDialog
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassSwitch
import com.arzhiva.presentation.designsystem.ArzhivaGlassTextField
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaMotion
import com.arzhiva.presentation.designsystem.ArzhivaPrimaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.automirrored.filled.ArrowBack
import com.arzhiva.presentation.designsystem.icons.filled.Cloud
import com.arzhiva.presentation.designsystem.icons.filled.CloudQueue
import com.arzhiva.presentation.designsystem.icons.filled.CloudSync
import com.arzhiva.presentation.designsystem.icons.filled.FolderOpen
import com.arzhiva.presentation.designsystem.icons.filled.Lock
import com.arzhiva.presentation.designsystem.icons.filled.Storage
import com.arzhiva.presentation.designsystem.icons.outlined.Visibility
import com.arzhiva.presentation.designsystem.icons.outlined.VisibilityOff
import com.arzhiva.presentation.platform.picker.LocalFolderPicker
import com.arzhiva.presentation.platform.picker.PickResult
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

private val wizardJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

private enum class S3Preset(
    val label: String,
    val defaultEndpoint: String,
    val defaultRegion: String,
    val defaultPathStyle: Boolean,
    val endpointExample: String
) {
    ARVAN_CLOUD("ArvanCloud", "https://s3.ir-central1.arvanstorage.ir", "ir-central1", true, "https://s3.ir-central1.arvanstorage.ir"),
    CLOUDFLARE_R2("Cloudflare R2", "", "auto", true, "https://<account-id>.r2.cloudflarestorage.com"),
    BACKBLAZE_B2("Backblaze B2", "https://s3.us-west-004.backblazeb2.com", "us-west-004", true, "https://s3.us-west-004.backblazeb2.com"),
    AWS_S3("AWS S3", "https://s3.amazonaws.com", "us-east-1", false, "https://s3.amazonaws.com"),
    CUSTOM("Custom S3", "", "us-east-1", true, "https://s3.example.com")
}

private data class CloudOption(
    val type: StorageProviderType,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

/**
 * 2-step visual "Connect a Cloud" wizard:
 * - Step 1: Clear visual grid of cloud & storage cards (zero jargon).
 * - Step 2: Focused form for ONLY the selected service, with Back, Test, and Connect actions.
 */
@Composable
fun AddSourceDialog(
    onConnectTelegram: () -> Unit,
    onTestConnection: suspend (StorageSource, String?) -> AppResult<Unit>,
    onSave: (StorageSource, String?) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val scope = rememberCoroutineScope()

    var selectedType by remember { mutableStateOf<StorageProviderType?>(null) }
    var displayName by remember { mutableStateOf("") }

    // Local Folder
    var localRootPath by remember { mutableStateOf("") }

    // S3
    var s3Preset by remember { mutableStateOf(S3Preset.ARVAN_CLOUD) }
    var s3Endpoint by remember { mutableStateOf(S3Preset.ARVAN_CLOUD.defaultEndpoint) }
    var s3Bucket by remember { mutableStateOf("") }
    var s3Region by remember { mutableStateOf(S3Preset.ARVAN_CLOUD.defaultRegion) }
    var s3AccessKey by remember { mutableStateOf("") }
    var s3SecretKey by remember { mutableStateOf("") }
    var s3ShowSecret by remember { mutableStateOf(false) }
    var s3Prefix by remember { mutableStateOf("") }
    var s3PathStyle by remember { mutableStateOf(S3Preset.ARVAN_CLOUD.defaultPathStyle) }
    var s3ShowAdvanced by remember { mutableStateOf(false) }

    // WebDAV
    var webDavUrl by remember { mutableStateOf("") }
    var webDavUsername by remember { mutableStateOf("") }
    var webDavPassword by remember { mutableStateOf("") }
    var webDavRootPath by remember { mutableStateOf("") }

    // SMB
    var smbHost by remember { mutableStateOf("") }
    var smbPort by remember { mutableStateOf("445") }
    var smbShare by remember { mutableStateOf("") }
    var smbUsername by remember { mutableStateOf("") }
    var smbPassword by remember { mutableStateOf("") }
    var smbDomain by remember { mutableStateOf("") }
    var smbRootPath by remember { mutableStateOf("") }

    // SFTP
    var sftpHost by remember { mutableStateOf("") }
    var sftpPort by remember { mutableStateOf("22") }
    var sftpUsername by remember { mutableStateOf("") }
    var sftpPassword by remember { mutableStateOf("") }
    var sftpRootPath by remember { mutableStateOf("/") }

    var testing by remember { mutableStateOf(false) }
    var testStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val options = remember {
        listOf(
            CloudOption(
                type = StorageProviderType.TELEGRAM,
                title = "Telegram Cloud",
                subtitle = "Free private vault",
                icon = Icons.Filled.CloudQueue
            ),
            CloudOption(
                type = StorageProviderType.S3,
                title = "S3 Cloud",
                subtitle = "R2, B2, AWS, Arvan",
                icon = Icons.Filled.Cloud
            ),
            CloudOption(
                type = StorageProviderType.WEBDAV,
                title = "WebDAV Cloud",
                subtitle = "Nextcloud & drives",
                icon = Icons.Filled.CloudSync
            ),
            CloudOption(
                type = StorageProviderType.SMB,
                title = "Home NAS",
                subtitle = "Shared Wi-Fi folder",
                icon = Icons.Filled.Storage
            ),
            CloudOption(
                type = StorageProviderType.SFTP,
                title = "SFTP Server",
                subtitle = "Remote SSH drive",
                icon = Icons.Filled.Lock
            ),
            CloudOption(
                type = StorageProviderType.LOCAL,
                title = "Local Folder",
                subtitle = "Pin a device folder",
                icon = Icons.Filled.FolderOpen
            )
        )
    }

    fun buildPayload(type: StorageProviderType?): Pair<StorageSource, String?>? {
        if (type == null || type == StorageProviderType.TELEGRAM) return null
        val now = System.currentTimeMillis()
        val id = "${type.name.lowercase()}:${UUID.randomUUID().toString().take(8)}"
        return when (type) {
            StorageProviderType.LOCAL -> {
                val root = localRootPath.trim()
                if (root.isBlank()) return null
                val name = displayName.trim().ifBlank {
                    root.substringAfterLast('/').substringAfterLast('\\').ifBlank { "Local Folder" }
                }
                StorageSource(
                    id = id,
                    type = StorageProviderType.LOCAL,
                    displayName = name,
                    rootPath = root,
                    isEnabled = true,
                    isDefault = false,
                    createdAt = now
                ) to null
            }

            StorageProviderType.S3 -> {
                val normalized = S3EndpointNormalizer.normalize(
                    rawEndpoint = s3Endpoint,
                    rawBucket = s3Bucket,
                    rawRegion = s3Region,
                    rawPrefix = s3Prefix
                )
                val ep = normalized.endpointUrl
                val bucket = normalized.bucket
                if (ep.isBlank() || bucket.isBlank() || s3AccessKey.isBlank() || s3SecretKey.isBlank()) return null
                val cfg = S3CredentialsConfig(
                    endpointUrl = ep,
                    region = normalized.region,
                    bucket = bucket,
                    accessKey = s3AccessKey.trim(),
                    secretKey = s3SecretKey.trim(),
                    pathStyle = s3PathStyle,
                    basePrefix = normalized.basePrefix
                )
                val name = displayName.trim().ifBlank { "${s3Preset.label} ($bucket)" }
                StorageSource(
                    id = id,
                    type = StorageProviderType.S3,
                    displayName = name,
                    rootPath = normalized.basePrefix.ifBlank { null },
                    endpoint = ep,
                    credentialsKey = id,
                    isEnabled = true,
                    createdAt = now
                ) to wizardJson.encodeToString(S3CredentialsConfig.serializer(), cfg)
            }

            StorageProviderType.WEBDAV -> {
                val base = S3EndpointNormalizer.ensureScheme(webDavUrl)
                if (base.isBlank()) return null
                val cfg = WebDavCredentialsConfig(
                    baseUrl = base,
                    username = webDavUsername.trim(),
                    password = webDavPassword,
                    rootPath = webDavRootPath.trim()
                )
                val name = displayName.trim().ifBlank {
                    base.removePrefix("https://").removePrefix("http://").substringBefore('/')
                }
                StorageSource(
                    id = id,
                    type = StorageProviderType.WEBDAV,
                    displayName = name,
                    rootPath = webDavRootPath.trim().ifBlank { null },
                    endpoint = base,
                    credentialsKey = id,
                    isEnabled = true,
                    createdAt = now
                ) to wizardJson.encodeToString(WebDavCredentialsConfig.serializer(), cfg)
            }

            StorageProviderType.SMB -> {
                val host = smbHost.trim()
                val share = smbShare.trim()
                if (host.isBlank() || share.isBlank()) return null
                val cfg = SmbCredentialsConfig(
                    host = host,
                    port = smbPort.toIntOrNull()?.coerceIn(1, 65535) ?: 445,
                    shareName = share,
                    domain = smbDomain.trim(),
                    username = smbUsername.trim(),
                    password = smbPassword,
                    rootPath = smbRootPath.trim()
                )
                val name = displayName.trim().ifBlank { "$host/$share" }
                StorageSource(
                    id = id,
                    type = StorageProviderType.SMB,
                    displayName = name,
                    rootPath = smbRootPath.trim().ifBlank { null },
                    endpoint = "smb://$host:$smbPort/$share",
                    credentialsKey = id,
                    isEnabled = true,
                    createdAt = now
                ) to wizardJson.encodeToString(SmbCredentialsConfig.serializer(), cfg)
            }

            StorageProviderType.SFTP -> {
                val host = sftpHost.trim()
                val user = sftpUsername.trim()
                if (host.isBlank() || user.isBlank()) return null
                val cfg = SftpCredentialsConfig(
                    host = host,
                    port = sftpPort.toIntOrNull()?.coerceIn(1, 65535) ?: 22,
                    username = user,
                    password = sftpPassword,
                    rootPath = sftpRootPath.trim().ifBlank { "/" }
                )
                val name = displayName.trim().ifBlank { "$user@$host" }
                StorageSource(
                    id = id,
                    type = StorageProviderType.SFTP,
                    displayName = name,
                    rootPath = sftpRootPath.trim().ifBlank { "/" },
                    endpoint = "sftp://$host:$sftpPort",
                    credentialsKey = id,
                    isEnabled = true,
                    createdAt = now
                ) to wizardJson.encodeToString(SftpCredentialsConfig.serializer(), cfg)
            }

            else -> null
        }
    }

    val payload = buildPayload(selectedType)
    val selectedOption = options.firstOrNull { it.type == selectedType }

    ArzhivaGlassDialog(
        onDismissRequest = onDismiss,
        title = if (selectedOption == null) "Connect a Cloud" else "Connect ${selectedOption.title}",
        subtitle = if (selectedOption == null) "Choose where to save or browse files" else selectedOption.subtitle,
        maxWidth = 540.dp,
        actions = {
            if (selectedType == null) {
                ArzhivaSecondaryButton(text = "Close", onClick = onDismiss)
            } else {
                ArzhivaSecondaryButton(
                    text = "Back",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = {
                        selectedType = null
                        testStatus = null
                    }
                )
                Spacer(Modifier.weight(1f))
                ArzhivaSecondaryButton(
                    text = if (testing) "Testing…" else "Test",
                    enabled = !testing && payload != null,
                    onClick = {
                        val current = payload ?: return@ArzhivaSecondaryButton
                        testing = true
                        testStatus = null
                        scope.launch {
                            val res = try {
                                onTestConnection(current.first, current.second)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                AppResult.Failure(
                                    com.arzhiva.core.common.AppError.TransferFailed(
                                        e.message ?: "Connection failed"
                                    )
                                )
                            }
                            testing = false
                            testStatus = when (res) {
                                is AppResult.Success -> true to "Connected successfully"
                                is AppResult.Failure -> false to when (val text = res.error.toUiText()) {
                                    is UiText.Plain -> text.value
                                    else -> "Connection failed"
                                }
                            }
                        }
                    }
                )
                Spacer(Modifier.width(8.dp))
                ArzhivaPrimaryButton(
                    text = "Connect",
                    enabled = !testing && payload != null,
                    onClick = {
                        val current = payload ?: return@ArzhivaPrimaryButton
                        onSave(current.first, current.second)
                    }
                )
            }
        }
    ) {
        AnimatedContent(
            targetState = selectedType,
            transitionSpec = {
                fadeIn(ArzhivaMotion.microTween()) togetherWith fadeOut(ArzhivaMotion.microTween())
            },
            label = "addCloudStep"
        ) { step ->
            if (step == null) {
                // Step 1: Big Visual Cloud Picker Grid (2 columns)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    options.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { option ->
                                CloudOptionCard(
                                    option = option,
                                    onClick = {
                                        if (option.type == StorageProviderType.TELEGRAM) {
                                            onDismiss()
                                            onConnectTelegram()
                                        } else {
                                            selectedType = option.type
                                            testStatus = null
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                // Step 2: Focused Form for Selected Provider
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArzhivaGlassTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        placeholder = "Optional name",
                        label = "Name",
                        modifier = Modifier.fillMaxWidth()
                    )

                    when (step) {
                        StorageProviderType.LOCAL -> {
                            val folderPicker = LocalFolderPicker.current
                            ArzhivaGlassTextField(
                                value = localRootPath,
                                onValueChange = { localRootPath = it },
                                placeholder = "/storage/emulated/0/Documents or ~/Archive",
                                label = "Folder Path",
                                forceLtrInput = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            ArzhivaSecondaryButton(
                                text = "Choose Folder…",
                                icon = Icons.Filled.FolderOpen,
                                onClick = {
                                    folderPicker.pick { result ->
                                        if (result is PickResult.Picked) {
                                            localRootPath = result.path
                                            if (displayName.isBlank()) {
                                                displayName = result.path.trimEnd('/', '\\')
                                                    .substringAfterLast('/')
                                                    .substringAfterLast('\\')
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        StorageProviderType.S3 -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                S3Preset.entries.forEach { preset ->
                                    ArzhivaFilterChip(
                                        label = preset.label,
                                        selected = s3Preset == preset,
                                        onClick = {
                                            s3Preset = preset
                                            s3Endpoint = preset.defaultEndpoint
                                            s3Region = preset.defaultRegion
                                            s3PathStyle = preset.defaultPathStyle
                                            testStatus = null
                                        }
                                    )
                                }
                            }
                            ArzhivaGlassTextField(
                                value = s3Endpoint,
                                onValueChange = { raw ->
                                    val parsed = S3EndpointNormalizer.normalize(
                                        rawEndpoint = raw,
                                        rawBucket = s3Bucket,
                                        rawRegion = s3Region
                                    )
                                    val pastedFullBucketLink =
                                        raw.contains("s3.", ignoreCase = true) &&
                                            parsed.bucket.isNotBlank() &&
                                            parsed.bucket != s3Bucket.trim()
                                    if (pastedFullBucketLink) {
                                        s3Endpoint = parsed.endpointUrl
                                        if (s3Bucket.isBlank()) s3Bucket = parsed.bucket
                                        s3Region = parsed.region
                                    } else {
                                        s3Endpoint = raw
                                        if (parsed.region.isNotBlank() && parsed.region != "us-east-1" && parsed.region != s3Region) {
                                            s3Region = parsed.region
                                        }
                                    }
                                    testStatus = null
                                },
                                placeholder = s3Preset.endpointExample,
                                label = "Server Address (Endpoint)",
                                supportingText = "Paste your storage address or full bucket link (https:// is added automatically)",
                                modifier = Modifier.fillMaxWidth()
                            )
                            ArzhivaGlassTextField(
                                value = s3Bucket,
                                onValueChange = {
                                    s3Bucket = it
                                    testStatus = null
                                },
                                placeholder = "e.g. my-photos",
                                label = "Bucket Name",
                                supportingText = "The bucket name from your cloud dashboard",
                                modifier = Modifier.fillMaxWidth()
                            )
                            ArzhivaGlassTextField(
                                value = s3AccessKey,
                                onValueChange = {
                                    s3AccessKey = it
                                    testStatus = null
                                },
                                placeholder = "Paste Access Key",
                                label = "Access Key",
                                modifier = Modifier.fillMaxWidth()
                            )
                            ArzhivaGlassTextField(
                                value = s3SecretKey,
                                onValueChange = {
                                    s3SecretKey = it
                                    testStatus = null
                                },
                                placeholder = "Paste Secret Key",
                                label = "Secret Key",
                                visualTransformation = if (s3ShowSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                trailing = {
                                    IconButton(onClick = { s3ShowSecret = !s3ShowSecret }) {
                                        Icon(
                                            imageVector = if (s3ShowSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = if (s3ShowSecret) "Hide secret key" else "Show secret key",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            ArzhivaSecondaryButton(
                                text = if (s3ShowAdvanced) "Hide advanced options" else "Advanced options (Region, Subfolder)",
                                onClick = { s3ShowAdvanced = !s3ShowAdvanced },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (s3ShowAdvanced) {
                                ArzhivaGlassTextField(
                                    value = s3Region,
                                    onValueChange = { s3Region = it },
                                    placeholder = s3Preset.defaultRegion,
                                    label = "Region (auto-filled)",
                                    modifier = Modifier.fillMaxWidth()
                                )
                                val prefixLooksLikeUrl = s3Prefix.trim().startsWith("http://", ignoreCase = true) ||
                                    s3Prefix.trim().startsWith("https://", ignoreCase = true)
                                ArzhivaGlassTextField(
                                    value = s3Prefix,
                                    onValueChange = { s3Prefix = it },
                                    placeholder = "Leave empty for whole bucket (e.g. photos)",
                                    label = "Subfolder inside bucket (optional)",
                                    isError = prefixLooksLikeUrl,
                                    supportingText = if (prefixLooksLikeUrl) {
                                        "Do not paste a website URL here — leave empty to see the whole bucket."
                                    } else {
                                        "Optional: only fill this to open one folder inside your bucket"
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Path-Style URLs",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.inkSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ArzhivaGlassSwitch(
                                        checked = s3PathStyle,
                                        onCheckedChange = { s3PathStyle = it }
                                    )
                                }
                            }
                        }

                        StorageProviderType.WEBDAV -> {
                            ArzhivaGlassTextField(
                                value = webDavUrl,
                                onValueChange = { webDavUrl = it },
                                placeholder = "https://cloud.example.com/remote.php/dav/files/user",
                                label = "Server URL",
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArzhivaGlassTextField(
                                    value = webDavUsername,
                                    onValueChange = { webDavUsername = it },
                                    placeholder = "Username",
                                    label = "Username",
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaGlassTextField(
                                    value = webDavPassword,
                                    onValueChange = { webDavPassword = it },
                                    placeholder = "Password",
                                    label = "Password",
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ArzhivaGlassTextField(
                                value = webDavRootPath,
                                onValueChange = { webDavRootPath = it },
                                placeholder = "Optional subfolder",
                                label = "Folder",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        StorageProviderType.SMB -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArzhivaGlassTextField(
                                    value = smbHost,
                                    onValueChange = { smbHost = it },
                                    placeholder = "192.168.1.10",
                                    label = "Address / IP",
                                    modifier = Modifier.weight(2f)
                                )
                                ArzhivaGlassTextField(
                                    value = smbPort,
                                    onValueChange = { smbPort = it.filter(Char::isDigit) },
                                    placeholder = "445",
                                    label = "Port",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArzhivaGlassTextField(
                                    value = smbShare,
                                    onValueChange = { smbShare = it },
                                    placeholder = "Media",
                                    label = "Shared Folder",
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaGlassTextField(
                                    value = smbDomain,
                                    onValueChange = { smbDomain = it },
                                    placeholder = "Optional",
                                    label = "Workgroup",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArzhivaGlassTextField(
                                    value = smbUsername,
                                    onValueChange = { smbUsername = it },
                                    placeholder = "Guest if blank",
                                    label = "Username",
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaGlassTextField(
                                    value = smbPassword,
                                    onValueChange = { smbPassword = it },
                                    placeholder = "Password",
                                    label = "Password",
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ArzhivaGlassTextField(
                                value = smbRootPath,
                                onValueChange = { smbRootPath = it },
                                placeholder = "Optional subfolder",
                                label = "Subfolder",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        StorageProviderType.SFTP -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArzhivaGlassTextField(
                                    value = sftpHost,
                                    onValueChange = { sftpHost = it },
                                    placeholder = "server.example.com",
                                    label = "Server / IP",
                                    modifier = Modifier.weight(2f)
                                )
                                ArzhivaGlassTextField(
                                    value = sftpPort,
                                    onValueChange = { sftpPort = it.filter(Char::isDigit) },
                                    placeholder = "22",
                                    label = "Port",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArzhivaGlassTextField(
                                    value = sftpUsername,
                                    onValueChange = { sftpUsername = it },
                                    placeholder = "Username",
                                    label = "Username",
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaGlassTextField(
                                    value = sftpPassword,
                                    onValueChange = { sftpPassword = it },
                                    placeholder = "Password",
                                    label = "Password",
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ArzhivaGlassTextField(
                                value = sftpRootPath,
                                onValueChange = { sftpRootPath = it },
                                placeholder = "/",
                                label = "Start Folder",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        else -> Unit
                    }

                    testStatus?.let { (ok, msg) ->
                        Row(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ArzhivaBadgeChip(
                                text = if (ok) "Ready" else "Failed",
                                tone = if (ok) ArzhivaTone.SUCCESS else ArzhivaTone.DANGER
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ok) palette.statusSuccess else palette.statusDanger
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudOptionCard(
    option: CloudOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalArzhivaPalette.current
    val (tint, bg) = when (option.type) {
        StorageProviderType.TELEGRAM -> palette.accentPrimary to palette.accentSubtle
        StorageProviderType.S3 -> palette.telemetryCobalt to palette.telemetryCobaltSubtle
        StorageProviderType.WEBDAV -> palette.statusSuccess to palette.statusSuccessSubtle
        StorageProviderType.SMB -> palette.vaultAmber to palette.vaultAmberSubtle
        StorageProviderType.SFTP -> palette.accentPrimary to palette.accentSubtle
        else -> palette.inkSecondary to palette.surfaceOverlay
    }
    ArzhivaGlassSurface(
        variant = ArzhivaGlassVariant.ELEVATED,
        shape = RoundedCornerShape(16.dp),
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = option.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = option.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

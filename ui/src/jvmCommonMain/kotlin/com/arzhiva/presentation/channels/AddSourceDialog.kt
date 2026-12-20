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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.arzhiva.core.common.AppResult
import com.arzhiva.domain.storage.GoogleDriveCredentialsConfig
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
import com.arzhiva.presentation.platform.system.GoogleDriveAuthRequest
import com.arzhiva.presentation.platform.system.LocalGoogleDriveAuthLauncher
import com.arzhiva.presentation.platform.system.LocalGoogleDriveOAuthClientConfig
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import com.arzhiva.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.common_back
import com.arzhiva.resources.common_optional
import com.arzhiva.resources.common_close
import com.arzhiva.resources.common_connect
import com.arzhiva.resources.common_folder
import com.arzhiva.resources.common_name
import com.arzhiva.resources.common_password
import com.arzhiva.resources.common_port
import com.arzhiva.resources.common_subfolder
import com.arzhiva.resources.common_username
import com.arzhiva.resources.provider_google_drive
import com.arzhiva.resources.src_access_key
import com.arzhiva.resources.src_connect_provider_title
import com.arzhiva.resources.src_gdrive_advanced_hide
import com.arzhiva.resources.src_gdrive_adv_guide_body
import com.arzhiva.resources.src_gdrive_adv_guide_note
import com.arzhiva.resources.src_gdrive_adv_guide_title
import com.arzhiva.resources.src_gdrive_advanced_show
import com.arzhiva.resources.src_gdrive_connected_account
import com.arzhiva.resources.src_gdrive_default_name
import com.arzhiva.resources.src_gdrive_desc_byok
import com.arzhiva.resources.src_gdrive_desc_default
import com.arzhiva.resources.src_gdrive_reconnect_btn
import com.arzhiva.resources.src_gdrive_scope_file
import com.arzhiva.resources.src_gdrive_scope_full
import com.arzhiva.resources.src_gdrive_signin_btn
import com.arzhiva.resources.src_gdrive_signin_failed
import com.arzhiva.resources.src_gdrive_waiting_btn
import com.arzhiva.resources.src_test_btn
import com.arzhiva.resources.src_test_connected_ok
import com.arzhiva.resources.src_test_connection_failed
import com.arzhiva.resources.src_test_failed
import com.arzhiva.resources.src_test_ready
import com.arzhiva.resources.src_testing_btn
import com.arzhiva.resources.src_wizard_subtitle
import com.arzhiva.resources.src_wizard_title
import com.arzhiva.resources.src_access_key_hint
import com.arzhiva.resources.src_address_ip
import com.arzhiva.resources.src_bucket_hint
import com.arzhiva.resources.src_bucket_name
import com.arzhiva.resources.src_bucket_subfolder
import com.arzhiva.resources.src_bucket_subfolder_hint
import com.arzhiva.resources.src_choose_folder
import com.arzhiva.resources.src_client_secret_hint
import com.arzhiva.resources.src_client_secret_opt
import com.arzhiva.resources.src_endpoint_hint
import com.arzhiva.resources.src_endpoint_label
import com.arzhiva.resources.src_folder_path
import com.arzhiva.resources.src_gdrive_subtitle
import com.arzhiva.resources.src_guest_if_blank
import com.arzhiva.resources.src_local_subtitle
import com.arzhiva.resources.src_local_title
import com.arzhiva.resources.src_oauth_client_id
import com.arzhiva.resources.src_oauth_client_id_hint
import com.arzhiva.resources.src_optional_name
import com.arzhiva.resources.src_optional_subfolder
import com.arzhiva.resources.src_path_style_urls
import com.arzhiva.resources.src_region_auto
import com.arzhiva.resources.src_s3_subtitle
import com.arzhiva.resources.src_s3_title
import com.arzhiva.resources.src_secret_key
import com.arzhiva.resources.src_secret_key_hint
import com.arzhiva.resources.src_server_ip
import com.arzhiva.resources.src_server_url
import com.arzhiva.resources.src_sftp_subtitle
import com.arzhiva.resources.src_sftp_title
import com.arzhiva.resources.src_shared_folder
import com.arzhiva.resources.src_signed_in
import com.arzhiva.resources.src_smb_subtitle
import com.arzhiva.resources.src_smb_title
import com.arzhiva.resources.src_start_folder
import com.arzhiva.resources.src_telegram_subtitle
import com.arzhiva.resources.src_telegram_title
import com.arzhiva.resources.src_webdav_subtitle
import com.arzhiva.resources.src_webdav_title
import com.arzhiva.resources.src_workgroup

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
    onDismiss: () -> Unit,
    initialType: StorageProviderType? = null
) {
    val palette = LocalArzhivaPalette.current
    val scope = rememberCoroutineScope()
    val googleDriveAuthLauncher = LocalGoogleDriveAuthLauncher.current
    val defaultGoogleOAuth = LocalGoogleDriveOAuthClientConfig.current

    var selectedType by remember(initialType) { mutableStateOf(initialType) }
    val draftSourceId = remember(selectedType) {
        selectedType?.let { "${it.name.lowercase()}:${UUID.randomUUID().toString().take(8)}" }.orEmpty()
    }
    var displayName by remember { mutableStateOf("") }

    // Google Drive
    // Default mode uses the built-in 1-click OAuth Client ID with free `drive.file` scope.
    // Advanced mode (BYOK) always enables Full Drive (`drive`) scope automatically with no extra toggle.
    var gdriveCustomClientId by remember { mutableStateOf("") }
    var gdriveClientSecret by remember { mutableStateOf("") }
    var gdriveShowSecret by remember { mutableStateOf(false) }
    var gdriveShowAdvanced by remember { mutableStateOf(!defaultGoogleOAuth.isConfigured) }
    var gdriveSigningIn by remember { mutableStateOf(false) }
    var gdriveAuthConfig by remember { mutableStateOf<GoogleDriveCredentialsConfig?>(null) }
    var gdriveAuthError by remember { mutableStateOf<String?>(null) }
    val effectiveGDriveClientId = if (gdriveShowAdvanced) gdriveCustomClientId.trim() else defaultGoogleOAuth.clientId.trim()
    val effectiveGDriveClientSecret = if (gdriveShowAdvanced) gdriveClientSecret.trim() else defaultGoogleOAuth.clientSecret.trim()
    val effectiveGDriveFullScope = gdriveShowAdvanced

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

    val options = listOf(
        CloudOption(
            type = StorageProviderType.GOOGLE_DRIVE,
            title = stringResource(Res.string.provider_google_drive),
            subtitle = stringResource(Res.string.src_gdrive_subtitle),
            icon = Icons.Filled.Cloud
        ),
        CloudOption(
            type = StorageProviderType.TELEGRAM,
            title = stringResource(Res.string.src_telegram_title),
            subtitle = stringResource(Res.string.src_telegram_subtitle),
            icon = Icons.Filled.CloudQueue
        ),
        CloudOption(
            type = StorageProviderType.S3,
            title = stringResource(Res.string.src_s3_title),
            subtitle = stringResource(Res.string.src_s3_subtitle),
            icon = Icons.Filled.Cloud
        ),
        CloudOption(
            type = StorageProviderType.WEBDAV,
            title = stringResource(Res.string.src_webdav_title),
            subtitle = stringResource(Res.string.src_webdav_subtitle),
            icon = Icons.Filled.CloudSync
        ),
        CloudOption(
            type = StorageProviderType.SMB,
            title = stringResource(Res.string.src_smb_title),
            subtitle = stringResource(Res.string.src_smb_subtitle),
            icon = Icons.Filled.Storage
        ),
        CloudOption(
            type = StorageProviderType.SFTP,
            title = stringResource(Res.string.src_sftp_title),
            subtitle = stringResource(Res.string.src_sftp_subtitle),
            icon = Icons.Filled.Lock
        ),
        CloudOption(
            type = StorageProviderType.LOCAL,
            title = stringResource(Res.string.src_local_title),
            subtitle = stringResource(Res.string.src_local_subtitle),
            icon = Icons.Filled.FolderOpen
        )
    )

    fun buildPayload(type: StorageProviderType?): Pair<StorageSource, String?>? {
        if (type == null || type == StorageProviderType.TELEGRAM) return null
        val now = System.currentTimeMillis()
        val id = draftSourceId.ifBlank { "${type.name.lowercase()}:${UUID.randomUUID().toString().take(8)}" }
        return when (type) {
            StorageProviderType.GOOGLE_DRIVE -> {
                val cfg = gdriveAuthConfig ?: return null
                val name = displayName.trim().ifBlank {
                    cfg.accountEmail.takeIf { it.isNotBlank() }?.let { "Google Drive ($it)" }
                        ?: "Google Drive"
                }
                val rootLabel = if (cfg.useFullDriveScope) null else cfg.rootFolderName.ifBlank { null }
                StorageSource(
                    id = id,
                    type = StorageProviderType.GOOGLE_DRIVE,
                    displayName = name,
                    rootPath = rootLabel,
                    endpoint = "https://www.googleapis.com/drive/v3",
                    credentialsKey = id,
                    isEnabled = true,
                    createdAt = now
                ) to wizardJson.encodeToString(GoogleDriveCredentialsConfig.serializer(), cfg)
            }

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
    val testConnectedOkText = stringResource(Res.string.src_test_connected_ok)
    val testConnectionFailedText = stringResource(Res.string.src_test_connection_failed)
    val gdriveSigninFailedText = stringResource(Res.string.src_gdrive_signin_failed)
    val gdriveDefaultNameFormat = stringResource(Res.string.src_gdrive_default_name)

    val launchGoogleSignIn: () -> Unit = {
        gdriveSigningIn = true
        gdriveAuthError = null
        testStatus = null
        scope.launch {
            val res = try {
                googleDriveAuthLauncher.authorize(
                    GoogleDriveAuthRequest(
                        clientId = effectiveGDriveClientId,
                        clientSecret = effectiveGDriveClientSecret,
                        useFullDriveScope = effectiveGDriveFullScope,
                        rootFolderName = GoogleDriveCredentialsConfig.DEFAULT_ROOT_FOLDER_NAME
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppResult.Failure(
                    com.arzhiva.core.common.AppError.AuthenticationFailed(
                        e.message ?: gdriveSigninFailedText
                    )
                )
            }
            gdriveSigningIn = false
            when (res) {
                is AppResult.Success -> {
                    val cfg = res.value
                    gdriveAuthConfig = cfg
                    val resolvedName = displayName.trim().ifBlank {
                        if (cfg.accountEmail.isNotBlank()) {
                            gdriveDefaultNameFormat.replace("%1\$s", cfg.accountEmail)
                        } else {
                            selectedOption?.title ?: "Google Drive"
                        }
                    }
                    displayName = resolvedName
                    val id = draftSourceId.ifBlank {
                        "${StorageProviderType.GOOGLE_DRIVE.name.lowercase()}:${UUID.randomUUID().toString().take(8)}"
                    }
                    val rootLabel = if (cfg.useFullDriveScope) null else cfg.rootFolderName.ifBlank { null }
                    val source = StorageSource(
                        id = id,
                        type = StorageProviderType.GOOGLE_DRIVE,
                        displayName = resolvedName,
                        rootPath = rootLabel,
                        endpoint = "https://www.googleapis.com/drive/v3",
                        credentialsKey = id,
                        isEnabled = true,
                        createdAt = System.currentTimeMillis()
                    )
                    val secretJson = wizardJson.encodeToString(
                        GoogleDriveCredentialsConfig.serializer(),
                        cfg
                    )
                    onSave(source, secretJson)
                }
                is AppResult.Failure -> {
                    gdriveAuthError = when (val text = res.error.toUiText()) {
                        is UiText.Plain -> text.value
                        else -> gdriveSigninFailedText
                    }
                }
            }
        }
    }

    ArzhivaGlassDialog(
        onDismissRequest = { if (!gdriveSigningIn) onDismiss() },
        title = if (selectedOption == null) {
            stringResource(Res.string.src_wizard_title)
        } else {
            stringResource(Res.string.src_connect_provider_title, selectedOption.title)
        },
        subtitle = if (selectedOption == null) {
            stringResource(Res.string.src_wizard_subtitle)
        } else {
            selectedOption.subtitle
        },
        maxWidth = 540.dp,
        actions = {
            if (selectedType == null) {
                ArzhivaSecondaryButton(text = stringResource(Res.string.common_close), onClick = onDismiss)
            } else if (selectedType == StorageProviderType.GOOGLE_DRIVE) {
                // Keep the primary Google Sign-In CTA pinned at the bottom so it stays
                // unmistakable even while scrolled inside Advanced BYOK settings.
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_back),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    enabled = !gdriveSigningIn,
                    onClick = {
                        selectedType = null
                        testStatus = null
                    }
                )
                Spacer(Modifier.width(10.dp))
                ArzhivaPrimaryButton(
                    text = if (gdriveSigningIn) {
                        stringResource(Res.string.src_gdrive_waiting_btn)
                    } else if (gdriveAuthConfig != null) {
                        stringResource(Res.string.src_gdrive_reconnect_btn)
                    } else {
                        stringResource(Res.string.src_gdrive_signin_btn)
                    },
                    icon = Icons.Filled.Cloud,
                    loading = gdriveSigningIn,
                    enabled = !gdriveSigningIn && effectiveGDriveClientId.isNotBlank(),
                    onClick = launchGoogleSignIn,
                    modifier = Modifier.weight(1f)
                )
            } else {
                ArzhivaSecondaryButton(
                    text = stringResource(Res.string.common_back),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = {
                        selectedType = null
                        testStatus = null
                    }
                )
                Spacer(Modifier.weight(1f))
                ArzhivaSecondaryButton(
                    text = if (testing) stringResource(Res.string.src_testing_btn) else stringResource(Res.string.src_test_btn),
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
                                        e.message ?: testConnectionFailedText
                                    )
                                )
                            }
                            testing = false
                            testStatus = when (res) {
                                is AppResult.Success -> true to testConnectedOkText
                                is AppResult.Failure -> false to when (val text = res.error.toUiText()) {
                                    is UiText.Plain -> text.value
                                    else -> testConnectionFailedText
                                }
                            }
                        }
                    }
                )
                Spacer(Modifier.width(8.dp))
                ArzhivaPrimaryButton(
                    text = stringResource(Res.string.common_connect),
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
                        .heightIn(max = 500.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArzhivaGlassTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        placeholder = stringResource(Res.string.src_optional_name),
                        label = stringResource(Res.string.common_name),
                        modifier = Modifier.fillMaxWidth()
                    )

                    when (step) {
                        StorageProviderType.GOOGLE_DRIVE -> {
                            val activeAuth = gdriveAuthConfig
                            if (activeAuth != null) {
                                ArzhivaGlassSurface(
                                    variant = ArzhivaGlassVariant.ELEVATED,
                                    shape = RoundedCornerShape(14.dp),
                                    accentBorder = true,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Cloud,
                                            contentDescription = null,
                                            tint = palette.accentPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = activeAuth.accountEmail.ifBlank { stringResource(Res.string.src_gdrive_connected_account) },
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (activeAuth.useFullDriveScope) {
                                                    stringResource(Res.string.src_gdrive_scope_full)
                                                } else {
                                                    stringResource(Res.string.src_gdrive_scope_file)
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.inkSecondary
                                            )
                                        }
                                        ArzhivaBadgeChip(text = stringResource(Res.string.src_signed_in), tone = ArzhivaTone.SUCCESS)
                                    }
                                }
                            } else {
                                Text(
                                    text = if (defaultGoogleOAuth.isConfigured) {
                                        stringResource(Res.string.src_gdrive_desc_default)
                                    } else {
                                        stringResource(Res.string.src_gdrive_desc_byok)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }

                            gdriveAuthError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.statusDanger
                                )
                            }

                            ArzhivaSecondaryButton(
                                text = if (gdriveShowAdvanced) {
                                    stringResource(Res.string.src_gdrive_advanced_hide)
                                } else {
                                    stringResource(Res.string.src_gdrive_advanced_show)
                                },
                                onClick = { gdriveShowAdvanced = !gdriveShowAdvanced },
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (gdriveShowAdvanced) {
                                ArzhivaGlassSurface(
                                    variant = ArzhivaGlassVariant.TINTED,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.src_gdrive_adv_guide_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.inkPrimary
                                        )
                                        val guideRaw = stringResource(Res.string.src_gdrive_adv_guide_body)
                                        val uriHandler = LocalUriHandler.current
                                        val consoleHost = "console.cloud.google.com"
                                        val guideAnnotated = remember(guideRaw, palette.accentPrimary) {
                                            buildAnnotatedString {
                                                append(guideRaw)
                                                val start = guideRaw.indexOf(consoleHost)
                                                if (start >= 0) {
                                                    addLink(
                                                        LinkAnnotation.Clickable(
                                                            tag = "gdrive_console",
                                                            styles = TextLinkStyles(
                                                                style = SpanStyle(
                                                                    color = palette.accentPrimary,
                                                                    textDecoration = TextDecoration.Underline,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                            ),
                                                            linkInteractionListener = {
                                                                runCatching {
                                                                    uriHandler.openUri("https://console.cloud.google.com")
                                                                }
                                                            }
                                                        ),
                                                        start = start,
                                                        end = start + consoleHost.length
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = guideAnnotated,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                        Text(
                                            text = stringResource(Res.string.src_gdrive_adv_guide_note),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accentPrimary
                                        )
                                    }
                                }
                                ArzhivaGlassTextField(
                                    value = gdriveCustomClientId,
                                    onValueChange = { gdriveCustomClientId = it },
                                    placeholder = "xxxx.apps.googleusercontent.com",
                                    label = stringResource(Res.string.src_oauth_client_id),
                                    forceLtrInput = true,
                                    supportingText = stringResource(Res.string.src_oauth_client_id_hint),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                ArzhivaGlassTextField(
                                    value = gdriveClientSecret,
                                    onValueChange = { gdriveClientSecret = it },
                                    placeholder = stringResource(Res.string.src_client_secret_hint),
                                    label = stringResource(Res.string.src_client_secret_opt),
                                    forceLtrInput = true,
                                    visualTransformation = if (gdriveShowSecret) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailing = {
                                        IconButton(onClick = { gdriveShowSecret = !gdriveShowSecret }) {
                                            Icon(
                                                imageVector = if (gdriveShowSecret) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = if (gdriveShowSecret) "Hide secret" else "Show secret",
                                                tint = palette.inkSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        StorageProviderType.LOCAL -> {
                            val folderPicker = LocalFolderPicker.current
                            ArzhivaGlassTextField(
                                value = localRootPath,
                                onValueChange = { localRootPath = it },
                                placeholder = "/storage/emulated/0/Documents or ~/Archive",
                                label = stringResource(Res.string.src_folder_path),
                                forceLtrInput = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            ArzhivaSecondaryButton(
                                text = stringResource(Res.string.src_choose_folder),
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
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                label = stringResource(Res.string.src_endpoint_label),
                                supportingText = stringResource(Res.string.src_endpoint_hint),
                                modifier = Modifier.fillMaxWidth()
                            )
                            ArzhivaGlassTextField(
                                value = s3Bucket,
                                onValueChange = {
                                    s3Bucket = it
                                    testStatus = null
                                },
                                placeholder = "e.g. my-photos",
                                label = stringResource(Res.string.src_bucket_name),
                                supportingText = stringResource(Res.string.src_bucket_hint),
                                modifier = Modifier.fillMaxWidth()
                            )
                            ArzhivaGlassTextField(
                                value = s3AccessKey,
                                onValueChange = {
                                    s3AccessKey = it
                                    testStatus = null
                                },
                                placeholder = stringResource(Res.string.src_access_key_hint),
                                label = stringResource(Res.string.src_access_key),
                                modifier = Modifier.fillMaxWidth()
                            )
                            ArzhivaGlassTextField(
                                value = s3SecretKey,
                                onValueChange = {
                                    s3SecretKey = it
                                    testStatus = null
                                },
                                placeholder = stringResource(Res.string.src_secret_key_hint),
                                label = stringResource(Res.string.src_secret_key),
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
                                    label = stringResource(Res.string.src_region_auto),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                val prefixLooksLikeUrl = s3Prefix.trim().startsWith("http://", ignoreCase = true) ||
                                    s3Prefix.trim().startsWith("https://", ignoreCase = true)
                                ArzhivaGlassTextField(
                                    value = s3Prefix,
                                    onValueChange = { s3Prefix = it },
                                    placeholder = stringResource(Res.string.src_bucket_subfolder_hint),
                                    label = stringResource(Res.string.src_bucket_subfolder),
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
                                        text = stringResource(Res.string.src_path_style_urls),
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
                                label = stringResource(Res.string.src_server_url),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ArzhivaGlassTextField(
                                    value = webDavUsername,
                                    onValueChange = { webDavUsername = it },
                                    placeholder = stringResource(Res.string.common_username),
                                    label = stringResource(Res.string.common_username),
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaGlassTextField(
                                    value = webDavPassword,
                                    onValueChange = { webDavPassword = it },
                                    placeholder = stringResource(Res.string.common_password),
                                    label = stringResource(Res.string.common_password),
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ArzhivaGlassTextField(
                                value = webDavRootPath,
                                onValueChange = { webDavRootPath = it },
                                placeholder = stringResource(Res.string.src_optional_subfolder),
                                label = stringResource(Res.string.common_folder),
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
                                    label = stringResource(Res.string.src_address_ip),
                                    modifier = Modifier.weight(2f)
                                )
                                ArzhivaGlassTextField(
                                    value = smbPort,
                                    onValueChange = { smbPort = it.filter(Char::isDigit) },
                                    placeholder = "445",
                                    label = stringResource(Res.string.common_port),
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
                                    label = stringResource(Res.string.src_shared_folder),
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaGlassTextField(
                                    value = smbDomain,
                                    onValueChange = { smbDomain = it },
                                    placeholder = stringResource(Res.string.common_optional),
                                    label = stringResource(Res.string.src_workgroup),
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
                                    placeholder = stringResource(Res.string.src_guest_if_blank),
                                    label = stringResource(Res.string.common_username),
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaGlassTextField(
                                    value = smbPassword,
                                    onValueChange = { smbPassword = it },
                                    placeholder = stringResource(Res.string.common_password),
                                    label = stringResource(Res.string.common_password),
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ArzhivaGlassTextField(
                                value = smbRootPath,
                                onValueChange = { smbRootPath = it },
                                placeholder = stringResource(Res.string.src_optional_subfolder),
                                label = stringResource(Res.string.common_subfolder),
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
                                    label = stringResource(Res.string.src_server_ip),
                                    modifier = Modifier.weight(2f)
                                )
                                ArzhivaGlassTextField(
                                    value = sftpPort,
                                    onValueChange = { sftpPort = it.filter(Char::isDigit) },
                                    placeholder = "22",
                                    label = stringResource(Res.string.common_port),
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
                                    placeholder = stringResource(Res.string.common_username),
                                    label = stringResource(Res.string.common_username),
                                    modifier = Modifier.weight(1f)
                                )
                                ArzhivaGlassTextField(
                                    value = sftpPassword,
                                    onValueChange = { sftpPassword = it },
                                    placeholder = stringResource(Res.string.common_password),
                                    label = stringResource(Res.string.common_password),
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ArzhivaGlassTextField(
                                value = sftpRootPath,
                                onValueChange = { sftpRootPath = it },
                                placeholder = "/",
                                label = stringResource(Res.string.src_start_folder),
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
                                text = if (ok) stringResource(Res.string.src_test_ready) else stringResource(Res.string.src_test_failed),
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
        StorageProviderType.GOOGLE_DRIVE -> palette.telemetryCobalt to palette.telemetryCobaltSubtle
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

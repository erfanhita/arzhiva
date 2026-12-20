package com.arzhiva.presentation

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.arzhiva.core.common.AppNotifications
import com.arzhiva.core.downloader.UrlExtractorUtils
import com.arzhiva.core.files.PendingShare
import com.arzhiva.core.media.PipController
import com.arzhiva.core.pairing.DevicePairingCodec
import com.arzhiva.domain.repository.SettingsRepository
import com.arzhiva.providers.googledrive.GoogleDriveOAuthCallbackBus
import com.arzhiva.presentation.platform.ProvidePlatformActions
import com.arzhiva.presentation.platform.ProvideTvFocus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

/** BiometricPrompt requires a FragmentActivity. */
class MainActivity : FragmentActivity() {

    private val settingsRepository: SettingsRepository by inject()
    private val pipController: PipController by inject()
    private val googleDriveOAuthCallbackBus: GoogleDriveOAuthCallbackBus by inject()


    /**
     * The launch theme can only name a static color, so the window is repainted with the theme's
     * color to hide the seam.
     */
    private fun applyWindowBackground() {
        val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val dark = nightMode == Configuration.UI_MODE_NIGHT_YES
        val bgColor = Color.parseColor(if (dark) "#080B10" else "#F4F3EE")
        window.setBackgroundDrawable(bgColor.toDrawable())
    }

    private fun observeScreenshotProtection() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                settingsRepository.preferences
                    .map { it.appLockEnabled || it.blockScreenCapture }
                    .distinctUntilChanged()
                    .collect { locked ->
                        if (locked) {
                            window.setFlags(
                                WindowManager.LayoutParams.FLAG_SECURE,
                                WindowManager.LayoutParams.FLAG_SECURE
                            )
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                        pipController.setSecureWindow(locked)
                    }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        pipController.enter(this)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipController.onModeChanged(isInPictureInPictureMode)
    }

    private val pendingShare: PendingShare by inject()

    private val destination = MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val rawViewUri = intent?.takeIf { it.action == Intent.ACTION_VIEW }?.data?.toString()
        if (GoogleDriveOAuthCallbackBus.isGoogleOAuthRedirect(rawViewUri)) {
            Log.i("ArzhivaGDrive", "onIntent redirect received scheme=${intent?.data?.scheme} path=${intent?.data?.path}")
            googleDriveOAuthCallbackBus.offerRedirectUri(rawViewUri!!)
            return
        }
        val pairCode = pairingCodeFrom(intent)
        if (!pairCode.isNullOrBlank()) {
            pendingShare.offerPairingCode(pairCode)
        }
        val shared = sharedUris(intent)
        val viewedHttpUrl = intent?.takeIf { it.action == Intent.ACTION_VIEW }
            ?.data
            ?.takeIf { uri ->
                uri.scheme.equals("http", ignoreCase = true) ||
                    uri.scheme.equals("https", ignoreCase = true)
            }
            ?.toString()
            ?.takeIf { UrlExtractorUtils.isValidHttpUrl(it) }
        val sharedText = intent?.takeIf { it.action == Intent.ACTION_SEND }
            ?.getStringExtra(Intent.EXTRA_TEXT)
        val sharedMediaUrl = viewedHttpUrl ?: if (shared.isEmpty()) {
            UrlExtractorUtils.extractFirstHttpUrl(sharedText)
        } else null

        pendingShare.offer(shared.map { it.toString() })
        if (!sharedMediaUrl.isNullOrBlank()) {
            pendingShare.offerMediaUrl(sharedMediaUrl)
        } else {
            pendingShare.offerText(sharedText)
        }
        destination.value = when {
            shared.isNotEmpty() -> AppNotifications.DESTINATION_FILES
            !sharedMediaUrl.isNullOrBlank() -> AppNotifications.DESTINATION_DOWNLOADER
            !sharedText.isNullOrBlank() -> AppNotifications.DESTINATION_NOTE
            else -> destinationOf(intent)
        }
    }

    private fun pairingCodeFrom(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (!data.scheme.equals("arzhiva", ignoreCase = true)) return null
        val raw = data.getQueryParameter("code") ?: data.toString()
        val normalized = DevicePairingCodec.extractToken(raw)
        return normalized.takeIf { DevicePairingCodec.looksLikePairingPayload(it) }
    }

    private fun sharedUris(intent: Intent?): List<Uri> = when (intent?.action) {
        Intent.ACTION_SEND ->
            listOfNotNull(
                IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java
                )
            )

        Intent.ACTION_SEND_MULTIPLE ->
            IntentCompat.getParcelableArrayListExtra(
                intent,
                Intent.EXTRA_STREAM,
                Uri::class.java
            ).orEmpty()

        else -> emptyList()
    }

    private fun destinationOf(intent: Intent?): String? = intent
        ?.takeIf { it.action == AppNotifications.ACTION_OPEN_DESTINATION }
        ?.getStringExtra(AppNotifications.EXTRA_DESTINATION)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Hand off directly to Arzhiva's branded Compose splash without a double icon animation.
            splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        applyWindowBackground()
        observeScreenshotProtection()
        handleIntent(intent)
        setContent {
            ProvideTvFocus {
                ProvidePlatformActions {
                    ArzhivaApp(
                        pendingShare = pendingShare,
                        notificationDestination = destination.collectAsStateWithLifecycle().value,
                        onDestinationHandled = { destination.value = null }
                    )
                }
            }
        }
    }
}

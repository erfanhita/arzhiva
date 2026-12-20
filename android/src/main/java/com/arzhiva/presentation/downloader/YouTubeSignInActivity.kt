package com.arzhiva.presentation.downloader

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.arzhiva.core.common.AppResult
import com.arzhiva.core.downloader.NetscapeCookieFormatter
import com.arzhiva.domain.downloader.MediaDownloaderEngine
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.util.Locale

/**
 * In-app YouTube sign-in flow so users can authenticate once when YouTube challenges
 * unauthenticated requests with bot verification. Cookies are stored privately in
 * `noBackupFilesDir` and never leave the device.
 */
class YouTubeSignInActivity : ComponentActivity() {

    private val engine: MediaDownloaderEngine by inject()
    private var webView: WebView? = null
    private var saved = false
    private var isFa: Boolean = false
    private var pendingPermissionRequest: PermissionRequest? = null
    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val req = pendingPermissionRequest
        pendingPermissionRequest = null
        if (req != null) {
            val cameraGranted = grants[Manifest.permission.CAMERA] == true ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            val grantable = mutableListOf<String>()
            if (cameraGranted && req.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                grantable.add(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
            }
            if (grantable.isNotEmpty()) {
                req.grant(grantable.toTypedArray())
            } else {
                req.deny()
            }
        }
    }

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        callback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data))
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        isFa = intent.getBooleanExtra(
            EXTRA_IS_PERSIAN,
            Locale.getDefault().language.equals("fa", ignoreCase = true)
        )
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (isFa) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            setBackgroundColor(Color.parseColor("#0B161B"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val hPad = dp(12)
        val vPad = dp(10)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#112128"))
            setPadding(hPad, vPad, hPad, vPad)
        }

        val cancelBtn = Button(this).apply {
            text = if (isFa) "انصراف" else "Cancel"
            setTextColor(Color.parseColor("#B5C9CF"))
            setBackgroundColor(Color.TRANSPARENT)
            isAllCaps = false
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
        }

        val titleView = TextView(this).apply {
            text = if (isFa) "ورود به یوتیوب" else "Sign in to YouTube"
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val saveBtn = Button(this).apply {
            text = if (isFa) "ذخیره و پایان" else "Save & Finish"
            setTextColor(Color.parseColor("#04221F"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2DD4BF"))
                cornerRadius = dp(10).toFloat()
            }
            isAllCaps = false
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener { trySaveCookies(manual = true) }
        }

        topBar.addView(cancelBtn)
        topBar.addView(titleView)
        topBar.addView(saveBtn)

        val progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(3)
            )
        }

        val wv = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setBackgroundColor(Color.parseColor("#0B161B"))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.databaseEnabled = true
            settings.setSupportMultipleWindows(false)
            settings.userAgentString = settings.userAgentString
                .replace("; wv", "")
                .replace("Version/4.0 ", "")
            val selfWebView = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(selfWebView, true)
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                    progressBar.progress = newProgress
                }

                override fun onPermissionRequest(request: PermissionRequest) {
                    if (!isTrustedGoogleOrigin(request.origin)) {
                        request.deny()
                        return
                    }
                    if (!request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                        request.deny()
                        return
                    }
                    if (ContextCompat.checkSelfPermission(
                            this@YouTubeSignInActivity,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                    ) {
                        runOnUiThread {
                            request.grant(arrayOf(PermissionRequest.RESOURCE_VIDEO_CAPTURE))
                        }
                    } else {
                        pendingPermissionRequest?.deny()
                        pendingPermissionRequest = request
                        cameraPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                    }
                }

                override fun onPermissionRequestCanceled(request: PermissionRequest) {
                    if (pendingPermissionRequest === request) {
                        pendingPermissionRequest = null
                    }
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = filePathCallback
                    val intent = fileChooserParams?.createIntent() ?: run {
                        pendingFileCallback?.onReceiveValue(null)
                        pendingFileCallback = null
                        return false
                    }
                    return try {
                        fileChooserLauncher.launch(intent)
                        true
                    } catch (_: Exception) {
                        pendingFileCallback?.onReceiveValue(null)
                        pendingFileCallback = null
                        false
                    }
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    return false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    val lower = url.orEmpty().lowercase()
                    if (lower.startsWith("https://m.youtube.com") || lower.startsWith("https://www.youtube.com")) {
                        if (!lower.contains("/signin")) {
                            trySaveCookies(manual = false)
                        }
                    }
                }
            }
            loadUrl(SIGN_IN_URL)
        }
        webView = wv

        root.addView(topBar)
        root.addView(progressBar)
        root.addView(wv)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            topBar.setPadding(hPad + bars.left, vPad + bars.top, hPad + bars.right, vPad)
            root.setPadding(0, 0, 0, bars.bottom)
            insets
        }
        setContentView(root)
    }

    private fun trySaveCookies(manual: Boolean) {
        if (saved) return
        val cm = CookieManager.getInstance()
        cm.flush()
        val domainMap = linkedMapOf<String, String>()
        for (origin in COOKIE_ORIGINS) {
            val header = cm.getCookie(origin)
            if (!header.isNullOrBlank()) {
                domainMap[origin] = header
            }
        }
        val netscape = NetscapeCookieFormatter.formatFromDomainCookies(domainMap)
        if (!NetscapeCookieFormatter.hasYouTubeAuthCookies(netscape)) {
            if (manual) {
                Toast.makeText(
                    this,
                    if (isFa) "لطفاً ابتدا وارد حساب یوتیوب شوید" else "Please finish signing in to YouTube first",
                    Toast.LENGTH_SHORT
                ).show()
            }
            return
        }
        saved = true
        lifecycleScope.launch {
            when (val res = engine.saveYouTubeCookies(netscape)) {
                is AppResult.Success -> {
                    setResult(Activity.RESULT_OK)
                    finish()
                }
                is AppResult.Failure -> {
                    saved = false
                    Toast.makeText(this@YouTubeSignInActivity, res.error.toString(), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun isTrustedGoogleOrigin(origin: Uri?): Boolean {
        if (origin == null || !origin.scheme.equals("https", ignoreCase = true)) return false
        val host = origin.host?.lowercase() ?: return false
        return host == "google.com" ||
            host == "youtube.com" ||
            host.endsWith(".google.com") ||
            host.endsWith(".youtube.com")
    }

    override fun onDestroy() {
        pendingPermissionRequest?.deny()
        pendingPermissionRequest = null
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_IS_PERSIAN = "extra_is_persian"
        private const val SIGN_IN_URL =
            "https://m.youtube.com/signin?action_handle_signin=true&app=m&next=https%3A%2F%2Fm.youtube.com%2F"
        private val COOKIE_ORIGINS = listOf(
            "https://www.youtube.com",
            "https://m.youtube.com",
            "https://youtube.com",
            "https://google.com",
            "https://accounts.google.com"
        )
    }
}

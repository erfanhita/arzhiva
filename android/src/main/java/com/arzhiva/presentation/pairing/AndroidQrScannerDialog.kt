package com.arzhiva.presentation.pairing

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import com.arzhiva.presentation.designsystem.icons.ArzhivaIcons as Icons
import com.arzhiva.presentation.designsystem.icons.filled.Close
import com.arzhiva.presentation.designsystem.icons.filled.FlashOff
import com.arzhiva.presentation.designsystem.icons.filled.FlashOn
import com.arzhiva.presentation.designsystem.icons.filled.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.arzhiva.core.pairing.DevicePairingCodec
import com.arzhiva.presentation.components.qr.QrDecoder
import com.arzhiva.presentation.designsystem.LocalArzhivaPalette
import com.arzhiva.presentation.designsystem.ArzhivaGlassIconButton
import com.arzhiva.presentation.designsystem.ArzhivaGlassSurface
import com.arzhiva.presentation.designsystem.ArzhivaGlassVariant
import com.arzhiva.presentation.designsystem.ArzhivaSecondaryButton
import com.arzhiva.presentation.designsystem.ArzhivaSpacing
import com.arzhiva.presentation.designsystem.ArzhivaTone
import com.arzhiva.presentation.platform.picker.LocalImagePicker
import com.arzhiva.presentation.platform.picker.PickResult
import com.arzhiva.presentation.platform.qr.QrScanResult
import com.arzhiva.presentation.platform.qr.decodeQrFromImagePath
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.arzhiva.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.arzhiva.resources.common_cancel
import com.arzhiva.resources.qr_close_scanner
import com.arzhiva.resources.qr_pick_image
import com.arzhiva.resources.qr_scan_title
import com.arzhiva.resources.qr_toggle_flash

@Composable
fun AndroidQrScannerDialog(
    onResult: (QrScanResult) -> Unit
) {
    val palette = LocalArzhivaPalette.current
    val context = LocalContext.current
    val imagePicker = LocalImagePicker.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var torchEnabled by remember { mutableStateOf(false) }
    var hasTorch by remember { mutableStateOf(false) }
    var statusMessage by remember {
        mutableStateOf("Point camera at the QR code on your other device")
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var controller by remember { mutableStateOf<CameraQrController?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            controller?.release()
            controller = null
        }
    }

    Dialog(
        onDismissRequest = { onResult(QrScanResult.Canceled) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    TextureView(ctx).also { tv ->
                        val ctrl = CameraQrController(
                            context = ctx,
                            textureView = tv,
                            onTorchSupportChanged = { supported ->
                                mainHandler.post { hasTorch = supported }
                            },
                            onQrTextDetected = { raw ->
                                if (DevicePairingCodec.looksLikePairingPayload(raw)) {
                                    mainHandler.post {
                                        onResult(QrScanResult.Scanned(DevicePairingCodec.extractToken(raw)))
                                    }
                                    true
                                } else {
                                    mainHandler.post {
                                        statusMessage = "Not a ARZHIVA QR code — scan the code inside Sync Phone / PC"
                                    }
                                    false
                                }
                            },
                            onError = { msg ->
                                mainHandler.post { cameraError = msg }
                            }
                        )
                        controller = ctrl
                        ctrl.start()
                    }
                }
            )

            // Dark viewfinder mask with clear square window & teal corners
            ScannerReticleOverlay(accentColor = palette.accentPrimary)

            // Top floating glass bar with safe area insets
            ArzhivaGlassSurface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.statusBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                variant = ArzhivaGlassVariant.CHROME,
                shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ArzhivaGlassIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = stringResource(Res.string.qr_close_scanner),
                        onClick = { onResult(QrScanResult.Canceled) }
                    )
                    Text(
                        text = stringResource(Res.string.qr_scan_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary
                    )
                    if (hasTorch) {
                        ArzhivaGlassIconButton(
                            icon = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                            contentDescription = stringResource(Res.string.qr_toggle_flash),
                            tone = if (torchEnabled) ArzhivaTone.AMBER else ArzhivaTone.NEUTRAL,
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                controller?.setTorch(next)
                            }
                        )
                    } else {
                        Spacer(Modifier.size(42.dp))
                    }
                }
            }

            // Bottom floating glass HUD + image picker fallback
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ArzhivaGlassSurface(
                    variant = if (cameraError != null) ArzhivaGlassVariant.DANGER_TINTED else ArzhivaGlassVariant.FROSTED,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusCard),
                    accentBorder = cameraError == null
                ) {
                    Text(
                        text = cameraError ?: statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (cameraError != null) palette.statusDanger else palette.inkPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }

                ArzhivaGlassSurface(
                    variant = ArzhivaGlassVariant.CHROME,
                    shape = RoundedCornerShape(ArzhivaSpacing.RadiusSheet)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.qr_pick_image),
                            icon = Icons.Filled.PhotoLibrary,
                            tone = ArzhivaTone.TEAL,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                imagePicker.pick { result ->
                                    when (result) {
                                        is PickResult.Picked -> {
                                            scope.launch {
                                                val decoded = withContext(Dispatchers.IO) {
                                                    decodeQrFromImagePath(result.path)
                                                }
                                                if (decoded != null && DevicePairingCodec.looksLikePairingPayload(decoded)) {
                                                    onResult(QrScanResult.Scanned(DevicePairingCodec.extractToken(decoded)))
                                                } else {
                                                    statusMessage = "No ARZHIVA QR code found in selected image."
                                                }
                                            }
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                        )

                        ArzhivaSecondaryButton(
                            text = stringResource(Res.string.common_cancel),
                            onClick = { onResult(QrScanResult.Canceled) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScannerReticleOverlay(accentColor: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    ) {
        val boxSide = (minOf(size.width, size.height) * 0.66f).coerceIn(320f, 760f)
        val left = (size.width - boxSide) / 2f
        val top = (size.height - boxSide) / 2f
        val radius = 28f

        drawRect(color = Color(0x88000000))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = ComposeSize(boxSide, boxSide),
            cornerRadius = CornerRadius(radius, radius),
            blendMode = BlendMode.Clear
        )
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(left, top),
            size = ComposeSize(boxSide, boxSide),
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = 5f)
        )
    }
}

private class CameraQrController(
    private val context: Context,
    private val textureView: TextureView,
    private val onTorchSupportChanged: (Boolean) -> Unit,
    private val onQrTextDetected: (String) -> Boolean,
    private val onError: (String) -> Unit
) {
    private val released = AtomicBoolean(false)
    private val detected = AtomicBoolean(false)
    private val lastDecodeMs = AtomicLong(0L)

    private var handlerThread: HandlerThread? = null
    private var bgHandler: Handler? = null
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var previewSize: Size = Size(1280, 720)
    private var sensorOrientation: Int = 90
    private var cameraId: String? = null
    private var previewBuilder: CaptureRequest.Builder? = null
    private var supportsContinuousAf = false

    fun start() {
        val thread = HandlerThread("arzhiva-qr-camera").apply { start() }
        handlerThread = thread
        bgHandler = Handler(thread.looper)

        if (textureView.isAvailable) {
            openCamera(textureView.width, textureView.height)
        } else {
            textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                    openCamera(w, h)
                }

                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                    configureTransform(w, h)
                }

                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true

                override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun openCamera(viewW: Int, viewH: Int) {
        if (released.get()) return
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: run {
            onError("Camera service unavailable on this device.")
            return
        }
        val selected = findCamera(manager) ?: run {
            onError("No usable camera found. Use 'Pick QR Image' instead.")
            return
        }
        cameraId = selected.first
        val chars = selected.second
        sensorOrientation = chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        onTorchSupportChanged(chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true)
        val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf()
        supportsContinuousAf = CameraCharacteristics.CONTROL_AF_MODE_CONTINUOUS_PICTURE in afModes

        val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val previewChoices = map?.getOutputSizes(SurfaceTexture::class.java).orEmpty().toList()
        previewSize = pickBestSize(previewChoices, 1280, 720)
        val analysisChoices = map?.getOutputSizes(ImageFormat.YUV_420_888).orEmpty().toList()
        val analysisSize = pickBestSize(analysisChoices, 1280, 720)

        configureTransform(viewW, viewH)

        imageReader = ImageReader.newInstance(
            analysisSize.width,
            analysisSize.height,
            ImageFormat.YUV_420_888,
            2
        ).apply {
            setOnImageAvailableListener({ reader ->
                val img = runCatching { reader.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
                try {
                    if (released.get() || detected.get()) return@setOnImageAvailableListener
                    val now = System.currentTimeMillis()
                    if (now - lastDecodeMs.get() < DECODE_INTERVAL_MS) return@setOnImageAvailableListener
                    lastDecodeMs.set(now)

                    val plane = img.planes.firstOrNull() ?: return@setOnImageAvailableListener
                    val w = img.width
                    val h = img.height
                    val rowStride = plane.rowStride
                    val yBytes = extractCompactYPlane(plane.buffer, w, h, rowStride)
                    val decoded = QrDecoder.decodeFromYuvPlane(yBytes, w, h)
                    if (!decoded.isNullOrBlank()) {
                        if (onQrTextDetected(decoded)) {
                            detected.set(true)
                        }
                    }
                } finally {
                    img.close()
                }
            }, bgHandler)
        }

        runCatching {
            manager.openCamera(
                selected.first,
                object : CameraDevice.StateCallback() {
                    override fun onOpened(camera: CameraDevice) {
                        if (released.get()) {
                            camera.close()
                            return
                        }
                        cameraDevice = camera
                        createSession(camera)
                    }

                    override fun onDisconnected(camera: CameraDevice) {
                        camera.close()
                    }

                    override fun onError(camera: CameraDevice, error: Int) {
                        camera.close()
                        onError("Could not start camera preview (code $error). Try 'Pick QR Image'.")
                    }
                },
                bgHandler
            )
        }.onFailure { err ->
            onError(err.message ?: "Failed to open camera")
        }
    }

    @Suppress("DEPRECATION")
    private fun createSession(camera: CameraDevice) {
        val texture = textureView.surfaceTexture ?: return
        texture.setDefaultBufferSize(previewSize.width, previewSize.height)
        val previewSurface = Surface(texture)
        val analysisSurface = imageReader?.surface ?: return

        val builder = runCatching {
            camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
        }.getOrNull() ?: return
        builder.addTarget(previewSurface)
        builder.addTarget(analysisSurface)
        builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
        if (supportsContinuousAf) {
            builder.set(
                CaptureRequest.CONTROL_AF_MODE,
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            )
        }
        previewBuilder = builder

        val targets = listOf(previewSurface, analysisSurface)
        val stateCb = object : CameraCaptureSession.StateCallback() {
            override fun onConfigured(session: CameraCaptureSession) {
                if (released.get()) {
                    runCatching { session.close() }
                    return
                }
                captureSession = session
                runCatching {
                    session.setRepeatingRequest(builder.build(), null, bgHandler)
                }
            }

            override fun onConfigureFailed(session: CameraCaptureSession) {
                onError("Failed to configure camera stream.")
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val outputs = targets.map { OutputConfiguration(it) }
            val executor = Executors.newSingleThreadExecutor()
            val cfg = SessionConfiguration(
                SessionConfiguration.SESSION_REGULAR,
                outputs,
                executor,
                stateCb
            )
            camera.createCaptureSession(cfg)
        } else {
            camera.createCaptureSession(targets, stateCb, bgHandler)
        }
    }

    fun setTorch(enabled: Boolean) {
        val builder = previewBuilder ?: return
        val session = captureSession ?: return
        runCatching {
            builder.set(
                CaptureRequest.FLASH_MODE,
                if (enabled) CaptureRequest.FLASH_MODE_TORCH else CaptureRequest.FLASH_MODE_OFF
            )
            session.setRepeatingRequest(builder.build(), null, bgHandler)
        }
    }

    private fun configureTransform(viewW: Int, viewH: Int) {
        if (viewW <= 0 || viewH <= 0) return
        val displayRot = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display.rotation
        } else {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.WINDOW_SERVICE) as? android.view.WindowManager)
                ?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
        val rotationDegrees = when (displayRot) {
            Surface.ROTATION_0 -> 0
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        val matrix = Matrix()
        val viewRect = RectF(0f, 0f, viewW.toFloat(), viewH.toFloat())
        val rotated = sensorOrientation == 90 || sensorOrientation == 270
        val bufW = (if (rotated) previewSize.height else previewSize.width).toFloat()
        val bufH = (if (rotated) previewSize.width else previewSize.height).toFloat()
        val bufferRect = RectF(0f, 0f, previewSize.height.toFloat(), previewSize.width.toFloat())
        val centerX = viewRect.centerX()
        val centerY = viewRect.centerY()

        if (displayRot == Surface.ROTATION_90 || displayRot == Surface.ROTATION_270) {
            bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
            matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
            val scale = max(viewH.toFloat() / previewSize.height, viewW.toFloat() / previewSize.width)
            matrix.postScale(scale, scale, centerX, centerY)
            matrix.postRotate((90 * (displayRot - 2)).toFloat(), centerX, centerY)
        } else {
            val scaleX = bufW / viewW.toFloat()
            val scaleY = bufH / viewH.toFloat()
            val scale = max(scaleX, scaleY) / minOf(scaleX, scaleY)
            if (bufW / bufH < viewW.toFloat() / viewH.toFloat()) {
                matrix.setScale(1f, scale, centerX, centerY)
            } else {
                matrix.setScale(scale, 1f, centerX, centerY)
            }
            if (displayRot == Surface.ROTATION_180) {
                matrix.postRotate(180f, centerX, centerY)
            } else if (rotationDegrees != 0) {
                matrix.postRotate(-rotationDegrees.toFloat(), centerX, centerY)
            }
        }
        mainPost { textureView.setTransform(matrix) }
    }

    private fun mainPost(block: () -> Unit) {
        textureView.post(block)
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        runCatching { captureSession?.close() }
        runCatching { cameraDevice?.close() }
        runCatching { imageReader?.close() }
        runCatching { handlerThread?.quitSafely() }
        captureSession = null
        cameraDevice = null
        imageReader = null
        handlerThread = null
    }

    private fun findCamera(manager: CameraManager): Pair<String, CameraCharacteristics>? {
        val ids = runCatching { manager.cameraIdList }.getOrNull().orEmpty()
        var fallback: Pair<String, CameraCharacteristics>? = null
        for (id in ids) {
            val chars = runCatching { manager.getCameraCharacteristics(id) }.getOrNull() ?: continue
            val facing = chars.get(CameraCharacteristics.LENS_FACING)
            if (facing == CameraCharacteristics.LENS_FACING_BACK) return id to chars
            if (fallback == null) fallback = id to chars
        }
        return fallback
    }

    private fun pickBestSize(sizes: List<Size>, targetW: Int, targetH: Int): Size {
        if (sizes.isEmpty()) return Size(targetW, targetH)
        return sizes
            .filter { it.width <= 1920 && it.height <= 1080 }
            .ifEmpty { sizes }
            .minByOrNull { abs(it.width * it.height - targetW * targetH) }
            ?: Size(targetW, targetH)
    }

    private fun extractCompactYPlane(
        buffer: java.nio.ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int
    ): ByteArray {
        val out = ByteArray(width * height)
        buffer.rewind()
        if (rowStride == width) {
            buffer.get(out, 0, minOf(buffer.remaining(), out.size))
            return out
        }
        val rowBuf = ByteArray(rowStride)
        for (row in 0 until height) {
            if (row == height - 1) {
                val rem = minOf(width, buffer.remaining())
                buffer.get(out, row * width, rem)
            } else {
                val read = minOf(rowStride, buffer.remaining())
                buffer.get(rowBuf, 0, read)
                System.arraycopy(rowBuf, 0, out, row * width, minOf(width, read))
            }
        }
        return out
    }

    companion object {
        private const val DECODE_INTERVAL_MS = 100L
    }
}

package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.ScaleGestureDetector
import android.view.Surface
import android.view.ViewGroup
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.ExploreOff
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.camera.FilterWatermarkEffect
import com.example.camera.WatermarkRenderer
import com.example.core.CameraFilter
import com.example.core.CameraMode
import com.example.core.FlashModeOption
import com.example.core.WatermarkCorner
import com.example.core.formatDuration
import com.example.core.formatNumber
import com.example.ui.components.CompassTapeHud
import com.example.ui.components.FilterStrip
import com.example.ui.components.FocusRing
import com.example.ui.components.LiveWatermarkCard
import com.example.ui.components.ProUpgradeBottomSheet
import com.example.ui.components.RuleOfThirdsGrid
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TelemetryTextStyle
import com.example.viewmodel.ShamsCamViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun CameraScreen(
    viewModel: ShamsCamViewModel,
    onOpenGallery: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val snapshot by viewModel.watermarkSnapshot.collectAsStateWithLifecycle()
    val cameraMode by viewModel.cameraMode.collectAsStateWithLifecycle()
    val flashMode by viewModel.flashMode.collectAsStateWithLifecycle()
    val isFrontCamera by viewModel.isFrontCamera.collectAsStateWithLifecycle()
    val zoomRatio by viewModel.zoomRatio.collectAsStateWithLifecycle()
    val isCapturingPhoto by viewModel.isCapturingPhoto.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val isPaused by viewModel.isPaused.collectAsStateWithLifecycle()
    val recordingDurationMs by viewModel.recordingDurationMs.collectAsStateWithLifecycle()
    val mediaItems by viewModel.mediaItems.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
    val showProSheet by viewModel.showProUpgradeSheet.collectAsStateWithLifecycle()
    val highlightedProSku by viewModel.highlightedProSku.collectAsStateWithLifecycle()
    val billingState by viewModel.billingState.collectAsStateWithLifecycle()
    val registryOwner = LocalActivityResultRegistryOwner.current

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        hasCameraPerm = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasAudioPerm = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionsUpdated()
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!hasCameraPerm) add(Manifest.permission.CAMERA)
            if (!hasAudioPerm) add(Manifest.permission.RECORD_AUDIO)
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
        if (needed.isNotEmpty()) {
            permLauncher.launch(needed.toTypedArray())
        }
    }

    if (!hasCameraPerm) {
        PermissionOnboardingScreen(
            onGrantClick = {
                permLauncher.launch(
                    arrayOf(
                        Manifest.permission.CAMERA,
                        Manifest.permission.RECORD_AUDIO,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onOpenSettingsClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                context.startActivity(intent)
            },
        )
        return
    }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCaptureRef by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var useGlEffect by remember { mutableStateOf(true) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var showFocusRing by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var deviceRotationDeg by remember { mutableStateOf(0) }
    var hasDetectedOrientation by remember { mutableStateOf(false) }

    // Real-time GLSL filter + Persian watermark processor
    val glEffect = remember {
        FilterWatermarkEffect(context) {
            scope.launch(Dispatchers.Main) {
                useGlEffect = false
            }
        }
    }

    // Track real phone rotation even when Auto-Rotate is turned off
    DisposableEffect(context, isRecording) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val snapped = when (orientation) {
                    in 45..134 -> 90
                    in 135..224 -> 180
                    in 225..314 -> 270
                    else -> 0
                }
                if (!hasDetectedOrientation || snapped != deviceRotationDeg) {
                    hasDetectedOrientation = true
                    deviceRotationDeg = snapped
                    val surfaceRotation = deviceRotationToSurfaceRotation(snapped)
                    imageCaptureRef?.targetRotation = surfaceRotation
                    if (!isRecording) {
                        videoCaptureRef?.targetRotation = surfaceRotation
                        cameraRef?.cameraInfo?.getSensorRotationDegrees(surfaceRotation)?.let {
                            glEffect.setVideoSensorToDisplayDegrees(it)
                        }
                    }
                    glEffect.setDeviceRotationDegrees(snapped)
                }
            }
        }
        if (listener.canDetectOrientation()) {
            listener.enable()
        }
        onDispose {
            listener.disable()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            glEffect.release()
        }
    }

    // Push filter, corner & scale updates to GL processor immediately
    LaunchedEffect(prefs.selectedFilter, prefs.showWatermark, prefs.watermarkCorner, prefs.watermarkScale) {
        glEffect.setFilter(prefs.selectedFilter)
        glEffect.setWatermarkEnabled(prefs.showWatermark, prefs.watermarkCorner)
        glEffect.setWatermarkScale(prefs.watermarkScale)
    }

    // Render lightweight Persian watermark bitmap ONLY when displayed values/settings actually change
    var lastWatermarkRenderKey by remember { mutableStateOf("") }
    LaunchedEffect(snapshot, prefs.showWatermark) {
        if (!prefs.showWatermark) {
            if (lastWatermarkRenderKey != "OFF") {
                lastWatermarkRenderKey = "OFF"
                glEffect.clearWatermarkBitmap()
            }
            return@LaunchedEffect
        }
        val key = WatermarkRenderer.computeRenderKey(snapshot)
        if (key == lastWatermarkRenderKey) return@LaunchedEffect
        lastWatermarkRenderKey = key
        val bitmap = withContext(Dispatchers.Default) {
            WatermarkRenderer.renderCardBitmap(context, snapshot, scale = 0.95f)
        }
        glEffect.updateWatermarkBitmap(bitmap)
    }

    // Auto-hide focus ring
    LaunchedEffect(showFocusRing, focusPoint) {
        if (showFocusRing) {
            delay(1600L)
            showFocusRing = false
        }
    }

    // Auto-hide shutter flash
    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            delay(110L)
            showShutterFlash = false
        }
    }

    // Bind CameraX whenever lens facing, mode, quality, or GL fallback flag changes.
    // VideoCapture is only bound in VIDEO mode and when the camera reports supported SDR EncoderProfiles.
    LaunchedEffect(previewViewRef, isFrontCamera, cameraMode, prefs.videoQuality, useGlEffect) {
        val pv = previewViewRef ?: return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                val selector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                if (!cameraProvider.hasCamera(selector)) {
                    viewModel.emitMessage(context.getString(R.string.no_camera_found))
                    return@addListener
                }

                val displayRotation = view.display?.rotation ?: Surface.ROTATION_0
                val captureRotation = if (hasDetectedOrientation) {
                    deviceRotationToSurfaceRotation(deviceRotationDeg)
                } else {
                    displayRotation
                }
                val preview = Preview.Builder()
                    .setTargetRotation(displayRotation)
                    .build()
                    .also { it.surfaceProvider = pv.surfaceProvider }

                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setTargetRotation(captureRotation)
                    .setFlashMode(flashMode.cameraXMode)
                    .build()

                var videoCapture: VideoCapture<Recorder>? = null
                if (cameraMode == CameraMode.VIDEO) {
                    val supportedQualities = runCatching {
                        val info = cameraProvider.getCameraInfo(selector)
                        Recorder.getVideoCapabilities(info).getSupportedQualities(DynamicRange.SDR)
                    }.getOrDefault(emptyList())

                    if (supportedQualities.isNotEmpty()) {
                        val preferredQuality = prefs.videoQuality.cameraQuality
                        val chosenQuality = if (preferredQuality in supportedQualities) {
                            preferredQuality
                        } else {
                            supportedQualities.first()
                        }
                        val recorder = Recorder.Builder()
                            .setQualitySelector(
                                QualitySelector.fromOrderedList(
                                    listOf(chosenQuality) + supportedQualities.filter { it != chosenQuality },
                                    FallbackStrategy.lowerQualityOrHigherThan(chosenQuality),
                                ),
                            )
                            .build()
                        videoCapture = VideoCapture.withOutput(recorder)
                            .apply { targetRotation = captureRotation }
                    } else {
                        viewModel.emitMessage("این دوربین از پروفایل ضبط ویدیو پشتیبانی نمی‌کند")
                    }
                }

                cameraProvider.unbindAll()

                val groupBuilder = UseCaseGroup.Builder()
                    .addUseCase(preview)
                if (videoCapture != null) {
                    groupBuilder.addUseCase(videoCapture)
                } else {
                    groupBuilder.addUseCase(imageCapture)
                }

                if (useGlEffect) {
                    val targets = if (videoCapture != null) {
                        CameraEffect.PREVIEW or CameraEffect.VIDEO_CAPTURE
                    } else {
                        CameraEffect.PREVIEW
                    }
                    groupBuilder.addEffect(glEffect.createCameraEffect(targets))
                }

                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    groupBuilder.build(),
                )
                cameraRef = camera
                imageCaptureRef = imageCapture
                videoCaptureRef = videoCapture
                glEffect.setVideoSensorToDisplayDegrees(
                    camera.cameraInfo.getSensorRotationDegrees(captureRotation),
                )
            }.onFailure {
                if (useGlEffect) {
                    useGlEffect = false
                } else {
                    viewModel.emitMessage(context.getString(R.string.capture_error))
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    LaunchedEffect(flashMode, imageCaptureRef) {
        imageCaptureRef?.flashMode = flashMode.cameraXMode
    }

    // Actions
    fun triggerPhotoCapture() {
        val ic = imageCaptureRef ?: return
        if (isCapturingPhoto || isRecording) return
        viewModel.setCapturingPhoto(true)
        showShutterFlash = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

        val currentSnapshot = snapshot
        val currentFilter = prefs.selectedFilter
        val front = isFrontCamera

        ic.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val rotationDeg = image.imageInfo.rotationDegrees
                    scope.launch {
                        val processed = withContext(Dispatchers.Default) {
                            runCatching {
                                val rawBitmap = image.toBitmap()
                                val oriented = orientBitmap(rawBitmap, rotationDeg, front)
                                if (oriented !== rawBitmap) rawBitmap.recycle()
                                val finalBitmap = WatermarkRenderer.applyFilterAndWatermarkToPhoto(
                                    context = context,
                                    source = oriented,
                                    filter = currentFilter,
                                    snapshot = currentSnapshot,
                                )
                                if (finalBitmap !== oriented) oriented.recycle()
                                finalBitmap
                            }.getOrNull()
                        }
                        image.close()
                        if (processed != null) {
                            viewModel.saveProcessedPhoto(processed, currentSnapshot) { }
                        } else {
                            viewModel.setCapturingPhoto(false)
                            viewModel.emitMessage(context.getString(R.string.capture_error))
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    viewModel.setCapturingPhoto(false)
                    viewModel.emitMessage(context.getString(R.string.capture_error))
                }
            },
        )
    }

    @SuppressLint("MissingPermission")
    fun toggleVideoRecording() {
        val currentRec = activeRecording
        if (currentRec != null) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            currentRec.stop()
            activeRecording = null
            glEffect.onRecordingStopped()
            return
        }

        val vc = videoCaptureRef
        if (vc == null) {
            viewModel.emitMessage("این دوربین از پروفایل ضبط ویدیو پشتیبانی نمی‌کند")
            return
        }
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

        val startDeg = if (hasDetectedOrientation) {
            deviceRotationDeg
        } else {
            when (view.display?.rotation ?: Surface.ROTATION_0) {
                Surface.ROTATION_90 -> 270
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 90
                else -> 0
            }
        }
        val startSurfaceRot = deviceRotationToSurfaceRotation(startDeg)
        vc.targetRotation = startSurfaceRot
        val startSensorToDisplayDeg = cameraRef?.cameraInfo?.getSensorRotationDegrees(startSurfaceRot) ?: 0
        glEffect.onRecordingStarted(startDeg, startSensorToDisplayDeg)

        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        )
            .setContentValues(viewModel.mediaRepo.createVideoContentValues())
            .build()

        var pending = vc.output.prepareRecording(context, outputOptions)
        if (hasAudioPerm) {
            pending = pending.withAudioEnabled()
        } else {
            viewModel.emitMessage(context.getString(R.string.perm_muted_recording))
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    viewModel.setRecordingState(recording = true, paused = false, durationMs = 0L)
                }
                is VideoRecordEvent.Status -> {
                    val durMs = TimeUnit.NANOSECONDS.toMillis(event.recordingStats.recordedDurationNanos)
                    viewModel.setRecordingState(
                        recording = true,
                        paused = isPaused,
                        durationMs = durMs,
                    )
                }
                is VideoRecordEvent.Pause -> {
                    viewModel.setRecordingState(
                        recording = true,
                        paused = true,
                        durationMs = recordingDurationMs,
                    )
                }
                is VideoRecordEvent.Resume -> {
                    viewModel.setRecordingState(
                        recording = true,
                        paused = false,
                        durationMs = recordingDurationMs,
                    )
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    glEffect.onRecordingStopped()
                    viewModel.setRecordingState(recording = false, paused = false, durationMs = 0L)
                    if (!event.hasError()) {
                        viewModel.refreshGallery()
                        viewModel.emitMessage(context.getString(R.string.video_saved))
                    } else {
                        viewModel.emitMessage(context.getString(R.string.recording_error))
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground),
    ) {
        // Full-bleed CameraX viewfinder with tap-to-focus & pinch-to-zoom
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.PERFORMANCE

                    val scaleDetector = ScaleGestureDetector(
                        ctx,
                        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                            override fun onScale(detector: ScaleGestureDetector): Boolean {
                                val cam = cameraRef ?: return false
                                val current = cam.cameraInfo.zoomState.value?.zoomRatio ?: 1f
                                val max = cam.cameraInfo.zoomState.value?.maxZoomRatio ?: 4f
                                val min = cam.cameraInfo.zoomState.value?.minZoomRatio ?: 1f
                                val next = (current * detector.scaleFactor).coerceIn(min, max)
                                cam.cameraControl.setZoomRatio(next)
                                viewModel.setZoomRatio(next)
                                return true
                            }
                        },
                    )

                    setOnTouchListener { v, event ->
                        scaleDetector.onTouchEvent(event)
                        if (event.action == MotionEvent.ACTION_UP && !scaleDetector.isInProgress) {
                            val cam = cameraRef
                            if (cam != null) {
                                val point = meteringPointFactory.createPoint(event.x, event.y)
                                val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                    .build()
                                cam.cameraControl.startFocusAndMetering(action)
                                focusPoint = Offset(event.x, event.y)
                                showFocusRing = true
                            }
                            v.performClick()
                        }
                        true
                    }
                    previewViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle fallback visual color tint when GPU SurfaceProcessor is unavailable
        if (!useGlEffect && prefs.selectedFilter != CameraFilter.NATURAL) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(prefs.selectedFilter.previewSwatch.copy(alpha = 0.14f)),
            )
        }

        // Optional 3x3 alignment grid for rock strata/horizon leveling
        if (prefs.showGrid) {
            RuleOfThirdsGrid()
        }

        // Animated tap-to-focus ring
        FocusRing(position = focusPoint, visible = showFocusRing)

        // Corner watermark card preview adapting to portrait/landscape and generous screen edge margins
        if (prefs.showWatermark) {
            val displayRotCw = when (view.display?.rotation ?: Surface.ROTATION_0) {
                Surface.ROTATION_90 -> 270
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 90
                else -> 0
            }
            val unappliedRot = ((deviceRotationDeg - displayRotCw) + 360) % 360
            val targetUiRotation = when (unappliedRot) {
                90 -> -90f
                180 -> 180f
                270 -> 90f
                else -> 0f
            }
            val animatedRotation by animateFloatAsState(
                targetValue = targetUiRotation,
                animationSpec = spring(stiffness = 280f),
                label = "watermark_rotation",
            )

            // Remap chosen upright corner to screen corner when Auto-Rotate is off
            val effectiveCorner = remapCornerForRotation(prefs.watermarkCorner, unappliedRot)

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                val isLandscape = maxWidth > maxHeight
                val isFilterStripVisible = showFilters && !isRecording
                val sidePad = if (isLandscape) 32.dp else 24.dp
                val isTop = effectiveCorner == WatermarkCorner.TOP_START || effectiveCorner == WatermarkCorner.TOP_END
                val topPad = if (isTop) {
                    if (isLandscape) {
                        if (prefs.showCompassHud && !isRecording) 114.dp else 74.dp
                    } else {
                        if (prefs.showCompassHud && !isRecording) 152.dp else 86.dp
                    }
                } else {
                    24.dp
                }
                val zoomExtraPad = if (zoomRatio > 1.05f) 34.dp else 0.dp
                val bottomPad = if (!isTop) {
                    when {
                        isRecording -> (if (isLandscape) 132.dp else 156.dp) + zoomExtraPad
                        isFilterStripVisible -> (if (isLandscape) 196.dp else 232.dp) + zoomExtraPad
                        else -> (if (isLandscape) 144.dp else 182.dp) + zoomExtraPad
                    }
                } else {
                    24.dp
                }

                val safeAvailW = (maxWidth - sidePad * 2).coerceAtLeast(120.dp)
                val safeAvailH = (maxHeight - topPad - bottomPad).coerceAtLeast(80.dp)
                val rotated = unappliedRot == 90 || unappliedRot == 270
                val cardMaxW = if (rotated) safeAvailH else safeAvailW

                val watermarkAlign = when (effectiveCorner) {
                    WatermarkCorner.BOTTOM_START -> Alignment.BottomStart
                    WatermarkCorner.BOTTOM_END -> Alignment.BottomEnd
                    WatermarkCorner.TOP_START -> Alignment.TopStart
                    WatermarkCorner.TOP_END -> Alignment.TopEnd
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = sidePad, end = sidePad, top = topPad, bottom = bottomPad),
                    contentAlignment = watermarkAlign,
                ) {
                    LiveWatermarkCard(
                        snapshot = snapshot,
                        modifier = Modifier
                            .widthIn(max = cardMaxW)
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val rad = Math.toRadians(animatedRotation.toDouble())
                                val c = abs(cos(rad)).toFloat()
                                val s = abs(sin(rad)).toFloat()
                                val outW = (placeable.width * c + placeable.height * s).roundToInt()
                                val outH = (placeable.width * s + placeable.height * c).roundToInt()
                                layout(outW, outH) {
                                    placeable.placeWithLayer(
                                        x = (outW - placeable.width) / 2,
                                        y = (outH - placeable.height) / 2,
                                    ) {
                                        rotationZ = animatedRotation
                                    }
                                }
                            },
                    )
                }
            }
        }

        // Top controls & geologist compass HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent),
                    ),
                )
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = viewModel::cycleFlashMode,
                        modifier = Modifier.testTag("flash_button"),
                    ) {
                        Icon(
                            imageVector = when (flashMode) {
                                FlashModeOption.OFF -> Icons.Rounded.FlashOff
                                FlashModeOption.AUTO -> Icons.Rounded.FlashAuto
                                FlashModeOption.ON -> Icons.Rounded.FlashOn
                            },
                            contentDescription = stringResource(R.string.cd_flash),
                            tint = if (flashMode == FlashModeOption.OFF) SlateTextPrimary else SolarAmber,
                        )
                    }
                    IconButton(
                        onClick = viewModel::toggleGrid,
                        modifier = Modifier.testTag("grid_button"),
                    ) {
                        Icon(
                            imageVector = if (prefs.showGrid) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                            contentDescription = stringResource(R.string.cd_grid),
                            tint = if (prefs.showGrid) SolarAmber else SlateTextPrimary,
                        )
                    }
                    IconButton(
                        onClick = viewModel::toggleCompassHud,
                        modifier = Modifier.testTag("compass_hud_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (prefs.showCompassHud) Icons.Rounded.Explore else Icons.Rounded.ExploreOff,
                            contentDescription = stringResource(R.string.cd_compass_hud),
                            tint = if (prefs.showCompassHud) SolarAmber else SlateTextSecondary,
                        )
                    }
                }

                // GPS status pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            when {
                                !snapshot.location.permissionGranted -> {
                                    permLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        ),
                                    )
                                }
                                !snapshot.location.isProviderEnabled -> {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                    }
                                }
                                else -> viewModel.onPermissionsUpdated()
                            }
                        }
                        .testTag("gps_status_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val gpsColor = when {
                            snapshot.location.hasFix -> EmeraldReady
                            snapshot.location.permissionGranted && snapshot.location.isProviderEnabled -> SolarAmber
                            else -> SlateTextSecondary
                        }
                        Icon(
                            imageVector = when {
                                snapshot.location.hasFix -> Icons.Rounded.GpsFixed
                                snapshot.location.permissionGranted && snapshot.location.isProviderEnabled -> Icons.Rounded.GpsNotFixed
                                else -> Icons.Rounded.GpsOff
                            },
                            contentDescription = null,
                            tint = gpsColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = when {
                                snapshot.location.hasFix -> "GPS"
                                !snapshot.location.permissionGranted -> "مجوز GPS"
                                !snapshot.location.isProviderEnabled -> "GPS خاموش"
                                else -> "جست‌وجو…"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = gpsColor,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showFilters = !showFilters },
                        enabled = !isRecording,
                        modifier = Modifier
                            .alpha(if (isRecording) 0.4f else 1f)
                            .testTag("toggle_filters_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.cd_filters),
                            tint = if (showFilters || prefs.selectedFilter != CameraFilter.NATURAL) {
                                SolarAmber
                            } else {
                                SlateTextPrimary
                            },
                        )
                    }
                    IconButton(
                        onClick = { viewModel.setShowSettingsSheet(true) },
                        modifier = Modifier.testTag("settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = SlateTextPrimary,
                        )
                    }
                }
            }

            if (isRecording) {
                RecordingIndicatorPill(
                    durationMs = recordingDurationMs,
                    isPaused = isPaused,
                    persianDigits = prefs.persianDigits,
                )
            } else if (prefs.showCompassHud) {
                Spacer(modifier = Modifier.height(4.dp))
                CompassTapeHud(
                    snapshot = snapshot,
                    onCalibrationTap = {
                        viewModel.emitMessage(context.getString(R.string.compass_calibrate_tip))
                    },
                )
            }
        }

        // Bottom controls area
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.92f)),
                    ),
                )
                .navigationBarsPadding()
                .padding(top = 12.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Zoom ratio chip when zoomed
            if (zoomRatio > 1.05f) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.5f)),
                ) {
                    val zoomText = formatNumber(String.format(Locale.US, "%.1f×", zoomRatio), prefs.persianDigits)
                    Text(
                        text = zoomText,
                        style = TelemetryTextStyle.copy(color = SolarAmber),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }

            // Collapsible preset filter strip — hidden by default & during recording for a clean viewfinder
            AnimatedVisibility(
                visible = showFilters && !isRecording,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(120)),
            ) {
                FilterStrip(
                    selectedFilter = prefs.selectedFilter,
                    onSelectFilter = { viewModel.selectFilter(it) },
                )
            }

            // Minimal active-filter badge when strip is collapsed and a filter is applied
            if (!showFilters && !isRecording && prefs.selectedFilter != CameraFilter.NATURAL) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { showFilters = true }
                        .testTag("active_filter_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = SolarAmber,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = stringResource(prefs.selectedFilter.labelRes),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = SolarAmber,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                }
            }

            // Photo / Video mode switch (hidden while recording to keep screen uncluttered)
            if (!isRecording) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModePill(
                        label = stringResource(R.string.mode_photo),
                        selected = cameraMode == CameraMode.PHOTO,
                        enabled = true,
                        onClick = { viewModel.setCameraMode(CameraMode.PHOTO) },
                        testTag = "mode_photo_button",
                    )
                    ModePill(
                        label = stringResource(R.string.mode_video),
                        selected = cameraMode == CameraMode.VIDEO,
                        enabled = true,
                        onClick = { viewModel.setCameraMode(CameraMode.VIDEO) },
                        testTag = "mode_video_button",
                    )
                }
            }

            // Shutter bar: Gallery Thumbnail | Shutter | Switch Camera (or Pause/Resume while recording)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Gallery Thumbnail / Pause button when recording
                if (isRecording) {
                    Surface(
                        shape = CircleShape,
                        color = ObsidianSurfaceHigh,
                        border = BorderStroke(1.dp, HairlineBorder),
                        modifier = Modifier
                            .size(52.dp)
                            .clickable {
                                val rec = activeRecording ?: return@clickable
                                if (isPaused) rec.resume() else rec.pause()
                            }
                            .testTag("pause_resume_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = stringResource(
                                    if (isPaused) R.string.cd_resume_recording else R.string.cd_pause_recording,
                                ),
                                tint = SolarAmber,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                } else {
                    val latest = mediaItems.firstOrNull()
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ObsidianSurfaceHigh)
                            .border(1.5.dp, HairlineBorder, RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenGallery)
                            .testTag("open_gallery_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (latest != null) {
                            AsyncImage(
                                model = latest.uri,
                                contentDescription = stringResource(R.string.cd_gallery),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = stringResource(R.string.cd_gallery),
                                tint = SlateTextSecondary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }

                // Central Shutter Button
                val isVideoMode = cameraMode == CameraMode.VIDEO
                val outerColor = if (isVideoMode) SignalRed else SlateTextPrimary
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .border(3.5.dp, outerColor, CircleShape)
                        .clickable {
                            if (isVideoMode) toggleVideoRecording() else triggerPhotoCapture()
                        }
                        .testTag("shutter_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isRecording) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SignalRed),
                        )
                    } else if (isVideoMode) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(SignalRed),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(if (isCapturingPhoto) SolarAmber else SlateTextPrimary),
                        )
                    }
                }

                // Switch Camera button
                Surface(
                    shape = CircleShape,
                    color = ObsidianSurfaceHigh,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .size(52.dp)
                        .alpha(if (isRecording) 0.4f else 1f)
                        .clickable(enabled = !isRecording) { viewModel.toggleCameraFacing() }
                        .testTag("switch_camera_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = stringResource(R.string.cd_switch_camera),
                            tint = SlateTextPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        // Shutter flash animation
        AnimatedVisibility(
            visible = showShutterFlash,
            enter = fadeIn(tween(50)),
            exit = fadeOut(tween(110)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.6f)),
            )
        }

        // Settings bottom sheet
        if (showSettings) {
            SettingsBottomSheet(
                preferences = prefs,
                viewModel = viewModel,
                onDismiss = { viewModel.setShowSettingsSheet(false) },
            )
        }

        // Cafe Bazaar Pro upgrade sheet (custom text / custom logo)
        if (showProSheet) {
            ProUpgradeBottomSheet(
                billingState = billingState,
                hasCustomText = prefs.proTextUnlocked,
                hasCustomLogo = prefs.proLogoUnlocked,
                highlightedProduct = highlightedProSku,
                onPurchase = { sku ->
                    val registry = registryOwner?.activityResultRegistry
                    if (registry != null) {
                        viewModel.purchaseProProduct(registry, sku)
                    } else {
                        viewModel.emitMessage("امکان باز کردن صفحه پرداخت در این وضعیت وجود ندارد")
                    }
                },
                onRestore = viewModel::restoreProPurchases,
                onDismiss = viewModel::dismissProSheet,
            )
        }
    }
}

@Composable
private fun RecordingIndicatorPill(
    durationMs: Long,
    isPaused: Boolean,
    persianDigits: Boolean,
) {
    val transition = rememberInfiniteTransition(label = "rec_pulse")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "dot_alpha",
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = ObsidianGlass,
        border = BorderStroke(1.dp, SignalRed.copy(alpha = 0.6f)),
        modifier = Modifier.padding(top = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .alpha(if (isPaused) 0.5f else dotAlpha)
                    .clip(CircleShape)
                    .background(if (isPaused) SolarAmber else SignalRed),
            )
            Text(
                text = formatDuration(durationMs, persianDigits),
                style = TelemetryTextStyle.copy(color = SlateTextPrimary, fontWeight = FontWeight.Bold),
            )
            if (isPaused) {
                Text(
                    text = "مکث",
                    style = MaterialTheme.typography.labelSmall.copy(color = SolarAmber),
                )
            }
        }
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) SolarAmber else Color.Transparent,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (selected) ObsidianBackground else SlateTextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun PermissionOnboardingScreen(
    onGrantClick: () -> Unit,
    onOpenSettingsClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ObsidianSurface,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = SolarAmber.copy(alpha = 0.16f),
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = SolarAmber,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.perm_title),
                    style = MaterialTheme.typography.headlineSmall.copy(color = SlateTextPrimary),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.perm_subtitle),
                    style = MaterialTheme.typography.bodyMedium.copy(color = SlateTextSecondary),
                    textAlign = TextAlign.Center,
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PermissionInfoRow(
                        icon = Icons.Rounded.CameraAlt,
                        title = stringResource(R.string.perm_camera_title),
                        desc = stringResource(R.string.perm_camera_desc),
                    )
                    PermissionInfoRow(
                        icon = Icons.Rounded.Mic,
                        title = stringResource(R.string.perm_audio_title),
                        desc = stringResource(R.string.perm_audio_desc),
                    )
                    PermissionInfoRow(
                        icon = Icons.Rounded.LocationOn,
                        title = stringResource(R.string.perm_location_title),
                        desc = stringResource(R.string.perm_location_desc),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onGrantClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarAmber,
                        contentColor = ObsidianBackground,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("grant_permissions_button"),
                ) {
                    Text(
                        text = stringResource(R.string.perm_grant_button),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = onOpenSettingsClick,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_app_settings_button"),
                ) {
                    Text(
                        text = stringResource(R.string.perm_open_settings),
                        style = MaterialTheme.typography.labelLarge.copy(color = SlateTextSecondary),
                    )
                }

                Text(
                    text = stringResource(R.string.creator_credit),
                    style = MaterialTheme.typography.bodySmall.copy(color = SlateTextSecondary.copy(alpha = 0.7f)),
                )
            }
        }
    }
}

@Composable
private fun PermissionInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = ObsidianSurfaceHigh,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.titleMedium.copy(color = SlateTextPrimary))
            Text(text = desc, style = MaterialTheme.typography.bodySmall.copy(color = SlateTextSecondary))
        }
    }
}

private fun deviceRotationToSurfaceRotation(deviceDeg: Int): Int = when (((deviceDeg % 360) + 360) % 360) {
    90 -> Surface.ROTATION_270
    180 -> Surface.ROTATION_180
    270 -> Surface.ROTATION_90
    else -> Surface.ROTATION_0
}

/**
 * Maps a user-chosen upright RTL watermark corner (START=right, END=left) to the corresponding
 * screen corner when the device is physically rotated by [unappliedRotDeg] CW relative to the UI.
 */
private fun remapCornerForRotation(
    corner: WatermarkCorner,
    unappliedRotDeg: Int,
): WatermarkCorner = when (((unappliedRotDeg % 360) + 360) % 360) {
    90 -> when (corner) {
        WatermarkCorner.BOTTOM_START -> WatermarkCorner.TOP_START
        WatermarkCorner.BOTTOM_END -> WatermarkCorner.BOTTOM_START
        WatermarkCorner.TOP_START -> WatermarkCorner.TOP_END
        WatermarkCorner.TOP_END -> WatermarkCorner.BOTTOM_END
    }
    180 -> when (corner) {
        WatermarkCorner.BOTTOM_START -> WatermarkCorner.TOP_END
        WatermarkCorner.BOTTOM_END -> WatermarkCorner.TOP_START
        WatermarkCorner.TOP_START -> WatermarkCorner.BOTTOM_END
        WatermarkCorner.TOP_END -> WatermarkCorner.BOTTOM_START
    }
    270 -> when (corner) {
        WatermarkCorner.BOTTOM_START -> WatermarkCorner.BOTTOM_END
        WatermarkCorner.BOTTOM_END -> WatermarkCorner.TOP_END
        WatermarkCorner.TOP_START -> WatermarkCorner.BOTTOM_START
        WatermarkCorner.TOP_END -> WatermarkCorner.TOP_START
    }
    else -> corner
}

private fun orientBitmap(source: Bitmap, rotationDegrees: Int, mirrorHorizontal: Boolean): Bitmap {
    if (rotationDegrees == 0 && !mirrorHorizontal) return source
    val matrix = Matrix()
    if (rotationDegrees != 0) {
        matrix.postRotate(rotationDegrees.toFloat())
    }
    if (mirrorHorizontal) {
        matrix.postScale(-1f, 1f)
    }
    return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
}

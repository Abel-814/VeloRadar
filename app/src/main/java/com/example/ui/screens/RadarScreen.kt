package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.RadarConfig
import com.example.location.GpsFix
import com.example.radar.FrameTelemetry
import com.example.radar.TrackedObject
import com.example.ui.CalibrationUiState
import com.example.ui.RadarViewModel
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RadarObsidian
import com.example.ui.theme.RadarOutline
import com.example.ui.theme.RadarSlate
import com.example.ui.theme.RadarSurfaceHigh
import com.example.ui.theme.TelemetryAmber
import com.example.ui.theme.TelemetryCrimson
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.TelemetryEmerald
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale
import java.util.concurrent.Executors

@Composable
fun RadarScreen(
    viewModel: RadarViewModel,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val config by viewModel.config.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val calibrationState by viewModel.calibrationState.collectAsStateWithLifecycle()
    val gpsFix by viewModel.gpsFix.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasLocationPermission by remember {
        mutableStateOf(viewModel.hasLocationPermission())
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        hasLocationPermission = granted
        if (granted) {
            viewModel.startLocationUpdates()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
        if (hasLocationPermission) {
            viewModel.startLocationUpdates()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopLocationUpdates()
        }
    }

    var flashVisible by remember { mutableStateOf(false) }
    val flashAlpha by animateFloatAsState(
        targetValue = if (flashVisible) 0.55f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "shutter_flash"
    )

    LaunchedEffect(Unit) {
        viewModel.captureFeedback.collect {
            flashVisible = true
            delay(140)
            flashVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RadarObsidian)
            .padding(bottom = contentPadding.calculateBottomPadding())
    ) {
        if (!hasCameraPermission) {
            CameraPermissionView(
                permissionRequestedOnce = permissionRequestedOnce,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }
            )
        } else {
            val latestConfig by rememberUpdatedState(config)
            var fitCenterMode by remember { mutableStateOf(false) }
            val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
            val cameraController = remember {
                LifecycleCameraController(context).apply {
                    setEnabledUseCases(
                        CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS
                    )
                    imageAnalysisBackpressureStrategy =
                        ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                }
            }
            val previewView = remember(context) {
                PreviewView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }

            DisposableEffect(Unit) {
                onDispose {
                    analysisExecutor.shutdown()
                }
            }

            LaunchedEffect(config.useFrontCamera) {
                cameraController.cameraSelector = if (config.useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
            }

            DisposableEffect(lifecycleOwner, previewView) {
                cameraController.setImageAnalysisAnalyzer(
                    analysisExecutor,
                    viewModel.detectionEngine.createAnalyzer(
                        callbackExecutor = ContextCompat.getMainExecutor(context),
                        configProvider = { latestConfig },
                        onTelemetry = { frame -> viewModel.onTelemetryUpdated(frame) }
                    )
                )
                previewView.controller = cameraController
                cameraController.bindToLifecycle(lifecycleOwner)
                onDispose {
                    cameraController.clearImageAnalysisAnalyzer()
                    cameraController.unbind()
                }
            }

            LaunchedEffect(cameraController) {
                viewModel.captureRequests.collect { request ->
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(request.file).build()
                    cameraController.takePicture(
                        outputOptions,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                viewModel.onPhotoSaved(request)
                            }

                            override fun onError(exception: ImageCaptureException) {
                                viewModel.onPhotoCaptureError(
                                    exception.message ?: "Fallo al capturar imagen"
                                )
                            }
                        }
                    )
                }
            }

            // Full-bleed live CameraX preview
            AndroidView(
                factory = { previewView },
                update = { view ->
                    view.scaleType = if (fitCenterMode) {
                        PreviewView.ScaleType.FIT_CENTER
                    } else {
                        PreviewView.ScaleType.FILL_CENTER
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Detection + Calibration Telemetry Overlay Canvas
            RadarOverlayCanvas(
                telemetry = telemetry,
                config = config,
                calibrationState = calibrationState,
                onViewportMeasured = { w, h -> viewModel.updateViewportSize(w, h) },
                onCalibrationTap = { offset -> viewModel.onCalibrationTap(offset) }
            )

            // Shutter flash feedback
            if (flashAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = flashAlpha))
                )
            }

            // Top Telemetry HUD
            TopTelemetryHud(
                config = config,
                telemetry = telemetry,
                calibrationState = calibrationState,
                gpsFix = gpsFix,
                hasLocationPermission = hasLocationPermission,
                onRequestLocation = {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                onAdjustLimit = { delta ->
                    viewModel.setSpeedLimit(config.speedLimitKmh + delta)
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )

            // Calibration instruction banner when active
            AnimatedVisibility(
                visible = calibrationState.isCalibrating,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                Surface(
                    color = RadarObsidian.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.7f))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val stepText = when {
                            calibrationState.point1Px == null -> "Paso 1/2: Toca el Punto A en la calzada"
                            calibrationState.point2Px == null -> "Paso 2/2: Toca el Punto B (fin del tramo)"
                            else -> String.format(
                                Locale.US,
                                "Segmento trazado: %.0f px",
                                calibrationState.pixelDistance
                            )
                        }
                        Text(
                            text = stepText,
                            style = MaterialTheme.typography.titleMedium,
                            color = TelemetryCyan,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.calibrating_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (calibrationState.point1Px != null && calibrationState.point2Px != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { viewModel.reopenCalibrationDistanceDialog() },
                                colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan)
                            ) {
                                Text("Ingresar Metros", color = RadarObsidian)
                            }
                        }
                    }
                }
            }

            // Floating Camera Lens & Aspect Ratio Controls
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = RadarObsidian.copy(alpha = 0.78f),
                    border = BorderStroke(
                        1.dp,
                        if (fitCenterMode) TelemetryCyan else RadarOutline
                    )
                ) {
                    FilledTonalIconButton(
                        onClick = { fitCenterMode = !fitCenterMode },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("toggle_scale_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = if (fitCenterMode) TelemetryCyan else TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AspectRatio,
                            contentDescription = if (fitCenterMode) "Llenar pantalla" else "Encuadre completo"
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = RadarObsidian.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, RadarOutline)
                ) {
                    FilledTonalIconButton(
                        onClick = { viewModel.toggleCameraLens() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("switch_camera_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = TextPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = "Cambiar cámara"
                        )
                    }
                }
            }

            // Bottom Speedometer & Control Dock
            BottomRadarDock(
                config = config,
                telemetry = telemetry,
                isCalibrating = calibrationState.isCalibrating,
                onToggleCalibration = { viewModel.toggleCalibrationMode() },
                onManualCapture = { viewModel.triggerManualCapture() },
                onToggleAutoCapture = { viewModel.setAutoCapture(!config.autoCaptureEnabled) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            )
        }
    }

    if (calibrationState.showDistanceDialog) {
        CalibrationDistanceDialog(
            pixelDistance = calibrationState.pixelDistance,
            initialMeters = config.calibrationRealMeters,
            onDismiss = { viewModel.dismissCalibrationDialog() },
            onConfirm = { realMeters -> viewModel.confirmCalibration(realMeters) }
        )
    }
}

@Composable
private fun RadarOverlayCanvas(
    telemetry: FrameTelemetry,
    config: RadarConfig,
    calibrationState: CalibrationUiState,
    onViewportMeasured: (Float, Float) -> Unit,
    onCalibrationTap: (Offset) -> Unit
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                onViewportMeasured(size.width.toFloat(), size.height.toFloat())
            }
            .then(
                if (calibrationState.isCalibrating) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures { offset ->
                            onCalibrationTap(offset)
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // Subtle corner tactical vignette
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    RadarObsidian.copy(alpha = 0.55f),
                    Color.Transparent,
                    Color.Transparent,
                    RadarObsidian.copy(alpha = 0.72f)
                )
            )
        )

        // Draw saved calibrated baseline subtly when not actively editing
        if (!calibrationState.isCalibrating && config.isCalibrated) {
            val p1 = Offset(config.calPoint1XNorm * size.width, config.calPoint1YNorm * size.height)
            val p2 = Offset(config.calPoint2XNorm * size.width, config.calPoint2YNorm * size.height)
            drawLine(
                color = TelemetryEmerald.copy(alpha = 0.45f),
                start = p1,
                end = p2,
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            )
            drawCircle(color = TelemetryEmerald.copy(alpha = 0.65f), radius = 4.dp.toPx(), center = p1)
            drawCircle(color = TelemetryEmerald.copy(alpha = 0.65f), radius = 4.dp.toPx(), center = p2)
        }

        // Draw active 2-point calibration overlay
        if (calibrationState.isCalibrating) {
            val p1 = calibrationState.point1Px
            val p2 = calibrationState.point2Px
            if (p1 != null) {
                drawCrosshairPoint(p1, "P1", TelemetryCyan, textMeasurer)
            }
            if (p2 != null) {
                drawCrosshairPoint(p2, "P2", TelemetryAmber, textMeasurer)
            }
            if (p1 != null && p2 != null) {
                drawLine(
                    color = TelemetryCyan,
                    start = p1,
                    end = p2,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val mid = Offset((p1.x + p2.x) / 2f, (p1.y + p2.y) / 2f - 24f)
                val pxLabel = String.format(Locale.US, "%.0f px", calibrationState.pixelDistance)
                drawTagBadge(
                    text = pxLabel,
                    anchor = mid,
                    bgColor = RadarObsidian.copy(alpha = 0.9f),
                    textColor = TelemetryCyan,
                    textMeasurer = textMeasurer
                )
            }
        } else {
            // Draw NMS-filtered tracked object bounding boxes + trails + speeds
            for (obj in telemetry.trackedObjects) {
                drawTrackedBoundingBox(
                    obj = obj,
                    speedLimitKmh = config.speedLimitKmh,
                    textMeasurer = textMeasurer
                )
            }
        }
    }
}

private fun DrawScope.drawCrosshairPoint(
    point: Offset,
    tag: String,
    color: Color,
    textMeasurer: TextMeasurer
) {
    val outerR = 16.dp.toPx()
    drawCircle(color = color.copy(alpha = 0.25f), radius = outerR, center = point)
    drawCircle(color = color, radius = outerR, center = point, style = Stroke(width = 2.dp.toPx()))
    drawCircle(color = color, radius = 4.dp.toPx(), center = point)
    drawTagBadge(
        text = tag,
        anchor = Offset(point.x - 12f, point.y - outerR - 28f),
        bgColor = RadarObsidian.copy(alpha = 0.85f),
        textColor = color,
        textMeasurer = textMeasurer
    )
}

private fun DrawScope.drawTrackedBoundingBox(
    obj: TrackedObject,
    speedLimitKmh: Float,
    textMeasurer: TextMeasurer
) {
    val boxColor = when {
        obj.isExceedingLimit -> TelemetryCrimson
        obj.speedKmh >= speedLimitKmh * 0.82f -> TelemetryAmber
        else -> TelemetryCyan
    }

    // Motion vector trail
    if (obj.trail.size >= 2) {
        for (i in 0 until obj.trail.size - 1) {
            val alpha = ((i + 1).toFloat() / obj.trail.size) * 0.75f
            drawLine(
                color = boxColor.copy(alpha = alpha),
                start = Offset(obj.trail[i].first, obj.trail[i].second),
                end = Offset(obj.trail[i + 1].first, obj.trail[i + 1].second),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }

    val rect = obj.boundingBox
    val left = rect.left.coerceIn(0f, size.width)
    val top = rect.top.coerceIn(0f, size.height)
    val right = rect.right.coerceIn(0f, size.width)
    val bottom = rect.bottom.coerceIn(0f, size.height)
    val w = (right - left).coerceAtLeast(1f)
    val h = (bottom - top).coerceAtLeast(1f)

    // Semi-transparent fill + crisp bounding rectangle
    drawRect(
        color = boxColor.copy(alpha = if (obj.isExceedingLimit) 0.16f else 0.06f),
        topLeft = Offset(left, top),
        size = Size(w, h)
    )
    drawRect(
        color = boxColor,
        topLeft = Offset(left, top),
        size = Size(w, h),
        style = Stroke(width = if (obj.isExceedingLimit) 3.dp.toPx() else 2.dp.toPx())
    )

    // Center reticle dot
    drawCircle(
        color = boxColor,
        radius = 4.dp.toPx(),
        center = Offset(obj.centerX.coerceIn(0f, size.width), obj.centerY.coerceIn(0f, size.height))
    )

    val speedStr = String.format(Locale.US, "%.1f km/h", obj.speedKmh)
    val labelText = "#${obj.trackingId} ${obj.label} • $speedStr"
    val badgeTop = (top - 34f).coerceAtLeast(8f)
    drawTagBadge(
        text = labelText,
        anchor = Offset(left, badgeTop),
        bgColor = if (obj.isExceedingLimit) TelemetryCrimson else RadarObsidian.copy(alpha = 0.88f),
        textColor = if (obj.isExceedingLimit) Color.White else boxColor,
        textMeasurer = textMeasurer
    )
}

private fun DrawScope.drawTagBadge(
    text: String,
    anchor: Offset,
    bgColor: Color,
    textColor: Color,
    textMeasurer: TextMeasurer
) {
    val style = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        color = textColor
    )
    val measured = textMeasurer.measure(text = text, style = style)
    val padH = 8.dp.toPx()
    val padV = 4.dp.toPx()
    val boxW = measured.size.width + padH * 2
    val boxH = measured.size.height + padV * 2
    val x = anchor.x.coerceIn(4f, (size.width - boxW - 4f).coerceAtLeast(4f))
    val y = anchor.y.coerceIn(4f, (size.height - boxH - 4f).coerceAtLeast(4f))

    drawRoundRect(
        color = bgColor,
        topLeft = Offset(x, y),
        size = Size(boxW, boxH),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx(), 8.dp.toPx())
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(x + padH, y + padV)
    )
}

@Composable
private fun TopTelemetryHud(
    config: RadarConfig,
    telemetry: FrameTelemetry,
    calibrationState: CalibrationUiState,
    gpsFix: GpsFix?,
    hasLocationPermission: Boolean,
    onRequestLocation: () -> Unit,
    onAdjustLimit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Calibration & Detection Diagnostics Pill
        Surface(
            color = RadarObsidian.copy(alpha = 0.82f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (config.isCalibrated) TelemetryEmerald.copy(alpha = 0.55f) else TelemetryAmber.copy(alpha = 0.55f)
            )
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (config.isCalibrated) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = "Estado de calibración",
                        tint = if (config.isCalibrated) TelemetryEmerald else TelemetryAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (config.isCalibrated) "CALIBRADO" else "SIN CALIBRAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (config.isCalibrated) TelemetryEmerald else TelemetryAmber
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = String.format(
                        Locale.US,
                        "%.4f m/px • %d FPS • NMS %d%%",
                        config.metersPerPixel,
                        telemetry.fps,
                        (config.nmsIouThreshold * 100).toInt()
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = if (!hasLocationPermission) {
                        Modifier.clickable(onClick = onRequestLocation)
                    } else {
                        Modifier
                    }
                ) {
                    Icon(
                        imageVector = if (gpsFix != null) Icons.Filled.LocationOn else Icons.Filled.LocationOff,
                        contentDescription = "Estado GPS",
                        tint = when {
                            gpsFix != null -> TelemetryEmerald
                            hasLocationPermission -> TelemetryAmber
                            else -> TextSecondary
                        },
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = when {
                            gpsFix != null -> String.format(
                                Locale.US,
                                "GPS: %.4f, %.4f",
                                gpsFix.latitude,
                                gpsFix.longitude
                            )
                            hasLocationPermission -> "GPS: Buscando señal..."
                            else -> "Activar GPS"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            gpsFix != null -> TelemetryEmerald
                            hasLocationPermission -> TelemetryAmber
                            else -> TelemetryCyan
                        }
                    )
                }
                if (telemetry.rawDetectionCount > 0 || calibrationState.isCalibrating) {
                    Text(
                        text = "Objetos: ${telemetry.trackedObjects.size} (Filtrados: ${telemetry.suppressedCount})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetryCyan
                    )
                }
            }
        }

        // Right: Interactive Speed Limit Stepper Pill
        Surface(
            color = RadarObsidian.copy(alpha = 0.85f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, RadarOutline)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = { onAdjustLimit(-5f) },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("limit_minus_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = RadarSurfaceHigh,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Reducir límite", modifier = Modifier.size(16.dp))
                }

                Column(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "LÍMITE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "${config.speedLimitKmh.toInt()} km/h",
                        style = MaterialTheme.typography.labelMedium,
                        color = TelemetryAmber
                    )
                }

                FilledTonalIconButton(
                    onClick = { onAdjustLimit(5f) },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("limit_plus_button"),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = RadarSurfaceHigh,
                        contentColor = TextPrimary
                    )
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Aumentar límite", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun BottomRadarDock(
    config: RadarConfig,
    telemetry: FrameTelemetry,
    isCalibrating: Boolean,
    onToggleCalibration: () -> Unit,
    onManualCapture: () -> Unit,
    onToggleAutoCapture: () -> Unit,
    modifier: Modifier = Modifier
) {
    val peakSpeed = telemetry.peakSpeedKmh
    val isExceeding = peakSpeed > config.speedLimitKmh
    val speedColor = when {
        isExceeding -> TelemetryCrimson
        peakSpeed >= config.speedLimitKmh * 0.82f -> TelemetryAmber
        else -> TelemetryCyan
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 580.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = RadarObsidian.copy(alpha = 0.88f)),
        border = BorderStroke(
            width = 1.dp,
            color = if (isExceeding) TelemetryCrimson else RadarOutline
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            // Live Speedometer Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = String.format(Locale.US, "%.1f", peakSpeed),
                        style = MaterialTheme.typography.displayLarge,
                        color = speedColor
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "km/h",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        color = if (isExceeding) TelemetryCrimson.copy(alpha = 0.22f) else RadarSurfaceHigh,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isExceeding) TelemetryCrimson else RadarOutline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = "Estado de velocidad",
                                tint = speedColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isExceeding) "EXCESO" else "EN RANGO",
                                style = MaterialTheme.typography.labelSmall,
                                color = speedColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Rastreo activo: ${telemetry.trackedObjects.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Calibrate 2-point toggle
                FilterChip(
                    selected = isCalibrating,
                    onClick = onToggleCalibration,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("calibrate_button"),
                    label = {
                        Text(
                            text = if (isCalibrating) "Cancelar" else stringResource(R.string.calibrate_btn),
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isCalibrating) Icons.Filled.Close else Icons.Filled.Straighten,
                            contentDescription = "Calibrar escala métrica",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TelemetryCyan,
                        selectedLabelColor = RadarObsidian,
                        selectedLeadingIconColor = RadarObsidian,
                        containerColor = RadarSurfaceHigh,
                        labelColor = TextPrimary,
                        iconColor = TelemetryCyan
                    )
                )

                // Auto-Foto toggle chip
                FilterChip(
                    selected = config.autoCaptureEnabled,
                    onClick = onToggleAutoCapture,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("auto_capture_chip"),
                    label = {
                        Text(
                            text = stringResource(R.string.auto_capture_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Fotodetección automática",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TelemetryEmerald.copy(alpha = 0.22f),
                        selectedLabelColor = TelemetryEmerald,
                        selectedLeadingIconColor = TelemetryEmerald,
                        containerColor = RadarSurfaceHigh,
                        labelColor = TextSecondary,
                        iconColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = config.autoCaptureEnabled,
                        selectedBorderColor = TelemetryEmerald
                    )
                )

                Spacer(modifier = Modifier.weight(1f))

                // Manual Shutter Button
                Surface(
                    shape = CircleShape,
                    color = TelemetryCyan,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("capture_manual_button")
                        .clickable(onClick = onManualCapture)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = stringResource(R.string.capture_manual),
                            tint = RadarObsidian,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalibrationDistanceDialog(
    pixelDistance: Float,
    initialMeters: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit
) {
    var inputText by remember {
        mutableStateOf(String.format(Locale.US, "%.1f", initialMeters))
    }
    val parsed = inputText.replace(",", ".").toFloatOrNull()
    val isValid = parsed != null && parsed > 0.1f && parsed <= 500f

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RadarSlate,
        title = {
            Text(
                text = "Calibración Métrica",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column {
                Text(
                    text = String.format(
                        Locale.US,
                        "Distancia medida en pantalla: %.0f px.\nIngresa la distancia real entre ambos puntos:",
                        pixelDistance
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Distancia real (metros)") },
                    suffix = { Text("m") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = !isValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calibration_meters_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3.5f, 5.0f, 10.0f).forEach { preset ->
                        OutlinedButton(
                            onClick = { inputText = String.format(Locale.US, "%.1f", preset) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("${preset} m", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (isValid && pixelDistance > 0f) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = String.format(
                            Locale.US,
                            "Factor resultante: %.5f m/px",
                            parsed!! / pixelDistance
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = TelemetryCyan
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { parsed?.let(onConfirm) },
                enabled = isValid,
                modifier = Modifier.testTag("confirm_calibration_button"),
                colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan)
            ) {
                Text("Aplicar Escala", color = RadarObsidian)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun CameraPermissionView(
    permissionRequestedOnce: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.widthIn(max = 460.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = RadarSlate),
            border = BorderStroke(1.dp, RadarOutline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = TelemetryCyan.copy(alpha = 0.14f),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.CenterFocusStrong,
                            contentDescription = "Cámara",
                            tint = TelemetryCyan,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.camera_permission_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("grant_camera_permission_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = TelemetryCyan)
                ) {
                    Text(
                        text = stringResource(R.string.camera_permission_grant),
                        color = RadarObsidian
                    )
                }
                if (permissionRequestedOnce) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(stringResource(R.string.camera_permission_settings))
                    }
                }
            }
        }
    }
}

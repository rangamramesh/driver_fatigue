package com.ramesh.fatiguepoc.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramesh.fatiguepoc.camera.FatigueDetectionAnalyzer
import com.ramesh.fatiguepoc.ml.FatigueStatus
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            FatigueApp()
        }
    }
}

@Composable
fun FatigueApp(viewModel: FatigueViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()
    val haptic = LocalHapticFeedback.current

    // Audio alarm
    val toneGenerator = remember { ToneGenerator(AudioManager.STREAM_ALARM, 100) }
    DisposableEffect(Unit) {
        onDispose { toneGenerator.release() }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            launcher.launch(Manifest.permission.CAMERA)
        }
    }

    if (uiState.status == FatigueStatus.CRITICAL || uiState.status == FatigueStatus.HEAD_DOWN) {
        LaunchedEffect(uiState.closedFrames, uiState.headDownFrames) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            toneGenerator.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 200)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCameraPermission) {
            CameraPreview(
                onStateUpdated = { viewModel.updateState(it) }
            )
            FaceMeshOverlay(uiState.facePoints)
        }

        // Calibration Button
        if (hasCameraPermission) {
            Button(
                onClick = {
                    if (uiState.status == FatigueStatus.CALIBRATING) {
                        viewModel.finishCalibration()
                    } else {
                        viewModel.startCalibration()
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.status == FatigueStatus.CALIBRATING) Color.Red else Color.DarkGray
                )
            ) {
                Text(if (uiState.status == FatigueStatus.CALIBRATING) "FINISH CALIBRATION" else "CALIBRATE")
            }
        }

        FatigueHud(
            uiState = uiState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
fun CameraPreview(
    onStateUpdated: (com.ramesh.fatiguepoc.ml.FatigueState) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember { PreviewView(context) }

    LaunchedEffect(Unit) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor, FatigueDetectionAnalyzer(onStateUpdated))
                }

            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )
            } catch (e: Exception) {
                // Handle binding failure
            }
        }, ContextCompat.getMainExecutor(context))
    }

    AndroidView(
        factory = { previewView },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun FaceMeshOverlay(points: List<android.graphics.PointF>) {
    if (points.isEmpty()) return

    // Note: This is a simplified overlay. 
    // In a real app, you'd need to properly scale and mirror these points 
    // based on the camera resolution and preview aspect ratio.
    // For now, we assume the points are coming in 480x640 range (common for front cam)
    // and we'll do a basic normalization.

    Canvas(modifier = Modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height

        // Assuming image analysis is 480x640 (portrait)
        // Adjust these if your analyzer resolution is different
        val scaleX = width / 480f
        val scaleY = height / 640f

        points.forEach { point ->
            // Mirrored for front camera
            val x = width - (point.x * scaleX)
            val y = point.y * scaleY
            
            drawCircle(
                color = Color.Cyan.copy(alpha = 0.5f),
                radius = 2f,
                center = Offset(x, y)
            )
        }
    }
}

@Composable
fun FatigueHud(
    uiState: com.ramesh.fatiguepoc.ml.FatigueState,
    modifier: Modifier = Modifier
) {
    val alertColor by animateColorAsState(
        targetValue = when (uiState.status) {
            FatigueStatus.NORMAL -> Color.Green
            FatigueStatus.WARNING -> Color.Yellow
            FatigueStatus.CRITICAL -> Color.Red
            FatigueStatus.CALIBRATING -> Color.Cyan
            FatigueStatus.YAWNING -> Color(0xFFFFA500) // Orange
            FatigueStatus.HEAD_DOWN -> Color.Red
        },
        label = "alertColor"
    )

    val alertText = when (uiState.status) {
        FatigueStatus.NORMAL -> "● ALERT"
        FatigueStatus.WARNING -> "⚠ DROWSY — Focus!"
        FatigueStatus.CRITICAL -> "🚨 FATIGUE DETECTED"
        FatigueStatus.CALIBRATING -> "⚙ CALIBRATING..."
        FatigueStatus.YAWNING -> "🥱 YAWN DETECTED"
        FatigueStatus.HEAD_DOWN -> "⬇ HEAD DROOPING"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        color = Color.Black.copy(alpha = 0.7f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = alertText,
                color = alertColor,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    EarText("L-EAR", uiState.leftEar)
                    EarText("R-EAR", uiState.rightEar)
                    EarText("MAR  ", uiState.mar)
                    EarText("PITCH", uiState.pitch.toDouble())
                    HudSmallText(String.format("THR: E:%.2f M:%.2f", uiState.earThreshold, uiState.marThreshold))
                }
                Column(horizontalAlignment = Alignment.End) {
                    HudSmallText("CLOSED: ${uiState.closedFrames}")
                    HudSmallText("LATENCY: ${uiState.latency}ms")
                }
            }
        }
    }
}

@Composable
fun EarText(label: String, value: Double) {
    Text(
        text = String.format("%s: %.3f", label, value),
        color = Color.White,
        fontFamily = FontFamily.Monospace,
        fontSize = 14.sp
    )
}

@Composable
fun HudSmallText(text: String) {
    Text(
        text = text,
        color = Color.Gray,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    )
}

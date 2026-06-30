package com.ramesh.fatiguepoc.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ramesh.fatiguepoc.ml.FatigueStatus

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
    val uiState by viewModel.uiState.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        hasCameraPermission = permissions[Manifest.permission.CAMERA] ?: false
    }

    LaunchedEffect(Unit) {
        val permissions = mutableListOf(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        launcher.launch(permissions.toTypedArray())
    }

    LaunchedEffect(hasCameraPermission) {
        if (hasCameraPermission) {
            viewModel.startService(context)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.unbindService(context)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF121212)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Watchdog Alert
            if (!uiState.isSystemHealthy) {
                Text(
                    "⚠️ SYSTEM OFFLINE - CHECK CAMERA",
                    color = Color.Red,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            // Main Status Indicator
            val progress = uiState.calibrationValues.size.toFloat() / 900f
            StatusIndicator(uiState.status, uiState.isFaceDetected, progress)

            Spacer(modifier = Modifier.height(48.dp))

            // AAOS Standard: Hide telemetry grid when vehicle is moving
            AnimatedVisibility(
                visible = !uiState.isVehicleMoving,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                DashboardGrid(uiState)
            }
            
            if (uiState.isVehicleMoving) {
                Text(
                    "SAFE DRIVING MODE ACTIVE",
                    color = Color.Gray,
                    fontSize = 14.sp,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Control Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Button(
                    onClick = { viewModel.startCalibration() },
                    modifier = Modifier.height(64.dp).padding(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                ) {
                    Text("RE-CALIBRATE", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun StatusIndicator(status: FatigueStatus, isFaceDetected: Boolean, calibrationProgress: Float) {
    val colorState = animateColorAsState(
        targetValue = when {
            !isFaceDetected -> Color.Gray
            status == FatigueStatus.NORMAL -> Color(0xFF00C853)
            status == FatigueStatus.WARNING -> Color(0xFFFFAB00)
            status == FatigueStatus.CRITICAL || status == FatigueStatus.HEAD_DOWN || status == FatigueStatus.DISTRACTED -> Color(0xFFFF1744)
            status == FatigueStatus.CALIBRATING -> Color(0xFF2979FF)
            else -> Color.Gray
        }, label = "statusColor"
    )
    val color = colorState.value

    val text = when {
        !isFaceDetected -> "NO FACE"
        status == FatigueStatus.CALIBRATING -> "CALIBRATING"
        status == FatigueStatus.NORMAL -> "SAFE"
        status == FatigueStatus.WARNING -> "DROWSY"
        status == FatigueStatus.CRITICAL -> "CRITICAL"
        status == FatigueStatus.HEAD_DOWN -> "HEAD DOWN"
        status == FatigueStatus.DISTRACTED -> "DISTRACTED"
        else -> "UNKNOWN"
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(200.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.1f))
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { if (status == FatigueStatus.CALIBRATING) calibrationProgress else 1f },
                modifier = Modifier.fillMaxSize(),
                color = if (isFaceDetected) color else color.copy(alpha = 0.3f),
                strokeWidth = 8.dp,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = text,
                    color = color,
                    fontSize = if (text.length > 8) 22.sp else 32.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                if (status == FatigueStatus.CALIBRATING) {
                    Text(
                        text = "${(calibrationProgress * 100).toInt()}%",
                        color = color,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardGrid(state: com.ramesh.fatiguepoc.ml.FatigueState) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            MetricCard("EYES (EAR)", String.format("%.2f", (state.leftEar + state.rightEar) / 2), Modifier.weight(1f))
            MetricCard("GAZE STABILITY", String.format("%.3f", state.gazeOffset), Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth()) {
            MetricCard("HEAD PITCH", String.format("%.1f°", state.pitch), Modifier.weight(1f))
            MetricCard("LATENCY", "${state.latency}ms", Modifier.weight(1f))
        }
    }
}

@Composable
fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.padding(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(text = label, color = Color.Gray, fontSize = 14.sp)
            Text(text = value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

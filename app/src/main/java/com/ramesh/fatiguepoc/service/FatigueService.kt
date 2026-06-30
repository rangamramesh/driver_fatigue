package com.ramesh.fatiguepoc.service

import android.app.*
import android.car.Car
import android.car.VehiclePropertyIds
import android.car.hardware.CarPropertyValue
import android.car.hardware.property.CarPropertyManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import com.ramesh.fatiguepoc.camera.FatigueDetectionAnalyzer
import com.ramesh.fatiguepoc.ml.FatigueState
import com.ramesh.fatiguepoc.ml.FatigueStatus
import com.ramesh.fatiguepoc.ui.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors

/**
 * Professional Fatigue Monitoring Service with Real AAOS VHAL Integration.
 */
class FatigueService : LifecycleService() {

    private val binder = LocalBinder()
    private val _fatigueState = MutableStateFlow(FatigueState())
    val fatigueState: StateFlow<FatigueState> = _fatigueState.asStateFlow()

    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private var lastStatus: FatigueStatus = FatigueStatus.NORMAL
    private lateinit var toneGenerator: ToneGenerator
    private lateinit var audioManager: AudioManager

    // AAOS VHAL Properties
    private var car: Car? = null
    private var carPropertyManager: CarPropertyManager? = null
    private var isVehicleMoving = false
    private var currentGear = 0 // GEAR_PARK

    // Mock Mode
    private var isMockActive = false

    private val mockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "com.ramesh.fatiguepoc.MOCK_EVENT") {
                val statusStr = intent.getStringExtra("status") ?: "NORMAL"
                val mockStatus = try { FatigueStatus.valueOf(statusStr) } catch(e: Exception) { FatigueStatus.NORMAL }
                
                isMockActive = mockStatus != FatigueStatus.NORMAL
                
                // Manually push a mock state
                val mockState = _fatigueState.value.copy(
                    status = mockStatus,
                    isFaceDetected = true,
                    // Simulate thresholds being met immediately for testing
                    closedFrames = if (mockStatus == FatigueStatus.CRITICAL || mockStatus == FatigueStatus.WARNING) 100 else 0,
                    distractedFrames = if (mockStatus == FatigueStatus.DISTRACTED) 100 else 0,
                    headDownFrames = if (mockStatus == FatigueStatus.HEAD_DOWN) 100 else 0,
                    microsleepFrames = if (mockStatus == FatigueStatus.CRITICAL && statusStr.contains("MICRO")) 100 else 0
                )
                _fatigueState.value = mockState
                handleStatusChange(mockStatus)
                Log.d("FatigueService", "Mock Event Injected: $mockStatus")
            }
        }
    }

    inner class LocalBinder : Binder() {
        fun getService(): FatigueService = this@FatigueService
    }

    override fun onBind(intent: Intent): IBinder {
        super.onBind(intent)
        return binder
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        toneGenerator = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        
        initVhal()
        
        // Register Mock Receiver
        val filter = IntentFilter("com.ramesh.fatiguepoc.MOCK_EVENT")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(mockReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(mockReceiver, filter)
        }
        
        createNotificationChannel()
        startForegroundService()
        initCamera()
    }

    private fun initVhal() {
        try {
            if (packageManager.hasSystemFeature("android.hardware.type.automotive")) {
                car = Car.createCar(this)
                carPropertyManager = car?.getCarManager(Car.PROPERTY_SERVICE) as? CarPropertyManager
                
                // Register for Speed and Gear Selection
                carPropertyManager?.registerCallback(
                    carPropertyEventCallback,
                    VehiclePropertyIds.PERF_VEHICLE_SPEED,
                    CarPropertyManager.SENSOR_RATE_ONCHANGE
                )
                carPropertyManager?.registerCallback(
                    carPropertyEventCallback,
                    VehiclePropertyIds.GEAR_SELECTION,
                    CarPropertyManager.SENSOR_RATE_ONCHANGE
                )
                Log.d("FatigueService", "VHAL Listeners Initialized Successfully")
            }
        } catch (e: Exception) {
            Log.e("FatigueService", "VHAL Initialization Failed", e)
        }
    }

    private val carPropertyEventCallback = object : CarPropertyManager.CarPropertyEventCallback {
        override fun onChangeEvent(value: CarPropertyValue<*>) {
            when (value.propertyId) {
                VehiclePropertyIds.PERF_VEHICLE_SPEED -> {
                    val speed = value.value as Float
                    isVehicleMoving = speed > 0.5f // Threshold for moving
                }
                VehiclePropertyIds.GEAR_SELECTION -> {
                    currentGear = value.value as Int
                    // 1 = Park, 4 = Drive, 8 = Neutral in typical VHAL
                    isVehicleMoving = currentGear != 1 && currentGear != 8
                }
            }
        }

        override fun onErrorEvent(propertyId: Int, area: Int) {
            Log.e("FatigueService", "VHAL Property Error: $propertyId")
        }
    }

    private fun playAlertSound(status: FatigueStatus) {
        if (status == FatigueStatus.NORMAL || !isVehicleMoving) return

        val focusRequest = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
                .build()
        } else null

        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioManager.requestAudioFocus(focusRequest!!)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        }

        if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            when (status) {
                FatigueStatus.CRITICAL, FatigueStatus.HEAD_DOWN -> {
                    toneGenerator.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 500)
                }
                FatigueStatus.WARNING, FatigueStatus.DISTRACTED, FatigueStatus.YAWNING -> {
                    toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 200)
                }
                else -> {}
            }
            logEvent(status)
        }
    }

    private fun logEvent(status: FatigueStatus) {
        try {
            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            val logEntry = "[$timestamp] STATUS: $status | GEAR: $currentGear | MOVING: $isVehicleMoving\n"
            val file = File(getExternalFilesDir(null), "fatigue_events.log")
            file.appendText(logEntry)
        } catch (e: Exception) {
            Log.e("FatigueService", "Logging failed", e)
        }
    }

    private fun startForegroundService() {
        val notification = createNotification("Monitoring Driver Fatigue", FatigueStatus.NORMAL)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun initCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor, FatigueDetectionAnalyzer { state ->
                        // Only update state from camera if Mock Mode is NOT active
                        if (!isMockActive) {
                            val enrichedState = state.copy(isVehicleMoving = isVehicleMoving)
                            _fatigueState.value = enrichedState
                            handleStatusChange(enrichedState.status)
                        }
                    })
                }

            val cameraSelector = CameraSelector.Builder()
                .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                .build()

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, imageAnalysis)
            } catch (e: Exception) {
                Log.e("FatigueService", "Camera binding failed", e)
            }
        }, androidx.core.content.ContextCompat.getMainExecutor(this))
    }

    private fun handleStatusChange(status: FatigueStatus) {
        if (status != lastStatus) {
            updateNotification(status)
            playAlertSound(status)
            lastStatus = status
        }
    }

    private fun updateNotification(status: FatigueStatus) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = createNotification(getAlertText(status), status)
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun createNotification(content: String, status: FatigueStatus): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Driver Fatigue Monitor")
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(pendingIntent)
            .setOngoing(true)

        if (status == FatigueStatus.CRITICAL || status == FatigueStatus.HEAD_DOWN) {
            builder.setColor(0xFFFF0000.toInt())
                .setColorized(true)
                .setVibrate(longArrayOf(0, 500, 200, 500))
        } else if (status == FatigueStatus.WARNING || status == FatigueStatus.YAWNING) {
            builder.setColor(0xFFFFA500.toInt())
                .setColorized(true)
        }

        return builder.build()
    }

    private fun getAlertText(status: FatigueStatus): String = when (status) {
        FatigueStatus.NORMAL -> "Monitoring Active"
        FatigueStatus.WARNING -> "⚠ DROWSY — Take a break!"
        FatigueStatus.CRITICAL -> "🚨 CRITICAL FATIGUE DETECTED"
        FatigueStatus.CALIBRATING -> "⚙ Auto-Calibrating Baseline..."
        FatigueStatus.YAWNING -> "🥱 Yawn Detected"
        FatigueStatus.HEAD_DOWN -> "⬇ Head Drooping!"
        FatigueStatus.DISTRACTED -> "👀 Eyes on the Road!"
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "fatigue_alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for driver fatigue and drowsiness"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(mockReceiver)
        car?.disconnect()
        toneGenerator.release()
        cameraExecutor.shutdown()
    }

    companion object {
        private const val CHANNEL_ID = "fatigue_alerts"
        private const val NOTIFICATION_ID = 1001
    }
}

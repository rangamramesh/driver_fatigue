package com.ramesh.fatiguepoc.ml

import android.graphics.PointF

enum class FatigueStatus {
    NORMAL, WARNING, CRITICAL, CALIBRATING, YAWNING, HEAD_DOWN, DISTRACTED
}

data class FatigueState(
    val status: FatigueStatus = FatigueStatus.NORMAL,
    val isFaceDetected: Boolean = false,
    val isVehicleMoving: Boolean = false,
    val isSystemHealthy: Boolean = true,
    val lastFrameTimestamp: Long = 0,
    val leftEar: Double = 0.0,
    val rightEar: Double = 0.0,
    val mar: Double = 0.0,
    val pitch: Float = 0f,
    val yaw: Float = 0f,
    val gazeOffset: Double = 0.0,
    val earThreshold: Double = 0.17,
    val marThreshold: Double = 0.5,
    val sensitivity: Float = 1.0f,
    val closedFrames: Int = 0,
    val yawnFrames: Int = 0,
    val headDownFrames: Int = 0,
    val distractedFrames: Int = 0,
    val microsleepFrames: Int = 0,
    val latency: Long = 0,
    val facePoints: List<PointF> = emptyList(),
    val calibrationValues: List<Double> = emptyList(),
    val isAutoCalibrating: Boolean = true
)

object FatigueAnalyzer {
    private const val WARNING_FRAMES = 50
    private const val CRITICAL_FRAMES = 90
    private const val YAWN_FRAMES_THRESHOLD = 45
    private const val HEAD_DOWN_THRESHOLD = 8.0f
    private const val HEAD_DOWN_FRAMES_THRESHOLD = 40
    private const val DISTRACTED_THRESHOLD = 5.0f
    private const val DISTRACTED_FRAMES_THRESHOLD = 60
    private const val MICROSLEEP_FRAMES_THRESHOLD = 30
    private const val SMOOTHING_FACTOR = 0.2
    private const val AUTO_CALIBRATION_FRAMES = 900
    private const val WATCHDOG_TIMEOUT_MS = 2000

    fun processFrame(
        isFaceDetected: Boolean,
        leftEar: Double,
        rightEar: Double,
        mar: Double,
        pitch: Float,
        yaw: Float,
        gazeOffset: Double,
        previousState: FatigueState,
        latency: Long,
        facePoints: List<PointF>
    ): FatigueState {
        val currentTime = System.currentTimeMillis()
        
        val isHealthy = if (previousState.lastFrameTimestamp == 0L) true 
                       else (currentTime - previousState.lastFrameTimestamp) < WATCHDOG_TIMEOUT_MS

        if (!isFaceDetected) {
            return previousState.copy(
                isFaceDetected = false,
                isSystemHealthy = isHealthy,
                lastFrameTimestamp = currentTime,
                closedFrames = 0,
                latency = latency,
                facePoints = emptyList()
            )
        }

        val smoothedLeft = if (previousState.leftEar == 0.0) leftEar 
        else (leftEar * SMOOTHING_FACTOR) + (previousState.leftEar * (1.0 - SMOOTHING_FACTOR))
        
        val smoothedRight = if (previousState.rightEar == 0.0) rightEar 
        else (rightEar * SMOOTHING_FACTOR) + (previousState.rightEar * (1.0 - SMOOTHING_FACTOR))

        val smoothedMar = if (previousState.mar == 0.0) mar
        else (mar * SMOOTHING_FACTOR) + (previousState.mar * (1.0 - SMOOTHING_FACTOR))

        val smoothedGaze = if (previousState.gazeOffset == 0.0) gazeOffset
        else (gazeOffset * SMOOTHING_FACTOR) + (previousState.gazeOffset * (1.0 - SMOOTHING_FACTOR))

        // Auto-Calibration
        var newEarThreshold = previousState.earThreshold
        var newCalibrationValues = previousState.calibrationValues
        var newIsAutoCalibrating = previousState.isAutoCalibrating

        if (newIsAutoCalibrating) {
            val currentAvgEar = (smoothedLeft + smoothedRight) / 2.0
            if (currentAvgEar > 0.22 && kotlin.math.abs(pitch) < 5.0f) { 
                newCalibrationValues = newCalibrationValues + currentAvgEar
            }
            
            if (newCalibrationValues.size >= AUTO_CALIBRATION_FRAMES) {
                val sorted = newCalibrationValues.sorted()
                val medianEar = sorted[sorted.size / 2]
                newEarThreshold = (medianEar * 0.58).coerceIn(0.14, 0.22)
                newIsAutoCalibrating = false
                newCalibrationValues = emptyList()
            }
        }

        val effectiveEarThreshold = newEarThreshold * previousState.sensitivity

        // Gaze/Microsleep
        val isEyesStatic = kotlin.math.abs(smoothedGaze - previousState.gazeOffset) < 0.001
        val newMicrosleepFrames = if (isEyesStatic && !newIsAutoCalibrating) previousState.microsleepFrames + 1 else 0

        val bothClosed = smoothedLeft < effectiveEarThreshold && smoothedRight < effectiveEarThreshold
        val newClosedFrames = if (bothClosed) previousState.closedFrames + 1 else 0

        val isHeadDown = pitch > HEAD_DOWN_THRESHOLD
        val newHeadDownFrames = if (isHeadDown) previousState.headDownFrames + 1 else 0

        val isDistracted = kotlin.math.abs(yaw) > DISTRACTED_THRESHOLD
        val newDistractedFrames = if (isDistracted) previousState.distractedFrames + 1 else 0

        val status = when {
            newClosedFrames >= CRITICAL_FRAMES -> FatigueStatus.CRITICAL
            newMicrosleepFrames >= MICROSLEEP_FRAMES_THRESHOLD -> FatigueStatus.CRITICAL
            newClosedFrames >= WARNING_FRAMES -> FatigueStatus.WARNING
            newHeadDownFrames >= HEAD_DOWN_FRAMES_THRESHOLD -> FatigueStatus.HEAD_DOWN
            newDistractedFrames >= DISTRACTED_FRAMES_THRESHOLD -> FatigueStatus.DISTRACTED
            newIsAutoCalibrating -> FatigueStatus.CALIBRATING
            else -> FatigueStatus.NORMAL
        }

        return previousState.copy(
            status = status,
            isFaceDetected = true,
            isSystemHealthy = isHealthy,
            lastFrameTimestamp = currentTime,
            leftEar = smoothedLeft,
            rightEar = smoothedRight,
            mar = smoothedMar,
            pitch = pitch,
            yaw = yaw,
            gazeOffset = smoothedGaze,
            earThreshold = newEarThreshold,
            closedFrames = newClosedFrames,
            headDownFrames = newHeadDownFrames,
            distractedFrames = newDistractedFrames,
            microsleepFrames = newMicrosleepFrames,
            latency = latency,
            facePoints = facePoints,
            calibrationValues = newCalibrationValues,
            isAutoCalibrating = newIsAutoCalibrating
        )
    }
}

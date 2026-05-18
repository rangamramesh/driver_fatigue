package com.ramesh.fatiguepoc.ml

import android.graphics.PointF

enum class FatigueStatus {
    NORMAL, WARNING, CRITICAL, CALIBRATING, YAWNING, HEAD_DOWN
}

data class FatigueState(
    val status: FatigueStatus = FatigueStatus.NORMAL,
    val leftEar: Double = 0.0,
    val rightEar: Double = 0.0,
    val mar: Double = 0.0,
    val pitch: Float = 0f,
    val earThreshold: Double = 0.17,
    val marThreshold: Double = 0.5,
    val closedFrames: Int = 0,
    val yawnFrames: Int = 0,
    val headDownFrames: Int = 0,
    val latency: Long = 0,
    val facePoints: List<PointF> = emptyList()
)

object FatigueAnalyzer {
    private const val WARNING_FRAMES = 50
    private const val CRITICAL_FRAMES = 90
    private const val YAWN_FRAMES_THRESHOLD = 45
    private const val HEAD_DOWN_THRESHOLD = 8.0f // More tilt required
    private const val HEAD_DOWN_FRAMES_THRESHOLD = 40
    private const val SMOOTHING_FACTOR = 0.2

    fun processFrame(
        leftEar: Double,
        rightEar: Double,
        mar: Double,
        pitch: Float,
        previousState: FatigueState,
        latency: Long,
        facePoints: List<PointF>
    ): FatigueState {
        val smoothedLeft = if (previousState.leftEar == 0.0) leftEar 
        else (leftEar * SMOOTHING_FACTOR) + (previousState.leftEar * (1.0 - SMOOTHING_FACTOR))
        
        val smoothedRight = if (previousState.rightEar == 0.0) rightEar 
        else (rightEar * SMOOTHING_FACTOR) + (previousState.rightEar * (1.0 - SMOOTHING_FACTOR))

        val smoothedMar = if (previousState.mar == 0.0) mar
        else (mar * SMOOTHING_FACTOR) + (previousState.mar * (1.0 - SMOOTHING_FACTOR))

        if (previousState.status == FatigueStatus.CALIBRATING) {
            return previousState.copy(
                leftEar = smoothedLeft,
                rightEar = smoothedRight,
                mar = smoothedMar,
                pitch = pitch,
                latency = latency,
                facePoints = facePoints
            )
        }

        // Eye fatigue
        val bothClosed = smoothedLeft < previousState.earThreshold && smoothedRight < previousState.earThreshold
        val newClosedFrames = if (bothClosed) previousState.closedFrames + 1 else 0

        // Yawn
        val isMouthOpen = smoothedMar > previousState.marThreshold
        val newYawnFrames = if (isMouthOpen) previousState.yawnFrames + 1 else 0

        // Head droop logic fix: positive pitch means head is down
        val isHeadDown = pitch > HEAD_DOWN_THRESHOLD
        val newHeadDownFrames = if (isHeadDown) previousState.headDownFrames + 1 else 0

        val status = when {
            newClosedFrames >= CRITICAL_FRAMES -> FatigueStatus.CRITICAL
            newClosedFrames >= WARNING_FRAMES -> FatigueStatus.WARNING
            newHeadDownFrames >= HEAD_DOWN_FRAMES_THRESHOLD -> FatigueStatus.HEAD_DOWN
            newYawnFrames >= YAWN_FRAMES_THRESHOLD -> FatigueStatus.YAWNING
            else -> FatigueStatus.NORMAL
        }

        return previousState.copy(
            status = status,
            leftEar = smoothedLeft,
            rightEar = smoothedRight,
            mar = smoothedMar,
            pitch = pitch,
            closedFrames = newClosedFrames,
            yawnFrames = newYawnFrames,
            headDownFrames = newHeadDownFrames,
            latency = latency,
            facePoints = facePoints
        )
    }
}

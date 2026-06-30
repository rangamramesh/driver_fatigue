package com.ramesh.fatiguepoc.camera

import android.graphics.PointF
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.facemesh.FaceMeshDetection
import com.google.mlkit.vision.facemesh.FaceMeshDetectorOptions
import com.ramesh.fatiguepoc.ml.EarCalculator
import com.ramesh.fatiguepoc.ml.FatigueAnalyzer
import com.ramesh.fatiguepoc.ml.FatigueState

class FatigueDetectionAnalyzer(
    private val onStateUpdated: (FatigueState) -> Unit
) : ImageAnalysis.Analyzer {

    private val detector = FaceMeshDetection.getClient(
        FaceMeshDetectorOptions.Builder()
            .setUseCase(FaceMeshDetectorOptions.FACE_MESH)
            .build()
    )

    private var currentState = FatigueState()

    private val leftEyeIndices = intArrayOf(33, 160, 158, 133, 153, 144)
    private val rightEyeIndices = intArrayOf(362, 385, 387, 263, 373, 380)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            // Support for Monochrome/IR: 
            // InputImage.fromMediaImage handles YUV_420_888 which is standard for IR cameras on Android.
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            val image = InputImage.fromMediaImage(mediaImage, rotationDegrees)
            val startTime = System.currentTimeMillis()

            detector.process(image)
                .addOnSuccessListener { faces ->
                    if (faces.isNotEmpty()) {
                        val face = faces[0]
                        val allPoints = face.allPoints
                        
                        val leftEar = EarCalculator.calculateEar(allPoints, leftEyeIndices)
                        val rightEar = EarCalculator.calculateEar(allPoints, rightEyeIndices)
                        val mar = EarCalculator.calculateMar(allPoints)
                        val pitch = EarCalculator.estimatePitch(allPoints)
                        val yaw = EarCalculator.estimateYaw(allPoints)
                        val gaze = EarCalculator.calculateGazeOffset(allPoints)
                        val latency = System.currentTimeMillis() - startTime

                        val points = allPoints.map { PointF(it.position.x, it.position.y) }

                        currentState = FatigueAnalyzer.processFrame(
                            true,
                            leftEar,
                            rightEar,
                            mar,
                            pitch,
                            yaw,
                            gaze,
                            currentState,
                            latency,
                            points
                        )
                        onStateUpdated(currentState)
                    } else {
                        currentState = FatigueAnalyzer.processFrame(
                            false, 0.0, 0.0, 0.0, 0f, 0f, 0.0,
                            currentState, 0, emptyList()
                        )
                        onStateUpdated(currentState)
                    }
                }
                .addOnFailureListener {
                    // Handle failure
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        } else {
            imageProxy.close()
        }
    }
}

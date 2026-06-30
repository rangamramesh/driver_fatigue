package com.ramesh.fatiguepoc.ml

import com.google.mlkit.vision.common.PointF3D
import com.google.mlkit.vision.facemesh.FaceMeshPoint
import kotlin.math.sqrt

object EarCalculator {

    fun calculateEar(points: List<FaceMeshPoint>, indices: IntArray): Double {
        if (indices.size != 6) return 0.0

        val p1 = points[indices[0]].position
        val p2 = points[indices[1]].position
        val p3 = points[indices[2]].position
        val p4 = points[indices[3]].position
        val p5 = points[indices[4]].position
        val p6 = points[indices[5]].position

        // Using 2D distance for EAR is more standard and stable against Z-axis noise
        val vertical1 = distance2D(p2, p6)
        val vertical2 = distance2D(p3, p5)
        val horizontal = distance2D(p1, p4)

        return (vertical1 + vertical2) / (2.0 * horizontal)
    }

    fun calculateMar(points: List<FaceMeshPoint>): Double {
        // Inner mouth landmarks
        val topLip = points[13].position
        val bottomLip = points[14].position
        val leftCorner = points[78].position
        val rightCorner = points[308].position

        val vertical = distance3D(topLip, bottomLip)
        val horizontal = distance3D(leftCorner, rightCorner)

        return vertical / horizontal
    }

    /**
     * Estimates head pitch (up/down tilt).
     * Returns a value where positive is up, negative is down.
     */
    fun estimatePitch(points: List<FaceMeshPoint>): Float {
        val forehead = points[10].position
        val nose = points[1].position
        val chin = points[152].position

        val upperDist = distance2D(forehead, nose)
        val lowerDist = distance2D(nose, chin)

        return ((upperDist / lowerDist) - 1.0).toFloat() * 20f
    }

    fun estimateYaw(points: List<FaceMeshPoint>): Float {
        val nose = points[1].position
        val leftEye = points[33].position
        val rightEye = points[263].position
        
        val leftDist = distance2D(nose, leftEye)
        val rightDist = distance2D(nose, rightEye)
        
        return ((leftDist / rightDist) - 1.0).toFloat() * 10f
    }

    /**
     * Calculates Gaze Offset. 
     * Returns a value indicating how far the pupil is from the center of the eye.
     * Higher value = looking away.
     */
    fun calculateGazeOffset(points: List<FaceMeshPoint>): Double {
        // ML Kit Iris points (468-472: Left, 473-477: Right)
        if (points.size < 478) return 0.0

        val leftIris = points[468].position
        val rightIris = points[473].position

        // Center of eyes (using simple average of horizontal corners)
        val leftEyeCenter = (points[33].position.x + points[133].position.x) / 2.0
        val rightEyeCenter = (points[362].position.x + points[263].position.x) / 2.0

        val leftOffset = kotlin.math.abs(leftIris.x - leftEyeCenter)
        val rightOffset = kotlin.math.abs(rightIris.x - rightEyeCenter)

        return (leftOffset + rightOffset) / 2.0
    }

    private fun distance3D(p1: PointF3D, p2: PointF3D): Double {
        return sqrt(
            ((p1.x - p2.x) * (p1.x - p2.x) +
             (p1.y - p2.y) * (p1.y - p2.y) +
             (p1.z - p2.z) * (p1.z - p2.z)).toDouble()
        )
    }

    private fun distance2D(p1: PointF3D, p2: PointF3D): Double {
        return sqrt(((p1.x - p2.x) * (p1.x - p2.x) + (p1.y - p2.y) * (p1.y - p2.y)).toDouble())
    }
}

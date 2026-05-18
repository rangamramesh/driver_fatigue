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

        // We use 2D distance for pitch because the projection change is what tells us the tilt
        val upperDist = distance2D(forehead, nose)
        val lowerDist = distance2D(nose, chin)

        return ((upperDist / lowerDist) - 1.0).toFloat() * 20f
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

package com.example.radar

import kotlin.math.max
import kotlin.math.min

data class BoundingBoxF(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun width(): Float = max(0f, right - left)
    fun height(): Float = max(0f, bottom - top)
    fun centerX(): Float = (left + right) * 0.5f
    fun centerY(): Float = (top + bottom) * 0.5f
}

enum class DetectionCategory {
    VEHICLE,
    PERSON,
    OBJECT
}

data class RawDetection(
    val boundingBox: BoundingBoxF,
    val trackingId: Int?,
    val label: String,
    val category: DetectionCategory,
    val confidence: Float
)

data class NmsResult(
    val kept: List<RawDetection>,
    val totalBeforeNms: Int,
    val suppressedCount: Int
)

object NmsFilter {

    fun calculateIoU(a: BoundingBoxF, b: BoundingBoxF): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)

        val interWidth = max(0f, interRight - interLeft)
        val interHeight = max(0f, interBottom - interTop)
        val interArea = interWidth * interHeight
        if (interArea <= 0f) return 0f

        val areaA = a.width() * a.height()
        val areaB = b.width() * b.height()
        val unionArea = areaA + areaB - interArea
        return if (unionArea > 0f) interArea / unionArea else 0f
    }

    fun apply(
        detections: List<RawDetection>,
        iouThreshold: Float = 0.45f,
        minConfidence: Float = 0.35f
    ): NmsResult {
        val eligible = detections
            .filter { it.confidence >= minConfidence && it.boundingBox.width() > 4f && it.boundingBox.height() > 4f }
            .sortedByDescending { it.confidence }

        val kept = mutableListOf<RawDetection>()
        for (candidate in eligible) {
            var shouldSuppress = false
            for (accepted in kept) {
                if (calculateIoU(candidate.boundingBox, accepted.boundingBox) > iouThreshold) {
                    shouldSuppress = true
                    break
                }
            }
            if (!shouldSuppress) {
                kept.add(candidate)
            }
        }

        return NmsResult(
            kept = kept,
            totalBeforeNms = eligible.size,
            suppressedCount = (eligible.size - kept.size).coerceAtLeast(0)
        )
    }
}

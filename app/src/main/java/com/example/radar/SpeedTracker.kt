package com.example.radar

import kotlin.math.hypot

data class TrackedObject(
    val trackingId: Int,
    val label: String,
    val category: DetectionCategory,
    val confidence: Float,
    val boundingBox: BoundingBoxF,
    val centerX: Float,
    val centerY: Float,
    val speedKmh: Float,
    val isExceedingLimit: Boolean,
    val trail: List<Pair<Float, Float>>
)

class SpeedTracker {

    private data class InternalTrack(
        val id: Int,
        var lastCenterX: Float,
        var lastCenterY: Float,
        var lastTimestampNs: Long,
        var smoothedSpeedKmh: Float,
        val trail: ArrayDeque<Pair<Float, Float>>
    )

    private val tracks = mutableMapOf<Int, InternalTrack>()
    private var nextFallbackId = 1000

    @Synchronized
    fun update(
        detections: List<RawDetection>,
        timestampNs: Long,
        metersPerPixel: Float,
        speedLimitKmh: Float
    ): List<TrackedObject> {
        val staleCutoffNs = timestampNs - 1_500_000_000L
        tracks.entries.removeAll { it.value.lastTimestampNs < staleCutoffNs }

        val usedTrackIds = mutableSetOf<Int>()
        val results = ArrayList<TrackedObject>(detections.size)

        for (det in detections) {
            val cx = det.boundingBox.centerX()
            val cy = det.boundingBox.centerY()

            val resolvedId = resolveTrackId(det.trackingId, cx, cy, usedTrackIds)
            usedTrackIds.add(resolvedId)

            val existing = tracks[resolvedId]
            val speedKmh: Float
            if (existing == null) {
                val trailQueue = ArrayDeque<Pair<Float, Float>>(8)
                trailQueue.addLast(cx to cy)
                tracks[resolvedId] = InternalTrack(
                    id = resolvedId,
                    lastCenterX = cx,
                    lastCenterY = cy,
                    lastTimestampNs = timestampNs,
                    smoothedSpeedKmh = 0f,
                    trail = trailQueue
                )
                speedKmh = 0f
            } else {
                val dtSec = (timestampNs - existing.lastTimestampNs) / 1_000_000_000f
                if (dtSec in 0.008f..1.5f) {
                    val dx = cx - existing.lastCenterX
                    val dy = cy - existing.lastCenterY
                    val pixelDistance = hypot(dx, dy)

                    // Filter sub-pixel bounding box jitter when target is stationary
                    val effectivePixels = if (pixelDistance < 2.2f) 0f else pixelDistance
                    val distanceMeters = effectivePixels * metersPerPixel
                    val instantSpeedKmh = ((distanceMeters / dtSec) * 3.6f).coerceIn(0f, 320f)

                    existing.smoothedSpeedKmh =
                        (existing.smoothedSpeedKmh * 0.65f) + (instantSpeedKmh * 0.35f)
                    if (existing.smoothedSpeedKmh < 0.8f && effectivePixels == 0f) {
                        existing.smoothedSpeedKmh = 0f
                    }
                }
                existing.lastCenterX = cx
                existing.lastCenterY = cy
                existing.lastTimestampNs = timestampNs
                if (existing.trail.size >= 8) {
                    existing.trail.removeFirst()
                }
                existing.trail.addLast(cx to cy)
                speedKmh = existing.smoothedSpeedKmh
            }

            val trackTrail = tracks[resolvedId]?.trail?.toList() ?: emptyList()
            results.add(
                TrackedObject(
                    trackingId = resolvedId,
                    label = det.label,
                    category = det.category,
                    confidence = det.confidence,
                    boundingBox = det.boundingBox,
                    centerX = cx,
                    centerY = cy,
                    speedKmh = speedKmh,
                    isExceedingLimit = speedKmh > speedLimitKmh,
                    trail = trackTrail
                )
            )
        }

        return results.sortedByDescending { it.speedKmh }
    }

    private fun resolveTrackId(
        mlKitId: Int?,
        cx: Float,
        cy: Float,
        usedIds: Set<Int>
    ): Int {
        if (mlKitId != null && mlKitId !in usedIds) {
            return mlKitId
        }
        var bestId: Int? = null
        var bestDist = 140f
        for ((id, track) in tracks) {
            if (id in usedIds) continue
            val d = hypot(cx - track.lastCenterX, cy - track.lastCenterY)
            if (d < bestDist) {
                bestDist = d
                bestId = id
            }
        }
        return bestId ?: nextFallbackId++
    }

    @Synchronized
    fun reset() {
        tracks.clear()
    }
}

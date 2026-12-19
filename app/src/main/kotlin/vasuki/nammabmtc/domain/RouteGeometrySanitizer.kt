package vasuki.nammabmtc.domain

import com.google.android.gms.maps.model.LatLng
import vasuki.nammabmtc.data.util.EtaParser
import kotlin.math.abs

object RouteGeometrySanitizer {

    private const val MIN_LAT = 11.0
    private const val MAX_LAT = 15.5
    private const val MIN_LON = 75.0
    private const val MAX_LON = 80.0
    private const val SEGMENT_GAP_THRESHOLD_METERS = 750.0
    private const val MIN_CONSECUTIVE_DISTANCE_METERS = 2.0
    private const val OVERLAP_TOLERANCE_METERS = 180.0
    private const val OVERLAP_RATIO_THRESHOLD = 0.75
    private const val LAT_LON_PREFILTER_DEG = 0.002
    private const val MAX_SAMPLE_POINTS = 60

    fun isValidPoint(point: LatLng): Boolean {
        return point.latitude.isFinite() &&
            point.longitude.isFinite() &&
            point.latitude in MIN_LAT..MAX_LAT &&
            point.longitude in MIN_LON..MAX_LON
    }

    fun sanitizeWaypoints(raw: List<LatLng>): List<LatLng> {
        val segments = sanitizeSegments(raw)
        if (segments.isEmpty()) return emptyList()
        if (segments.size == 1) return segments.first()
        return segments.flatten()
    }

    fun sanitizeSegments(raw: List<LatLng>): List<List<LatLng>> {
        val split = splitDiscontinuousSegments(raw)
        return deduplicateSegments(split)
    }

    fun splitDiscontinuousSegments(
        points: List<LatLng>,
        gapThresholdMeters: Double = SEGMENT_GAP_THRESHOLD_METERS
    ): List<List<LatLng>> {
        val segments = mutableListOf<List<LatLng>>()
        var current = mutableListOf<LatLng>()

        for (point in points) {
            if (!isValidPoint(point)) continue
            if (current.isEmpty()) {
                current.add(point)
                continue
            }
            val prev = current.last()
            val distance = EtaParser.distanceMeters(prev, point)
            if (distance > gapThresholdMeters) {
                if (current.size >= 2) {
                    segments.add(current)
                }
                current = mutableListOf(point)
            } else if (distance >= MIN_CONSECUTIVE_DISTANCE_METERS) {
                current.add(point)
            }
        }
        if (current.size >= 2) {
            segments.add(current)
        }
        return segments
    }

    fun deduplicateSegments(segments: List<List<LatLng>>): List<List<LatLng>> {
        if (segments.size <= 1) return segments

        val lengths = segments.map { pathLengthMeters(it) }
        val rankedIndices = segments.indices.sortedWith(
            compareByDescending<Int> { lengths[it] }
                .thenByDescending { segments[it].size }
        )

        val kept = mutableListOf<Int>()
        for (candidateIdx in rankedIndices) {
            val candidate = segments[candidateIdx]
            val coveredByExisting = kept.any { keptIdx ->
                coverageFraction(candidate, segments[keptIdx], OVERLAP_TOLERANCE_METERS) >= OVERLAP_RATIO_THRESHOLD
            }
            if (!coveredByExisting) {
                kept.add(candidateIdx)
            }
        }
        return kept.sorted().map { segments[it] }
    }

    fun hasDiscontinuity(
        points: List<LatLng>,
        gapThresholdMeters: Double = SEGMENT_GAP_THRESHOLD_METERS
    ): Boolean {
        for (i in 0 until points.size - 1) {
            if (EtaParser.distanceMeters(points[i], points[i + 1]) > gapThresholdMeters) {
                return true
            }
        }
        return false
    }

    private fun pathLengthMeters(points: List<LatLng>): Double {
        var total = 0.0
        for (i in 0 until points.size - 1) {
            total += EtaParser.distanceMeters(points[i], points[i + 1])
        }
        return total
    }

    private fun coverageFraction(
        candidate: List<LatLng>,
        reference: List<LatLng>,
        toleranceMeters: Double
    ): Double {
        if (candidate.isEmpty() || reference.isEmpty()) return 0.0
        val step = maxOf(1, candidate.size / MAX_SAMPLE_POINTS)
        var sampled = 0
        var matched = 0
        var i = 0
        while (i < candidate.size) {
            sampled++
            if (isPointNearPath(candidate[i], reference, toleranceMeters)) {
                matched++
            }
            i += step
        }
        if (i - step != candidate.lastIndex && candidate.size > 1) {
            sampled++
            if (isPointNearPath(candidate.last(), reference, toleranceMeters)) {
                matched++
            }
        }
        return if (sampled == 0) 0.0 else matched.toDouble() / sampled.toDouble()
    }

    private fun isPointNearPath(
        target: LatLng,
        path: List<LatLng>,
        toleranceMeters: Double
    ): Boolean {
        for (pt in path) {
            if (abs(pt.latitude - target.latitude) > LAT_LON_PREFILTER_DEG ||
                abs(pt.longitude - target.longitude) > LAT_LON_PREFILTER_DEG
            ) {
                continue
            }
            if (EtaParser.distanceMeters(target, pt) <= toleranceMeters) {
                return true
            }
        }
        return false
    }
}

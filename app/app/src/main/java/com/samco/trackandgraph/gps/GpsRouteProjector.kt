package com.samco.trackandgraph.gps

import kotlin.math.cos
import kotlin.math.min
import kotlin.math.PI

data class GpsMapPoint(
    val x: Float,
    val y: Float,
)

fun projectGpsRoute(
    points: List<GpsPoint>,
    width: Float,
    height: Float,
    padding: Float = 24f,
): List<GpsMapPoint> {
    if (points.isEmpty()) return emptyList()

    val safeWidth = width.coerceAtLeast(0f)
    val safeHeight = height.coerceAtLeast(0f)
    val safePadding = padding.coerceAtLeast(0f)
    val centerLatitude = points.map { it.latitude }.average()
    val longitudeScale = cos(centerLatitude * PI / 180.0).toFloat()
    val projectedX = points.map { (it.longitude * longitudeScale).toFloat() }
    val projectedY = points.map { it.latitude.toFloat() }
    val minX = projectedX.minOrNull()!!
    val maxX = projectedX.maxOrNull()!!
    val minY = projectedY.minOrNull()!!
    val maxY = projectedY.maxOrNull()!!
    val rangeX = maxX - minX
    val rangeY = maxY - minY
    val availableWidth = (safeWidth - 2 * safePadding).coerceAtLeast(0f)
    val availableHeight = (safeHeight - 2 * safePadding).coerceAtLeast(0f)
    val scale = when {
        rangeX > 0f && rangeY > 0f -> min(availableWidth / rangeX, availableHeight / rangeY)
        rangeX > 0f -> availableWidth / rangeX
        rangeY > 0f -> availableHeight / rangeY
        else -> 1f
    }
    val drawnWidth = rangeX * scale
    val drawnHeight = rangeY * scale
    val offsetX = safePadding + (availableWidth - drawnWidth) / 2f
    val offsetY = safePadding + (availableHeight - drawnHeight) / 2f

    return points.indices.map { index ->
        GpsMapPoint(
            x = offsetX + (projectedX[index] - minX) * scale,
            y = safeHeight - offsetY - (projectedY[index] - minY) * scale,
        )
    }
}

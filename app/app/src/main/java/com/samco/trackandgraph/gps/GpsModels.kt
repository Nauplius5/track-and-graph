package com.samco.trackandgraph.gps

import kotlinx.serialization.Serializable

@Serializable
data class GpsPoint(
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
    val altitudeMeters: Double? = null,
    val accuracyMeters: Float? = null,
)

@Serializable
data class GpsTrace(
    val startedAt: Long,
    val points: List<GpsPoint> = emptyList(),
    val isRecording: Boolean = false,
)

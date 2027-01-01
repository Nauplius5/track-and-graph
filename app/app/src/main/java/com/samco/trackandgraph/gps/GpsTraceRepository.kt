package com.samco.trackandgraph.gps

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GpsTraceRepository @Inject constructor(
    private val storage: GpsTraceStorage,
) {
    private val mutex = Mutex()
    private val _trace = MutableStateFlow<GpsTrace?>(null)
    private var loaded = false

    val trace: StateFlow<GpsTrace?> = _trace.asStateFlow()

    suspend fun load(): GpsTrace? = mutex.withLock {
        ensureLoadedLocked()
        _trace.value
    }

    suspend fun startRecording(startedAt: Long): GpsTrace = mutex.withLock {
        ensureLoadedLocked()
        val trace = GpsTrace(startedAt = startedAt, isRecording = true)
        updateLocked(trace)
        trace
    }

    suspend fun addPoint(point: GpsPoint) = mutex.withLock {
        ensureLoadedLocked()
        val current = _trace.value ?: return@withLock
        if (!current.isRecording) return@withLock
        updateLocked(current.copy(points = current.points + point))
    }

    suspend fun stopRecording() = mutex.withLock {
        ensureLoadedLocked()
        val current = _trace.value ?: return@withLock
        if (current.isRecording) {
            updateLocked(current.copy(isRecording = false))
        }
    }

    suspend fun clear() = mutex.withLock {
        ensureLoadedLocked()
        storage.delete()
        _trace.value = null
    }

    private suspend fun ensureLoadedLocked() {
        if (loaded) return
        _trace.value = storage.read()
        loaded = true
    }

    private suspend fun updateLocked(trace: GpsTrace) {
        storage.write(trace)
        _trace.value = trace
    }
}

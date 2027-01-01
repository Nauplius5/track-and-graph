package com.samco.trackandgraph.gps

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsTraceRepositoryTest {
    @Test
    fun `recording stores points in order`() = runTest {
        val repository = GpsTraceRepository(FakeGpsTraceStorage())
        val first = point(48.0, 2.0, 100)
        val second = point(48.1, 2.1, 200)

        repository.startRecording(50)
        repository.addPoint(first)
        repository.addPoint(second)

        val trace = repository.trace.value!!
        assertTrue(trace.isRecording)
        assertEquals(50L, trace.startedAt)
        assertEquals(listOf(first, second), trace.points)
    }

    @Test
    fun `stopped recording ignores new points`() = runTest {
        val repository = GpsTraceRepository(FakeGpsTraceStorage())
        val first = point(48.0, 2.0, 100)

        repository.startRecording(50)
        repository.addPoint(first)
        repository.stopRecording()
        repository.addPoint(point(48.1, 2.1, 200))

        val trace = repository.trace.value!!
        assertFalse(trace.isRecording)
        assertEquals(listOf(first), trace.points)
    }

    @Test
    fun `saved trace can be loaded by a new repository`() = runTest {
        val storage = FakeGpsTraceStorage()
        val saved = GpsTrace(
            startedAt = 50,
            points = listOf(point(48.0, 2.0, 100)),
            isRecording = false,
        )
        storage.write(saved)
        val repository = GpsTraceRepository(storage)

        assertEquals(saved, repository.load())
    }

    @Test
    fun `clear removes the saved trace`() = runTest {
        val storage = FakeGpsTraceStorage()
        val repository = GpsTraceRepository(storage)
        repository.startRecording(50)

        repository.clear()

        assertNull(repository.trace.value)
        assertNull(storage.read())
    }

    private fun point(latitude: Double, longitude: Double, timestamp: Long) = GpsPoint(
        latitude = latitude,
        longitude = longitude,
        timestamp = timestamp,
    )

    private class FakeGpsTraceStorage : GpsTraceStorage {
        private var value: GpsTrace? = null

        override suspend fun read(): GpsTrace? = value

        override suspend fun write(trace: GpsTrace) {
            value = trace
        }

        override suspend fun delete() {
            value = null
        }
    }
}

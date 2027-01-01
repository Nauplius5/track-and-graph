package com.samco.trackandgraph.gps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsRouteProjectorTest {
    @Test
    fun `empty route has no map points`() {
        assertTrue(projectGpsRoute(emptyList(), 200f, 100f).isEmpty())
    }

    @Test
    fun `single point is centered`() {
        val projected = projectGpsRoute(
            points = listOf(point(48.0, 2.0)),
            width = 200f,
            height = 100f,
            padding = 10f,
        )

        assertEquals(1, projected.size)
        assertEquals(100f, projected.single().x, 0.001f)
        assertEquals(50f, projected.single().y, 0.001f)
    }

    @Test
    fun `route preserves direction and stays inside padding`() {
        val projected = projectGpsRoute(
            points = listOf(
                point(48.0, 2.0),
                point(48.001, 2.002),
            ),
            width = 200f,
            height = 100f,
            padding = 10f,
        )

        assertEquals(2, projected.size)
        assertTrue(projected.all { it.x in 10f..190f && it.y in 10f..90f })
        assertTrue(projected[0].x < projected[1].x)
        assertTrue(projected[0].y > projected[1].y)
    }

    @Test
    fun `stationary route remains centered`() {
        val projected = projectGpsRoute(
            points = listOf(point(48.0, 2.0), point(48.0, 2.0)),
            width = 200f,
            height = 100f,
            padding = 10f,
        )

        assertTrue(projected.all { it.x == 100f && it.y == 50f })
    }

    private fun point(latitude: Double, longitude: Double) = GpsPoint(
        latitude = latitude,
        longitude = longitude,
        timestamp = 0,
    )
}

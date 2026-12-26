package com.example

import org.junit.Assert.*
import org.junit.Test

class GeoPointTest {
    @Test fun onlyValidCoordinates() {
        assertNull(mapPoint(null, 2.0))
        assertNull(mapPoint(2.0, Double.NaN))
        assertNull(mapPoint(-91.0, 0.0))
        assertNull(mapPoint(0.0, 181.0))
        assertEquals(GeoPoint(0.0, -180.0), mapPoint(0.0, -180.0))
    }
}

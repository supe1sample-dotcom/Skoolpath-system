package com.example.ui.screens

import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Test

class SchoolClockTest {
    @Test fun schoolMidnightAndFallbacks() {
        val clock = SchoolClock("Asia/Kolkata", Date(0))
        assertEquals("Today", clock.date("1969-12-31T18:30:00.000Z"))
        assertEquals("Yesterday · 31 Dec", clock.date("1969-12-31T18:29:59Z"))
        assertEquals("12:00 AM", clock.time("1969-12-31T18:30:00Z"))
        assertEquals("03:45 PM", clock.time("2026-12-14T15:45:00+05:30"))
        assertEquals("--", clock.time(""))
        assertEquals("BUS-04", displayBus("Bus 4"))
        assertEquals("BUS-14", displayBus("BUS-14"))
    }
}

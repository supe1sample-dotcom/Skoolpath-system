package com.example.ui.screens

import com.example.data.model.AttendanceRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class DailyCardsTest {
    @Test fun pairsOnlySingleReturnJourneys() {
        val pickup = AttendanceRecord("Dec 06, 2026", "Sunday · Morning", "07:38 AM", null, "p", "boarded", false)
        val drop = pickup.copy(tripId = "d", status = "deboarded", pickedTime = null, droppedTime = "03:42 PM")
        assertEquals(pickup.copy(day = "Sunday", droppedTime = "03:42 PM"), dailyCards(listOf(drop, pickup)).single())
        assertEquals(3, dailyCards(listOf(pickup, drop, pickup.copy(tripId = "extra"))).size)
        assertEquals(2, dailyCards(listOf(pickup, drop.copy(date = "Dec 07, 2026"))).size)
        assertEquals(2, dailyCards(listOf(pickup, drop.copy(status = "absent", isAbsent = true))).size)
    }
}

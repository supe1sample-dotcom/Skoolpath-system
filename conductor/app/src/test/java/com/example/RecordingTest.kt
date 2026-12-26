package com.example

import com.example.data.device.recordingState
import com.example.data.device.usableFix
import com.example.data.device.canMarkStop
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordingTest {
    @Test fun markOnlyAtFreshFix() {
        assertEquals(true,canMarkStop(3000))
        assertEquals(false,canMarkStop(3001))
        assertEquals(false,canMarkStop(-1))
    }
    @Test fun rejectsStaleDuplicateAndInvalidFixes() {
        assertEquals(true,usableFix(3000,3000,100f,90.0,-180.0))
        assertEquals(false,usableFix(3001,3000,1f,0.0,0.0))
        assertEquals(false,usableFix(100,0,1f,0.0,0.0))
        assertEquals(false,usableFix(-1,3000,1f,0.0,0.0))
        assertEquals(false,usableFix(0,3000,101f,0.0,0.0))
        assertEquals(false,usableFix(0,3000,1f,Double.NaN,0.0))
    }
    @Test fun gapBoundaries() {
        for ((gap,status) in listOf(9999L to "recording",10000L to "interrupted",30000L to "interrupted",30001L to "failed",-1L to "failed"))
            assertEquals(status, recordingState(gap))
    }
}

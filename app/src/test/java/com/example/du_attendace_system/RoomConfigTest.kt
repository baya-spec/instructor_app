package com.example.du_attendace_system

import com.example.du_attendace_system.data.location.isAcceptableRoomLocationAccuracy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomConfigTest {

    @Test
    fun acceptsAccuracyAtOrBelowConfiguredLimit() {
        assertTrue(isAcceptableRoomLocationAccuracy(20f))
        assertTrue(isAcceptableRoomLocationAccuracy(19.9f))
    }

    @Test
    fun rejectsInaccurateOrInvalidFixes() {
        assertFalse(isAcceptableRoomLocationAccuracy(20.1f))
        assertFalse(isAcceptableRoomLocationAccuracy(0f))
        assertFalse(isAcceptableRoomLocationAccuracy(-1f))
        assertFalse(isAcceptableRoomLocationAccuracy(Float.NaN))
        assertFalse(isAcceptableRoomLocationAccuracy(Float.POSITIVE_INFINITY))
    }
}

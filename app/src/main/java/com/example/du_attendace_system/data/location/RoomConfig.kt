package com.example.du_attendace_system.data.location

// Compass bearing of the classroom's long side, clockwise from north. 0 = long side runs north-south. Change to 90.0 only if the classroom's long side runs east-west.
const val ROOM_BEARING_DEGREES = 0.0
const val ROOM_LENGTH_METERS = 11.0
const val ROOM_WIDTH_METERS = 6.0
const val ROOM_MARGIN_METERS = 1.0
const val ROOM_MAX_ACCURACY_METERS = 20.0

fun isAcceptableRoomLocationAccuracy(accuracyMeters: Float): Boolean =
    accuracyMeters.isFinite() && accuracyMeters > 0f &&
        accuracyMeters.toDouble() <= ROOM_MAX_ACCURACY_METERS
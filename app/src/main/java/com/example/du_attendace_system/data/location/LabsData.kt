package com.example.du_attendace_system.data.location

import com.example.du_attendace_system.data.model.LabZone

object LabsData {

    // Hardcoded fallback labs list used ONLY if Cloud Firestore is empty or unreachable
    val fallbackLabs = listOf(
        LabZone(
            id = "debecha",
            name = "Debecha lab",
            latitude = 6.4312069,
            longitude = 38.2881649,
            radiusMeters = 50
        ),
        LabZone(
            id = "jemila",
            name = "Jemila lab",
            latitude = 6.4312069,
            longitude = 38.2881649,
            radiusMeters = 50
        ),
        LabZone(
            id = "emebet",
            name = "Emebet lab",
            latitude = 6.4311133,
            longitude = 38.2881243,
            radiusMeters = 50
        ),
        LabZone(
            id = "nati",
            name = "Nati lab",
            latitude = 6.4312885,
            longitude = 38.2881032,
            radiusMeters = 50
        )
    )
}

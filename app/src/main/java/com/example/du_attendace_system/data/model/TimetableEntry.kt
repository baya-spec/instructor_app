package com.example.du_attendace_system.data.model

enum class ClassType {
    LECTURE,
    LABORATORY
}

data class TimetableEntry(
    val id: String,
    val courseCode: String,
    val courseName: String,
    val dayOfWeek: String, // e.g. "Monday", "Tuesday"
    val startTime: String, // e.g. "09:00 AM"
    val endTime: String,   // e.g. "10:30 AM"
    val type: ClassType,
    val groupSection: String, // e.g. "Group A" or "Section 102"
    val classroom: String,    // e.g. "CS Building - Lab 102"
    val classYear: String = "Year III", // "Year II", "Year III", "Year IV"
    val semester: String = "Semester I", // "Semester I", "Semester II"
    val isUpcoming: Boolean = true
)

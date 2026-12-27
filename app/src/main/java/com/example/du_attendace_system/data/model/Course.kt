package com.example.du_attendace_system.data.model

data class Course(
    val id: String,
    val code: String,
    val name: String,
    val department: String = "Computer Science",
    val enrolledStudentsCount: Int,
    val buildingRoom: String,
    val schedule: String,
    val classYear: String = "Year III", // "Year II", "Year III", "Year IV"
    val semester: String = "Semester I"  // "Semester I", "Semester II"
)

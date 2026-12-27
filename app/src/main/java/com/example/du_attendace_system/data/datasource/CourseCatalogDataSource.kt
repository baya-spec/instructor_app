package com.example.du_attendace_system.data.datasource

import com.example.du_attendace_system.data.model.Course

object CourseCatalogDataSource {

    val officialCourseCatalog = listOf(
        // Official Year IV Semester I Computer Science Courses
        Course(
            id = "COSC-4121",
            code = "CoSc 4121",
            name = "Real Time and Embedded Systems",
            department = "Computer Science",
            enrolledStudentsCount = 38,
            buildingRoom = "Tech Block B - Lab 202",
            schedule = "Mon / Wed 08:30 - 10:00 AM",
            classYear = "Year IV",
            semester = "Semester I"
        ),
        Course(
            id = "COSC-4122",
            code = "CoSc 4122",
            name = "Computer Vision and Image Processing",
            department = "Computer Science",
            enrolledStudentsCount = 38,
            buildingRoom = "Tech Block B - Lab 204",
            schedule = "Mon / Wed 10:30 - 12:00 PM",
            classYear = "Year IV",
            semester = "Semester I"
        ),
        Course(
            id = "GTR-4101",
            code = "GTr 4101",
            name = "Global Trends",
            department = "Computer Science",
            enrolledStudentsCount = 42,
            buildingRoom = "CS Hall 101",
            schedule = "Tue 08:30 - 11:30 AM",
            classYear = "Year IV",
            semester = "Semester I"
        ),
        Course(
            id = "COSC-4123",
            code = "CoSc 4123",
            name = "Elective 1 (Mobile Application)",
            department = "Computer Science",
            enrolledStudentsCount = 40,
            buildingRoom = "Innovation Lab - Room 3",
            schedule = "Tue / Thu 02:00 - 03:30 PM",
            classYear = "Year IV",
            semester = "Semester I"
        ),
        Course(
            id = "HIST-4101",
            code = "Hist 4101",
            name = "History of Ethiopia and the Horn",
            department = "Computer Science",
            enrolledStudentsCount = 45,
            buildingRoom = "Auditorium Hall A",
            schedule = "Fri 08:30 - 11:30 AM",
            classYear = "Year IV",
            semester = "Semester I"
        ),
        Course(
            id = "COSC-4124",
            code = "CoSc 4124",
            name = "Computer Security",
            department = "Computer Science",
            enrolledStudentsCount = 38,
            buildingRoom = "Tech Block B - Lab 204",
            schedule = "Wed / Fri 02:00 - 03:30 PM",
            classYear = "Year IV",
            semester = "Semester I"
        )
    )

    fun findCourseByCodeOrId(codeOrId: String): Course? {
        return officialCourseCatalog.find { course ->
            course.code.equals(codeOrId, ignoreCase = true) ||
            course.id.equals(codeOrId, ignoreCase = true) ||
            course.name.contains(codeOrId, ignoreCase = true)
        }
    }
}

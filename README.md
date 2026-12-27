# Dilla University — Geofencing Student Attendance Platform (Instructor App)

**Institution:** Dilla University ("University of the Green Land")  
**Department:** Computer Science Department  
**Tech Stack:** Kotlin, Jetpack Compose, Material 3, Firebase Auth, Retrofit 2, OkHttp 3, Location Services, ZXing QR  
**Target Platform:** Android (API 24+)

---

## 1. Project Boundaries & System Scope

This repository contains **ONLY** the **Instructor Android Application**.

* **Target Users:** Computer Science Department Instructors.
* **Exclusions:**
  * No Student Application screens or workflows.
  * No direct database connection to PostgreSQL (communication flows via REST APIs + Firebase ID Tokens).
  * Cloud Firestore database is managed via Spring Boot (Firebase Admin SDK) and shared with the Student App project (`geoattend-du`).

---

## 2. Color Palette & Visual Identity

The application is styled using **Dilla University's official emblem brand colors**:
* **Primary:** University Green (`#00823B`)
* **Secondary:** "DU" Emblem Gold (`#C69A00`)
* **Tertiary:** Coffee Berry Terracotta (`#E05A2B`)
* **Surface/Background:** `#F6FAF7` (Light University Green Tint)

---

## 3. Implemented Screen Suite (11 Screens)

1. **Instructor Login (`LoginScreen.kt`):** Firebase Auth sign-in with password toggle.
2. **Instructor Registration (`RegisterScreen.kt`):** Account creation with CS course assignment checkboxes.
3. **Instructor Dashboard (`DashboardScreen.kt`):** Welcome banner, backend health check chip, statistics grid, and quick actions.
4. **My Courses (`AssignedCoursesScreen.kt`):** CS courses list with real-time code/title search.
5. **Course Details (`CourseDetailScreen.kt`):** Syllabus, schedule, location, and enrolled student roster with attendance rates.
6. **Create Class Session (`CreateSessionScreen.kt`):** Duration selector (15, 30, 45, 60 min), geofence zone picker, and QR backup switch.
7. **Geofence Map Config (`GeofenceMapScreen.kt`):** Map graphic preview, GPS coordinates (`6.4081° N, 38.3122° E`), device distance, and radius slider.
8. **Live Attendance Monitor (`AttendanceSessionScreen.kt`):** Countdown timer (`MM:SS`), live student ticker, Pause/Resume, backup QR code modal, and manual override modal.
9. **Attendance History (`AttendanceHistoryScreen.kt`):** Historical log of past conducted sessions.
10. **Attendance Reports (`AttendanceReportsScreen.kt`):** Analytics summaries, <80% attendance warning flags, and PDF/CSV report exporter.
11. **Profile & Settings (`ProfileSettingsScreen.kt`):** Faculty ID credentials, push notification toggle, API Base URL switcher, and Sign Out.
12. **Instructor Timetable (`TimetableScreen.kt`):** Weekly class schedule categorized by day and Lecture vs Laboratory types.

---

## 4. Setup & Execution Instructions

1. Open project in **Android Studio**.
2. Run `:app` on an Android Emulator or connected physical device (API 24+).
3. **Firebase Configuration:** The app uses live config `app/google-services.json` for Firebase project `geoattend-du`.
4. **Testing Accounts:**
   * Email: `instructor@cs.du.edu`
   * Password: `password123`

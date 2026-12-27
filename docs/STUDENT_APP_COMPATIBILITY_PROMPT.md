# Prompt: Make the Student App Compatible with the Dilla University Instructor App

Use this prompt to update the **Student Android App** (`geoattend-du`, package `com.aistudio.geoattend.dupxvr`) so it connects to the same backend and Firebase project as the **Instructor App** (`com.example.du_attendace_system`) and makes attendance work end to end.

---

## 1. Project and Firebase identity

- Firebase project id: `geoattend-du`.
- Use the same `google-services.json` (project number `152414071360`).
- Auth: Firebase Authentication (email/password and Google). Same Firebase Auth instance for both apps.
- Database: Cloud Firestore, default database, project `geoattend-du`.
- Backend (Spring Boot) base URL: `http://10.0.2.2:8080/api/v1/` on emulator, configurable by the user. REST calls use `Authorization: Bearer <FIREBASE_ID_TOKEN>`.

## 2. User profile (Firestore `users/{uid}`)

Student profile document must use these field names so the instructor app and backend read it correctly:

- `uid` (string): Firebase Auth UID.
- `name` (string): student full name. The instructor app reads `fullName` or `name`.
- `email` (string).
- `role` (string): `"STUDENT"` for students, `"INSTRUCTOR"`/`"teacher"` for instructors. The instructor app checks `role`.
- `department` (string): default `"Computer Science"`.
- `studentId` (string): university student id, e.g. `"DU-CS-101"`.
- `enrolledCourseCodes` (array of strings): e.g. `["CS 101", "CS 302"]`. Used to filter sessions.
- `createdAt` (timestamp or number).

Instructor profiles are stored with `role` = `"INSTRUCTOR"` or `"teacher"`. Do not overwrite instructor documents.

## 3. Courses (Firestore `courses/{courseId}`)

- `id` (string), `code` (string) e.g. `"CS 101"`, `name`/`title` (string), `department`, `instructorUid`, `enrolledStudentsCount` (number), `buildingRoom`, `schedule`, `semester`, `academicYear`.
- The instructor app reads courses where `teacherId` == instructor uid (field `teacherId`) OR from `instructor_courses/{uid}` with `courseCodes`.
- Student app should read courses where the student is enrolled, or all courses for the department.

## 4. Sessions (Firestore `sessions/{sessionId}`)

Instructor app creates sessions through the backend; the backend writes a document here. Fields:

- `id` (string), `courseId` (string), `instructorUid` (string), `courseCode` (string), `courseName` (string), `buildingRoom` (string), `startTime` (timestamp/string), `durationMinutes` (number), `remainingSeconds` (number), `presentCount` (number), `totalEnrolled` (number), `status` (string: `"PENDING"`, `"ACTIVE"`, `"PAUSED"`, `"COMPLETED"`), `geofenceId` (string) e.g. `"CS_BUILDING_ZONE_A"`.

Student app must:
- Query `sessions` where `status == "ACTIVE"` to show available sessions.
- Filter by `courseCode` in the student's `enrolledCourseCodes` when possible.
- Treat `PAUSED`/`COMPLETED` sessions as not check-in-able.

## 5. Check-in write (THIS IS THE KEY FOR ATTENDANCE)

The instructor app reads live check-ins from the Firestore collection **`attendance`** (not the `sessions/{id}/checkins` sub-collection). Query: `attendance.whereEqualTo("sessionId", sessionId)`.

Therefore the student app MUST write each check-in to the **`attendance`** collection with these exact fields:

- `sessionId` (string): the session id the student is checking into.
- `studentId` (string): university student id, e.g. `"DU-CS-101"`. The instructor app reads `studentId` or `studentUid`.
- `studentUid` (string): Firebase Auth UID of the student (recommended, for identity).
- `studentName` (string): student name. The instructor app reads `studentName`.
- `markedAt` (Timestamp): server timestamp of check-in. The instructor app reads `markedAt` timestamp.
- `authMethod` (string): one of `"GPS_GEOFENCE"`, `"QR_CODE"`, `"MANUAL_OVERRIDE"`. The instructor app reads `authMethod` (default `"GPS_GEOFENCE"`).
- `status` (string): `"PRESENT"` (also `"EXCUSED"`, `"ABSENT"` possible).
- `courseCode` (string, optional but recommended).
- `latitude` (number, optional), `longitude` (number, optional): student location at check-in.

Also write a mirror document to `sessions/{sessionId}/checkins/{studentUid}` with the same fields, for redundancy and future use. Do not fail the whole check-in if the mirror write fails.

Use `FieldValue.serverTimestamp()` for `markedAt` so the instructor app's timestamp is consistent.

Do not allow duplicate check-ins: if a document for this student already exists for the session, update it instead of creating a new one. Use document id = student uid (or `{sessionId}_{studentUid}`) to make it idempotent.

## 6. Geofence zones

The instructor app uses these campus lab zones. The student app must use the same coordinates and radius to decide if the student is inside the geofence:

- `DEBECHA_LAB` / "Debecha lab": lat 6.4312069, lng 38.2881649, radius 50 m.
- `JEMILA_LAB` / "Jemila lab": lat 6.4312069, lng 38.2881649, radius 50 m.
- `EMEBET_LAB` / "Emebet lab": lat 6.4311133, lng 38.2881243, radius 50 m.
- `NATI_LAB` / "Nati lab": lat 6.4312885, lng 38.2881032, radius 50 m.

Default site: lat 6.4312069, lng 38.2881649, radius 100 m. Session's `geofenceId` selects the zone; if unknown, fall back to default site with 100 m radius.

Geofence check: distance between student location and zone center <= radius (use `Location.distanceBetween` or Haversine). Check-in method = `"GPS_GEOFENCE"` only when inside radius; otherwise block GPS check-in and offer QR check-in.

Location permission: request `ACCESS_FINE_LOCATION` (and background if needed). Use FusedLocationProviderClient.

## 7. QR code backup check-in

Instructor app generates a QR payload with this exact format:

`DU-ATTENDANCE-QR|SESSION:{sessionId}|COURSE:{courseCode}|TS:{timestamp}|SIG:{signature}`

Example: `DU-ATTENDANCE-QR|SESSION:SESS-984210|COURSE:CS 101|TS:173...|SIG:123456`

Student app must:
- Scan QR with a barcode scanner (ZXing or ML Kit).
- Parse `SESSION:` and `COURSE:` fields.
- Verify the session exists and is `ACTIVE` (or `PAUSED`? no — only `ACTIVE`).
- Write the check-in to `attendance` with `authMethod = "QR_CODE"`.
- The `TS`/`SIG` are informational; do not require strict signature validation, but you may log them.

## 8. Auth and token handling

- Sign in with Firebase Auth. Store the Firebase ID token and refresh it on 401 (same pattern as instructor app).
- Backend REST base URL configurable; default `http://10.0.2.2:8080/api/v1/`.
- Send `Authorization: Bearer <token>` and `Accept: application/json`.

## 9. Real-time updates

- Use Firestore snapshot listeners on `attendance` filtered by `sessionId` so the student sees their check-in status update.
- Also listen to `sessions/{sessionId}` to react to pause/end.

## 10. Security rules

Firestore rules must allow authenticated users to read/write the collections used. Use the rules from the instructor app setup guide (authenticated read/write). Student app relies on the same rules.

## 11. Compatibility checklist

- [ ] Same Firebase project `geoattend-du` and `google-services.json`.
- [ ] Student profile in `users/{uid}` with `role = "STUDENT"` and `enrolledCourseCodes`.
- [ ] Reads active sessions from `sessions` where `status == "ACTIVE"`.
- [ ] Writes check-ins to `attendance` collection with fields in section 5.
- [ ] Also mirrors to `sessions/{sessionId}/checkins/{uid}`.
- [ ] Uses the same geofence coordinates/radii in section 6.
- [ ] Parses QR payload format in section 7.
- [ ] Uses `FieldValue.serverTimestamp()` for `markedAt`.
- [ ] Idempotent check-in (no duplicates per student per session).
- [ ] Handles 401 token refresh.

## 12. Testing

1. Instructor creates a session for course CS 101. Confirm a `sessions` document with `status = "ACTIVE"` appears.
2. Student (enrolled in CS 101) opens app, sees the active session.
3. Student checks in via GPS inside the geofence. Confirm an `attendance` document appears with `sessionId`, `studentName`, `markedAt`, `authMethod = "GPS_GEOFENCE"`, `status = "PRESENT"`.
4. Instructor app's Live Attendance Monitor shows the student within a few seconds.
5. Repeat with QR scan; confirm `authMethod = "QR_CODE"`.
6. End session from instructor app; student app stops allowing check-in.

---

End of prompt.

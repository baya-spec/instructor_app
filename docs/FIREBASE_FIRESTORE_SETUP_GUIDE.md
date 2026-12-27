# Firebase Cloud Firestore Database Setup Guide

**Project:** Geofencing-Based Student Attendance Management System  
**Department:** Computer Science Department  
**Database Engine:** Cloud Firestore (Central Database)

---

## 1. Firebase Console Creation Steps

1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Select your project: **`du-attendance-system`**.
3. In the left navigation menu under **Build**, click **Firestore Database**.
4. Click **Create Database**:
   * **Database ID:** `(default)`
   * **Location:** Choose an optimal region (e.g. `europe-west1` or `us-central`).
   * **Security Rules Mode:** Select **Production mode** (or Start in test mode for initial deployment).

---

## 2. Recommended Cloud Firestore Collections Schema

### Collection 1: `users`
* **Document ID:** `{firebase_auth_uid}`
* **Fields:**
  * `uid` (string): Firebase Auth User ID
  * `name` (string): e.g. `"Ins. Yared"`
  * `email` (string): e.g. `"yared@cs.du.edu.et"`
  * `employeeId` (string): e.g. `"DU-CS-4092"`
  * `department` (string): `"Computer Science"`
  * `role` (string): `"INSTRUCTOR"` or `"STUDENT"`
  * `assignedCourseCodes` (array): `["CS 101", "CS 302", "CS 405"]`
  * `createdAt` (timestamp): Registration date

### Collection 2: `courses`
* **Document ID:** `{course_id}` (e.g. `CS-101-A`)
* **Fields:**
  * `id` (string): `"CS-101-A"`
  * `code` (string): `"CS 101"`
  * `name` (string): `"Introduction to Programming & Logic"`
  * `department` (string): `"Computer Science"`
  * `instructorUid` (string): `{firebase_auth_uid}`
  * `enrolledStudentsCount` (number): `45`
  * `buildingRoom` (string): `"CS Building - Lab 102"`
  * `schedule` (string): `"Mon / Wed 09:00 - 10:30 AM"`
  * `semester` (string): `"Fall 2026"`

### Collection 3: `timetables`
* **Document ID:** `{timetable_id}` (e.g. `TT-101`)
* **Fields:**
  * `id` (string): `"TT-101"`
  * `instructorUid` (string): `{firebase_auth_uid}`
  * `courseCode` (string): `"CS 101"`
  * `courseName` (string): `"Introduction to Programming"`
  * `dayOfWeek` (string): `"Monday"`
  * `startTime` (string): `"09:00 AM"`
  * `endTime` (string): `"10:30 AM"`
  * `type` (string): `"LECTURE"` or `"LABORATORY"`
  * `groupSection` (string): `"Group A"`
  * `classroom` (string): `"CS Hall 101"`

### Collection 4: `sessions`
* **Document ID:** `{session_id}` (e.g. `SESS-984210`)
* **Fields:**
  * `id` (string): `"SESS-984210"`
  * `courseId` (string): `"CS-101-A"`
  * `instructorUid` (string): `{firebase_auth_uid}`
  * `courseCode` (string): `"CS 101"`
  * `courseName` (string): `"Introduction to Programming"`
  * `buildingRoom` (string): `"CS Building - Lab 102"`
  * `startTime` (timestamp / string)
  * `durationMinutes` (number): `30`
  * `remainingSeconds` (number): `1800`
  * `presentCount` (number): `18`
  * `totalEnrolled` (number): `45`
  * `status` (string): `"ACTIVE"`, `"PAUSED"`, or `"COMPLETED"`
  * `geofenceId` (string): `"CS_BUILDING_ZONE_ALPHA"`
* **Sub-collection:** `sessions/{session_id}/checkins`
  * Document ID: `{student_id}`
  * Fields:
    * `studentId` (string): `"DU-CS-101"`
    * `studentName` (string): `"Abebe Bikila"`
    * `checkInTime` (timestamp)
    * `method` (string): `"GPS_GEOFENCE"`, `"QR_CODE"`, or `"MANUAL_OVERRIDE"`
    * `status` (string): `"PRESENT"`, `"EXCUSED"`, `"ABSENT"`

---

## 3. Firestore Security Rules (`firestore.rules`)

In the Firebase Console under **Firestore Database** -> **Rules**, paste the following security rules:

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    
    // Helper function
    function isAuthenticated() {
      return request.auth != null;
    }
    
    // Users Collection
    match /users/{userId} {
      allow read, write: if isAuthenticated();
    }
    
    // Courses Collection
    match /courses/{courseId} {
      allow read, write: if isAuthenticated();
    }
    
    // Timetables Collection
    match /timetables/{entryDoc} {
      allow read, write: if isAuthenticated();
    }
    
    // Sessions Collection & Checkins Sub-collection
    match /sessions/{sessionId} {
      allow read, write: if isAuthenticated();
      
      match /checkins/{checkInDoc} {
        allow read, write: if isAuthenticated();
      }
    }
  }
}
```

---

## 4. How Spring Boot Connects to Cloud Firestore

The **Spring Boot Backend** connects to Cloud Firestore using the **Firebase Admin SDK**:

```kotlin
// Spring Boot Initialization
val options = FirebaseOptions.builder()
    .setCredentials(GoogleCredentials.fromStream(serviceAccountInputStream))
    .build()

FirebaseApp.initializeApp(options)
val db: Firestore = FirestoreClient.getFirestore()
```

The Android application makes HTTPS REST requests to Spring Boot with `Authorization: Bearer <FIREBASE_ID_TOKEN>`, and Spring Boot executes queries on Firestore via the Firebase Admin SDK.

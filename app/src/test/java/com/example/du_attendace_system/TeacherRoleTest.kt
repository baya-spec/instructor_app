package com.example.du_attendace_system

import com.example.du_attendace_system.data.model.TeacherProfile
import com.example.du_attendace_system.data.remote.TeacherAuthRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeacherRoleTest {

    @Test
    fun acceptsTeacherRoleSpellingsUsedByTheApps() {
        assertTrue(TeacherAuthRepository.isTeacherProfile(TeacherProfile(role = "teacher")))
        assertTrue(TeacherAuthRepository.isTeacherProfile(TeacherProfile(role = "INSTRUCTOR")))
    }

    @Test
    fun rejectsMissingOrNonTeacherRoles() {
        assertFalse(TeacherAuthRepository.isTeacherProfile(null))
        assertFalse(TeacherAuthRepository.isTeacherProfile(TeacherProfile(role = "STUDENT")))
        assertFalse(TeacherAuthRepository.isTeacherProfile(TeacherProfile(role = "")))
    }
}

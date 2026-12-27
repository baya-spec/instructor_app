package com.example.du_attendace_system.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.du_attendace_system.ui.screens.courses.AssignedCoursesScreen
import com.example.du_attendace_system.ui.screens.courses.CourseDetailScreen
import com.example.du_attendace_system.ui.screens.dashboard.DashboardScreen
import com.example.du_attendace_system.ui.screens.excuse.ExcuseRequestsScreen
import com.example.du_attendace_system.ui.screens.geofence.GeofenceMapScreen
import com.example.du_attendace_system.ui.screens.history.AttendanceHistoryScreen
import com.example.du_attendace_system.ui.screens.messages.MessagesScreen
import com.example.du_attendace_system.ui.screens.messages.MessageThreadScreen
import com.example.du_attendace_system.ui.screens.login.LoginScreen
import com.example.du_attendace_system.ui.screens.profile.ProfileSettingsScreen
import com.example.du_attendace_system.ui.screens.register.RegisterScreen
import com.example.du_attendace_system.ui.screens.reports.AttendanceReportsScreen
import com.example.du_attendace_system.ui.screens.session.AttendanceSessionScreen
import com.example.du_attendace_system.ui.screens.session.CreateSessionScreen
import com.example.du_attendace_system.ui.screens.teacherauth.SignInScreen
import com.example.du_attendace_system.ui.screens.teacherauth.SignUpScreen
import com.example.du_attendace_system.ui.screens.teacherauth.CompleteProfileScreen
import com.example.du_attendace_system.ui.screens.teacherauth.TeacherVerifyScreen
import com.example.du_attendace_system.ui.screens.teacherauth.TeacherWelcomeScreen
import com.example.du_attendace_system.ui.viewmodel.TeacherAuthViewModel
import com.example.du_attendace_system.ui.viewmodel.TeacherRoute

@Composable
fun AppNavGraph(
    navController: NavHostController,
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    val teacherAuthViewModel: TeacherAuthViewModel = viewModel()

    fun routeFor(route: TeacherRoute): String = when (route) {
        TeacherRoute.WELCOME -> Screen.TeacherWelcome.route
        TeacherRoute.VERIFY -> Screen.TeacherVerify.route
        TeacherRoute.COMPLETE_PROFILE -> Screen.TeacherCompleteProfile.route
        TeacherRoute.HOME -> Screen.Dashboard.route
    }

    fun navigateOnce(destination: String, popUpToRoute: String? = null, inclusive: Boolean = false) {
        if (navController.currentDestination?.route == destination) return
        navController.navigate(destination) {
            launchSingleTop = true
            if (popUpToRoute != null) {
                popUpTo(popUpToRoute) { this.inclusive = inclusive }
            }
        }
    }

    fun navigateToRoute(route: TeacherRoute) {
        val currentRoute = navController.currentDestination?.route
        val destination = routeFor(route)
        if (currentRoute == destination) return
        navigateOnce(
            destination = destination,
            popUpToRoute = if (route == TeacherRoute.WELCOME) {
                currentRoute
            } else {
                Screen.TeacherWelcome.route
            },
            inclusive = route == TeacherRoute.WELCOME
        )
    }

    NavHost(
        navController = navController,
        startDestination = Screen.TeacherWelcome.route
    ) {
        // Teacher auth: Welcome
        composable(Screen.TeacherWelcome.route) {
            TeacherWelcomeScreen(
                viewModel = teacherAuthViewModel,
                onNavigateToEmailSignUp = {
                    navigateOnce(Screen.TeacherEmailSignUp.route)
                },
                onNavigateToEmailSignIn = {
                    navigateOnce(Screen.TeacherEmailSignIn.route)
                },
                onRouted = { route -> navigateToRoute(route) }
            )
        }

        // Teacher auth: Sign up
        composable(Screen.TeacherEmailSignUp.route) {
            SignUpScreen(
                viewModel = teacherAuthViewModel,
                onVerificationSent = {
                    navigateOnce(
                        Screen.TeacherVerify.route,
                        Screen.TeacherWelcome.route,
                        inclusive = true
                    )
                },
                onProfileSaved = {
                    navigateToRoute(TeacherRoute.HOME)
                },
                onNavigateToSignIn = {
                    navigateOnce(
                        Screen.TeacherEmailSignIn.route,
                        Screen.TeacherWelcome.route
                    )
                }
            )
        }

        // Teacher auth: Verify email
        composable(Screen.TeacherVerify.route) {
            TeacherVerifyScreen(
                viewModel = teacherAuthViewModel,
                onRouted = { route -> navigateToRoute(route) },
                onUseDifferentEmail = {
                    teacherAuthViewModel.signOut()
                    navigateToRoute(TeacherRoute.WELCOME)
                }
            )
        }

        // Teacher auth: Complete profile
        composable(Screen.TeacherCompleteProfile.route) {
            CompleteProfileScreen(
                viewModel = teacherAuthViewModel,
                onProfileSaved = {
                    navigateToRoute(TeacherRoute.HOME)
                },
                onSignOut = {
                    teacherAuthViewModel.signOut()
                    navigateToRoute(TeacherRoute.WELCOME)
                }
            )
        }

        // Teacher auth: Sign in
        composable(Screen.TeacherEmailSignIn.route) {
            SignInScreen(
                viewModel = teacherAuthViewModel,
                onRouted = { route -> navigateToRoute(route) },
                onNavigateToSignUp = {
                    navigateOnce(
                        Screen.TeacherEmailSignUp.route,
                        Screen.TeacherWelcome.route
                    )
                }
            )
        }
        // 1. Login Screen
        composable(Screen.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    navigateOnce(
                        Screen.Dashboard.route,
                        Screen.Login.route,
                        inclusive = true
                    )
                },
                onNavigateToRegister = {
                    navigateOnce(Screen.Register.route)
                }
            )
        }

        // Registration Screen
        composable(Screen.Register.route) {
            RegisterScreen(
                onNavigateToLogin = {
                    navigateOnce(Screen.Login.route, Screen.Register.route, inclusive = true)
                },
                onRegisterSuccess = {
                    navigateOnce(
                        Screen.Dashboard.route,
                        Screen.Login.route,
                        inclusive = true
                    )
                }
            )
        }

        // 2. Instructor Dashboard
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                onNavigateToCourses = {
                    navController.navigate(Screen.MyCourses.route)
                },
                onNavigateToReports = {
                    navController.navigate(Screen.AttendanceReports.route)
                },
                onNavigateToProfileSettings = {
                    navController.navigate(Screen.ProfileSettings.route)
                },
                onNavigateToMessages = {
                    navController.navigate(Screen.Messages.route)
                },
                darkTheme = darkTheme,
                onDarkThemeChange = onDarkThemeChange
            )
        }

        // 3. My Courses
        composable(Screen.MyCourses.route) {
            AssignedCoursesScreen(
                onNavigateBack = { navController.popBackStack() },
                onStartSession = { courseId ->
                    navController.navigate(Screen.CourseDetails.createRoute(courseId))
                }
            )
        }

        // 4. Course Details
        composable(
            route = Screen.CourseDetails.route,
            arguments = listOf(navArgument("courseId") { type = NavType.StringType })
        ) { backStackEntry ->
            val courseId = backStackEntry.arguments?.getString("courseId") ?: "CS-101-A"
            CourseDetailScreen(
                courseId = courseId,
                onNavigateBack = { navController.popBackStack() },
                onStartSession = { cId ->
                    navController.navigate(Screen.CreateSession.createRoute(cId))
                },
                onConfigureGeofence = { cId ->
                    navController.navigate(Screen.GeofenceMap.createRoute(cId))
                }
            )
        }

        // 5. Create Class Session
        composable(
            route = Screen.CreateSession.route,
            arguments = listOf(navArgument("courseId") { type = NavType.StringType })
        ) { backStackEntry ->
            val courseId = backStackEntry.arguments?.getString("courseId") ?: "CS-101-A"
            CreateSessionScreen(
                courseId = courseId,
                onNavigateBack = { navController.popBackStack() },
                onSessionCreated = { sessionId ->
                    navController.navigate(Screen.LiveAttendance.createRoute(sessionId)) {
                        popUpTo(Screen.CreateSession.route) { inclusive = true }
                    }
                }
            )
        }

        // 6. Geofence Configuration Map
        composable(
            route = Screen.GeofenceMap.route,
            arguments = listOf(navArgument("courseId") { type = NavType.StringType })
        ) { backStackEntry ->
            val courseId = backStackEntry.arguments?.getString("courseId") ?: "CS-101-A"
            GeofenceMapScreen(
                courseId = courseId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // 7. Live Attendance Monitoring
        composable(
            route = Screen.LiveAttendance.route,
            arguments = listOf(navArgument("courseId") { type = NavType.StringType })
        ) { backStackEntry ->
            val courseId = backStackEntry.arguments?.getString("courseId") ?: "CS-101-A"
            AttendanceSessionScreen(
                courseId = courseId,
                onNavigateBack = {
                    navController.popBackStack(Screen.Dashboard.route, false)
                }
            )
        }

        // 8. Attendance History
        composable(Screen.AttendanceHistory.route) {
            AttendanceHistoryScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // 9. Attendance Reports
        composable(Screen.AttendanceReports.route) {
            AttendanceReportsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // 10. Excuse & Leave Requests Management
        composable(Screen.ExcuseRequests.route) {
            ExcuseRequestsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Messages
        composable(Screen.Messages.route) {
            MessagesScreen(
                onOpenThread = { threadId, studentUid ->
                    navController.navigate(Screen.MessageThread.createRoute(threadId, studentUid))
                }
            )
        }

        composable(
            route = Screen.MessageThread.route,
            arguments = listOf(
                navArgument("threadId") { type = NavType.StringType },
                navArgument("studentUid") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val threadId = backStackEntry.arguments?.getString("threadId") ?: ""
            val studentUid = backStackEntry.arguments?.getString("studentUid") ?: ""
            MessageThreadScreen(threadId = threadId, studentUid = studentUid)
        }

        // 11. Profile and Settings
        composable(Screen.ProfileSettings.route) {
            ProfileSettingsScreen(
                onNavigateBack = { navController.popBackStack() },
                onLogout = {
                    teacherAuthViewModel.signOut()
                    navigateOnce(
                        Screen.TeacherWelcome.route,
                        Screen.Dashboard.route,
                        inclusive = true
                    )
                }
            )
        }
    }
}

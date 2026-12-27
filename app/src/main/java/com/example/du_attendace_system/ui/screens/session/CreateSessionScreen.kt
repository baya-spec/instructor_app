package com.example.du_attendace_system.ui.screens.session

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.du_attendace_system.data.location.ROOM_MAX_ACCURACY_METERS
import com.example.du_attendace_system.data.location.isAcceptableRoomLocationAccuracy
import com.example.du_attendace_system.ui.components.AppTopBar
import com.example.du_attendace_system.ui.components.FullScreenLoading
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

@Composable
fun CreateSessionScreen(
    courseId: String,
    onNavigateBack: () -> Unit,
    onSessionCreated: (String) -> Unit,
    viewModel: CreateSessionViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showCancelSetupDialog by remember { mutableStateOf(false) }
    var showCancelExistingDialog by remember { mutableStateOf(false) }
    var showChangeClassroomLocationDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val requestCancelSetup: () -> Unit = {
        if (!uiState.isLoading || uiState.selectedCourse == null) {
            showCancelSetupDialog = true
        }
    }

    // Read a fresh, accurate Fused Location fix; the saved classroom center remains selected
    // if a replacement GPS fix is stale or inaccurate.
    val fetchLocationAction: () -> Unit = {
        viewModel.onLocating()
        coroutineScope.launch {
            try {
                val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val hasGps = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                val hasNetwork = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                if (!hasGps && !hasNetwork) {
                    viewModel.onLocationFailed(
                        "Location is turned off. Turn on Location in phone settings, then tap Update my position."
                    )
                    return@launch
                }

                val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
                val cancellationToken = CancellationTokenSource()
                val fix = try {
                    withTimeout(12_000) {
                        fusedLocationClient.getCurrentLocation(
                            Priority.PRIORITY_HIGH_ACCURACY,
                            cancellationToken.token
                        ).await()
                    }
                } catch (_: TimeoutCancellationException) {
                    cancellationToken.cancel()
                    null
                } catch (_: SecurityException) {
                    null
                } catch (_: Exception) {
                    null
                } ?: try {
                    withTimeout(4_000) {
                        fusedLocationClient.lastLocation.await()
                    }
                } catch (_: Exception) {
                    null
                }

                val fixAgeMillis = fix?.let { System.currentTimeMillis() - it.time }
                when {
                    fix == null || !fix.hasAccuracy() ||
                        fixAgeMillis == null || fixAgeMillis !in 0L..30_000L -> {
                        viewModel.onLocationFailed(
                            "No recent GPS fix with accuracy data yet. Go near a window or outside, then retry. A saved classroom center remains selected."
                        )
                    }
                    !isAcceptableRoomLocationAccuracy(fix.accuracy) -> {
                        viewModel.onLocationFailed(
                            "GPS accuracy is ${fix.accuracy.toInt()}m; the maximum allowed is ${ROOM_MAX_ACCURACY_METERS.toInt()}m. Improve the signal and retry. A saved classroom center remains selected."
                        )
                    }
                    else -> viewModel.updateInstructorGps(
                        fix.latitude,
                        fix.longitude,
                        fix.accuracy,
                        fix.time
                    )
                }
            } catch (e: SecurityException) {
                viewModel.onLocationFailed(
                    "Location permission is off. Allow Location for this app in phone settings."
                )
            } catch (e: Exception) {
                viewModel.onLocationFailed(
                    "Could not read your position: ${e.localizedMessage ?: "location service error"}"
                )
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            fetchLocationAction()
        } else {
            viewModel.onLocationFailed("Location permission is off. Allow Location for this app in the phone settings.")
        }
    }

    val requestPosition: () -> Unit = {
        val finePermission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarsePermission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (finePermission == PackageManager.PERMISSION_GRANTED || coarsePermission == PackageManager.PERMISSION_GRANTED) {
            fetchLocationAction()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(
        uiState.selectedCourse,
        uiState.savedClassroomLocation,
        uiState.classroomLocationLoadFailed
    ) {
        if (
            uiState.selectedCourse != null &&
            uiState.savedClassroomLocation == null &&
            !uiState.classroomLocationLoadFailed &&
            !uiState.isGpsAcquired
        ) {
            requestPosition()
        }
    }

    LaunchedEffect(courseId) {
        viewModel.initCourse(courseId)
    }

    LaunchedEffect(uiState.isSessionCreated) {
        val sessionId = uiState.createdSessionId
        if (uiState.isSessionCreated && sessionId != null) {
            viewModel.resetCreatedState()
            onSessionCreated(sessionId)
        }
    }

    if (showCancelSetupDialog) {
        AlertDialog(
            onDismissRequest = { showCancelSetupDialog = false },
            title = { Text("Discard session setup?") },
            text = { Text("No attendance session has been created yet. Your setup will be discarded.") },
            confirmButton = {
                TextButton(onClick = onNavigateBack) {
                    Text("Discard Setup")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelSetupDialog = false }) {
                    Text("Continue Setup")
                }
            }
        )
    }

    if (showChangeClassroomLocationDialog) {
        AlertDialog(
            onDismissRequest = { showChangeClassroomLocationDialog = false },
            title = { Text("Change classroom location?") },
            text = {
                Text("The new position will become the saved location used for this and future sessions of this course.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showChangeClassroomLocationDialog = false
                        requestPosition()
                    }
                ) {
                    Text("Set New Location")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangeClassroomLocationDialog = false }) {
                    Text("Keep Saved Location")
                }
            }
        )
    }

    if (showCancelExistingDialog && uiState.existingSessionIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showCancelExistingDialog = false },
            title = { Text("Cancel existing session?") },
            text = {
                val count = uiState.existingSessionIds.size
                Text(
                    if (count == 1) {
                        "An active session exists for this course. Students will no longer be able to check in, and existing attendance records will be kept."
                    } else {
                        "$count active sessions exist for this course. Students will no longer be able to check in, and existing attendance records will be kept."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelExistingDialog = false
                        viewModel.cancelExistingSessions()
                    }
                ) {
                    Text("Cancel Existing", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelExistingDialog = false }) {
                    Text("Keep Session")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Create Class Session",
                canNavigateBack = true,
                onNavigateBack = requestCancelSetup
            )
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            if (uiState.isLoading) {
                FullScreenLoading("Initializing Attendance Session...")
            } else if (uiState.selectedCourse == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = uiState.errorMessage ?: "The selected course could not be found.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(onClick = onNavigateBack) {
                        Text("Go Back")
                    }
                }
            } else {
                val course = uiState.selectedCourse!!
                val accuracy = uiState.gpsAccuracyMeters
                val openEnabled = uiState.isGpsAcquired &&
                    uiState.roomName.isNotBlank() &&
                    !uiState.classroomLocationLoadFailed &&
                    !uiState.isLocating &&
                    !uiState.isLoading

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = "Selected Course",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = "${course.code}: ${course.name}",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${course.classYear} (${course.semester}) • ${course.buildingRoom}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Text(
                        text = "Classroom Center",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (uiState.isGpsAcquired) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.MyLocation,
                                    contentDescription = null,
                                    tint = if (uiState.isGpsAcquired) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = when {
                                            uiState.isLocating -> "Getting your position..."
                                            uiState.savedClassroomLocation != null -> "Saved classroom center for this course"
                                            uiState.isGpsAcquired ->                                             "Current GPS fix is the classroom center"
                                            else -> "Your position is not available yet"
                                        },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (uiState.isGpsAcquired) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (uiState.isGpsAcquired) {
                                        Text(
                                            text = "${String.format(java.util.Locale.US, "%.5f", uiState.instructorLatitude)}° N, ${String.format(java.util.Locale.US, "%.5f", uiState.instructorLongitude)}° E" +
                                                    (accuracy?.let { " • GPS accuracy ±${it.toInt()} m" } ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF2E7D32)
                                        )
                                        Text(
                                            text = if (uiState.savedClassroomLocation != null) {
                                                "This saved classroom position and room size are reused for every session of this course."
                                            } else {
                                                "This position will be saved and reused for future sessions of this course."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF2E7D32)
                                        )
                                    } else {
                                        Text(
                                            text = "Stand at the classroom center and acquire a GPS fix accurate to ${ROOM_MAX_ACCURACY_METERS.toInt()}m or better. You can retry GPS acquisition.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            uiState.gpsErrorMessage?.let { msg ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            if (uiState.classroomLocationLoadFailed) {
                                TextButton(
                                    onClick = { viewModel.initCourse(courseId) },
                                    enabled = !uiState.isLoading
                                ) {
                                    Text("Retry loading saved classroom")
                                }
                            } else {
                                TextButton(
                                    onClick = {
                                        if (uiState.savedClassroomLocation != null) {
                                            showChangeClassroomLocationDialog = true
                                        } else {
                                            requestPosition()
                                        }
                                    },
                                    enabled = !uiState.isLocating
                                ) {
                                    Text(
                                        if (uiState.savedClassroomLocation != null) {
                                            "Change saved classroom location"
                                        } else {
                                            "Update my position"
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "Classroom Details",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    OutlinedTextField(
                        value = uiState.roomName,
                        onValueChange = viewModel::setRoomName,
                        label = { Text("Room name") },
                        supportingText = { Text("${uiState.roomName.length}/40") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.roomLengthText,
                            onValueChange = viewModel::setRoomLengthText,
                            label = { Text("Room length (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = uiState.roomWidthText,
                            onValueChange = viewModel::setRoomWidthText,
                            label = { Text("Room width (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "Session Duration",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(15, 30, 45, 60).forEach { mins ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewModel.setDuration(mins) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (uiState.durationMinutes == mins) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$mins min",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (uiState.durationMinutes == mins) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(text = "Enable Dynamic QR Backup", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(text = "Fallback check-in mode for low GPS signal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = uiState.isQrBackupEnabled,
                            onCheckedChange = viewModel::toggleQrBackup
                        )
                    }

                    if (uiState.existingSessionIds.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val count = uiState.existingSessionIds.size
                                Text(
                                    text = if (count == 1) {
                                        "An active session for this course was detected."
                                    } else {
                                        "$count active sessions for this course were detected."
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                OutlinedButton(
                                    onClick = { showCancelExistingDialog = true },
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Cancel Existing Session${if (count == 1) "" else "s"}")
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    uiState.errorMessage?.let { message ->
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Button(
                        onClick = viewModel::createSession,
                        enabled = openEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start Live Attendance Session", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }

                    TextButton(
                        onClick = requestCancelSetup,
                        enabled = !uiState.isLoading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel Setup")
                    }
                }
            }
        }
    }
}
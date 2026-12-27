package com.example.du_attendace_system.ui.screens.session

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.du_attendace_system.data.model.SessionStatus
import com.example.du_attendace_system.ui.components.AppTopBar
import com.example.du_attendace_system.ui.components.ErrorBanner
import com.example.du_attendace_system.ui.components.FullScreenLoading

@Composable
fun AttendanceSessionScreen(
    courseId: String,
    onNavigateBack: () -> Unit,
    viewModel: SessionViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showCancelSessionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(courseId) {
        viewModel.loadOrCreateSession(courseId)
    }

    // Dynamic Backup QR Code Dialog
    if (uiState.isQrDialogVisible && uiState.qrBitmap != null) {
        AlertDialog(
            onDismissRequest = viewModel::hideBackupQrCode,
            title = { Text("Dynamic Backup QR Code") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Display this QR code for students experiencing low GPS accuracy in the classroom.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    Image(
                        bitmap = uiState.qrBitmap!!.asImageBitmap(),
                        contentDescription = "Session QR Code",
                        modifier = Modifier.size(240.dp)
                    )
                }
            },
            confirmButton = {
                Button(onClick = viewModel::hideBackupQrCode) {
                    Text("Close QR Code")
                }
            }
        )
    }

    // Manual Override Modal
    val overrideStudent = uiState.selectedStudentForOverride
    if (overrideStudent != null) {
        AlertDialog(
            onDismissRequest = { viewModel.selectStudentForOverride(null) },
            title = { Text("Manual Attendance Override") },
            text = {
                Column {
                    Text(text = "Student: ${overrideStudent.studentName} (${overrideStudent.studentId})")
                    Text(text = "Current Status: ${overrideStudent.status}")
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(text = "Adjust Attendance Status:", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.applyManualOverride(overrideStudent.studentId, "PRESENT") }) {
                            Text("Mark Present")
                        }
                        OutlinedButton(onClick = { viewModel.applyManualOverride(overrideStudent.studentId, "EXCUSED") }) {
                            Text("Mark Excused")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { viewModel.selectStudentForOverride(null) }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCancelSessionDialog) {
        AlertDialog(
            onDismissRequest = { showCancelSessionDialog = false },
            title = { Text("Cancel attendance session?") },
            text = {
                Text("Students will no longer be able to check in. Existing attendance records will be kept.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelSessionDialog = false
                        viewModel.cancelSession()
                    }
                ) {
                    Text("Cancel Session", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelSessionDialog = false }) {
                    Text("Keep Session")
                }
            }
        )
    }

    val handleExit = {
        viewModel.resetSessionState()
        onNavigateBack()
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Live Attendance Monitor",
                canNavigateBack = true,
                onNavigateBack = handleExit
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
                FullScreenLoading("Starting Attendance Session...")
            } else {
                val session = uiState.session
                val sessionFinished = session?.status == SessionStatus.COMPLETED ||
                    session?.status == SessionStatus.CANCELLED
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (uiState.errorMessage != null) {
                        ErrorBanner(message = uiState.errorMessage!!)
                    }

                    if (session != null) {
                        // Status Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = when (session.status) {
                                    SessionStatus.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
                                    SessionStatus.PAUSED -> MaterialTheme.colorScheme.secondaryContainer
                                    SessionStatus.CANCELLED -> MaterialTheme.colorScheme.surfaceVariant
                                    else -> Color(0xFFE8F5E9)
                                }
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = when (session.status) {
                                        SessionStatus.ACTIVE -> Color(0xFF4CAF50)
                                        SessionStatus.PAUSED -> Color(0xFFFF9800)
                                        SessionStatus.CANCELLED -> Color(0xFF757575)
                                        else -> Color(0xFF2E7D32)
                                    }
                                ) {
                                    Text(
                                        text = if (uiState.expirationSyncPending) {
                                            "STATUS: EXPIRED LOCALLY - CLOSURE SYNC PENDING"
                                        } else {
                                            when (session.status) {
                                                SessionStatus.COMPLETED -> "STATUS: SESSION CONCLUDED & SAVED"
                                                SessionStatus.CANCELLED -> "STATUS: SESSION CANCELLED"
                                                else -> "STATUS: ${session.status.name}"
                                            }
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = "${session.courseCode}: ${session.courseName}",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // Countdown Timer Display
                                Text(
                                    text = uiState.formattedRemainingTime,
                                    style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Text(
                                    text = when (session.status) {
                                        SessionStatus.COMPLETED -> "Session Finalized"
                                        SessionStatus.CANCELLED -> "Session Cancelled"
                                        else -> "Remaining Session Time"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Session Control Actions Row (Active / Paused)
                        if (sessionFinished != true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (session.status == SessionStatus.ACTIVE) {
                                    OutlinedButton(
                                        onClick = viewModel::pauseSession,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Pause, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Pause")
                                    }
                                } else if (session.status == SessionStatus.PAUSED) {
                                    Button(
                                        onClick = viewModel::resumeSession,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Resume")
                                    }
                                }

                                if (session.status == SessionStatus.ACTIVE) {
                                    Button(
                                        onClick = viewModel::showBackupQrCode,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                                    ) {
                                        Icon(Icons.Default.QrCode, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Show QR")
                                    }
                                }
                            }
                        }

                        // Live Student Check-Ins Stream List
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (sessionFinished == true) "Final Attendance Record" else "Live Student Check-Ins",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = "${uiState.liveCheckIns.size} / ${session.totalEnrolled} Present",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                if (uiState.liveCheckIns.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "No Student Check-Ins Yet",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Live student check-ins will appear here as students check in via GPS Geofence or QR code.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    uiState.liveCheckIns.forEach { checkIn ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (sessionFinished != true) {
                                                        viewModel.selectStudentForOverride(checkIn)
                                                    }
                                                }
                                                .padding(vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = checkIn.studentName,
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                                )
                                                Text(
                                                    text = "${checkIn.studentId} • ${checkIn.checkInTime} (${checkIn.method})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (checkIn.status == "PRESENT") Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
                                                ) {
                                                    Text(
                                                        text = checkIn.status,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = if (checkIn.status == "PRESENT") Color(0xFF2E7D32) else Color(0xFFE65100),
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                                if (sessionFinished != true) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(Icons.Default.Edit, contentDescription = "Override", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Action Buttons: Active vs Completed
                        if (sessionFinished != true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = viewModel::endSession,
                                    modifier = Modifier.weight(1f).height(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("End Session", style = MaterialTheme.typography.titleMedium)
                                }
                                OutlinedButton(
                                    onClick = { showCancelSessionDialog = true },
                                    modifier = Modifier.weight(1f).height(50.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Cancel Session", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        } else {
                            // Completed Session Action: Return to Dashboard
                            Button(
                                onClick = handleExit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                )
                            ) {
                                Icon(Icons.Default.Home, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Return to Dashboard", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }
        }
    }
}

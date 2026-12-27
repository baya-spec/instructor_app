package com.example.du_attendace_system.ui.screens.messages

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.du_attendace_system.R
import com.example.du_attendace_system.data.auth.FirebaseAuthManager
import com.example.du_attendace_system.data.model.ChatMessage
import com.example.du_attendace_system.data.repository.MessagesRepository
import com.example.du_attendace_system.data.repository.StudentInfo
import com.google.firebase.storage.StorageException
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MessageThreadScreen(
    threadId: String,
    studentUid: String,
    repository: MessagesRepository = MessagesRepository()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val teacherUid = FirebaseAuthManager.getCurrentUser()?.uid.orEmpty()

    val messagesFlow = remember(threadId) { repository.observeMessages(threadId) }
    val messages by messagesFlow.collectAsState(initial = emptyList())
    LaunchedEffect(threadId, teacherUid, messages.lastOrNull()?.id) {
        messages.lastOrNull()?.let { latestMessage ->
            repository.markThreadRead(
                context = context,
                teacherUid = teacherUid,
                threadId = threadId,
                messageId = latestMessage.id
            )
        }
    }
    val student by produceState(initialValue = StudentInfo(), studentUid) {
        value = repository.getStudentInfo(studentUid)
    }
    val studentLabel = student.label(studentUid)

    var text by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val mime = context.contentResolver.getType(uri).orEmpty()
        val type = when {
            mime.startsWith("image/") -> "image"
            mime == "application/pdf" -> "pdf"
            else -> null
        }
        if (type == null) {
            errorText = "Only images and PDF files can be attached."
            return@rememberLauncherForActivityResult
        }
        val size = context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
        if (size > 10L * 1024 * 1024) {
            errorText = "This file is too large. The limit is 10 MB."
            return@rememberLauncherForActivityResult
        }
        val name = displayName(context, uri) ?: "attachment"
        scope.launch {
            isSending = true
            errorText = null
            try {
                val url = repository.uploadAttachment(threadId, uri, name)
                repository.sendMessage(
                    threadId = threadId,
                    studentUid = studentUid,
                    teacherUid = teacherUid,
                    text = "",
                    attachmentUrl = url,
                    attachmentName = name,
                    attachmentType = type
                )
            } catch (e: Exception) {
                errorText = if (e is StorageException) {
                    "File upload failed (${e.localizedMessage}). Firebase Storage needs the Blaze plan on this project."
                } else {
                    "Could not send the file: ${e.localizedMessage ?: "unknown error"}"
                }
            } finally {
                isSending = false
            }
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(studentLabel) }) }
    ) { padding ->
        Surface(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(messages, key = { it.id }) { message ->
                        MessageRow(
                            message = message,
                            senderLabel = if (message.senderUid == teacherUid) "You" else studentLabel,
                            onOpenAttachment = { url ->
                                try {
                                    uriHandler.openUri(url)
                                } catch (e: Exception) {
                                    errorText = "No app on this phone can open the file."
                                }
                            }
                        )
                    }
                }

                errorText?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { if (it.length <= 500) text = it },
                        label = { Text(stringResource(R.string.message_hint)) },
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (text.isBlank()) return@Button
                            scope.launch {
                                isSending = true
                                errorText = null
                                try {
                                    repository.sendMessage(
                                        threadId = threadId,
                                        studentUid = studentUid,
                                        teacherUid = teacherUid,
                                        text = text
                                    )
                                    text = ""
                                } catch (e: Exception) {
                                    errorText = "Could not send the message: ${e.localizedMessage ?: "unknown error"}"
                                } finally {
                                    isSending = false
                                }
                            }
                        },
                        enabled = !isSending
                    ) {
                        Text(stringResource(R.string.send_message))
                    }
                    Button(
                        onClick = { picker.launch("*/*") },
                        enabled = !isSending
                    ) {
                        Text(stringResource(R.string.attach_file))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: ChatMessage,
    senderLabel: String,
    onOpenAttachment: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(
            text = senderLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        if (message.text.isNotBlank()) {
            Text(text = message.text)
        }

        val url = message.attachmentUrl
        val fileName = message.attachmentName?.takeIf { it.isNotBlank() }
        if (!url.isNullOrBlank()) {
            val kind = when (message.attachmentType) {
                "image" -> "image"
                "pdf" -> "PDF"
                else -> "file"
            }
            TextButton(onClick = { onOpenAttachment(url) }) {
                Text("\uD83D\uDCCE Open $kind: ${fileName ?: "attachment"}")
            }
        } else if (fileName != null) {
            Text(
                text = "\uD83D\uDCCE $fileName (file not available)",
                style = MaterialTheme.typography.bodySmall
            )
        } else if (message.text.isBlank()) {
            Text(
                text = "(empty message)",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun displayName(context: Context, uri: Uri): String? =
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
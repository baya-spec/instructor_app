package com.example.du_attendace_system.ui.screens.messages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.du_attendace_system.R
import com.example.du_attendace_system.data.auth.FirebaseAuthManager
import com.example.du_attendace_system.data.model.MessageThread
import com.example.du_attendace_system.data.repository.MessagesRepository
import com.example.du_attendace_system.data.repository.StudentInfo

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    onOpenThread: (String, String) -> Unit,
    repository: MessagesRepository = MessagesRepository()
) {
    val teacherUid = FirebaseAuthManager.getCurrentUser()?.uid.orEmpty()
    val threadsFlow = remember(teacherUid) { repository.observeThreads(teacherUid) }
    val threads by threadsFlow.collectAsState(initial = emptyList())

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.messages_title)) }) }
    ) { padding ->
        Surface(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (threads.isEmpty()) {
                Text(
                    text = stringResource(R.string.messages_empty),
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(threads, key = { it.threadId }) { thread ->
                        ThreadRow(
                            thread = thread,
                            repository = repository,
                            onClick = { onOpenThread(thread.threadId, thread.studentUid) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThreadRow(
    thread: MessageThread,
    repository: MessagesRepository,
    onClick: () -> Unit
) {
    val student by produceState(initialValue = StudentInfo(), thread.studentUid) {
        value = repository.getStudentInfo(thread.studentUid)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = student.label(thread.studentUid), style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = thread.lastMessage, style = MaterialTheme.typography.bodySmall)
        }
    }
}
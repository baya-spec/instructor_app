package com.example.du_attendace_system.data.repository

import android.net.Uri
import android.content.Context
import android.util.Log
import com.example.du_attendace_system.data.model.ChatMessage
import com.example.du_attendace_system.data.model.MessageThread
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Name and university ID of a student, read from students/{uid}. Either part can be empty. */
data class StudentInfo(
    val name: String = "",
    val studentId: String = ""
) {
    /** Text shown in the UI, for example "Abebe Kebede (DU/1234/15)". */
    fun label(uid: String): String = when {
        name.isNotBlank() && studentId.isNotBlank() -> "$name ($studentId)"
        name.isNotBlank() -> name
        studentId.isNotBlank() -> studentId
        else -> "Student " + uid.take(6)
    }
}

class MessagesRepository {

    private val firestore = FirebaseFirestore.getInstance()
    private val storage = FirebaseStorage.getInstance()

    private val studentCache = mutableMapOf<String, StudentInfo>()

    fun observeUnreadThreadCount(context: Context, teacherUid: String): Flow<Int> = callbackFlow {
        if (teacherUid.isBlank()) {
            trySend(0)
            awaitClose { }
            return@callbackFlow
        }

        val preferences = context.getSharedPreferences(
            "teacher_message_reads_$teacherUid",
            Context.MODE_PRIVATE
        )
        val latestMessages = mutableMapOf<String, Pair<String, String>>()
        val messageListeners = mutableMapOf<String, com.google.firebase.firestore.ListenerRegistration>()
        val lock = Any()

        fun publishCount() {
            val unreadCount = synchronized(lock) {
                latestMessages.count { (threadId, latest) ->
                    latest.second != teacherUid &&
                        preferences.getString(threadId, null) != latest.first
                }
            }
            trySend(unreadCount)
        }

        val preferencesListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            publishCount()
        }
        preferences.registerOnSharedPreferenceChangeListener(preferencesListener)

        val threadsListener = firestore.collection("threads")
            .whereArrayContains("participants", teacherUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Failed to observe message threads for unread count", error)
                    return@addSnapshotListener
                }
                val threadIds = snapshot?.documents?.map { it.id }?.toSet().orEmpty()
                synchronized(lock) {
                    val removedThreadIds = messageListeners.keys - threadIds
                    removedThreadIds.forEach { threadId ->
                        messageListeners.remove(threadId)?.remove()
                        latestMessages.remove(threadId)
                    }

                    (threadIds - messageListeners.keys).forEach { threadId ->
                        val registration = firestore.collection("threads")
                            .document(threadId)
                            .collection("messages")
                            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                            .limit(1)
                            .addSnapshotListener { messageSnapshot, messageError ->
                                if (messageError != null) {
                                    Log.e(TAG, "Failed to observe latest message in thread $threadId", messageError)
                                    return@addSnapshotListener
                                }
                                synchronized(lock) {
                                    val latest = messageSnapshot?.documents?.firstOrNull()
                                    if (latest == null) {
                                        latestMessages.remove(threadId)
                                    } else {
                                        latestMessages[threadId] = Pair(
                                            latest.id,
                                            latest.getString("senderUid").orEmpty()
                                        )
                                    }
                                }
                                publishCount()
                            }
                        messageListeners[threadId] = registration
                    }
                }
                publishCount()
            }

        awaitClose {
            threadsListener.remove()
            synchronized(lock) {
                messageListeners.values.forEach { it.remove() }
                messageListeners.clear()
                latestMessages.clear()
            }
            preferences.unregisterOnSharedPreferenceChangeListener(preferencesListener)
        }
    }

    fun markThreadRead(context: Context, teacherUid: String, threadId: String, messageId: String) {
        context.getSharedPreferences(
            "teacher_message_reads_$teacherUid",
            Context.MODE_PRIVATE
        ).edit().putString(threadId, messageId).apply()
    }

    /**
     * Reads the student's name and ID. The Firestore rules let a teacher read students/{uid}.
     * Several common field names are tried because the student app decides how it stores them.
     */
    suspend fun getStudentInfo(studentUid: String): StudentInfo {
        studentCache[studentUid]?.let { return it }
        return try {
            val doc = firestore.collection("students").document(studentUid).get().await()
            val name = listOf("fullName", "name", "studentName", "displayName")
                .firstNotNullOfOrNull { field -> doc.get(field)?.toString()?.takeIf { it.isNotBlank() } }
                .orEmpty()
            val studentId = listOf("studentId", "studentID", "idNumber", "universityId", "id")
                .firstNotNullOfOrNull { field -> doc.get(field)?.toString()?.takeIf { it.isNotBlank() } }
                .orEmpty()
            StudentInfo(name = name, studentId = studentId).also { studentCache[studentUid] = it }
        } catch (e: Exception) {
            StudentInfo()
        }
    }

    fun observeThreads(teacherUid: String): Flow<List<MessageThread>> = callbackFlow {
        val registration = firestore.collection("threads")
            .whereArrayContains("participants", teacherUid)
            .addSnapshotListener { snapshot, _ ->
                val threads = snapshot?.documents?.map { doc ->
                    MessageThread(
                        threadId = doc.getString("threadId") ?: doc.id,
                        studentUid = doc.getString("studentUid") ?: "",
                        teacherUid = doc.getString("teacherUid") ?: "",
                        participants = doc.get("participants") as? List<String> ?: emptyList(),
                        lastMessage = doc.getString("lastMessage") ?: "",
                        lastMessageAt = doc.getTimestamp("lastMessageAt")
                    )
                }?.sortedByDescending { it.lastMessageAt?.seconds ?: 0L } ?: emptyList()
                trySend(threads)
            }
        awaitClose { registration.remove() }
    }

    fun observeMessages(threadId: String): Flow<List<ChatMessage>> = callbackFlow {
        val registration = firestore.collection("threads").document(threadId)
            .collection("messages")
            .orderBy("createdAt")
            .addSnapshotListener { snapshot, _ ->
                val messages = snapshot?.documents?.map { doc ->
                    ChatMessage(
                        id = doc.id,
                        senderUid = doc.getString("senderUid") ?: "",
                        text = doc.getString("text") ?: "",
                        attachmentUrl = doc.getString("attachmentUrl"),
                        attachmentName = doc.getString("attachmentName"),
                        attachmentType = doc.getString("attachmentType"),
                        createdAt = doc.getTimestamp("createdAt")
                    )
                } ?: emptyList()
                trySend(messages)
            }
        awaitClose { registration.remove() }
    }

    suspend fun ensureThread(threadId: String, studentUid: String, teacherUid: String) {
        val data = mapOf(
            "threadId" to threadId,
            "studentUid" to studentUid,
            "teacherUid" to teacherUid,
            "participants" to listOf(studentUid, teacherUid),
            "lastMessage" to "",
            "lastMessageAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("threads").document(threadId).set(data, com.google.firebase.firestore.SetOptions.merge()).await()
    }

    suspend fun uploadAttachment(threadId: String, uri: Uri, fileName: String): String {
        val ref = storage.reference.child("threads/$threadId/${System.currentTimeMillis()}_${fileName}")
        ref.putFile(uri).await()
        return ref.downloadUrl.await().toString()
    }

    suspend fun sendMessage(
        threadId: String,
        studentUid: String,
        teacherUid: String,
        text: String,
        attachmentUrl: String? = null,
        attachmentName: String? = null,
        attachmentType: String? = null
    ) {
        ensureThread(threadId, studentUid, teacherUid)
        val messageData = mapOf(
            "senderUid" to teacherUid,
            "text" to text.take(500),
            "attachmentUrl" to attachmentUrl,
            "attachmentName" to attachmentName,
            "attachmentType" to attachmentType,
            "createdAt" to FieldValue.serverTimestamp()
        )
        firestore.collection("threads").document(threadId)
            .collection("messages").add(messageData).await()
        val lastMessage = if (text.isNotBlank()) text.take(500) else (attachmentName ?: "")
        firestore.collection("threads").document(threadId).update(
            mapOf(
                "lastMessage" to lastMessage,
                "lastMessageAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private companion object {
        const val TAG = "MessagesRepository"
    }
}
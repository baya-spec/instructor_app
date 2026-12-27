package com.example.du_attendace_system.data.model

import com.google.firebase.Timestamp

data class MessageThread(
    val threadId: String = "",
    val studentUid: String = "",
    val teacherUid: String = "",
    val participants: List<String> = emptyList(),
    val lastMessage: String = "",
    val lastMessageAt: Timestamp? = null
)

data class ChatMessage(
    val id: String = "",
    val senderUid: String = "",
    val text: String = "",
    val attachmentUrl: String? = null,
    val attachmentName: String? = null,
    val attachmentType: String? = null,
    val createdAt: Timestamp? = null
)
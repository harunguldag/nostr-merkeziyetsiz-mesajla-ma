package com.example.message_test.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity representing a message in a group chat.
 */
@Entity(tableName = "group_messages")
data class GroupMessageEntity(
    @PrimaryKey
    val id: String,
    val groupId: String,
    val senderPubKeyHex: String,
    val senderName: String,
    val content: String,
    val timestamp: Long,
    val isMe: Boolean = false
)

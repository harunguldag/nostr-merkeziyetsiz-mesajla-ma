package com.example.message_test.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey 
    val id: String,
    val content: String,
    val isMe: Boolean,
    val timestamp: Long,
    val chatPubKeyHex: String
)

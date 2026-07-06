package com.example.message_test.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity for global chat messages.
 * Uses custom event kind 20001 (ephemeral) - not visible to other Nostr clients.
 */
@Entity(tableName = "global_chat_messages")
data class GlobalChatMessageEntity(
    @PrimaryKey
    val id: String,
    val content: String,
    val senderPubKeyHex: String,
    val timestamp: Long
)

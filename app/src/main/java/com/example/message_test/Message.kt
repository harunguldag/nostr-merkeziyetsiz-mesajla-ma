package com.example.message_test

/**
 * Represents a chat message.
 */
data class Message(
    val id: String,
    val content: String,
    val isMe: Boolean,
    val timestamp: Long,
    val chatPubKeyHex: String = ""
)

/**
 * Represents a chat contact.
 */
data class ChatContact(
    val pubKeyHex: String,
    val name: String = "Anonim",
    val lastMsg: String = "",
    val isApproved: Boolean = false,
    val isPending: Boolean = false
)

/**
 * Represents a pending contact request.
 */
data class ContactRequest(
    val fromPubKeyHex: String,
    val name: String,
    val timestamp: Long,
    val status: String = "pending"
)

/**
 * Represents a group chat.
 */
data class GroupInfo(
    val groupId: String,
    val name: String,
    val creatorPubKeyHex: String
)

/**
 * Represents a pending group invite.
 */
data class GroupInvite(
    val groupId: String,
    val groupName: String,
    val fromPubKeyHex: String,
    val timestamp: Long,
    val status: String = "pending"
)

/**
 * Represents a message in a group chat.
 */
data class GroupMessage(
    val id: String,
    val groupId: String,
    val content: String,
    val senderPubKeyHex: String,
    val senderName: String,
    val timestamp: Long,
    val isMe: Boolean
)
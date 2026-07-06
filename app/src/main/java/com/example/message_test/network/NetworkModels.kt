package com.example.message_test.network

/**
 * Data classes for network communication
 */
data class IncomingMessage(
    val id: String,
    val content: String,
    val timestamp: Long,
    val senderPubKeyHex: String
)

data class ContactRequestEvent(
    val fromPubKeyHex: String,
    val name: String
)

/**
 * Global chat message from custom event kind 20001
 */
data class GlobalChatMessage(
    val id: String,
    val content: String,
    val senderPubKeyHex: String,
    val timestamp: Long
)

/**
 * User profile from custom event kind 30078
 */
data class UserProfile(
    val pubKeyHex: String,
    val username: String
)

/**
 * Group invite event received via DM
 */
data class GroupInviteEvent(
    val groupId: String,
    val groupName: String,
    val fromPubKeyHex: String
)

/**
 * Group message event from custom event kind 20002
 */
data class GroupMessageEvent(
    val id: String,
    val groupId: String,
    val content: String,
    val senderPubKeyHex: String,
    val senderName: String,
    val timestamp: Long
)

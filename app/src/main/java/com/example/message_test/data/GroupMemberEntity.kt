package com.example.message_test.data

import androidx.room.Entity

/**
 * Entity representing a member of a group chat.
 */
@Entity(
    tableName = "group_members",
    primaryKeys = ["groupId", "memberPubKeyHex"]
)
data class GroupMemberEntity(
    val groupId: String,
    val memberPubKeyHex: String,
    val isAccepted: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

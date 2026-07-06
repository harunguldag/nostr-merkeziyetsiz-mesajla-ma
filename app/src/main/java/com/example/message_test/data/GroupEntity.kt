package com.example.message_test.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity representing a group chat.
 */
@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey
    val groupId: String,
    val name: String,
    val creatorPubKeyHex: String,
    val createdAt: Long = System.currentTimeMillis()
)

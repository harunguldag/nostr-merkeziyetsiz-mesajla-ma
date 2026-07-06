package com.example.message_test.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity representing a chat contact stored in the local database.
 */
@Entity(tableName = "contacts")
data class ContactEntity(
    @PrimaryKey 
    val pubKeyHex: String,
    val name: String,
    val isApproved: Boolean = false,
    val isPending: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

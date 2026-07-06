package com.example.message_test.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity for storing app-specific usernames.
 * Uses custom event kind 30078 - not visible to other Nostr clients.
 */
@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey
    val pubKeyHex: String,
    val username: String,
    val updatedAt: Long = System.currentTimeMillis()
)

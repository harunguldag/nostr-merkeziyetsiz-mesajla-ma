package com.example.message_test.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity representing a pending contact request.
 */
@Entity(tableName = "contact_requests")
data class ContactRequestEntity(
    @PrimaryKey 
    val fromPubKeyHex: String,
    val name: String,
    val timestamp: Long,
    val status: String = "pending" // pending, accepted, rejected
)

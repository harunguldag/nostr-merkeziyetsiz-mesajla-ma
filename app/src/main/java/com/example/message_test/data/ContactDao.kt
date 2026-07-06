package com.example.message_test.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for contacts.
 */
@Dao
interface ContactDao {
    
    @Query("SELECT * FROM contacts WHERE isApproved = 1 ORDER BY addedAt DESC")
    fun getApprovedContacts(): Flow<List<ContactEntity>>
    
    @Query("SELECT * FROM contacts ORDER BY addedAt DESC")
    fun getAllContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE isPending = 1 AND isApproved = 0 ORDER BY addedAt DESC")
    fun getPendingOutgoingContacts(): Flow<List<ContactEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContact(contact: ContactEntity)
    
    @Query("UPDATE contacts SET isApproved = 1, isPending = 0 WHERE pubKeyHex = :pubKeyHex")
    suspend fun approveContact(pubKeyHex: String)
    
    @Query("DELETE FROM contacts WHERE pubKeyHex = :pubKeyHex")
    suspend fun deleteContact(pubKeyHex: String)
    
    @Query("SELECT * FROM contacts WHERE pubKeyHex = :pubKeyHex LIMIT 1")
    suspend fun getContactByPubKey(pubKeyHex: String): ContactEntity?
    
    @Query("SELECT EXISTS(SELECT 1 FROM contacts WHERE pubKeyHex = :pubKeyHex)")
    suspend fun contactExists(pubKeyHex: String): Boolean
    
    @Query("SELECT EXISTS(SELECT 1 FROM contacts WHERE pubKeyHex = :pubKeyHex AND isApproved = 1)")
    suspend fun isApprovedContact(pubKeyHex: String): Boolean
    
    @Query("SELECT EXISTS(SELECT 1 FROM contacts WHERE pubKeyHex = :pubKeyHex AND isPending = 1 AND isApproved = 0)")
    suspend fun isPendingOutgoingContact(pubKeyHex: String): Boolean
    
    @Query("UPDATE contacts SET name = :name WHERE pubKeyHex = :pubKeyHex")
    suspend fun updateContactName(pubKeyHex: String, name: String)
}

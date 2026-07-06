package com.example.message_test.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for contact requests.
 */
@Dao
interface ContactRequestDao {
    
    @Query("SELECT * FROM contact_requests WHERE status = 'pending' ORDER BY timestamp DESC")
    fun getPendingRequests(): Flow<List<ContactRequestEntity>>
    
    @Query("SELECT * FROM contact_requests ORDER BY timestamp DESC")
    fun getAllRequests(): Flow<List<ContactRequestEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRequest(request: ContactRequestEntity)
    
    @Query("UPDATE contact_requests SET status = 'accepted' WHERE fromPubKeyHex = :pubKeyHex")
    suspend fun acceptRequest(pubKeyHex: String)
    
    @Query("UPDATE contact_requests SET status = 'rejected' WHERE fromPubKeyHex = :pubKeyHex")
    suspend fun rejectRequest(pubKeyHex: String)
    
    @Query("DELETE FROM contact_requests WHERE fromPubKeyHex = :pubKeyHex")
    suspend fun deleteRequest(pubKeyHex: String)
    
    @Query("SELECT EXISTS(SELECT 1 FROM contact_requests WHERE fromPubKeyHex = :pubKeyHex AND status = 'pending')")
    suspend fun hasPendingRequest(pubKeyHex: String): Boolean
}

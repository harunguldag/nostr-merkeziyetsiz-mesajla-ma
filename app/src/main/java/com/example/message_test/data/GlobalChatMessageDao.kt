package com.example.message_test.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO for global chat messages.
 */
@Dao
interface GlobalChatMessageDao {
    
    @Query("SELECT * FROM global_chat_messages ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentMessages(): Flow<List<GlobalChatMessageEntity>>
    
    @Query("SELECT * FROM global_chat_messages ORDER BY timestamp ASC")
    fun observeAllMessages(): Flow<List<GlobalChatMessageEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: GlobalChatMessageEntity)
    
    @Query("SELECT EXISTS(SELECT 1 FROM global_chat_messages WHERE id = :id)")
    suspend fun exists(id: String): Boolean
    
    @Query("DELETE FROM global_chat_messages")
    suspend fun clearAll()
}

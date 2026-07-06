package com.example.message_test.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for group messages.
 */
@Dao
interface GroupMessageDao {

    @Query("SELECT * FROM group_messages WHERE groupId = :groupId ORDER BY timestamp ASC")
    fun observeMessagesForGroup(groupId: String): Flow<List<GroupMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: GroupMessageEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM group_messages WHERE id = :messageId)")
    suspend fun messageExists(messageId: String): Boolean
}

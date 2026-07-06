package com.example.message_test.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for groups and group members.
 */
@Dao
interface GroupDao {

    @Query("SELECT * FROM `groups` ORDER BY createdAt DESC")
    fun getAllGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM `groups` WHERE groupId = :groupId LIMIT 1")
    suspend fun getGroupById(groupId: String): GroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: GroupEntity)

    @Query("DELETE FROM `groups` WHERE groupId = :groupId")
    suspend fun deleteGroup(groupId: String)

    // Group Members
    @Query("SELECT * FROM group_members WHERE groupId = :groupId")
    fun getGroupMembers(groupId: String): Flow<List<GroupMemberEntity>>

    @Query("SELECT * FROM group_members WHERE groupId = :groupId AND isAccepted = 1")
    suspend fun getAcceptedMembers(groupId: String): List<GroupMemberEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: GroupMemberEntity)

    @Query("UPDATE group_members SET isAccepted = 1 WHERE groupId = :groupId AND memberPubKeyHex = :pubKeyHex")
    suspend fun acceptMember(groupId: String, pubKeyHex: String)

    @Query("DELETE FROM group_members WHERE groupId = :groupId AND memberPubKeyHex = :pubKeyHex")
    suspend fun removeMember(groupId: String, pubKeyHex: String)

    @Query("SELECT EXISTS(SELECT 1 FROM group_members WHERE groupId = :groupId AND memberPubKeyHex = :pubKeyHex)")
    suspend fun isMember(groupId: String, pubKeyHex: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM `groups` WHERE groupId = :groupId)")
    suspend fun groupExists(groupId: String): Boolean
}

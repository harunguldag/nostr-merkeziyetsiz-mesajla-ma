package com.example.message_test.repository

import com.example.message_test.GroupMessage
import com.example.message_test.data.GroupDao
import com.example.message_test.data.GroupEntity
import com.example.message_test.data.GroupMemberEntity
import com.example.message_test.data.GroupMessageDao
import com.example.message_test.data.GroupMessageEntity
import com.example.message_test.network.NostrDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Repository for group chat operations - coordinates between local DB and Nostr network.
 */
class GroupRepository(
    private val groupDao: GroupDao,
    private val groupMessageDao: GroupMessageDao,
    private val nostrDataSource: NostrDataSource
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    init {
        observeIncomingGroupMessages()
    }
    
    fun observeGroups() = groupDao.getAllGroups()
    
    fun observeGroupMembers(groupId: String) = groupDao.getGroupMembers(groupId)
    
    fun observeMessagesForGroup(groupId: String): Flow<List<GroupMessage>> {
        return groupMessageDao.observeMessagesForGroup(groupId).map { entities ->
            entities.map { it.toGroupMessage() }
        }
    }
    
    suspend fun createGroup(groupId: String, name: String, creatorPubKeyHex: String) {
        groupDao.insertGroup(GroupEntity(
            groupId = groupId,
            name = name,
            creatorPubKeyHex = creatorPubKeyHex
        ))
        // Add self as accepted member
        groupDao.insertMember(GroupMemberEntity(
            groupId = groupId,
            memberPubKeyHex = creatorPubKeyHex,
            isAccepted = true
        ))
    }
    
    suspend fun addGroupFromInvite(groupId: String, name: String, creatorPubKeyHex: String) {
        groupDao.insertGroup(GroupEntity(
            groupId = groupId,
            name = name,
            creatorPubKeyHex = creatorPubKeyHex
        ))
        // Add self as accepted member
        groupDao.insertMember(GroupMemberEntity(
            groupId = groupId,
            memberPubKeyHex = nostrDataSource.myPubKeyHex,
            isAccepted = true
        ))
    }
    
    suspend fun addMember(groupId: String, pubKeyHex: String) {
        groupDao.insertMember(GroupMemberEntity(
            groupId = groupId,
            memberPubKeyHex = pubKeyHex,
            isAccepted = false
        ))
    }
    
    suspend fun acceptMember(groupId: String, pubKeyHex: String) {
        groupDao.acceptMember(groupId, pubKeyHex)
    }
    
    suspend fun isMember(groupId: String, pubKeyHex: String): Boolean {
        return groupDao.isMember(groupId, pubKeyHex)
    }
    
    suspend fun groupExists(groupId: String): Boolean {
        return groupDao.groupExists(groupId)
    }
    
    suspend fun getGroup(groupId: String): GroupEntity? {
        return groupDao.getGroupById(groupId)
    }
    
    suspend fun sendMessage(content: String, groupId: String, senderName: String) {
        val timestamp = System.currentTimeMillis() / 1000
        val localId = "grp_local_${System.currentTimeMillis()}"
        
        val entity = GroupMessageEntity(
            id = localId,
            groupId = groupId,
            senderPubKeyHex = nostrDataSource.myPubKeyHex,
            senderName = senderName,
            content = content,
            timestamp = timestamp,
            isMe = true
        )
        
        groupMessageDao.insert(entity)
        nostrDataSource.sendGroupMessage(content, groupId, senderName)
    }
    
    private fun observeIncomingGroupMessages() {
        scope.launch {
            nostrDataSource.groupMessages.collect { event ->
                // Skip own messages (already saved locally)
                if (event.senderPubKeyHex == nostrDataSource.myPubKeyHex) return@collect
                
                // Only store messages for groups we belong to
                if (!groupDao.groupExists(event.groupId)) return@collect
                
                if (!groupMessageDao.messageExists(event.id)) {
                    val entity = GroupMessageEntity(
                        id = event.id,
                        groupId = event.groupId,
                        senderPubKeyHex = event.senderPubKeyHex,
                        senderName = event.senderName,
                        content = event.content,
                        timestamp = event.timestamp,
                        isMe = false
                    )
                    groupMessageDao.insert(entity)
                }
            }
        }
    }
    
    private fun GroupMessageEntity.toGroupMessage(): GroupMessage {
        return GroupMessage(
            id = id,
            groupId = groupId,
            content = content,
            senderPubKeyHex = senderPubKeyHex,
            senderName = senderName,
            timestamp = timestamp,
            isMe = isMe
        )
    }
}

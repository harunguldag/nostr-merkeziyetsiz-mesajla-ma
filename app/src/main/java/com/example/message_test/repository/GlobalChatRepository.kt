package com.example.message_test.repository

import com.example.message_test.data.GlobalChatMessageDao
import com.example.message_test.data.GlobalChatMessageEntity
import com.example.message_test.network.GlobalChatMessage
import com.example.message_test.network.NostrDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Repository for app-exclusive global chat.
 * Uses custom event kind 20001 - not visible to other Nostr clients.
 */
class GlobalChatRepository(
    private val globalChatDao: GlobalChatMessageDao,
    private val nostrDataSource: NostrDataSource
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    init {
        observeIncomingMessages()
    }
    
    /**
     * Observe all global chat messages (sorted by timestamp ascending for chat display)
     */
    fun observeMessages(): Flow<List<GlobalChatMessage>> {
        return globalChatDao.observeAllMessages().map { entities ->
            entities.map { it.toModel() }
        }
    }
    
    /**
     * Send a message to the global chat
     */
    suspend fun sendMessage(content: String) {
        nostrDataSource.sendGlobalChatMessage(content)
    }
    
    /**
     * Get my public key hex for identifying own messages
     */
    val myPubKeyHex: String
        get() = nostrDataSource.myPubKeyHex
    
    /**
     * Observe incoming global chat messages from the network
     */
    private fun observeIncomingMessages() {
        scope.launch {
            nostrDataSource.globalChatMessages.collect { message ->
                // Check if message already exists to avoid duplicates
                if (!globalChatDao.exists(message.id)) {
                    globalChatDao.insert(GlobalChatMessageEntity(
                        id = message.id,
                        content = message.content,
                        senderPubKeyHex = message.senderPubKeyHex,
                        timestamp = message.timestamp
                    ))
                }
            }
        }
    }
    
    private fun GlobalChatMessageEntity.toModel(): GlobalChatMessage {
        return GlobalChatMessage(
            id = id,
            content = content,
            senderPubKeyHex = senderPubKeyHex,
            timestamp = timestamp
        )
    }
}

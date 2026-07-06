package com.example.message_test.repository

import com.example.message_test.Message
import com.example.message_test.data.MessageDao
import com.example.message_test.data.MessageEntity
import com.example.message_test.network.NostrDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Repository - coordinates between local database and remote Nostr network
 */
class MessageRepository(
    private val messageDao: MessageDao,
    private val nostrDataSource: NostrDataSource
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    init {
        observeIncomingMessages()
    }
    
    fun observeMessagesForChat(chatPubKeyHex: String): Flow<List<Message>> {
        return messageDao.observeMessagesForChat(chatPubKeyHex).map { entities ->
            entities.map { it.toMessage() }
        }
    }
    
    suspend fun sendMessage(content: String, toPubKeyHex: String, myUsername: String): Message {
        val timestamp = System.currentTimeMillis() / 1000
        val localId = "local_${System.currentTimeMillis()}"
        
        val entity = MessageEntity(
            id = localId,
            content = content,
            isMe = true,
            timestamp = timestamp,
            chatPubKeyHex = toPubKeyHex
        )
        
        messageDao.insert(entity)
        // Include username in message for automatic sync on receiver's side
        nostrDataSource.sendMessageWithUsername(content, toPubKeyHex, myUsername)
        
        return entity.toMessage()
    }
    
    private fun observeIncomingMessages() {
        scope.launch {
            nostrDataSource.incomingMessages.collect { incoming ->
                val entity = MessageEntity(
                    id = incoming.id,
                    content = incoming.content,
                    isMe = false,
                    timestamp = incoming.timestamp,
                    chatPubKeyHex = incoming.senderPubKeyHex
                )
                messageDao.insert(entity)
            }
        }
    }
    
    private fun MessageEntity.toMessage(): Message {
        return Message(
            id = id,
            content = content,
            isMe = isMe,
            timestamp = timestamp,
            chatPubKeyHex = chatPubKeyHex
        )
    }
}

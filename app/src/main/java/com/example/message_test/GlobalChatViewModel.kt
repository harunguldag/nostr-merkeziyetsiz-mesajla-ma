package com.example.message_test

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.message_test.data.AppDatabase
import com.example.message_test.network.GlobalChatMessage
import com.example.message_test.network.NostrDataSourceProvider
import com.example.message_test.repository.GlobalChatRepository
import com.example.message_test.repository.UserProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for the app-exclusive Global Chat feature.
 */
class GlobalChatViewModel(application: Application) : AndroidViewModel(application) {
    
    private val database = AppDatabase.getDatabase(application)
    
    // Use singleton NostrDataSource to ensure single WebSocket connection
    private val nostrDataSource = NostrDataSourceProvider.getInstance(application)
    
    private val globalChatRepository = GlobalChatRepository(
        globalChatDao = database.globalChatMessageDao(),
        nostrDataSource = nostrDataSource
    )
    
    private val userProfileRepository = UserProfileRepository(
        userProfileDao = database.userProfileDao(),
        nostrDataSource = nostrDataSource
    )
    
    private val _messages = MutableStateFlow<List<GlobalChatMessageUI>>(emptyList())
    val messages = _messages.asStateFlow()
    
    private val _inputText = MutableStateFlow("")
    val inputText = _inputText.asStateFlow()
    
    private val _isLoading = MutableStateFlow(true)
    val isLoading = _isLoading.asStateFlow()
    
    val myPubKeyHex: String
        get() = nostrDataSource.myPubKeyHex
    
    init {
        // Ensure connection is active (singleton may already be connected)
        nostrDataSource.connect()
        observeMessages()
    }
    
    private fun observeMessages() {
        viewModelScope.launch {
            globalChatRepository.observeMessages().collect { messageList ->
                val uiMessages = messageList.map { msg ->
                    val senderName = userProfileRepository.getUsernameOrDefault(msg.senderPubKeyHex)
                    GlobalChatMessageUI(
                        id = msg.id,
                        content = msg.content,
                        senderPubKeyHex = msg.senderPubKeyHex,
                        senderName = senderName,
                        timestamp = msg.timestamp,
                        isMe = msg.senderPubKeyHex == myPubKeyHex
                    )
                }
                _messages.value = uiMessages
                _isLoading.value = false
            }
        }
    }
    
    fun onInputTextChanged(text: String) {
        _inputText.value = text
    }
    
    fun sendMessage() {
        val content = _inputText.value.trim()
        if (content.isBlank()) return
        
        viewModelScope.launch {
            globalChatRepository.sendMessage(content)
            _inputText.value = ""
        }
    }
    
    // Don't disconnect on clear since we use singleton - other ViewModels may still need it
}

/**
 * UI model for global chat messages (includes resolved sender name)
 */
data class GlobalChatMessageUI(
    val id: String,
    val content: String,
    val senderPubKeyHex: String,
    val senderName: String,
    val timestamp: Long,
    val isMe: Boolean
)

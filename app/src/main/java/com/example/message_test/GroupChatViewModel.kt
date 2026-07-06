package com.example.message_test

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.message_test.data.AppDatabase
import com.example.message_test.data.GroupMemberEntity
import com.example.message_test.network.NostrDataSourceProvider
import com.example.message_test.repository.GroupRepository
import com.example.message_test.repository.UserProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for a specific group chat screen.
 */
class GroupChatViewModel(application: Application) : AndroidViewModel(application) {
    
    private val database = AppDatabase.getDatabase(application)
    private val nostrDataSource = NostrDataSourceProvider.getInstance(application)
    
    private val groupRepository = GroupRepository(
        groupDao = database.groupDao(),
        groupMessageDao = database.groupMessageDao(),
        nostrDataSource = nostrDataSource
    )
    
    private val userProfileRepository = UserProfileRepository(
        userProfileDao = database.userProfileDao(),
        nostrDataSource = nostrDataSource
    )
    
    private val _messages = MutableStateFlow<List<GroupMessage>>(emptyList())
    val messages = _messages.asStateFlow()
    
    private val _members = MutableStateFlow<List<GroupMemberEntity>>(emptyList())
    val members = _members.asStateFlow()
    
    private val _inputText = MutableStateFlow("")
    val inputText = _inputText.asStateFlow()
    
    private val _myUsername = MutableStateFlow<String?>(null)
    val myUsername = _myUsername.asStateFlow()
    
    var currentGroupId: String? = null
        private set
    
    val myPubKey: String
        get() = nostrDataSource.myPubKeyHex
    
    init {
        viewModelScope.launch {
            _myUsername.value = userProfileRepository.getMyUsername()
        }
    }
    
    fun openGroup(groupId: String) {
        currentGroupId = groupId
        observeGroupMessages(groupId)
        observeGroupMembers(groupId)
    }
    
    private fun observeGroupMessages(groupId: String) {
        viewModelScope.launch {
            groupRepository.observeMessagesForGroup(groupId).collect { messageList ->
                _messages.value = messageList
            }
        }
    }
    
    private fun observeGroupMembers(groupId: String) {
        viewModelScope.launch {
            groupRepository.observeGroupMembers(groupId).collect { memberList ->
                _members.value = memberList
            }
        }
    }
    
    fun onInputTextChanged(text: String) {
        _inputText.value = text
    }
    
    fun sendMessage() {
        val content = _inputText.value.trim()
        val groupId = currentGroupId ?: return
        if (content.isBlank()) return
        
        viewModelScope.launch {
            val senderName = _myUsername.value ?: "Nostr User"
            groupRepository.sendMessage(content, groupId, senderName)
            _inputText.value = ""
        }
    }
    
    fun addMember(pubKeyHex: String) {
        val groupId = currentGroupId ?: return
        if (pubKeyHex.isBlank() || pubKeyHex == myPubKey) return
        
        viewModelScope.launch {
            if (!groupRepository.isMember(groupId, pubKeyHex)) {
                groupRepository.addMember(groupId, pubKeyHex)
                val group = groupRepository.getGroup(groupId)
                if (group != null) {
                    nostrDataSource.sendGroupInvite(pubKeyHex, groupId, group.name)
                }
            }
        }
    }
}

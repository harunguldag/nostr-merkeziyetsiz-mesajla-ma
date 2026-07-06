package com.example.message_test

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.message_test.data.AppDatabase
import com.example.message_test.data.ContactEntity
import com.example.message_test.data.ContactRequestEntity
import com.example.message_test.data.GroupEntity
import com.example.message_test.network.NostrDataSourceProvider
import com.example.message_test.repository.GroupRepository
import com.example.message_test.repository.MessageRepository
import com.example.message_test.repository.UserProfileRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ChatViewModel - manages chat UI state
 */
class ChatViewModel(application: Application) : AndroidViewModel(application) {
    
    private val database = AppDatabase.getDatabase(application)
    private val contactDao = database.contactDao()
    private val contactRequestDao = database.contactRequestDao()
    
    // Use singleton NostrDataSource to ensure single WebSocket connection
    private val nostrDataSource = NostrDataSourceProvider.getInstance(application)
    
    private val messageRepository = MessageRepository(
        messageDao = database.messageDao(),
        nostrDataSource = nostrDataSource
    )
    
    private val userProfileRepository = UserProfileRepository(
        userProfileDao = database.userProfileDao(),
        nostrDataSource = nostrDataSource
    )
    
    private val groupRepository = GroupRepository(
        groupDao = database.groupDao(),
        groupMessageDao = database.groupMessageDao(),
        nostrDataSource = nostrDataSource
    )
    
    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages = _messages.asStateFlow()
    
    private val _contacts = MutableStateFlow<List<ChatContact>>(emptyList())
    val contacts = _contacts.asStateFlow()
    
    private val _pendingRequests = MutableStateFlow<List<ContactRequest>>(emptyList())
    val pendingRequests = _pendingRequests.asStateFlow()

    private val _pendingOutgoingContacts = MutableStateFlow<List<ChatContact>>(emptyList())
    val pendingOutgoingContacts = _pendingOutgoingContacts.asStateFlow()
    
    private val _inputText = MutableStateFlow("")
    val inputText = _inputText.asStateFlow()
    
    private val _myUsername = MutableStateFlow<String?>(null)
    val myUsername = _myUsername.asStateFlow()
    
    // Group-related state
    private val _groups = MutableStateFlow<List<GroupEntity>>(emptyList())
    val groups = _groups.asStateFlow()
    
    private val _pendingGroupInvites = MutableStateFlow<List<GroupInvite>>(emptyList())
    val pendingGroupInvites = _pendingGroupInvites.asStateFlow()
    
    var currentChatPubHex: String? = null
        private set
    
    private var messageCollectionJob: Job? = null
    
    val myPubKey: String
        get() = nostrDataSource.myPubKeyHex
    
    init {
        nostrDataSource.connect()
        loadContacts()
        loadPendingRequests()
        loadPendingOutgoingContacts()
        observeContactRequests()
        observeContactAcceptances()
        observeIncomingProfiles()
        loadMyUsername()
        startPeriodicProfileRefresh()
        loadGroups()
        observeGroupInvites()
        observeGroupInviteAcceptances()
    }
    
    private fun loadMyUsername() {
        viewModelScope.launch {
            _myUsername.value = userProfileRepository.getMyUsername()
        }
    }
    
    /**
     * Periodically request profiles for all contacts (every 10 seconds)
     * This ensures username updates are fetched regularly
     */
    private fun startPeriodicProfileRefresh() {
        viewModelScope.launch {
            while (true) {
                try {
                    val contacts = _contacts.value
                    contacts.forEach { contact ->
                        nostrDataSource.requestUserProfile(contact.pubKeyHex)
                    }
                } catch (e: Exception) {
                    // Ignore errors in periodic refresh
                }
                kotlinx.coroutines.delay(10_000) // 10 seconds
            }
        }
    }
    
    private fun loadContacts() {
        viewModelScope.launch {
            contactDao.getAllContacts().collect { entities ->
                val contactsWithUsernames = entities.map { e ->
                    // Try to get custom username, fallback to stored name
                    val customUsername = userProfileRepository.getUsernameOrDefault(e.pubKeyHex)
                    val displayName = if (customUsername != "${e.pubKeyHex.take(8)}...") {
                        customUsername
                    } else {
                        e.name
                    }
                    ChatContact(e.pubKeyHex, displayName, isApproved = e.isApproved, isPending = e.isPending)
                }
                _contacts.value = contactsWithUsernames
            }
        }
    }
    
    private fun loadPendingRequests() {
        viewModelScope.launch {
            contactRequestDao.getPendingRequests().collect { entities ->
                _pendingRequests.value = entities.map { e ->
                    ContactRequest(e.fromPubKeyHex, e.name, e.timestamp, e.status)
                }
            }
        }
    }

    private fun loadPendingOutgoingContacts() {
        viewModelScope.launch {
            contactDao.getPendingOutgoingContacts().collect { entities ->
                _pendingOutgoingContacts.value = entities.map { e ->
                    ChatContact(e.pubKeyHex, e.name, isApproved = e.isApproved, isPending = e.isPending)
                }
            }
        }
    }
    
    private fun observeContactRequests() {
        viewModelScope.launch {
            nostrDataSource.contactRequests.collect { event ->
                // Skip if user is already a fully approved contact
                if (contactDao.isApprovedContact(event.fromPubKeyHex)) {
                    return@collect
                }

                // If we already sent them a request (pending outgoing), auto-approve (mutual add)
                if (contactDao.isPendingOutgoingContact(event.fromPubKeyHex)) {
                    contactDao.approveContact(event.fromPubKeyHex)
                    // Send acceptance back so they get approved on their side too
                    nostrDataSource.acceptContactRequest(event.fromPubKeyHex, _myUsername.value ?: "Nostr User")
                    return@collect
                }

                // Skip if there's already a pending request from this user
                if (contactRequestDao.hasPendingRequest(event.fromPubKeyHex)) {
                    return@collect
                }

                contactRequestDao.insertRequest(ContactRequestEntity(
                    fromPubKeyHex = event.fromPubKeyHex,
                    name = event.name.ifBlank { event.fromPubKeyHex.take(8) + "..." },
                    timestamp = System.currentTimeMillis() / 1000
                ))
            }
        }
    }

    
    /**
     * Observe contact acceptance events to approve pending contacts
     */
    private fun observeContactAcceptances() {
        viewModelScope.launch {
            nostrDataSource.contactAccepted.collect { pubKeyHex ->
                // When they accept our request, approve the contact
                if (contactDao.contactExists(pubKeyHex)) {
                    contactDao.approveContact(pubKeyHex)
                }
            }
        }
    }
    
    /**
     * Observe incoming user profile updates to refresh contact display names
     */
    private fun observeIncomingProfiles() {
        viewModelScope.launch {
            nostrDataSource.userProfiles.collect { profile ->
                // Update the contact's display name in the database
                if (contactDao.contactExists(profile.pubKeyHex)) {
                    contactDao.updateContactName(profile.pubKeyHex, profile.username)
                }
                // Also refresh the contacts list UI
                refreshContactsList()
            }
        }
    }
    
    /**
     * Manually refresh the contacts list to pick up username changes
     */
    private suspend fun refreshContactsList() {
        val currentContacts = _contacts.value
        val updatedContacts = currentContacts.map { contact ->
            val customUsername = userProfileRepository.getUsernameOrDefault(contact.pubKeyHex)
            val displayName = if (customUsername != "${contact.pubKeyHex.take(8)}...") {
                customUsername
            } else {
                contact.name
            }
            contact.copy(name = displayName)
        }
        _contacts.value = updatedContacts
    }
    
    fun addContact(pubKey: String, name: String = "") {
        // Aggressively strip any invisible characters, spaces, or formatting added by external apps
        val cleanKey = pubKey.lowercase().replace(Regex("[^0-9a-f]"), "")
        
        if (cleanKey.length != 64) {
            android.util.Log.e("ChatViewModel", "Geçersiz PubKey uzunluğu: ${cleanKey.length}. Tam 64 karakter olmalı.")
            return
        }
        
        if (cleanKey == myPubKey) return
        val displayName = name.ifBlank { cleanKey.take(8) + "..." }
        
        viewModelScope.launch {
            if (!contactDao.contactExists(cleanKey)) {
                // Set isPending=true until the other user accepts
                contactDao.insertContact(ContactEntity(
                    pubKeyHex = cleanKey,
                    name = displayName,
                    isApproved = false,
                    isPending = true
                ))
                nostrDataSource.sendContactRequest(cleanKey, _myUsername.value ?: "Nostr User")
                // Request the user's profile to get their username
                nostrDataSource.requestUserProfile(cleanKey)
            }
        }
    }
    
    fun acceptContactRequest(fromPubKeyHex: String) {
        viewModelScope.launch {
            contactRequestDao.acceptRequest(fromPubKeyHex)
            val request = _pendingRequests.value.find { it.fromPubKeyHex == fromPubKeyHex }
            
            contactDao.insertContact(ContactEntity(
                pubKeyHex = fromPubKeyHex,
                name = request?.name ?: fromPubKeyHex.take(8) + "...",
                isApproved = true,
                isPending = false
            ))
            nostrDataSource.acceptContactRequest(fromPubKeyHex, _myUsername.value ?: "Nostr User")
            contactRequestDao.deleteRequest(fromPubKeyHex)
            // Request the user's profile
            nostrDataSource.requestUserProfile(fromPubKeyHex)
        }
    }
    
    fun rejectContactRequest(fromPubKeyHex: String) {
        viewModelScope.launch {
            contactRequestDao.rejectRequest(fromPubKeyHex)
            contactRequestDao.deleteRequest(fromPubKeyHex)
        }
    }
    
    fun deleteContact(pubKeyHex: String) {
        viewModelScope.launch {
            contactDao.deleteContact(pubKeyHex)
        }
    }
    
    fun openChat(contact: ChatContact) {
        currentChatPubHex = contact.pubKeyHex
        observeMessagesForChat(contact.pubKeyHex)
        // Request latest profile to get updated username
        nostrDataSource.requestUserProfile(contact.pubKeyHex)
    }
    
    private fun observeMessagesForChat(chatPubKeyHex: String) {
        messageCollectionJob?.cancel()
        
        messageCollectionJob = viewModelScope.launch {
            messageRepository.observeMessagesForChat(chatPubKeyHex).collect { messageList ->
                _messages.value = messageList
            }
        }
    }
    
    fun onInputTextChanged(text: String) {
        _inputText.value = text
    }
    
    fun sendMsg() {
        val content = _inputText.value.trim()
        val target = currentChatPubHex ?: return
        if (content.isBlank()) return
        
        viewModelScope.launch {
            // Include username in message for automatic sync on receiver's side
            val myName = _myUsername.value ?: "Nostr User"
            messageRepository.sendMessage(content, target, myName)
            _inputText.value = ""
        }
    }
    
    /**
     * Set app-specific username (does not affect NIP-01 metadata on other clients)
     */
    fun setUsername(username: String) {
        viewModelScope.launch {
            userProfileRepository.setMyUsername(username)
            _myUsername.value = username
        }
    }
    
    fun resetHexKey(): String {
        // Just reset the key, keep data? The user request said "change hex code as it is now"
        // The previous implementation was:
        // NostrDataSourceProvider.clearInstance()
        // val newNostrDataSource = NostrDataSourceProvider.getInstance(getApplication())
        // newNostrDataSource.connect()
        // return newNostrDataSource.myPubKeyHex
        
        // Better implementation:
        val context = getApplication<Application>()
        val newKey = nostrDataSource.resetKey(context)
        
        viewModelScope.launch {
            _myUsername.value = null
            // We might want to clear local messages/contacts if the key changes, 
            // but the user only asked to "change the hex code". 
            // For now, I'll rely on resetApp for full cleanup.
            // But strict key change usually implies new identity.
        }
        return newKey
    }

    fun resetApp() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            // 1. Clear Database
            database.clearAllTables()
            
            // 2. Reset Private Key
            val context = getApplication<Application>()
            nostrDataSource.resetKey(context)
            
            // 3. Clear Local State
            _messages.value = emptyList()
            _contacts.value = emptyList()
            _pendingRequests.value = emptyList()
            _pendingOutgoingContacts.value = emptyList()
            _groups.value = emptyList()
            _pendingGroupInvites.value = emptyList()
            _myUsername.value = null
            _inputText.value = ""
            currentChatPubHex = null
        }
    }
    
    // ==================== GROUP FUNCTIONS ====================
    
    private fun loadGroups() {
        viewModelScope.launch {
            groupRepository.observeGroups().collect { groupList ->
                _groups.value = groupList
            }
        }
    }
    
    private fun observeGroupInvites() {
        viewModelScope.launch {
            nostrDataSource.groupInvites.collect { event ->
                // Skip if we already have this group
                if (groupRepository.groupExists(event.groupId)) return@collect
                
                // Skip duplicate invites
                if (_pendingGroupInvites.value.any { it.groupId == event.groupId }) return@collect
                
                val invite = GroupInvite(
                    groupId = event.groupId,
                    groupName = event.groupName,
                    fromPubKeyHex = event.fromPubKeyHex,
                    timestamp = System.currentTimeMillis() / 1000
                )
                _pendingGroupInvites.value = _pendingGroupInvites.value + invite
            }
        }
    }
    
    private fun observeGroupInviteAcceptances() {
        viewModelScope.launch {
            nostrDataSource.groupInviteAccepted.collect { (groupId, pubKeyHex) ->
                // When someone accepts our group invite, mark them as accepted member
                if (groupRepository.groupExists(groupId)) {
                    groupRepository.acceptMember(groupId, pubKeyHex)
                }
            }
        }
    }
    
    fun createGroup(name: String) {
        if (name.isBlank()) return
        
        viewModelScope.launch {
            // Generate a random hex group ID
            val randomBytes = ByteArray(16)
            java.security.SecureRandom().nextBytes(randomBytes)
            val groupId = randomBytes.joinToString("") { "%02x".format(it) }
            
            groupRepository.createGroup(groupId, name, myPubKey)
        }
    }
    
    fun acceptGroupInvite(invite: GroupInvite) {
        viewModelScope.launch {
            // Create the group locally
            groupRepository.addGroupFromInvite(
                groupId = invite.groupId,
                name = invite.groupName,
                creatorPubKeyHex = invite.fromPubKeyHex
            )
            
            // Send acceptance DM back
            nostrDataSource.acceptGroupInvite(invite.fromPubKeyHex, invite.groupId)
            
            // Remove from pending list
            _pendingGroupInvites.value = _pendingGroupInvites.value.filter { it.groupId != invite.groupId }
        }
    }
    
    fun rejectGroupInvite(invite: GroupInvite) {
        _pendingGroupInvites.value = _pendingGroupInvites.value.filter { it.groupId != invite.groupId }
    }
    
    // Don't disconnect on clear since we use singleton - other ViewModels may still need it
}
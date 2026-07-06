package com.example.message_test.network

import android.content.Context
import android.util.Log
import com.example.message_test.PreferencesManager
import com.vitorpamplona.quartz.nip01Core.core.Event
import com.vitorpamplona.quartz.nip01Core.core.toHexKey
import com.vitorpamplona.quartz.nip01Core.crypto.KeyPair
import com.vitorpamplona.quartz.nip01Core.signers.NostrSignerInternal
import com.vitorpamplona.quartz.nip01Core.tags.people.PTag
import com.vitorpamplona.quartz.nip04Dm.messages.PrivateDmEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * NostrDataSource - handles all Nostr WebSocket communication
 * Supports both standard NIP-04 DMs and custom app-exclusive event kinds.
 * Connects to MULTIPLE relays for reliability and auto-reconnects on failure.
 */
class NostrDataSource(context: Context) {
    
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    private var keyPair: KeyPair
    private var signer: NostrSignerInternal
    
    // Multi-relay support
    private val relayUrls = listOf(
        "wss://relay.damus.io",
        "wss://nos.lol",
        "wss://relay.nostr.band"
    )
    
    // Per-relay connection state
    private data class RelayConnection(
        val url: String,
        var webSocket: WebSocket? = null,
        var isConnected: Boolean = false,
        var retryCount: Int = 0
    )
    
    private val relays = mutableListOf<RelayConnection>()
    private var client: OkHttpClient? = null
    private var shouldBeConnected = false
    
    // Event deduplication - track processed event IDs to avoid duplicates from multiple relays
    private val processedEventIds = ConcurrentHashMap.newKeySet<String>()
    private val MAX_PROCESSED_IDS = 5000
    
    // Flows for emitting events
    // Replay = 64 to ensure we don't miss events if the ViewModel subscribes slightly after connection
    private val _incomingMessages = MutableSharedFlow<IncomingMessage>(extraBufferCapacity = 64, replay = 64)
    val incomingMessages: SharedFlow<IncomingMessage> = _incomingMessages.asSharedFlow()
    
    private val _contactRequests = MutableSharedFlow<ContactRequestEvent>(extraBufferCapacity = 64, replay = 64)
    val contactRequests: SharedFlow<ContactRequestEvent> = _contactRequests.asSharedFlow()
    
    // App-exclusive flows
    private val _globalChatMessages = MutableSharedFlow<GlobalChatMessage>(extraBufferCapacity = 64, replay = 64)
    val globalChatMessages: SharedFlow<GlobalChatMessage> = _globalChatMessages.asSharedFlow()
    
    private val _userProfiles = MutableSharedFlow<UserProfile>(extraBufferCapacity = 64, replay = 1)
    val userProfiles: SharedFlow<UserProfile> = _userProfiles.asSharedFlow()
    
    // Flow for contact acceptance events
    private val _contactAccepted = MutableSharedFlow<String>(extraBufferCapacity = 64, replay = 64)
    val contactAccepted: SharedFlow<String> = _contactAccepted.asSharedFlow()
    
    // Group-related flows
    private val _groupInvites = MutableSharedFlow<GroupInviteEvent>(extraBufferCapacity = 64, replay = 64)
    val groupInvites: SharedFlow<GroupInviteEvent> = _groupInvites.asSharedFlow()
    
    private val _groupInviteAccepted = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 64, replay = 64) // groupId, pubKeyHex
    val groupInviteAccepted: SharedFlow<Pair<String, String>> = _groupInviteAccepted.asSharedFlow()
    
    private val _groupMessages = MutableSharedFlow<GroupMessageEvent>(extraBufferCapacity = 64, replay = 64)
    val groupMessages: SharedFlow<GroupMessageEvent> = _groupMessages.asSharedFlow()
    
    private companion object {
        const val TAG = "NostrDataSource"
        const val PREFIX_CONTACT_REQ = "REQ:"
        const val PREFIX_CONTACT_ACC = "ACC:"
        const val PREFIX_MSG = "MSG:"  // Format: MSG:username:content
        const val PREFIX_GROUP_INV = "GINV:"  // Format: GINV:groupId:groupName
        const val PREFIX_GROUP_ACC = "GACC:"  // Format: GACC:groupId
        
        // Custom event kinds for app exclusivity
        const val KIND_GLOBAL_CHAT = 20001    // Ephemeral range (20000-29999)
        const val KIND_GROUP_CHAT = 20002     // Custom group chat events
        const val KIND_APP_USERNAME = 30078   // Parameterized replaceable (30000-39999)
        const val APP_TAG = "nostr-messaging-app"
        const val APP_PROFILE_D_TAG = "nostr-messaging-app-profile"
        
        const val RECONNECT_BASE_DELAY_MS = 3000L
        const val RECONNECT_MAX_DELAY_MS = 30000L
    }
    
    init {
        val privateKeyHex = PreferencesManager.getOrCreatePrivateKey(context)
        val privateKeyBytes = hexToBytes(privateKeyHex)
        keyPair = KeyPair(privateKeyBytes)
        signer = NostrSignerInternal(keyPair)
        Log.d(TAG, "Initialized with pubKey: ${myPubKeyHex.take(12)}...")
    }
    
    val myPubKeyHex: String
        get() = keyPair.pubKey.toHexKey()
    
    fun connect() {
        if (shouldBeConnected) {
            Log.d(TAG, "Already connecting/connected, skipping connect()")
            return
        }
        
        shouldBeConnected = true
        Log.d(TAG, "Connecting to ${relayUrls.size} relays...")
        
        client = OkHttpClient.Builder()
            .pingInterval(30, TimeUnit.SECONDS)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.MINUTES) // No read timeout for WebSocket
            .build()
        
        // Initialize relay connections
        relays.clear()
        for (url in relayUrls) {
            val relay = RelayConnection(url)
            relays.add(relay)
            connectToRelay(relay)
        }
    }
    
    private fun connectToRelay(relay: RelayConnection) {
        if (!shouldBeConnected) return
        
        Log.d(TAG, "Connecting to relay: ${relay.url} (attempt ${relay.retryCount + 1})")
        
        val request = Request.Builder()
            .url(relay.url)
            .build()
        
        relay.webSocket = client?.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                Log.d(TAG, "✅ Connected to relay: ${relay.url}")
                relay.isConnected = true
                relay.retryCount = 0
                subscribeAll(ws)
            }
            
            override fun onMessage(ws: WebSocket, text: String) {
                handleMessage(text)
            }
            
            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                Log.e(TAG, "❌ Relay error (${relay.url}): ${t.message}")
                relay.isConnected = false
                relay.webSocket = null
                scheduleReconnect(relay)
            }
            
            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                Log.d(TAG, "Relay closed (${relay.url}): $reason")
                relay.isConnected = false
                relay.webSocket = null
                scheduleReconnect(relay)
            }
        })
    }
    
    /**
     * Schedule an automatic reconnection with exponential backoff.
     */
    private fun scheduleReconnect(relay: RelayConnection) {
        if (!shouldBeConnected) return
        
        val delayMs = minOf(
            RECONNECT_BASE_DELAY_MS * (1L shl minOf(relay.retryCount, 5)),
            RECONNECT_MAX_DELAY_MS
        )
        relay.retryCount++
        
        Log.d(TAG, "⏳ Reconnecting to ${relay.url} in ${delayMs}ms (attempt ${relay.retryCount})")
        
        scope.launch {
            delay(delayMs)
            if (shouldBeConnected && !relay.isConnected) {
                connectToRelay(relay)
            }
        }
    }
    
    fun disconnect() {
        shouldBeConnected = false
        for (relay in relays) {
            relay.webSocket?.close(1000, "Disconnect")
            relay.webSocket = null
            relay.isConnected = false
        }
        relays.clear()
    }
    
    fun resetKey(context: Context): String {
        disconnect()
        val newPrivateKeyHex = PreferencesManager.resetPrivateKey(context)
        val privateKeyBytes = hexToBytes(newPrivateKeyHex)
        keyPair = KeyPair(privateKeyBytes)
        signer = NostrSignerInternal(keyPair)
        return keyPair.pubKey.toHexKey()
    }
    
    private fun subscribeAll(ws: WebSocket) {
        subscribeToDMs(ws)
        subscribeToGlobalChat(ws)
        subscribeToUserProfiles(ws)
        subscribeToGroupChat(ws)
    }
    
    private fun subscribeToDMs(ws: WebSocket) {
        val myPub = myPubKeyHex
        
        val filter1 = """{"kinds":[4],"limit":100,"#p":["$myPub"]}"""
        ws.send("""["REQ","sub_dm_in",$filter1]""")
        
        val filter2 = """{"kinds":[4],"limit":100,"authors":["$myPub"]}"""
        ws.send("""["REQ","sub_dm_out",$filter2]""")
        
        Log.d(TAG, "Subscribed to DMs on relay")
    }
    
    private fun subscribeToGlobalChat(ws: WebSocket) {
        val filter = """{"kinds":[$KIND_GLOBAL_CHAT],"limit":100,"#c":["$APP_TAG"]}"""
        ws.send("""["REQ","sub_global",$filter]""")
        Log.d(TAG, "Subscribed to Global Chat (kind $KIND_GLOBAL_CHAT)")
    }
    
    private fun subscribeToUserProfiles(ws: WebSocket) {
        val filter = """{"kinds":[$KIND_APP_USERNAME],"limit":500,"#c":["$APP_TAG"]}"""
        ws.send("""["REQ","sub_profiles",$filter]""")
        Log.d(TAG, "Subscribed to User Profiles (kind $KIND_APP_USERNAME)")
    }
    
    /**
     * Subscribe to group chat events (kind 20002)
     */
    private fun subscribeToGroupChat(ws: WebSocket) {
        val filter = """{"kinds":[$KIND_GROUP_CHAT],"limit":200,"#c":["$APP_TAG"]}"""
        ws.send("""["REQ","sub_groups",$filter]""")
        Log.d(TAG, "Subscribed to Group Chat (kind $KIND_GROUP_CHAT)")
    }
    
    private fun handleMessage(text: String) {
        // Handle EVENT messages
        if (text.startsWith("[\"EVENT\"")) {
            try {
                val jsonStart = text.indexOf("{")
                val jsonEnd = text.lastIndexOf("}") + 1
                if (jsonStart < 0 || jsonEnd <= jsonStart) return
                
                val event = Event.fromJson(text.substring(jsonStart, jsonEnd))
                
                // Deduplicate: skip if we already processed this event from another relay
                if (!processedEventIds.add(event.id)) {
                    return // Already processed
                }
                
                // Trim dedup cache if too large
                if (processedEventIds.size > MAX_PROCESSED_IDS) {
                    val excess = processedEventIds.size - MAX_PROCESSED_IDS
                    val iterator = processedEventIds.iterator()
                    repeat(excess) {
                        if (iterator.hasNext()) {
                            iterator.next()
                            iterator.remove()
                        }
                    }
                }
                
                when (event.kind) {
                    4 -> {
                        Log.d(TAG, "Received DM from ${event.pubKey.take(8)}")
                        processDM(event)
                    }
                    KIND_GLOBAL_CHAT -> {
                        Log.d(TAG, "Received Global Chat from ${event.pubKey.take(8)}")
                        processGlobalChat(event)
                    }
                    KIND_GROUP_CHAT -> {
                        Log.d(TAG, "Received Group Chat from ${event.pubKey.take(8)}")
                        processGroupChat(event)
                    }
                    KIND_APP_USERNAME -> {
                        Log.d(TAG, "Received User Profile from ${event.pubKey.take(8)}: ${event.content}")
                        processUserProfile(event)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Parse error: ${e.message}")
            }
        }
        // Handle OK messages (event acceptance confirmations)
        else if (text.startsWith("[\"OK\"")) {
            Log.d(TAG, "Event accepted: $text")
        }
        // Handle NOTICE messages
        else if (text.startsWith("[\"NOTICE\"")) {
            Log.w(TAG, "Relay notice: $text")
        }
    }
    
    private fun processDM(event: Event) {
        if (event.pubKey == myPubKeyHex) return
        
        scope.launch {
            try {
                val decrypted = try {
                    signer.decrypt(event.content, event.pubKey)
                        .replace("[//]: # (nip18)\n", "")
                        .replace("[//]: # (nip18)", "")
                        .trim()
                } catch (e: Exception) {
                    Log.e(TAG, "Decryption failed for event ${event.id.take(8)} from ${event.pubKey.take(8)}: ${e.message}")
                    "⚠️ Şifre çözülemedi"
                }
                
                Log.d(TAG, "Decrypted DM from ${event.pubKey.take(8)}: ${decrypted.take(30)}...")
                
                when {
                    decrypted.startsWith(PREFIX_CONTACT_REQ) -> {
                        val name = decrypted.removePrefix(PREFIX_CONTACT_REQ)
                        Log.d(TAG, "📩 Contact REQUEST from ${event.pubKey.take(8)} with name: $name")
                        _contactRequests.emit(ContactRequestEvent(event.pubKey, name))
                        // Also emit as profile so the name gets saved
                        if (name.isNotBlank()) {
                            _userProfiles.emit(UserProfile(
                                pubKeyHex = event.pubKey,
                                username = name
                            ))
                        }
                    }
                    decrypted.startsWith(PREFIX_CONTACT_ACC) -> {
                        // Contact accepted - extract their username and emit as a profile
                        val name = decrypted.removePrefix(PREFIX_CONTACT_ACC)
                        Log.d(TAG, "✅ Contact ACCEPTED from ${event.pubKey.take(8)} with name: $name")
                        // Emit contact acceptance event
                        _contactAccepted.emit(event.pubKey)
                        if (name.isNotBlank()) {
                            _userProfiles.emit(UserProfile(
                                pubKeyHex = event.pubKey,
                                username = name
                            ))
                        }
                    }
                    decrypted.startsWith(PREFIX_MSG) -> {
                        // Format: MSG:username:content
                        val parts = decrypted.removePrefix(PREFIX_MSG).split(":", limit = 2)
                        if (parts.size >= 2) {
                            val senderUsername = parts[0]
                            val actualContent = parts[1]
                            
                            // Emit username update
                            if (senderUsername.isNotBlank()) {
                                _userProfiles.emit(UserProfile(
                                    pubKeyHex = event.pubKey,
                                    username = senderUsername
                                ))
                                Log.d(TAG, "Updated username from message: ${event.pubKey.take(8)} -> $senderUsername")
                            }
                            
                            // Emit the actual message
                            _incomingMessages.emit(IncomingMessage(
                                id = event.id,
                                content = actualContent,
                                timestamp = event.createdAt,
                                senderPubKeyHex = event.pubKey
                            ))
                        } else {
                            // Malformed MSG, treat as regular message
                            _incomingMessages.emit(IncomingMessage(
                                id = event.id,
                                content = decrypted.removePrefix(PREFIX_MSG),
                                timestamp = event.createdAt,
                                senderPubKeyHex = event.pubKey
                            ))
                        }
                    }
                    decrypted.startsWith(PREFIX_GROUP_INV) -> {
                        // Format: GINV:groupId:groupName
                        val parts = decrypted.removePrefix(PREFIX_GROUP_INV).split(":", limit = 2)
                        if (parts.size >= 2) {
                            val groupId = parts[0]
                            val groupName = parts[1]
                            Log.d(TAG, "📩 Group INVITE from ${event.pubKey.take(8)} for group: $groupName ($groupId)")
                            _groupInvites.emit(GroupInviteEvent(
                                groupId = groupId,
                                groupName = groupName,
                                fromPubKeyHex = event.pubKey
                            ))
                        }
                    }
                    decrypted.startsWith(PREFIX_GROUP_ACC) -> {
                        // Format: GACC:groupId
                        val groupId = decrypted.removePrefix(PREFIX_GROUP_ACC)
                        Log.d(TAG, "✅ Group invite ACCEPTED by ${event.pubKey.take(8)} for group: $groupId")
                        _groupInviteAccepted.emit(Pair(groupId, event.pubKey))
                    }
                    else -> {
                        _incomingMessages.emit(IncomingMessage(
                            id = event.id,
                            content = decrypted,
                            timestamp = event.createdAt,
                            senderPubKeyHex = event.pubKey
                        ))
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "DM process error: ${e.message}")
            }
        }
    }
    
    private fun processGlobalChat(event: Event) {
        // Verify app tag exists
        if (!hasAppTag(event)) {
            Log.d(TAG, "Global chat event missing app tag, ignoring")
            return
        }
        
        scope.launch {
            _globalChatMessages.emit(GlobalChatMessage(
                id = event.id,
                content = event.content,
                senderPubKeyHex = event.pubKey,
                timestamp = event.createdAt
            ))
        }
    }
    
    private fun processUserProfile(event: Event) {
        // Verify both app tag and correct d-tag exist
        if (!hasAppTag(event)) {
            Log.d(TAG, "User profile missing app tag, ignoring")
            return
        }
        if (!hasDTag(event, APP_PROFILE_D_TAG)) {
            Log.d(TAG, "User profile missing d-tag, ignoring")
            return
        }
        
        scope.launch {
            try {
                val json = JSONObject(event.content)
                val username = json.optString("username", "")
                Log.d(TAG, "Parsed username: '$username' for ${event.pubKey.take(8)}")
                if (username.isNotBlank()) {
                    _userProfiles.emit(UserProfile(
                        pubKeyHex = event.pubKey,
                        username = username
                    ))
                    Log.d(TAG, "Emitted UserProfile: ${event.pubKey.take(8)} -> $username")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Profile parse error: ${e.message}")
            }
        }
    }
    
    /**
     * Process incoming group chat events
     */
    private fun processGroupChat(event: Event) {
        if (!hasAppTag(event)) {
            Log.d(TAG, "Group chat event missing app tag, ignoring")
            return
        }
        
        val groupId = event.tags.firstOrNull { it.size >= 2 && it[0] == "group" }?.get(1) ?: return
        
        scope.launch {
            try {
                val json = JSONObject(event.content)
                val content = json.optString("text", "")
                val senderName = json.optString("senderName", event.pubKey.take(8) + "...")
                
                _groupMessages.emit(GroupMessageEvent(
                    id = event.id,
                    groupId = groupId,
                    content = content,
                    senderPubKeyHex = event.pubKey,
                    senderName = senderName,
                    timestamp = event.createdAt
                ))
            } catch (e: Exception) {
                Log.e(TAG, "Group chat parse error: ${e.message}")
            }
        }
    }
    
    private fun hasAppTag(event: Event): Boolean {
        return event.tags.any { tag ->
            tag.size >= 2 && ((tag[0] == "c" && tag[1] == APP_TAG) || (tag[0] == "app" && tag[1] == APP_TAG))
        }
    }
    
    private fun hasDTag(event: Event, value: String): Boolean {
        return event.tags.any { tag ->
            tag.size >= 2 && tag[0] == "d" && tag[1] == value
        }
    }
    
    /**
     * Send data to ALL connected relays for maximum delivery probability.
     */
    private fun sendToAllRelays(message: String) {
        var sentCount = 0
        for (relay in relays) {
            if (relay.isConnected && relay.webSocket != null) {
                relay.webSocket?.send(message)
                sentCount++
            }
        }
        Log.d(TAG, "Sent to $sentCount/${relays.size} relays")
    }
    
    fun sendPrivateMessage(content: String, toPubHex: String) {
        scope.launch {
            try {
                val template = PrivateDmEvent.build(
                    toUser = PTag(toPubHex),
                    message = content,
                    signer = signer,
                    createdAt = System.currentTimeMillis() / 1000,
                    replyingTo = null
                )
                
                val signed = signer.sign(template)
                val eventMessage = """["EVENT",${signed.toJson()}]"""
                sendToAllRelays(eventMessage)
                Log.d(TAG, "Sent DM to ${toPubHex.take(8)}")
            } catch (e: Exception) {
                Log.e(TAG, "Send DM error: ${e.message}")
            }
        }
    }
    
    fun sendContactRequest(toPubHex: String, myName: String = "User") {
        sendPrivateMessage("$PREFIX_CONTACT_REQ$myName", toPubHex)
    }
    
    fun acceptContactRequest(toPubHex: String, myName: String = "User") {
        sendPrivateMessage("$PREFIX_CONTACT_ACC$myName", toPubHex)
    }
    
    /**
     * Send a message with username included for automatic sync
     * Format: MSG:username:content
     */
    fun sendMessageWithUsername(content: String, toPubHex: String, username: String) {
        val messageWithUsername = "$PREFIX_MSG$username:$content"
        sendPrivateMessage(messageWithUsername, toPubHex)
    }
    
    /**
     * Send a group invite to a user via DM
     * Format: GINV:groupId:groupName
     */
    fun sendGroupInvite(toPubHex: String, groupId: String, groupName: String) {
        sendPrivateMessage("$PREFIX_GROUP_INV$groupId:$groupName", toPubHex)
    }
    
    /**
     * Accept a group invite via DM
     * Format: GACC:groupId
     */
    fun acceptGroupInvite(toPubHex: String, groupId: String) {
        sendPrivateMessage("$PREFIX_GROUP_ACC$groupId", toPubHex)
    }
    
    /**
     * Request a specific user's profile from the network
     */
    fun requestUserProfile(pubKeyHex: String) {
        val filter = """{"kinds":[$KIND_APP_USERNAME],"authors":["$pubKeyHex"],"#c":["$APP_TAG"],"limit":1}"""
        val message = """["REQ","prof_${pubKeyHex.take(8)}",$filter]"""
        sendToAllRelays(message)
        Log.d(TAG, "Requested profile for ${pubKeyHex.take(8)}")
    }
    
    /**
     * Send a message to the app-exclusive global chat (kind 20001)
     */
    fun sendGlobalChatMessage(content: String) {
        scope.launch {
            try {
                val timestamp = System.currentTimeMillis() / 1000
                
                val tags = JSONArray().apply {
                    put(JSONArray().apply {
                        put("c")
                        put(APP_TAG)
                    })
                }
                
                val eventJson = JSONObject().apply {
                    put("pubkey", myPubKeyHex)
                    put("created_at", timestamp)
                    put("kind", KIND_GLOBAL_CHAT)
                    put("tags", tags)
                    put("content", content)
                }
                
                val signedEvent = signEvent(eventJson)
                sendToAllRelays("""["EVENT",$signedEvent]""")
                Log.d(TAG, "Sent Global Chat message")
                
                // Also emit locally so it shows immediately
                val eventId = JSONObject(signedEvent).getString("id")
                _globalChatMessages.emit(GlobalChatMessage(
                    id = eventId,
                    content = content,
                    senderPubKeyHex = myPubKeyHex,
                    timestamp = timestamp
                ))
            } catch (e: Exception) {
                Log.e(TAG, "Global chat send error: ${e.message}")
            }
        }
    }
    
    /**
     * Publish an app-specific username (kind 30078)
     * This does NOT affect standard NIP-01 metadata visible to other clients
     */
    fun publishUsername(username: String) {
        scope.launch {
            try {
                val timestamp = System.currentTimeMillis() / 1000
                val content = JSONObject().apply {
                    put("username", username)
                }.toString()
                
                val tags = JSONArray().apply {
                    // d-tag for parameterized replaceable events
                    put(JSONArray().apply {
                        put("d")
                        put(APP_PROFILE_D_TAG)
                    })
                    put(JSONArray().apply {
                        put("c")
                        put(APP_TAG)
                    })
                }
                
                val eventJson = JSONObject().apply {
                    put("pubkey", myPubKeyHex)
                    put("created_at", timestamp)
                    put("kind", KIND_APP_USERNAME)
                    put("tags", tags)
                    put("content", content)
                }
                
                val signedEvent = signEvent(eventJson)
                sendToAllRelays("""["EVENT",$signedEvent]""")
                Log.d(TAG, "Published username: $username")
                
                // Emit locally
                _userProfiles.emit(UserProfile(
                    pubKeyHex = myPubKeyHex,
                    username = username
                ))
                Log.d(TAG, "Emitted local UserProfile: ${myPubKeyHex.take(8)} -> $username")
            } catch (e: Exception) {
                Log.e(TAG, "Username publish error: ${e.message}")
                e.printStackTrace()
            }
        }
    }
    
    /**
     * Send a message to a group chat (kind 20002)
     */
    fun sendGroupMessage(content: String, groupId: String, senderName: String) {
        scope.launch {
            try {
                val timestamp = System.currentTimeMillis() / 1000
                
                val messageContent = JSONObject().apply {
                    put("text", content)
                    put("senderName", senderName)
                }.toString()
                
                val tags = JSONArray().apply {
                    put(JSONArray().apply {
                        put("c")
                        put(APP_TAG)
                    })
                    put(JSONArray().apply {
                        put("group")
                        put(groupId)
                    })
                }
                
                val eventJson = JSONObject().apply {
                    put("pubkey", myPubKeyHex)
                    put("created_at", timestamp)
                    put("kind", KIND_GROUP_CHAT)
                    put("tags", tags)
                    put("content", messageContent)
                }
                
                val signedEvent = signEvent(eventJson)
                sendToAllRelays("""["EVENT",$signedEvent]""")
                Log.d(TAG, "Sent Group message to group $groupId")
                
                // Emit locally so it shows immediately
                val eventId = JSONObject(signedEvent).getString("id")
                _groupMessages.emit(GroupMessageEvent(
                    id = eventId,
                    groupId = groupId,
                    content = content,
                    senderPubKeyHex = myPubKeyHex,
                    senderName = senderName,
                    timestamp = timestamp
                ))
            } catch (e: Exception) {
                Log.e(TAG, "Group message send error: ${e.message}")
            }
        }
    }
    
    private fun signEvent(eventJson: JSONObject): String {
        // Create serialization for signing
        val pubkey = eventJson.getString("pubkey")
        val createdAt = eventJson.getLong("created_at")
        val kind = eventJson.getInt("kind")
        val tags = eventJson.getJSONArray("tags")
        val content = eventJson.getString("content")
        
        // NIP-01 serialization: [0,<pubkey>,<created_at>,<kind>,<tags>,<content>]
        val serialized = JSONArray().apply {
            put(0)
            put(pubkey)
            put(createdAt)
            put(kind)
            put(tags)
            put(content)
        }.toString()
        
        val eventId = sha256Hex(serialized)
        val eventIdBytes = hexToBytes(eventId)
        
        // Sign with Schnorr using secp256k1
        val signature = fr.acinq.secp256k1.Secp256k1.signSchnorr(eventIdBytes, keyPair.privKey!!, null)
        val signatureHex = signature.joinToString("") { "%02x".format(it) }
        
        eventJson.put("id", eventId)
        eventJson.put("sig", signatureHex)
        
        Log.d(TAG, "Signed event: id=${eventId.take(12)}..., sig=${signatureHex.take(12)}...")
        
        return eventJson.toString()
    }
    
    private fun sha256Hex(input: String): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val digest = md.digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
    
    private fun hexToBytes(hex: String): ByteArray {
        val data = ByteArray(hex.length / 2)
        for (i in data.indices) {
            data[i] = ((Character.digit(hex[i * 2], 16) shl 4) + 
                       Character.digit(hex[i * 2 + 1], 16)).toByte()
        }
        return data
    }
}

package com.example.message_test.repository

import android.util.Log
import com.example.message_test.data.UserProfileDao
import com.example.message_test.data.UserProfileEntity
import com.example.message_test.network.NostrDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Repository for managing app-specific usernames.
 * Uses custom event kind 30078 - not visible to other Nostr clients.
 */
class UserProfileRepository(
    private val userProfileDao: UserProfileDao,
    private val nostrDataSource: NostrDataSource
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    
    companion object {
        private const val TAG = "UserProfileRepo"
    }
    
    init {
        observeIncomingProfiles()
    }
    
    /**
     * Observe username for a specific public key
     */
    fun observeUsername(pubKeyHex: String): Flow<String?> {
        return userProfileDao.observeUserProfile(pubKeyHex).map { it?.username }
    }
    
    /**
     * Get username synchronously (for display purposes)
     * Returns shortened hex if no custom username is set
     */
    suspend fun getUsernameOrDefault(pubKeyHex: String): String {
        val username = userProfileDao.getUsername(pubKeyHex)
        Log.d(TAG, "getUsernameOrDefault($pubKeyHex): $username")
        return username ?: "${pubKeyHex.take(8)}..."
    }
    
    /**
     * Set my app-specific username and publish it to the network
     */
    suspend fun setMyUsername(username: String) {
        val myPubKeyHex = nostrDataSource.myPubKeyHex
        Log.d(TAG, "Setting my username: $username for ${myPubKeyHex.take(12)}")
        
        // Save locally
        userProfileDao.insertOrUpdate(UserProfileEntity(
            pubKeyHex = myPubKeyHex,
            username = username,
            updatedAt = System.currentTimeMillis()
        ))
        Log.d(TAG, "Saved username locally")
        
        // Publish to network
        nostrDataSource.publishUsername(username)
        Log.d(TAG, "Published username to network")
    }
    
    /**
     * Get my current app-specific username
     */
    suspend fun getMyUsername(): String? {
        val username = userProfileDao.getUsername(nostrDataSource.myPubKeyHex)
        Log.d(TAG, "getMyUsername(): $username")
        return username
    }
    
    /**
     * Observe incoming username updates from the network
     */
    private fun observeIncomingProfiles() {
        scope.launch {
            Log.d(TAG, "Starting to observe incoming profiles...")
            nostrDataSource.userProfiles.collect { profile ->
                Log.d(TAG, "Received profile update: ${profile.pubKeyHex.take(12)} -> ${profile.username}")
                userProfileDao.insertOrUpdate(UserProfileEntity(
                    pubKeyHex = profile.pubKeyHex,
                    username = profile.username,
                    updatedAt = System.currentTimeMillis()
                ))
                Log.d(TAG, "Saved profile to database")
            }
        }
    }
}

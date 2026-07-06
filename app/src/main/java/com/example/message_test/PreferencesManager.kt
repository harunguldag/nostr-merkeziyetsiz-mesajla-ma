package com.example.message_test

import android.content.Context
import android.content.SharedPreferences
import com.vitorpamplona.quartz.nip01Core.core.toHexKey
import com.vitorpamplona.quartz.nip01Core.crypto.KeyPair

/**
 * Manages persistent storage for app preferences including private key.
 */
object PreferencesManager {
    private const val PREFS_NAME = "nostr_prefs"
    private const val KEY_PRIVATE_KEY = "private_key_hex"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Returns the stored private key hex, or generates and stores a new one if none exists.
     */
    fun getOrCreatePrivateKey(context: Context): String {
        val prefs = getPrefs(context)
        val existing = prefs.getString(KEY_PRIVATE_KEY, null)
        
        if (existing != null && existing.isNotBlank()) {
            return existing
        }

        val newKeyPair = KeyPair()
        val privateKeyHex = newKeyPair.privKey?.toHexKey() ?: throw IllegalStateException("Failed to generate private key")
        
        prefs.edit().putString(KEY_PRIVATE_KEY, privateKeyHex).apply()
        return privateKeyHex
    }

    /**
     * Gets the stored private key without creating a new one.
     */
    fun getPrivateKey(context: Context): String? {
        return getPrefs(context).getString(KEY_PRIVATE_KEY, null)
    }

    /**
     * Resets the private key by generating a new one.
     */
    fun resetPrivateKey(context: Context): String {
        val newKeyPair = KeyPair()
        val privateKeyHex = newKeyPair.privKey?.toHexKey() ?: throw IllegalStateException("Failed to generate private key")
        
        getPrefs(context).edit().putString(KEY_PRIVATE_KEY, privateKeyHex).apply()
        return privateKeyHex
    }
}

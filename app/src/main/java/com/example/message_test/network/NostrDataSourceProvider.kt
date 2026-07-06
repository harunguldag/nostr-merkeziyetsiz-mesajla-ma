package com.example.message_test.network

import android.content.Context

/**
 * Singleton provider for NostrDataSource.
 * Ensures only one WebSocket connection exists across the entire app.
 */
object NostrDataSourceProvider {
    @Volatile
    private var instance: NostrDataSource? = null
    
    fun getInstance(context: Context): NostrDataSource {
        return instance ?: synchronized(this) {
            instance ?: NostrDataSource(context.applicationContext).also { instance = it }
        }
    }
    
    /**
     * Clear the instance (useful for testing or resetting connection)
     */
    fun clearInstance() {
        synchronized(this) {
            instance?.disconnect()
            instance = null
        }
    }
}

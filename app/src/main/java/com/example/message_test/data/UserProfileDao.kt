package com.example.message_test.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * DAO for app-specific user profiles (usernames).
 */
@Dao
interface UserProfileDao {
    
    @Query("SELECT * FROM user_profiles WHERE pubKeyHex = :pubKeyHex")
    fun observeUserProfile(pubKeyHex: String): Flow<UserProfileEntity?>
    
    @Query("SELECT * FROM user_profiles WHERE pubKeyHex = :pubKeyHex")
    suspend fun getUserProfile(pubKeyHex: String): UserProfileEntity?
    
    @Query("SELECT username FROM user_profiles WHERE pubKeyHex = :pubKeyHex")
    suspend fun getUsername(pubKeyHex: String): String?
    
    @Query("SELECT * FROM user_profiles")
    fun observeAllProfiles(): Flow<List<UserProfileEntity>>
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(profile: UserProfileEntity)
    
    @Query("DELETE FROM user_profiles WHERE pubKeyHex = :pubKeyHex")
    suspend fun delete(pubKeyHex: String)
}

package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface UserAccountDao {
    @Query("SELECT * FROM user_accounts WHERE uid = :uid LIMIT 1")
    fun observeByUid(uid: String): Flow<UserAccountEntity?>

    @Query("SELECT * FROM user_accounts WHERE identifierNormalized = :identifierNormalized LIMIT 1")
    suspend fun findByNormalizedIdentifier(identifierNormalized: String): UserAccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAccount(account: UserAccountEntity)

    @Query("SELECT COUNT(*) FROM user_accounts")
    suspend fun countAccounts(): Int
}

@Dao
interface CreatorProfileDao {
    @Query("SELECT * FROM creator_profiles WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<CreatorProfileEntity?>

    @Query("SELECT * FROM creator_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfileOnce(userId: String): CreatorProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: CreatorProfileEntity)
}

@Dao
interface ViralScriptDao {
    @Query("SELECT * FROM viral_scripts WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeScripts(userId: String): Flow<List<ViralScriptEntity>>

    @Query("SELECT * FROM viral_scripts WHERE id = :scriptId AND userId = :userId LIMIT 1")
    suspend fun getScriptById(userId: String, scriptId: String): ViralScriptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScript(script: ViralScriptEntity)

    @Query("UPDATE viral_scripts SET filmed = :filmed, updatedAtMs = :updatedAtMs WHERE id = :scriptId AND userId = :userId")
    suspend fun updateFilmedStatus(userId: String, scriptId: String, filmed: Boolean, updatedAtMs: Long)

    @Query("DELETE FROM viral_scripts WHERE id = :scriptId AND userId = :userId")
    suspend fun deleteScript(userId: String, scriptId: String)
}

@Dao
interface VideoAnalysisDao {
    @Query("SELECT * FROM video_analyses WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeAnalyses(userId: String): Flow<List<VideoAnalysisEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnalysis(analysis: VideoAnalysisEntity)

    @Query("DELETE FROM video_analyses WHERE id = :analysisId AND userId = :userId")
    suspend fun deleteAnalysis(userId: String, analysisId: String)
}

@Dao
interface SocialAccountAuditDao {
    @Query("SELECT * FROM social_account_audits WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeAccountAudits(userId: String): Flow<List<SocialAccountAuditEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccountAudit(audit: SocialAccountAuditEntity)

    @Query("DELETE FROM social_account_audits WHERE id = :auditId AND userId = :userId")
    suspend fun deleteAccountAudit(userId: String, auditId: String)
}

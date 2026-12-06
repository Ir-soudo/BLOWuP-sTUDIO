package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserAccountEntity::class,
        CreatorProfileEntity::class,
        ViralScriptEntity::class,
        VideoAnalysisEntity::class,
        SocialAccountAuditEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(StringListConverter::class, ScriptSequenceListConverter::class)
abstract class BlowUpDatabase : RoomDatabase() {
    abstract fun userAccountDao(): UserAccountDao
    abstract fun creatorProfileDao(): CreatorProfileDao
    abstract fun viralScriptDao(): ViralScriptDao
    abstract fun videoAnalysisDao(): VideoAnalysisDao
    abstract fun socialAccountAuditDao(): SocialAccountAuditDao

    companion object {
        @Volatile
        private var instance: BlowUpDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE viral_scripts ADD COLUMN sequences TEXT NOT NULL DEFAULT '[]'"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS social_account_audits (
                        id TEXT NOT NULL PRIMARY KEY,
                        userId TEXT NOT NULL,
                        platform TEXT NOT NULL,
                        accountIdentifier TEXT NOT NULL,
                        displayHandle TEXT NOT NULL,
                        accountUrl TEXT,
                        nicheOrTheme TEXT NOT NULL,
                        handleSource TEXT NOT NULL,
                        followers INTEGER NOT NULL,
                        avgViewsPerPost INTEGER NOT NULL,
                        postsPerWeek INTEGER NOT NULL,
                        engagementRatePercent REAL NOT NULL,
                        dominantFormats TEXT NOT NULL,
                        followersSource TEXT NOT NULL,
                        viewsSource TEXT NOT NULL,
                        frequencySource TEXT NOT NULL,
                        engagementSource TEXT NOT NULL,
                        overallScore INTEGER NOT NULL,
                        hookRetentionScore INTEGER NOT NULL,
                        formatFitScore INTEGER NOT NULL,
                        consistencyScore INTEGER NOT NULL,
                        conversionScore INTEGER NOT NULL,
                        projectedPostAuditScore INTEGER NOT NULL,
                        strengths TEXT NOT NULL,
                        growthBlockers TEXT NOT NULL,
                        platformOpportunities TEXT NOT NULL,
                        recommendedFormats TEXT NOT NULL,
                        recommendedCadencePerWeek INTEGER NOT NULL,
                        editorialAngles TEXT NOT NULL,
                        priorityActionPlan TEXT NOT NULL,
                        beforeSummary TEXT NOT NULL,
                        afterSummary TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_social_account_audits_userId_createdAtMs ON social_account_audits(userId, createdAtMs)"
                )
            }
        }

        fun getInstance(context: Context): BlowUpDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BlowUpDatabase::class.java,
                    "blowup_studio.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

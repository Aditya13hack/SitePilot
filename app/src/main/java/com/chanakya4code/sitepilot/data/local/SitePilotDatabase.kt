package com.chanakya4code.sitepilot.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SnagTicketEntity::class, SyncLogEntity::class, UserProfileEntity::class],
    version = 2,
    exportSchema = true
)
abstract class SitePilotDatabase : RoomDatabase() {
    abstract fun snagTicketDao(): SnagTicketDao
    abstract fun syncLogDao(): SyncLogDao
    abstract fun userProfileDao(): UserProfileDao

    companion object {
        private const val DB_NAME = "sitepilot.db"

        /**
         * Non-destructive migration preserving all existing v1 snag tickets and sync logs
         * while adding offline user profiles and ECDSA audit columns.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN siteCode TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN createdByProfileId TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN createdByRole TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN createdByPublicKey TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN createdByBadge TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN creationSignature TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN resolvedByProfileId TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN resolvedByRole TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN resolvedByPublicKey TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN resolvedByBadge TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN resolutionSignature TEXT")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN signatureVerified TEXT NOT NULL DEFAULT 'UNSIGNED'")
                db.execSQL("ALTER TABLE snag_tickets ADD COLUMN resolutionVerified TEXT NOT NULL DEFAULT 'UNSIGNED'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_profiles (
                        profileId TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        role TEXT NOT NULL,
                        tradeOrTeam TEXT NOT NULL,
                        siteCode TEXT NOT NULL,
                        badgeFingerprint TEXT NOT NULL,
                        publicKeyBase64 TEXT NOT NULL,
                        pinSaltBase64 TEXT,
                        pinHashBase64 TEXT,
                        createdAtEpochMs INTEGER NOT NULL,
                        lastActiveEpochMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_user_profiles_badgeFingerprint ON user_profiles (badgeFingerprint)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_user_profiles_lastActiveEpochMs ON user_profiles (lastActiveEpochMs)")
            }
        }

        fun create(context: Context): SitePilotDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SitePilotDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}

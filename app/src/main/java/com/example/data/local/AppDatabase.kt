package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChatEntity::class,
        MessageEntity::class,
        ContactEntity::class,
        StatusEntity::class,
        ChannelEntity::class,
        CommunityEntity::class,
        CallLogEntity::class,
        AiConversationEntity::class,
        AiMessageEntity::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun updatesDao(): UpdatesDao
    abstract fun communityDao(): CommunityDao
    abstract fun callLogDao(): CallLogDao
    abstract fun aiDao(): AiDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN peerUserId TEXT")
                db.execSQL("ALTER TABLE chats ADD COLUMN peerPhoneE164 TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS contacts (
                        phoneE164 TEXT NOT NULL PRIMARY KEY,
                        displayName TEXT NOT NULL,
                        username TEXT,
                        avatarUrl TEXT,
                        aboutText TEXT,
                        remoteUserId TEXT,
                        isRegistered INTEGER NOT NULL DEFAULT 0,
                        isOnline INTEGER NOT NULL DEFAULT 0,
                        lastSeenText TEXT,
                        isFromPhoneBook INTEGER NOT NULL DEFAULT 0,
                        lastContactedAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN isMuted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE messages ADD COLUMN replyToMessageId TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN replyToText TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN replyToSender TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN isStarred INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN isEdited INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN isDeletedForEveryone INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN reactionEmoji TEXT")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ai_conversations (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        providerType TEXT NOT NULL DEFAULT 'GEMINI_FREE',
                        modelId TEXT NOT NULL DEFAULT 'gemini-4-hydrogen',
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS ai_messages (
                        id TEXT NOT NULL PRIMARY KEY,
                        conversationId TEXT NOT NULL,
                        role TEXT NOT NULL,
                        text TEXT NOT NULL,
                        imageUri TEXT,
                        modelUsed TEXT,
                        latencyMs INTEGER NOT NULL DEFAULT 0,
                        timestamp INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(conversationId) REFERENCES ai_conversations(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_ai_messages_conversationId_timestamp ON ai_messages(conversationId, timestamp)"
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN disappearingDurationHours INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE chats ADD COLUMN communityId TEXT")
                db.execSQL("ALTER TABLE chats ADD COLUMN isAnnouncementChannel INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE messages ADD COLUMN mediaUri TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaMimeType TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaName TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaDurationSec INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN expiresAt INTEGER")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS statuses (
                        id TEXT NOT NULL PRIMARY KEY,
                        authorName TEXT NOT NULL,
                        authorPhone TEXT,
                        isMine INTEGER NOT NULL DEFAULT 0,
                        type TEXT NOT NULL DEFAULT 'text',
                        text TEXT NOT NULL DEFAULT '',
                        imageUri TEXT,
                        backgroundColorHex INTEGER NOT NULL DEFAULT 4278222953,
                        viewerNamesCsv TEXT NOT NULL DEFAULT '',
                        viewCount INTEGER NOT NULL DEFAULT 0,
                        isViewed INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        expiresAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS channels (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        followerCount INTEGER NOT NULL DEFAULT 0,
                        isVerified INTEGER NOT NULL DEFAULT 1,
                        isFollowing INTEGER NOT NULL DEFAULT 0,
                        latestPostText TEXT NOT NULL DEFAULT '',
                        latestPostAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS communities (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        announcementChatId TEXT NOT NULL,
                        memberCount INTEGER NOT NULL DEFAULT 1,
                        createdAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS call_logs (
                        id TEXT NOT NULL PRIMARY KEY,
                        peerName TEXT NOT NULL,
                        peerPhone TEXT,
                        chatId TEXT,
                        isVideo INTEGER NOT NULL DEFAULT 0,
                        direction TEXT NOT NULL DEFAULT 'outgoing',
                        durationSec INTEGER NOT NULL DEFAULT 0,
                        timestamp INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN participantPhonesCsv TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "sam_chat_db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

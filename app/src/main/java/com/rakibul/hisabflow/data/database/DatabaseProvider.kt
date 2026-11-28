package com.rakibul.hisabflow.data.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Manual dependency injection (no Hilt): a single Room database instance
 * for the whole app, created lazily on first use.
 */
object DatabaseProvider {
    @Volatile
    private var instance: HisabFlowDatabase? = null

    /**
     * v1 -> v2 (HisabFlow v1.2): adds the ai_chat_messages table for the AI
     * Assistant's chat history. A real migration (not destructive) so an
     * upgrade from v1.1 keeps all existing user data. Columns match the
     * AiChatMessage entity exactly.
     */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `ai_chat_messages` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`role` TEXT NOT NULL, " +
                    "`text` TEXT NOT NULL, " +
                    "`sourceLabel` TEXT NOT NULL, " +
                    "`timestamp` INTEGER NOT NULL)"
            )
        }
    }

    fun get(context: Context): HisabFlowDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                HisabFlowDatabase::class.java,
                "hisabflow.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
                .also { instance = it }
        }
    }
}

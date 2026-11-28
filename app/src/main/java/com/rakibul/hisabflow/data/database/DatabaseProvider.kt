package com.rakibul.hisabflow.data.database

import android.content.Context
import androidx.room.Room

/**
 * Manual dependency injection (no Hilt): a single Room database instance
 * for the whole app, created lazily on first use.
 */
object DatabaseProvider {
    @Volatile
    private var instance: HisabFlowDatabase? = null

    fun get(context: Context): HisabFlowDatabase {
        return instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                HisabFlowDatabase::class.java,
                "hisabflow.db"
            )
                // v1 only: a schema change wipes local data rather than
                // crashing. Replace with real migrations before v2.
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}

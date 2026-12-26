package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TrashItemEntity::class, SafeVaultItemEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KgDatabase : RoomDatabase() {
    abstract fun trashDao(): TrashDao
    abstract fun safeVaultDao(): SafeVaultDao

    companion object {
        @Volatile
        private var INSTANCE: KgDatabase? = null

        fun getInstance(context: Context): KgDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KgDatabase::class.java,
                    "kg_manager.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}

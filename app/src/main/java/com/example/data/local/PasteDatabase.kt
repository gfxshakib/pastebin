package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [PasteEntity::class], version = 1, exportSchema = false)
abstract class PasteDatabase : RoomDatabase() {
    abstract fun pasteDao(): PasteDao

    companion object {
        @Volatile
        private var INSTANCE: PasteDatabase? = null

        fun getInstance(context: Context): PasteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PasteDatabase::class.java,
                    "pastebox_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

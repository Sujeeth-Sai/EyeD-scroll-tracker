package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SessionEntity::class], version = 1, exportSchema = false)
abstract class EyeDDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        private const val DB_NAME = "eyed_wellbeing.db"

        @Volatile
        private var instance: EyeDDatabase? = null

        fun getInstance(context: Context): EyeDDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    EyeDDatabase::class.java,
                    DB_NAME
                ).build().also { instance = it }
            }
        }
    }
}

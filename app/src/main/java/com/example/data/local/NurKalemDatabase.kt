package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocalNoteEntity::class,
        LocalFolderEntity::class,
        LocalAudioAttachment::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NurKalemDatabase : RoomDatabase() {
    abstract fun noteDao(): NoteDao

    companion object {
        @Volatile
        private var INSTANCE: NurKalemDatabase? = null

        fun getInstance(context: Context): NurKalemDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NurKalemDatabase::class.java,
                    "nurkalem_offline.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

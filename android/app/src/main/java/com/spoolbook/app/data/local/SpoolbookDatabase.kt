package com.spoolbook.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SpoolEntity::class, PrintEntity::class, AdjustmentEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class SpoolbookDatabase : RoomDatabase() {
    abstract fun spoolDao(): SpoolDao
    abstract fun printDao(): PrintDao
    abstract fun adjustmentDao(): AdjustmentDao

    companion object {
        @Volatile
        private var instance: SpoolbookDatabase? = null

        fun getInstance(context: Context): SpoolbookDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpoolbookDatabase::class.java,
                    "spoolbook.db",
                ).build().also { instance = it }
            }
    }
}

package com.spoolbook.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SpoolEntity::class, PrintEntity::class, AdjustmentEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class SpoolbookDatabase : RoomDatabase() {
    abstract fun spoolDao(): SpoolDao

    abstract fun printDao(): PrintDao

    abstract fun adjustmentDao(): AdjustmentDao

    companion object {
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE spools ADD COLUMN revision INTEGER NOT NULL DEFAULT 1")
                    db.execSQL("ALTER TABLE prints ADD COLUMN revision INTEGER NOT NULL DEFAULT 1")
                    db.execSQL("ALTER TABLE adjustments ADD COLUMN revision INTEGER NOT NULL DEFAULT 1")
                }
            }

        @Volatile
        private var instance: SpoolbookDatabase? = null

        fun getInstance(context: Context): SpoolbookDatabase =
            instance ?: synchronized(this) {
                instance ?: Room
                    .databaseBuilder(
                        context.applicationContext,
                        SpoolbookDatabase::class.java,
                        "spoolbook.db",
                    ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}

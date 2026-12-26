package com.spoolbook.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [SpoolEntity::class, PrintEntity::class, AdjustmentEntity::class, AmsGroupEntity::class],
    version = 4,
    exportSchema = true,
)
abstract class SpoolbookDatabase : RoomDatabase() {
    abstract fun spoolDao(): SpoolDao

    abstract fun printDao(): PrintDao

    abstract fun adjustmentDao(): AdjustmentDao

    abstract fun amsGroupDao(): AmsGroupDao

    companion object {
        val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE spools ADD COLUMN revision INTEGER NOT NULL DEFAULT 1")
                    db.execSQL("ALTER TABLE prints ADD COLUMN revision INTEGER NOT NULL DEFAULT 1")
                    db.execSQL("ALTER TABLE adjustments ADD COLUMN revision INTEGER NOT NULL DEFAULT 1")
                }
            }

        val MIGRATION_2_3 =
            object : Migration(2, 3) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE spools ADD COLUMN labels TEXT")
                }
            }

        val MIGRATION_3_4 =
            object : Migration(3, 4) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE prints ADD COLUMN amsPrintId TEXT")
                    db.execSQL("CREATE INDEX IF NOT EXISTS index_prints_amsPrintId ON prints(amsPrintId)")
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS ams_groups (
                            id TEXT NOT NULL PRIMARY KEY,
                            name TEXT NOT NULL,
                            spoolIds TEXT NOT NULL,
                            notes TEXT,
                            createdAt TEXT NOT NULL,
                            updatedAt TEXT NOT NULL,
                            revision INTEGER NOT NULL DEFAULT 1
                        )
                        """.trimIndent(),
                    )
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
                    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
    }
}

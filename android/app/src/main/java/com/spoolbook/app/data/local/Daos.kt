package com.spoolbook.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.MapColumn
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SpoolDao {
    @Query("SELECT * FROM spools ORDER BY createdAt, id")
    fun observeAll(): Flow<List<SpoolEntity>>

    @Query("SELECT * FROM spools ORDER BY createdAt, id")
    suspend fun getAll(): List<SpoolEntity>

    @Query("SELECT id, revision FROM spools")
    suspend fun revisions(): Map<
        @MapColumn(columnName = "id")
        String,
        @MapColumn(columnName = "revision")
        Long,
    >

    @Query("SELECT * FROM spools WHERE id = :id")
    suspend fun findById(id: String): SpoolEntity?

    @Upsert
    suspend fun upsert(spool: SpoolEntity)

    @Query("DELETE FROM spools WHERE id = :id")
    suspend fun deleteById(id: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(spools: List<SpoolEntity>)

    @Query("DELETE FROM spools")
    suspend fun deleteAll()
}

@Dao
interface PrintDao {
    @Query("SELECT * FROM prints ORDER BY printedAt, id")
    fun observeAll(): Flow<List<PrintEntity>>

    @Query("SELECT * FROM prints ORDER BY createdAt, id")
    suspend fun getAll(): List<PrintEntity>

    @Query("SELECT id, revision FROM prints")
    suspend fun revisions(): Map<
        @MapColumn(columnName = "id")
        String,
        @MapColumn(columnName = "revision")
        Long,
    >

    @Query("SELECT * FROM prints WHERE id = :id")
    suspend fun findById(id: String): PrintEntity?

    @Query("SELECT * FROM prints WHERE amsPrintId = :amsPrintId ORDER BY createdAt, id")
    suspend fun findByAmsPrintId(amsPrintId: String): List<PrintEntity>

    @Query("DELETE FROM prints WHERE amsPrintId = :amsPrintId")
    suspend fun deleteByAmsPrintId(amsPrintId: String)

    @Upsert
    suspend fun upsert(print: PrintEntity)

    @Query("DELETE FROM prints WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM prints")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(prints: List<PrintEntity>)
}

@Dao
interface AdjustmentDao {
    @Query("SELECT * FROM adjustments ORDER BY adjustedAt, id")
    fun observeAll(): Flow<List<AdjustmentEntity>>

    @Query("SELECT * FROM adjustments ORDER BY createdAt, id")
    suspend fun getAll(): List<AdjustmentEntity>

    @Query("SELECT id, revision FROM adjustments")
    suspend fun revisions(): Map<
        @MapColumn(columnName = "id")
        String,
        @MapColumn(columnName = "revision")
        Long,
    >

    @Query("SELECT * FROM adjustments WHERE id = :id")
    suspend fun findById(id: String): AdjustmentEntity?

    @Upsert
    suspend fun upsert(adjustment: AdjustmentEntity)

    @Query("DELETE FROM adjustments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM adjustments")
    suspend fun deleteAll()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(adjustments: List<AdjustmentEntity>)
}

@Dao
interface AmsGroupDao {
    @Query("SELECT * FROM ams_groups ORDER BY createdAt, id")
    fun observeAll(): Flow<List<AmsGroupEntity>>

    @Query("SELECT * FROM ams_groups ORDER BY createdAt, id")
    suspend fun getAll(): List<AmsGroupEntity>

    @Query("SELECT id, revision FROM ams_groups")
    suspend fun revisions(): Map<
        @MapColumn(columnName = "id")
        String,
        @MapColumn(columnName = "revision")
        Long,
    >

    @Query("SELECT * FROM ams_groups WHERE id = :id")
    suspend fun findById(id: String): AmsGroupEntity?

    @Upsert
    suspend fun upsert(group: AmsGroupEntity)

    @Query("DELETE FROM ams_groups WHERE id = :id")
    suspend fun deleteById(id: String)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(groups: List<AmsGroupEntity>)

    @Query("DELETE FROM ams_groups")
    suspend fun deleteAll()
}

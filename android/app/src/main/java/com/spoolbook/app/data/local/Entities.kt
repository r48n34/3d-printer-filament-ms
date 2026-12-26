package com.spoolbook.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "spools")
data class SpoolEntity(
    @PrimaryKey val id: String,
    val name: String,
    val initialWeightG: Double,
    val material: String?,
    val customMaterial: String?,
    val color: String?,
    val brand: String?,
    val labels: String? = null,
    val purchaseDate: String?,
    val purchasePrice: Double?,
    val purchaseCurrency: String?,
    val notes: String?,
    val archivedAt: String?,
    val createdAt: String,
    val updatedAt: String,
    val revision: Long = 1,
)

@Entity(
    tableName = "prints",
    foreignKeys = [
        ForeignKey(
            entity = SpoolEntity::class,
            parentColumns = ["id"],
            childColumns = ["spoolId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("spoolId"), Index("printedAt"), Index("amsPrintId")],
)
data class PrintEntity(
    @PrimaryKey val id: String,
    val spoolId: String,
    val projectName: String,
    val quantity: Int,
    val gramsPerItem: Double,
    val printedAt: String,
    val notes: String?,
    val createdAt: String,
    val updatedAt: String,
    val revision: Long = 1,
    val amsPrintId: String? = null,
)

@Entity(
    tableName = "adjustments",
    foreignKeys = [
        ForeignKey(
            entity = SpoolEntity::class,
            parentColumns = ["id"],
            childColumns = ["spoolId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("spoolId"), Index("adjustedAt")],
)
data class AdjustmentEntity(
    @PrimaryKey val id: String,
    val spoolId: String,
    val kind: String,
    val amountG: Double,
    val reason: String,
    val adjustedAt: String,
    val notes: String?,
    val createdAt: String,
    val updatedAt: String,
    val revision: Long = 1,
)

@Entity(tableName = "ams_groups")
data class AmsGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val spoolIds: String,
    val notes: String?,
    val createdAt: String,
    val updatedAt: String,
    val revision: Long = 1,
)

package com.churchsoundai.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "sound_systems")
data class SoundSystemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

@Entity(
    tableName = "equipment",
    foreignKeys = [
        ForeignKey(
            entity = SoundSystemEntity::class,
            parentColumns = ["id"],
            childColumns = ["systemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("systemId"),
        Index(value = ["systemId", "sortOrder"]),
        Index(value = ["systemId", "identityKey"], unique = true),
    ],
)
data class EquipmentEntity(
    @PrimaryKey val id: String,
    val systemId: String,
    val type: String,
    val identityKey: String,
    val displayName: String,
    val manufacturer: String?,
    val model: String?,
    val quantity: Int,
    val amplificationMode: String?,
    val notes: String?,
    val imageUri: String?,
    val sortOrder: Int,
    val archivedAtEpochMillis: Long?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
)

@Entity(
    tableName = "equipment_specifications",
    foreignKeys = [
        ForeignKey(
            entity = EquipmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["equipmentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("equipmentId"),
        Index(value = ["equipmentId", "kind"], unique = true),
    ],
)
data class EquipmentSpecificationEntity(
    @PrimaryKey val id: String,
    val equipmentId: String,
    val kind: String,
    val numberValue: Double?,
    val secondaryNumberValue: Double?,
    val textValue: String?,
    val sortOrder: Int,
)

/** Preserves invalid legacy duplicates for diagnosis instead of silently discarding data. */
@Entity(
    tableName = "equipment_specification_conflicts",
    indices = [Index("equipmentId")],
)
data class EquipmentSpecificationConflictEntity(
    @PrimaryKey val id: String,
    val equipmentId: String,
    val kind: String,
    val numberValue: Double?,
    val secondaryNumberValue: Double?,
    val textValue: String?,
    val sortOrder: Int,
    val conflictReason: String,
)

@Entity(tableName = "app_metadata")
data class AppMetadataEntity(
    @PrimaryKey @ColumnInfo(name = "metadataKey") val key: String,
    val value: String,
)

data class EquipmentWithSpecifications(
    @Embedded val equipment: EquipmentEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "equipmentId",
    )
    val specifications: List<EquipmentSpecificationEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "equipmentId",
        entity = EquipmentSpecificationConflictEntity::class,
    )
    val specificationConflicts: List<EquipmentSpecificationConflictEntity> = emptyList(),
)

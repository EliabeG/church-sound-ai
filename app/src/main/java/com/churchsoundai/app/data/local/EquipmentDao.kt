package com.churchsoundai.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class EquipmentDao {
    @Transaction
    @Query(
        """
        SELECT * FROM equipment
        WHERE systemId = :systemId AND archivedAtEpochMillis IS NULL
        ORDER BY sortOrder ASC, createdAtEpochMillis ASC
        """,
    )
    abstract fun observeActive(systemId: String): Flow<List<EquipmentWithSpecifications>>

    @Transaction
    @Query(
        """
        SELECT * FROM equipment
        WHERE systemId = :systemId AND archivedAtEpochMillis IS NOT NULL
        ORDER BY archivedAtEpochMillis DESC, sortOrder ASC
        """,
    )
    abstract fun observeArchived(systemId: String): Flow<List<EquipmentWithSpecifications>>

    @Transaction
    @Query("SELECT * FROM equipment WHERE id = :equipmentId LIMIT 1")
    abstract fun observeById(equipmentId: String): Flow<EquipmentWithSpecifications?>

    @Transaction
    @Query("SELECT * FROM equipment WHERE id = :equipmentId LIMIT 1")
    abstract suspend fun getById(equipmentId: String): EquipmentWithSpecifications?

    @Query("SELECT * FROM equipment WHERE id = :equipmentId LIMIT 1")
    protected abstract suspend fun getEntityById(equipmentId: String): EquipmentEntity?

    @Query("SELECT * FROM equipment_specifications WHERE equipmentId = :equipmentId")
    protected abstract suspend fun getSpecificationsByEquipmentId(equipmentId: String): List<EquipmentSpecificationEntity>

    @Query("SELECT * FROM equipment_specification_conflicts WHERE id = :conflictId LIMIT 1")
    protected abstract suspend fun getSpecificationConflictById(conflictId: String): EquipmentSpecificationConflictEntity?

    @Query(
        "DELETE FROM equipment_specification_conflicts WHERE equipmentId = :equipmentId AND kind = :kind",
    )
    protected abstract suspend fun deleteSpecificationConflicts(equipmentId: String, kind: String)

    @Query("SELECT COUNT(*) FROM equipment WHERE imageUri = :imageUri")
    abstract suspend fun countImageReferences(imageUri: String): Int

    @Query("SELECT DISTINCT imageUri FROM equipment WHERE imageUri IS NOT NULL")
    abstract suspend fun referencedImageUris(): List<String>

    @Query(
        """
        SELECT * FROM equipment
        WHERE systemId = :systemId AND (
            identityKey = :canonicalIdentityKey OR (
                substr(identityKey, 1, length(:canonicalIdentityKey)) = :canonicalIdentityKey AND
                substr(
                    identityKey,
                    length(:canonicalIdentityKey) + 1,
                    length('|#legacy-duplicate:')
                ) = '|#legacy-duplicate:'
            )
        )
        LIMIT 1
        """,
    )
    protected abstract suspend fun getEntityByCanonicalIdentity(
        systemId: String,
        canonicalIdentityKey: String,
    ): EquipmentEntity?

    @Query("SELECT MAX(sortOrder) FROM equipment WHERE systemId = :systemId")
    abstract suspend fun maximumSortOrder(systemId: String): Int?

    @Upsert
    protected abstract suspend fun upsertEquipment(entity: EquipmentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertEquipmentIfAbsent(entity: EquipmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertSpecifications(entities: List<EquipmentSpecificationEntity>)

    @Query("DELETE FROM equipment_specifications WHERE equipmentId = :equipmentId")
    protected abstract suspend fun deleteSpecifications(equipmentId: String)

    @Query(
        """
        UPDATE equipment
        SET archivedAtEpochMillis = :archivedAt,
            updatedAtEpochMillis = CASE
                WHEN :archivedAt > updatedAtEpochMillis THEN :archivedAt
                ELSE updatedAtEpochMillis + 1
            END
        WHERE id = :equipmentId AND archivedAtEpochMillis IS NULL
        """,
    )
    abstract suspend fun archive(equipmentId: String, archivedAt: Long): Int

    @Query(
        """
        UPDATE equipment
        SET archivedAtEpochMillis = NULL,
            updatedAtEpochMillis = CASE
                WHEN :restoredAt > updatedAtEpochMillis THEN :restoredAt
                ELSE updatedAtEpochMillis + 1
            END
        WHERE id = :equipmentId AND archivedAtEpochMillis IS NOT NULL
        """,
    )
    abstract suspend fun restore(equipmentId: String, restoredAt: Long): Int

    @Query(
        """
        UPDATE equipment
        SET updatedAtEpochMillis = CASE
            WHEN :resolvedAt > updatedAtEpochMillis THEN :resolvedAt
            ELSE updatedAtEpochMillis + 1
        END
        WHERE id = :equipmentId
        """,
    )
    protected abstract suspend fun touchEquipment(equipmentId: String, resolvedAt: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertSoundSystem(entity: SoundSystemEntity): Long

    @Query("SELECT value FROM app_metadata WHERE metadataKey = :key LIMIT 1")
    protected abstract suspend fun metadataValue(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun putMetadata(entity: AppMetadataEntity)

    @Transaction
    open suspend fun saveGraph(
        equipment: EquipmentEntity,
        specifications: List<EquipmentSpecificationEntity>,
    ) {
        upsertEquipment(equipment)
        deleteSpecifications(equipment.id)
        if (specifications.isNotEmpty()) insertSpecifications(specifications)
    }

    /**
     * Resolves one quarantined legacy kind without losing either choice silently. A null choice
     * explicitly keeps the active value; otherwise the selected quarantined candidate replaces it.
     */
    @Transaction
    open suspend fun resolveSpecificationConflict(
        equipmentId: String,
        kind: String,
        selectedConflictId: String?,
        resolvedAt: Long,
    ): Boolean {
        if (getEntityById(equipmentId) == null) return false
        if (selectedConflictId != null) {
            val selected = getSpecificationConflictById(selectedConflictId)
                ?.takeIf { it.equipmentId == equipmentId && it.kind == kind }
                ?: return false
            insertSpecifications(
                listOf(
                    EquipmentSpecificationEntity(
                        id = "$equipmentId:$kind",
                        equipmentId = equipmentId,
                        kind = kind,
                        numberValue = selected.numberValue,
                        secondaryNumberValue = selected.secondaryNumberValue,
                        textValue = selected.textValue,
                        sortOrder = selected.sortOrder,
                    ),
                ),
            )
        } else if (getSpecificationsByEquipmentId(equipmentId).none { it.kind == kind }) {
            return false
        }
        deleteSpecificationConflicts(equipmentId, kind)
        touchEquipment(equipmentId, resolvedAt)
        return true
    }

    @Transaction
    open suspend fun createGraphIdempotently(
        equipment: EquipmentEntity,
        specifications: List<EquipmentSpecificationEntity>,
    ): CreateEquipmentResult {
        val committed = getEntityById(equipment.id)
        if (committed != null) {
            val committedSpecifications = getSpecificationsByEquipmentId(equipment.id)
            return if (
                committed.sameCreationPayload(equipment) &&
                committedSpecifications.sortedBy { it.id } == specifications.sortedBy { it.id }
            ) {
                CreateEquipmentResult.ALREADY_COMMITTED
            } else {
                CreateEquipmentResult.IDEMPOTENCY_CONFLICT
            }
        }
        if (getEntityByCanonicalIdentity(equipment.systemId, equipment.identityKey) != null) {
            return CreateEquipmentResult.DUPLICATE
        }
        val ordered = equipment.copy(sortOrder = (maximumSortOrder(equipment.systemId) ?: -1) + 1)
        if (insertEquipmentIfAbsent(ordered) == -1L) return CreateEquipmentResult.DUPLICATE
        if (specifications.isNotEmpty()) insertSpecifications(specifications)
        return CreateEquipmentResult.CREATED
    }

    @Transaction
    open suspend fun updateGraphIfCurrent(
        equipment: EquipmentEntity,
        specifications: List<EquipmentSpecificationEntity>,
        expectedUpdatedAtEpochMillis: Long,
    ): UpdateEquipmentResult {
        val current = getEntityById(equipment.id) ?: return UpdateEquipmentResult.NOT_FOUND
        if (current.archivedAtEpochMillis != null) return UpdateEquipmentResult.ARCHIVED
        if (current.updatedAtEpochMillis != expectedUpdatedAtEpochMillis) {
            val currentSpecifications = getSpecificationsByEquipmentId(equipment.id)
            return if (
                current.sameUpdatePayload(equipment) &&
                currentSpecifications.sortedBy { it.id } == specifications.sortedBy { it.id }
            ) {
                UpdateEquipmentResult.ALREADY_COMMITTED
            } else {
                UpdateEquipmentResult.CONFLICT
            }
        }
        // An unchanged legacy alias is intentionally preserved and remains editable. When the
        // business identity changes, check both the canonical row and every migrated alias.
        if (current.identityKey != equipment.identityKey) {
            val duplicate = getEntityByCanonicalIdentity(equipment.systemId, equipment.identityKey)
            if (duplicate != null && duplicate.id != equipment.id) return UpdateEquipmentResult.DUPLICATE
        }
        val monotonicEquipment = equipment.copy(
            updatedAtEpochMillis = if (equipment.updatedAtEpochMillis > current.updatedAtEpochMillis) {
                equipment.updatedAtEpochMillis
            } else {
                current.updatedAtEpochMillis + 1
            },
        )
        saveGraph(monotonicEquipment, specifications)
        return UpdateEquipmentResult.UPDATED
    }

    @Transaction
    open suspend fun seedOnce(
        system: SoundSystemEntity,
        equipment: List<Pair<EquipmentEntity, List<EquipmentSpecificationEntity>>>,
    ) {
        if (metadataValue(SEED_METADATA_KEY) == SEED_METADATA_VALUE) return
        insertSoundSystem(system)
        equipment.forEach { (entity, specifications) ->
            val idExists = getEntityById(entity.id) != null
            val identityExists = getEntityByCanonicalIdentity(entity.systemId, entity.identityKey) != null
            if (!idExists && !identityExists) saveGraph(entity, specifications)
        }
        putMetadata(AppMetadataEntity(SEED_METADATA_KEY, SEED_METADATA_VALUE))
    }

    companion object {
        const val SEED_METADATA_KEY = "equipment_seed_version"
        const val SEED_METADATA_VALUE = "1"
    }
}

private fun EquipmentEntity.sameCreationPayload(other: EquipmentEntity): Boolean =
    systemId == other.systemId &&
        type == other.type &&
        identityKey == other.identityKey &&
        displayName == other.displayName &&
        manufacturer == other.manufacturer &&
        model == other.model &&
        quantity == other.quantity &&
        amplificationMode == other.amplificationMode &&
        notes == other.notes &&
        imageUri == other.imageUri &&
        archivedAtEpochMillis == other.archivedAtEpochMillis

private fun EquipmentEntity.sameUpdatePayload(other: EquipmentEntity): Boolean =
    sameCreationPayload(other) && sortOrder == other.sortOrder

enum class CreateEquipmentResult { CREATED, ALREADY_COMMITTED, IDEMPOTENCY_CONFLICT, DUPLICATE }

enum class UpdateEquipmentResult { UPDATED, ALREADY_COMMITTED, NOT_FOUND, ARCHIVED, CONFLICT, DUPLICATE }

package com.churchsoundai.app.data

import com.churchsoundai.app.data.local.EquipmentDao
import com.churchsoundai.app.data.local.EquipmentEntity
import com.churchsoundai.app.data.local.EquipmentSpecificationEntity
import com.churchsoundai.app.data.local.EquipmentWithSpecifications
import com.churchsoundai.app.data.local.CreateEquipmentResult
import com.churchsoundai.app.data.local.SoundSystemEntity
import com.churchsoundai.app.data.local.UpdateEquipmentResult
import com.churchsoundai.app.domain.model.AmplificationMode
import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentSpecification
import com.churchsoundai.app.domain.model.EquipmentSpecificationConflict
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.model.SpecificationKind
import com.churchsoundai.app.domain.repository.EquipmentDataIntegrityException
import com.churchsoundai.app.domain.repository.EquipmentArchivedException
import com.churchsoundai.app.domain.repository.EquipmentConflictException
import com.churchsoundai.app.domain.repository.EquipmentDuplicateException
import com.churchsoundai.app.domain.repository.EquipmentIdempotencyConflictException
import com.churchsoundai.app.domain.repository.EquipmentImageAccessException
import com.churchsoundai.app.domain.repository.EquipmentNotFoundException
import com.churchsoundai.app.domain.repository.EquipmentRepository
import com.churchsoundai.app.domain.repository.EquipmentRepository.Companion.DEFAULT_SYSTEM_ID
import com.churchsoundai.app.domain.validation.ValidatedEquipmentDraft
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class EquipmentRepositoryImpl(
    private val dao: EquipmentDao,
    private val clock: () -> Long = System::currentTimeMillis,
    private val idFactory: () -> String = { UUID.randomUUID().toString() },
    private val imagePermissionManager: EquipmentImagePermissionManager = NoOpEquipmentImagePermissionManager,
) : EquipmentRepository {
    override fun observeActive(systemId: String): Flow<List<Equipment>> =
        dao.observeActive(systemId).map { records -> records.map(::toDomain) }

    override fun observeArchived(systemId: String): Flow<List<Equipment>> =
        dao.observeArchived(systemId).map { records -> records.map(::toDomain) }

    override fun observe(equipmentId: String): Flow<Equipment?> =
        dao.observeById(equipmentId).map { it?.let(::toDomain) }

    override suspend fun initialize() = withContext(Dispatchers.IO) {
        val now = clock()
        val system = SoundSystemEntity(
            id = DEFAULT_SYSTEM_ID,
            name = "Meu Sistema",
            createdAtEpochMillis = now,
            updatedAtEpochMillis = now,
        )
        dao.seedOnce(system, DefaultEquipmentCatalog.create(now).map(::toPersistencePair))
        val referenced = dao.referencedImageUris().toSet()
        val staleBefore = now - PENDING_IMAGE_GRANT_GRACE_MILLIS
        imagePermissionManager.ownedGrants()
            .filter { it.acquiredAtEpochMillis <= staleBefore && it.uri !in referenced }
            .forEach { imagePermissionManager.release(it.uri) }
    }

    override suspend fun create(draft: ValidatedEquipmentDraft): String = withContext(Dispatchers.IO) {
        draft.imageUri?.let { uri ->
            if (!imagePermissionManager.acquire(uri, clock())) throw EquipmentImageAccessException()
        }
        try {
            val id = draft.creationToken.ifBlank(idFactory)
            val now = clock()
            val equipment = draft.toDomain(
                id = id,
                sortOrder = 0,
                createdAt = now,
                updatedAt = now,
            )
            val (entity, specifications) = toPersistencePair(equipment)
            when (dao.createGraphIdempotently(entity, specifications)) {
                CreateEquipmentResult.CREATED,
                CreateEquipmentResult.ALREADY_COMMITTED,
                -> Unit
                CreateEquipmentResult.IDEMPOTENCY_CONFLICT -> throw EquipmentIdempotencyConflictException()
                CreateEquipmentResult.DUPLICATE -> throw EquipmentDuplicateException()
            }
            id
        } catch (error: Exception) {
            draft.imageUri?.let { uri ->
                if (dao.countImageReferences(uri) == 0) imagePermissionManager.release(uri)
            }
            throw error
        }
    }

    override suspend fun update(
        equipmentId: String,
        draft: ValidatedEquipmentDraft,
    ) = withContext(Dispatchers.IO) {
        val existingRecord = dao.getById(equipmentId)
            ?: throw EquipmentNotFoundException(equipmentId)
        val existing = toDomain(existingRecord)
        val newlyAcquiredImage = draft.imageUri?.takeIf { it != existing.imageUri }
        if (newlyAcquiredImage != null) {
            if (!imagePermissionManager.acquire(newlyAcquiredImage, clock())) throw EquipmentImageAccessException()
        }
        try {
            val expectedVersion = draft.expectedUpdatedAtEpochMillis
                ?: throw EquipmentConflictException()
            val equipment = draft.toDomain(
                id = equipmentId,
                sortOrder = existing.sortOrder,
                createdAt = existing.createdAtEpochMillis,
                updatedAt = clock(),
            )
            val (canonicalEntity, specifications) = toPersistencePair(equipment)
            val entity = if (canonicalEntity.identityKey == existing.identityKey()) {
                canonicalEntity.copy(identityKey = existingRecord.equipment.identityKey)
            } else {
                canonicalEntity
            }
            when (dao.updateGraphIfCurrent(entity, specifications, expectedVersion)) {
                UpdateEquipmentResult.UPDATED,
                UpdateEquipmentResult.ALREADY_COMMITTED,
                -> if (existing.imageUri != null && existing.imageUri != draft.imageUri) {
                    releaseImageAccessIfUnused(existing.imageUri)
                }
                UpdateEquipmentResult.NOT_FOUND -> throw EquipmentNotFoundException(equipmentId)
                UpdateEquipmentResult.ARCHIVED -> throw EquipmentArchivedException()
                UpdateEquipmentResult.CONFLICT -> throw EquipmentConflictException()
                UpdateEquipmentResult.DUPLICATE -> throw EquipmentDuplicateException()
            }
        } catch (error: Exception) {
            newlyAcquiredImage?.let { uri ->
                if (dao.countImageReferences(uri) == 0) imagePermissionManager.release(uri)
            }
            throw error
        }
    }

    override suspend fun resolveSpecificationConflict(
        equipmentId: String,
        kind: String,
        selectedConflictId: String?,
    ) = withContext(Dispatchers.IO) {
        if (!dao.resolveSpecificationConflict(equipmentId, kind, selectedConflictId, clock())) {
            throw EquipmentDataIntegrityException("O conflito selecionado não existe mais.")
        }
    }

    override suspend fun acquireImageAccess(uri: String): Boolean = withContext(Dispatchers.IO) {
        imagePermissionManager.acquire(uri, clock())
    }

    override suspend fun releaseImageAccessIfUnused(uri: String) = withContext(Dispatchers.IO) {
        if (dao.countImageReferences(uri) == 0) imagePermissionManager.release(uri)
    }

    override suspend fun archive(equipmentId: String) = withContext(Dispatchers.IO) {
        if (dao.archive(equipmentId, clock()) != 1) throw EquipmentNotFoundException(equipmentId)
    }

    override suspend fun restore(equipmentId: String) = withContext(Dispatchers.IO) {
        if (dao.restore(equipmentId, clock()) != 1) throw EquipmentNotFoundException(equipmentId)
    }

    private fun ValidatedEquipmentDraft.toDomain(
        id: String,
        sortOrder: Int,
        createdAt: Long,
        updatedAt: Long,
    ) = Equipment(
        id = id,
        type = type,
        displayName = displayName,
        manufacturer = manufacturer,
        model = model,
        quantity = quantity,
        amplificationMode = amplificationMode,
        specifications = specifications,
        notes = notes,
        imageUri = imageUri,
        sortOrder = sortOrder,
        archivedAtEpochMillis = null,
        createdAtEpochMillis = createdAt,
        updatedAtEpochMillis = updatedAt,
    )

    private fun toPersistencePair(
        equipment: Equipment,
    ): Pair<EquipmentEntity, List<EquipmentSpecificationEntity>> {
        val entity = EquipmentEntity(
            id = equipment.id,
            systemId = DEFAULT_SYSTEM_ID,
            type = equipment.type.name,
            identityKey = equipment.identityKey(),
            displayName = equipment.displayName,
            manufacturer = equipment.manufacturer,
            model = equipment.model,
            quantity = equipment.quantity,
            amplificationMode = equipment.amplificationMode?.name,
            notes = equipment.notes,
            imageUri = equipment.imageUri,
            sortOrder = equipment.sortOrder,
            archivedAtEpochMillis = equipment.archivedAtEpochMillis,
            createdAtEpochMillis = equipment.createdAtEpochMillis,
            updatedAtEpochMillis = equipment.updatedAtEpochMillis,
        )
        val specifications = equipment.specifications.mapIndexed { index, specification ->
            EquipmentSpecificationEntity(
                id = "${equipment.id}:${specification.kind.name}",
                equipmentId = equipment.id,
                kind = specification.kind.name,
                numberValue = specification.numberValue,
                secondaryNumberValue = specification.secondaryNumberValue,
                textValue = specification.textValue,
                sortOrder = index,
            )
        }
        return entity to specifications
    }

    private fun toDomain(record: EquipmentWithSpecifications): Equipment {
        val entity = record.equipment
        if (entity.quantity !in 1..99) {
            throw EquipmentDataIntegrityException("Quantidade inválida no banco para ${entity.id}.")
        }
        val equipment = Equipment(
            id = entity.id,
            type = safeEnumValueOf<EquipmentType>(entity.type)
                ?: throw EquipmentDataIntegrityException("Categoria inválida no banco: ${entity.type}"),
            displayName = entity.displayName,
            manufacturer = entity.manufacturer,
            model = entity.model,
            quantity = entity.quantity,
            amplificationMode = entity.amplificationMode?.let {
                safeEnumValueOf<AmplificationMode>(it)
                    ?: throw EquipmentDataIntegrityException("Amplificação inválida no banco: $it")
            },
            specifications = record.specifications.sortedBy { it.sortOrder }.map { specification ->
                EquipmentSpecification(
                    id = specification.id,
                    kind = safeEnumValueOf<SpecificationKind>(specification.kind)
                        ?: throw EquipmentDataIntegrityException("Especificação inválida no banco: ${specification.kind}"),
                    numberValue = specification.numberValue,
                    secondaryNumberValue = specification.secondaryNumberValue,
                    textValue = specification.textValue,
                    sortOrder = specification.sortOrder,
                )
            },
            specificationConflicts = record.specificationConflicts.sortedBy { it.sortOrder }.map { conflict ->
                EquipmentSpecificationConflict(
                    id = conflict.id,
                    specification = EquipmentSpecification(
                        id = conflict.id,
                        kind = safeEnumValueOf<SpecificationKind>(conflict.kind)
                            ?: throw EquipmentDataIntegrityException("Conflito com tipo inválido: ${conflict.kind}"),
                        numberValue = conflict.numberValue,
                        secondaryNumberValue = conflict.secondaryNumberValue,
                        textValue = conflict.textValue,
                        sortOrder = conflict.sortOrder,
                    ),
                    reason = conflict.conflictReason,
                )
            },
            notes = entity.notes,
            imageUri = entity.imageUri,
            sortOrder = entity.sortOrder,
            archivedAtEpochMillis = entity.archivedAtEpochMillis,
            createdAtEpochMillis = entity.createdAtEpochMillis,
            updatedAtEpochMillis = entity.updatedAtEpochMillis,
        )
        runCatching { equipment.specificationValues() }.getOrElse { error ->
            throw EquipmentDataIntegrityException(
                "Especificações inválidas no banco para ${entity.id}: ${error.message.orEmpty()}",
            )
        }
        return equipment
    }
}

private const val PENDING_IMAGE_GRANT_GRACE_MILLIS = 24L * 60L * 60L * 1_000L

private fun Equipment.identityKey(): String = EquipmentIdentity.canonicalKey(
    type = type.name,
    manufacturer = manufacturer,
    model = model,
    displayName = displayName,
)

private inline fun <reified T : Enum<T>> safeEnumValueOf(value: String): T? =
    runCatching { enumValueOf<T>(value) }.getOrNull()

private object DefaultEquipmentCatalog {
    fun create(now: Long): List<Equipment> = listOf(
        equipment(
            id = "equipment-mixer-amw-m12",
            type = EquipmentType.MIXER,
            displayName = "Mesa",
            manufacturer = "AMW",
            model = "M12",
            sortOrder = 0,
            now = now,
            specs = listOf(
                number(SpecificationKind.CHANNELS, 12.0, 0),
                text(SpecificationKind.CONNECTION, "Analógica", 1),
                text(SpecificationKind.PURPOSE, "Mixagem principal", 2),
            ),
        ),
        equipment(
            id = "equipment-equalizer-15-bands",
            type = EquipmentType.EQUALIZER,
            displayName = "Equalizador",
            sortOrder = 1,
            now = now,
            specs = listOf(
                number(SpecificationKind.BANDS, 15.0, 0),
                text(SpecificationKind.CONNECTION, "Analógica", 1),
            ),
        ),
        equipment(
            id = "equipment-pa-oneal-opb-1660",
            type = EquipmentType.PA,
            displayName = "PA Principal",
            manufacturer = "Oneal",
            model = "OPB-1660",
            quantity = 2,
            amplificationMode = AmplificationMode.ACTIVE_AND_PASSIVE,
            sortOrder = 2,
            now = now,
            specs = listOf(
                range(SpecificationKind.FREQUENCY_RESPONSE, 60.0, 18_000.0, 0),
                number(SpecificationKind.POWER_RMS, 230.0, 1),
                number(SpecificationKind.HORIZONTAL_COVERAGE, 60.0, 2),
                number(SpecificationKind.VERTICAL_COVERAGE, 40.0, 3),
                number(SpecificationKind.IMPEDANCE, 8.0, 4),
                number(SpecificationKind.DRIVER_SIZE, 12.0, 5),
            ),
        ),
        equipment(
            id = "equipment-monitor-oneal-opmv1412x",
            type = EquipmentType.MONITOR,
            displayName = "Monitor/Retorno",
            manufacturer = "Oneal",
            model = "OPMV1412X",
            sortOrder = 3,
            now = now,
            specs = listOf(
                number(SpecificationKind.DRIVER_SIZE, 12.0, 0),
                text(SpecificationKind.PURPOSE, "Retorno de palco", 1),
            ),
        ),
        equipment(
            id = "equipment-subwoofer-wattson",
            type = EquipmentType.SUBWOOFER,
            displayName = "Subwoofer",
            manufacturer = "Wattson",
            sortOrder = 4,
            now = now,
            specs = listOf(text(SpecificationKind.PURPOSE, "Reforço de graves", 0)),
        ),
    )

    private fun equipment(
        id: String,
        type: EquipmentType,
        displayName: String,
        manufacturer: String? = null,
        model: String? = null,
        quantity: Int = 1,
        amplificationMode: AmplificationMode? = null,
        sortOrder: Int,
        now: Long,
        specs: List<EquipmentSpecification>,
    ) = Equipment(
        id = id,
        type = type,
        displayName = displayName,
        manufacturer = manufacturer,
        model = model,
        quantity = quantity,
        amplificationMode = amplificationMode,
        specifications = specs,
        sortOrder = sortOrder,
        createdAtEpochMillis = now,
        updatedAtEpochMillis = now,
    )

    private fun number(kind: SpecificationKind, value: Double, order: Int) =
        EquipmentSpecification(kind = kind, numberValue = value, sortOrder = order)

    private fun range(kind: SpecificationKind, start: Double, end: Double, order: Int) =
        EquipmentSpecification(kind = kind, numberValue = start, secondaryNumberValue = end, sortOrder = order)

    private fun text(kind: SpecificationKind, value: String, order: Int) =
        EquipmentSpecification(kind = kind, textValue = value, sortOrder = order)
}

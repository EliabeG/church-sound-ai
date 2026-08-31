package com.churchsoundai.app.domain.repository

import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.validation.ValidatedEquipmentDraft
import kotlinx.coroutines.flow.Flow

interface EquipmentRepository {
    fun observeActive(systemId: String = DEFAULT_SYSTEM_ID): Flow<List<Equipment>>
    fun observeArchived(systemId: String = DEFAULT_SYSTEM_ID): Flow<List<Equipment>>
    fun observe(equipmentId: String): Flow<Equipment?>
    suspend fun initialize()
    suspend fun create(draft: ValidatedEquipmentDraft): String
    suspend fun update(equipmentId: String, draft: ValidatedEquipmentDraft)
    suspend fun archive(equipmentId: String)
    suspend fun restore(equipmentId: String)
    suspend fun resolveSpecificationConflict(equipmentId: String, kind: String, selectedConflictId: String?) {
        throw UnsupportedOperationException("Resolução de conflito não disponível.")
    }
    suspend fun acquireImageAccess(uri: String): Boolean = true
    suspend fun releaseImageAccessIfUnused(uri: String) = Unit

    companion object {
        const val DEFAULT_SYSTEM_ID = "current-system"
    }
}

class EquipmentNotFoundException(equipmentId: String) :
    IllegalStateException("Equipamento não encontrado: $equipmentId")

class EquipmentDataIntegrityException(message: String) : IllegalStateException(message)

class EquipmentDuplicateException : IllegalStateException("Já existe um equipamento com a mesma identificação.")

class EquipmentIdempotencyConflictException :
    IllegalStateException("Esta solicitação já foi concluída com dados diferentes. Reabra o formulário.")

class EquipmentConflictException : IllegalStateException("O equipamento foi alterado em outra tela.")

class EquipmentArchivedException : IllegalStateException("O equipamento está arquivado.")

class EquipmentImageAccessException : IllegalStateException("Não foi possível manter acesso à imagem escolhida.")

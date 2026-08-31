package com.churchsoundai.app.feature.equipment

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentFormInput
import com.churchsoundai.app.domain.repository.EquipmentArchivedException
import com.churchsoundai.app.domain.repository.EquipmentConflictException
import com.churchsoundai.app.domain.repository.EquipmentDuplicateException
import com.churchsoundai.app.domain.repository.EquipmentIdempotencyConflictException
import com.churchsoundai.app.domain.repository.EquipmentImageAccessException
import com.churchsoundai.app.domain.repository.EquipmentNotFoundException
import com.churchsoundai.app.domain.repository.EquipmentRepository
import com.churchsoundai.app.domain.validation.EquipmentField
import com.churchsoundai.app.domain.validation.EquipmentValidator
import java.util.logging.Level
import java.util.logging.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface EquipmentRouteUiState {
    data object Idle : EquipmentRouteUiState
    data object Loading : EquipmentRouteUiState
    data class Ready(val equipment: Equipment) : EquipmentRouteUiState
    data object NotFound : EquipmentRouteUiState
    data class Failure(val message: String) : EquipmentRouteUiState
}

data class EquipmentListUiState(
    val isLoading: Boolean = true,
    val equipment: List<Equipment> = emptyList(),
    val archivedEquipment: List<Equipment> = emptyList(),
    val errorMessage: String? = null,
    val operationMessage: String? = null,
    val isSaving: Boolean = false,
    val isArchiving: Boolean = false,
    val isRestoring: Boolean = false,
    val isResolvingConflict: Boolean = false,
    val conflictResolutionError: String? = null,
    val formErrors: Map<EquipmentField, String> = emptyMap(),
    val formStorageError: String? = null,
    val formCanReload: Boolean = false,
    val formReloadToken: Int = 0,
    val savedEquipmentId: String? = null,
    val pendingUndoIds: List<String> = emptyList(),
    val route: String = EquipmentRoutes.LIST,
    val routeState: EquipmentRouteUiState = EquipmentRouteUiState.Idle,
) {
    val canUndo: Boolean get() = pendingUndoIds.isNotEmpty()
    val routeEquipment: Equipment? get() = (routeState as? EquipmentRouteUiState.Ready)?.equipment
    val isRouteLoading: Boolean get() = routeState is EquipmentRouteUiState.Loading
}

private data class RouteEmission(val route: String, val state: EquipmentRouteUiState)

@OptIn(ExperimentalCoroutinesApi::class)
class EquipmentViewModel(
    private val repository: EquipmentRepository,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val _uiState = MutableStateFlow(EquipmentListUiState())
    val uiState: StateFlow<EquipmentListUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private val routeRetryRevision = MutableStateFlow(0)

    init {
        load()
        observeRoute()
    }

    private fun observeRoute() {
        viewModelScope.launch {
            combine(
                savedStateHandle.getStateFlow(ROUTE_KEY, EquipmentRoutes.LIST),
                routeRetryRevision,
            ) { route, _ -> route }
                .flatMapLatest { route ->
                    val equipmentId = EquipmentRoutes.equipmentId(route)
                    if (equipmentId == null) {
                        flowOf(RouteEmission(route, EquipmentRouteUiState.Idle))
                    } else {
                        repository.observe(equipmentId)
                            .map { equipment ->
                                RouteEmission(
                                    route,
                                    equipment?.let { EquipmentRouteUiState.Ready(it) } ?: EquipmentRouteUiState.NotFound,
                                )
                            }
                            .onStart { emit(RouteEmission(route, EquipmentRouteUiState.Loading)) }
                            .catch { error ->
                                if (error is CancellationException) throw error
                                logFailure("observe route", error as? Exception ?: RuntimeException(error))
                                emit(
                                    RouteEmission(
                                        route,
                                        EquipmentRouteUiState.Failure(
                                            "Os dados deste equipamento estão inconsistentes. Tente novamente ou volte ao sistema.",
                                        ),
                                    ),
                                )
                            }
                    }
                }
                .collect { emission ->
                    _uiState.update { it.copy(route = emission.route, routeState = emission.state) }
                }
        }
    }

    fun retryRoute() {
        routeRetryRevision.value += 1
    }

    fun openDetails(equipmentId: String) {
        savedStateHandle[ROUTE_KEY] = EquipmentRoutes.detail(equipmentId)
    }

    fun openAdd() {
        clearFormFeedback()
        savedStateHandle[ROUTE_KEY] = EquipmentRoutes.ADD
    }

    fun openEdit(equipmentId: String) {
        clearFormFeedback()
        savedStateHandle[ROUTE_KEY] = EquipmentRoutes.edit(equipmentId)
    }

    fun openArchived() {
        savedStateHandle[ROUTE_KEY] = EquipmentRoutes.ARCHIVED
    }

    fun closeDestination() {
        clearFormFeedback()
        savedStateHandle[ROUTE_KEY] = EquipmentRoutes.LIST
    }

    fun retry() = load()

    private fun load() {
        loadJob?.cancel()
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        loadJob = viewModelScope.launch {
            try {
                repository.initialize()
                combine(repository.observeActive(), repository.observeArchived()) { active, archived ->
                    active to archived
                }.collect { (active, archived) ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            equipment = active,
                            archivedEquipment = archived,
                            errorMessage = null,
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logFailure("load", error)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Não foi possível carregar os equipamentos. Tente novamente.",
                    )
                }
            }
        }
    }

    /** Save completion is lifecycle-aware state, never a retained callback from a composition. */
    fun save(input: EquipmentFormInput) {
        if (_uiState.value.isSaving) return
        val validation = EquipmentValidator.validate(input)
        val draft = validation.value
        if (draft == null) {
            _uiState.update {
                it.copy(formErrors = validation.errors, formStorageError = null, savedEquipmentId = null)
            }
            return
        }

        _uiState.update {
            it.copy(
                isSaving = true,
                operationMessage = null,
                formErrors = emptyMap(),
                formStorageError = null,
                formCanReload = false,
                savedEquipmentId = null,
            )
        }
        viewModelScope.launch {
            try {
                val id = if (input.id == null) {
                    repository.create(draft)
                } else {
                    repository.update(input.id, draft)
                    input.id
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        savedEquipmentId = id,
                        pendingUndoIds = emptyList(),
                        operationMessage = if (input.id == null) "Equipamento adicionado." else "Alterações salvas.",
                        formCanReload = false,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logFailure("save", error)
                val publicMessage = when (error) {
                    is EquipmentDuplicateException -> "Já existe um equipamento igual. Se ele foi removido, restaure-o em Arquivados."
                    is EquipmentIdempotencyConflictException ->
                        "Esta solicitação já foi salva com outros dados. Reabra o formulário e tente novamente."
                    is EquipmentConflictException -> "Este equipamento foi alterado em outra tela. Reabra-o antes de salvar."
                    is EquipmentArchivedException -> "Este equipamento foi arquivado e não pode ser alterado."
                    is EquipmentNotFoundException -> "Este equipamento não existe mais. Volte ao sistema para continuar."
                    is EquipmentImageAccessException -> "O Android não permitiu manter acesso à imagem escolhida. Escolha outra foto."
                    else -> "Não foi possível salvar os dados neste dispositivo. Tente novamente."
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        formStorageError = publicMessage,
                        formCanReload = error is EquipmentConflictException,
                        savedEquipmentId = null,
                    )
                }
            }
        }
    }

    fun consumeSaveCompletion() {
        _uiState.update {
            it.copy(savedEquipmentId = null, formErrors = emptyMap(), formStorageError = null, formCanReload = false)
        }
    }

    fun clearFormFeedback() {
        _uiState.update {
            it.copy(formErrors = emptyMap(), formStorageError = null, formCanReload = false, savedEquipmentId = null)
        }
    }

    fun reloadFormFromCurrent() {
        _uiState.update {
            it.copy(
                formErrors = emptyMap(),
                formStorageError = null,
                formCanReload = false,
                savedEquipmentId = null,
                formReloadToken = it.formReloadToken + 1,
            )
        }
    }

    fun clearFormError(field: EquipmentField) {
        _uiState.update { it.copy(formErrors = it.formErrors - field) }
    }

    fun archive(equipmentId: String) {
        if (_uiState.value.isArchiving || _uiState.value.isRestoring) return
        _uiState.update { it.copy(isArchiving = true, operationMessage = null) }
        viewModelScope.launch {
            try {
                repository.archive(equipmentId)
                _uiState.update {
                    it.copy(
                        isArchiving = false,
                        pendingUndoIds = listOf(equipmentId) + it.pendingUndoIds.filterNot { id -> id == equipmentId },
                        operationMessage = "Equipamento removido. Você pode desfazer ou recuperá-lo em Arquivados.",
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logFailure("archive", error)
                _uiState.update {
                    it.copy(isArchiving = false, operationMessage = "Não foi possível remover o equipamento. Tente novamente.")
                }
            }
        }
    }

    fun undoArchive() {
        val equipmentId = _uiState.value.pendingUndoIds.firstOrNull() ?: return
        restore(equipmentId, isUndo = true)
    }

    fun restore(equipmentId: String, isUndo: Boolean = false) {
        if (_uiState.value.isRestoring || _uiState.value.isArchiving) return
        _uiState.update { it.copy(isRestoring = true) }
        viewModelScope.launch {
            try {
                repository.restore(equipmentId)
                _uiState.update {
                    val remainingUndoIds = it.pendingUndoIds.filterNot { id -> id == equipmentId }
                    it.copy(
                        isRestoring = false,
                        pendingUndoIds = remainingUndoIds,
                        operationMessage = if (remainingUndoIds.isEmpty()) {
                            "Equipamento restaurado."
                        } else {
                            "Equipamento restaurado. Você ainda pode desfazer outra remoção."
                        },
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logFailure("restore", error)
                _uiState.update {
                    it.copy(
                        isRestoring = false,
                        operationMessage = if (isUndo) {
                            "Não foi possível desfazer agora. Toque em Tentar novamente ou use Arquivados."
                        } else {
                            "Não foi possível restaurar o equipamento. Tente novamente."
                        },
                    )
                }
            }
        }
    }

    fun clearOperationMessage() {
        _uiState.update { it.copy(operationMessage = null, pendingUndoIds = emptyList()) }
    }

    fun resolveSpecificationConflict(equipmentId: String, kind: String, selectedConflictId: String?) {
        if (_uiState.value.isResolvingConflict) return
        _uiState.update { it.copy(isResolvingConflict = true, conflictResolutionError = null) }
        viewModelScope.launch {
            try {
                repository.resolveSpecificationConflict(equipmentId, kind, selectedConflictId)
                _uiState.update { it.copy(isResolvingConflict = false, conflictResolutionError = null) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logFailure("resolve specification conflict", error)
                _uiState.update {
                    it.copy(
                        isResolvingConflict = false,
                        conflictResolutionError = "Não foi possível resolver este dado agora. Tente novamente.",
                    )
                }
            }
        }
    }

    fun acquireImageAccess(uri: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val acquired = try {
                repository.acquireImageAccess(uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logFailure("acquire image access", error)
                false
            }
            onResult(acquired)
        }
    }

    fun releaseImageAccessIfUnused(uri: String) {
        viewModelScope.launch {
            try {
                repository.releaseImageAccessIfUnused(uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logFailure("release image access", error)
            }
        }
    }

    class Factory(
        private val repository: EquipmentRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(EquipmentViewModel::class.java))
            return EquipmentViewModel(repository) as T
        }

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            require(modelClass.isAssignableFrom(EquipmentViewModel::class.java))
            return EquipmentViewModel(repository, extras.createSavedStateHandle()) as T
        }
    }

    private fun logFailure(operation: String, error: Exception) {
        logger.log(Level.WARNING, "Equipment operation failed: $operation", error)
    }

    companion object {
        private const val ROUTE_KEY = "equipment_route"
        private val logger: Logger = Logger.getLogger(EquipmentViewModel::class.java.name)
    }
}

object EquipmentRoutes {
    const val LIST = "list"
    const val ADD = "add"
    const val ARCHIVED = "archived"
    private const val DETAIL_PREFIX = "detail:"
    private const val EDIT_PREFIX = "edit:"

    fun detail(id: String): String = "$DETAIL_PREFIX$id"
    fun edit(id: String): String = "$EDIT_PREFIX$id"
    fun isDetail(route: String): Boolean = route.startsWith(DETAIL_PREFIX)
    fun isEdit(route: String): Boolean = route.startsWith(EDIT_PREFIX)
    fun equipmentId(route: String): String? = when {
        isDetail(route) -> route.removePrefix(DETAIL_PREFIX)
        isEdit(route) -> route.removePrefix(EDIT_PREFIX)
        else -> null
    }?.takeIf { it.isNotBlank() }
}

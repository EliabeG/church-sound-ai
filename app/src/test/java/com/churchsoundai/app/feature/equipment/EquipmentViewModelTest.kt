package com.churchsoundai.app.feature.equipment

import androidx.lifecycle.SavedStateHandle
import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentFormInput
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.repository.EquipmentRepository
import com.churchsoundai.app.domain.repository.EquipmentConflictException
import com.churchsoundai.app.domain.repository.EquipmentIdempotencyConflictException
import com.churchsoundai.app.domain.validation.ValidatedEquipmentDraft
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EquipmentViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun saveCompletionIsStateAndArchiveCanBeRestored() = runTest(dispatcher) {
        val repository = FakeEquipmentRepository()
        val viewModel = EquipmentViewModel(repository)
        advanceUntilIdle()

        viewModel.save(validInput("created-id", "Mesa reserva"))
        advanceUntilIdle()
        assertEquals("created-id", viewModel.uiState.value.savedEquipmentId)
        assertEquals(2, viewModel.uiState.value.equipment.size)

        viewModel.archive("created-id")
        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.archivedEquipment.size)
        assertTrue(viewModel.uiState.value.canUndo)

        viewModel.undoArchive()
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.equipment.size)
        assertFalse(viewModel.uiState.value.isSaving)
    }

    @Test
    fun twoRemovalsRemainRecoverableAndUndoUsesStackOrder() = runTest(dispatcher) {
        val repository = FakeEquipmentRepository(
            initial = listOf(equipment("one", "Mesa 1"), equipment("two", "Mesa 2")),
        )
        val viewModel = EquipmentViewModel(repository)
        advanceUntilIdle()

        viewModel.archive("one")
        advanceUntilIdle()
        viewModel.archive("two")
        advanceUntilIdle()
        assertEquals(listOf("two", "one"), viewModel.uiState.value.pendingUndoIds)
        assertEquals(2, viewModel.uiState.value.archivedEquipment.size)

        viewModel.undoArchive()
        advanceUntilIdle()
        assertEquals(listOf("one"), viewModel.uiState.value.pendingUndoIds)
        viewModel.restore("one")
        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.equipment.size)
    }

    @Test
    fun dismissingRemovalBannerPreventsUnrelatedLaterUndoAction() = runTest(dispatcher) {
        val repository = FakeEquipmentRepository(initial = listOf(equipment("one", "Mesa 1")))
        val viewModel = EquipmentViewModel(repository)
        advanceUntilIdle()

        viewModel.archive("one")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canUndo)
        viewModel.clearOperationMessage()
        assertFalse(viewModel.uiState.value.canUndo)

        viewModel.save(validInput("new-id", "Mesa nova"))
        advanceUntilIdle()
        assertEquals("Equipamento adicionado.", viewModel.uiState.value.operationMessage)
        assertFalse(viewModel.uiState.value.canUndo)
    }

    @Test
    fun failedUndoKeepsRetryAndSecondAttemptSucceeds() = runTest(dispatcher) {
        val repository = FakeEquipmentRepository(initial = listOf(equipment("one", "Mesa 1")))
        val viewModel = EquipmentViewModel(repository)
        advanceUntilIdle()
        viewModel.archive("one")
        advanceUntilIdle()
        repository.restoreFailuresRemaining = 1

        viewModel.undoArchive()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canUndo)
        assertTrue(viewModel.uiState.value.operationMessage.orEmpty().contains("Tentar novamente"))

        viewModel.undoArchive()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.canUndo)
        assertEquals(1, viewModel.uiState.value.equipment.size)
    }

    @Test
    fun doubleRestoreDispatchesOnlyOneRepositoryCall() = runTest(dispatcher) {
        val repository = FakeEquipmentRepository(initial = listOf(equipment("one", "Mesa 1", archived = true)))
        repository.restoreGate = CompletableDeferred()
        val viewModel = EquipmentViewModel(repository)
        advanceUntilIdle()

        viewModel.restore("one")
        viewModel.restore("one")
        runCurrent()
        assertEquals(1, repository.restoreCalls)
        repository.restoreGate?.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, repository.restoreCalls)
    }

    @Test
    fun storageFailureNeverExposesTechnicalMessage() = runTest(dispatcher) {
        val repository = FakeEquipmentRepository().apply { saveFailure = IllegalStateException("SQL table equipment path=C:/secret") }
        val viewModel = EquipmentViewModel(repository)
        advanceUntilIdle()
        viewModel.save(validInput("new-id", "Mesa segura"))
        advanceUntilIdle()

        val message = viewModel.uiState.value.formStorageError.orEmpty()
        assertTrue(message.contains("Não foi possível salvar"))
        assertFalse(message.contains("SQL"))
        assertFalse(message.contains("secret"))
    }

    @Test
    fun reusedTokenWithDifferentPayloadShowsExplicitRecoverableConflict() = runTest(dispatcher) {
        val repository = FakeEquipmentRepository().apply {
            saveFailure = EquipmentIdempotencyConflictException()
        }
        val viewModel = EquipmentViewModel(repository)
        advanceUntilIdle()

        viewModel.save(validInput("reused-token", "Dados diferentes"))
        advanceUntilIdle()

        val message = viewModel.uiState.value.formStorageError.orEmpty()
        assertTrue(message.contains("já foi salva com outros dados"))
        assertTrue(message.contains("Reabra o formulário"))
        assertNull(viewModel.uiState.value.savedEquipmentId)
    }

    @Test
    fun optimisticConflictPreservesFormAndOffersExplicitReload() = runTest(dispatcher) {
        val repository = FakeEquipmentRepository().apply { saveFailure = EquipmentConflictException() }
        val viewModel = EquipmentViewModel(repository)
        advanceUntilIdle()

        viewModel.save(validInput("seed-id", "Edição local").copy(id = "seed-id", expectedUpdatedAtEpochMillis = 1L))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.formCanReload)
        assertTrue(viewModel.uiState.value.formStorageError.orEmpty().contains("alterado em outra tela"))
        val priorToken = viewModel.uiState.value.formReloadToken
        viewModel.reloadFormFromCurrent()
        assertEquals(priorToken + 1, viewModel.uiState.value.formReloadToken)
        assertFalse(viewModel.uiState.value.formCanReload)
    }

    @Test
    fun routeDistinguishesNotFoundFromRecoverableDataFailure() = runTest(dispatcher) {
        val repository = FakeEquipmentRepository(initial = emptyList())
        val viewModel = EquipmentViewModel(repository)
        advanceUntilIdle()
        viewModel.openDetails("missing")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.routeState is EquipmentRouteUiState.NotFound)

        repository.observeFailure = IllegalArgumentException("corrupt enum")
        viewModel.retryRoute()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.routeState is EquipmentRouteUiState.Failure)
        assertFalse((viewModel.uiState.value.routeState as EquipmentRouteUiState.Failure).message.contains("enum"))
    }

    @Test
    fun savedRouteAndDirectObservationSurviveViewModelRecreation() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val repository = FakeEquipmentRepository(initial = listOf(equipment("one", "Mesa 1")))
        val first = EquipmentViewModel(repository, handle)
        advanceUntilIdle()
        first.openDetails("one")
        advanceUntilIdle()
        assertEquals("one", first.uiState.value.routeEquipment?.id)

        val recreated = EquipmentViewModel(repository, handle)
        advanceUntilIdle()
        assertTrue(EquipmentRoutes.isDetail(recreated.uiState.value.route))
        assertEquals("one", recreated.uiState.value.routeEquipment?.id)

        repository.archive("one")
        advanceUntilIdle()
        assertTrue(recreated.uiState.value.routeEquipment?.archivedAtEpochMillis != null)
        repository.removePermanentlyForTest("one")
        advanceUntilIdle()
        assertNull(recreated.uiState.value.routeEquipment)
    }

    private fun validInput(token: String, name: String) = EquipmentFormInput(
        creationToken = token,
        type = EquipmentType.MIXER,
        displayName = name,
        quantity = "1",
    )
}

private class FakeEquipmentRepository(
    initial: List<Equipment> = listOf(equipment("seed-id", "Mesa principal")),
) : EquipmentRepository {
    private val all = MutableStateFlow(initial)
    var initializeCalls = 0
    var restoreCalls = 0
    var restoreFailuresRemaining = 0
    var restoreGate: CompletableDeferred<Unit>? = null
    var saveFailure: Exception? = null
    var observeFailure: Exception? = null

    override fun observeActive(systemId: String): Flow<List<Equipment>> =
        all.map { values -> values.filter { it.archivedAtEpochMillis == null } }

    override fun observeArchived(systemId: String): Flow<List<Equipment>> =
        all.map { values -> values.filter { it.archivedAtEpochMillis != null } }

    override fun observe(equipmentId: String): Flow<Equipment?> = observeFailure?.let { error ->
        flow { throw error }
    } ?: all.map { values -> values.firstOrNull { it.id == equipmentId } }

    override suspend fun initialize() {
        initializeCalls++
    }

    override suspend fun create(draft: ValidatedEquipmentDraft): String {
        saveFailure?.let { throw it }
        if (all.value.none { it.id == draft.creationToken }) {
            all.value += equipment(draft.creationToken, draft.displayName)
        }
        return draft.creationToken
    }

    override suspend fun update(equipmentId: String, draft: ValidatedEquipmentDraft) {
        saveFailure?.let { throw it }
        all.value = all.value.map { if (it.id == equipmentId) it.copy(displayName = draft.displayName) else it }
    }

    override suspend fun archive(equipmentId: String) {
        all.value = all.value.map { if (it.id == equipmentId) it.copy(archivedAtEpochMillis = 2L) else it }
    }

    override suspend fun restore(equipmentId: String) {
        restoreCalls++
        restoreGate?.await()
        if (restoreFailuresRemaining > 0) {
            restoreFailuresRemaining--
            throw IllegalStateException("transient database failure")
        }
        all.value = all.value.map { if (it.id == equipmentId) it.copy(archivedAtEpochMillis = null) else it }
    }

    fun removePermanentlyForTest(equipmentId: String) {
        all.value = all.value.filterNot { it.id == equipmentId }
    }
}

private fun equipment(id: String, name: String, archived: Boolean = false) = Equipment(
    id = id,
    type = EquipmentType.MIXER,
    displayName = name,
    archivedAtEpochMillis = if (archived) 2L else null,
    createdAtEpochMillis = 1L,
    updatedAtEpochMillis = 1L,
)

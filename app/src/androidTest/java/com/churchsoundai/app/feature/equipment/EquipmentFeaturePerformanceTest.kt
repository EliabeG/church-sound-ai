package com.churchsoundai.app.feature.equipment

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollToNode
import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.repository.EquipmentRepository
import com.churchsoundai.app.domain.validation.ValidatedEquipmentDraft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EquipmentFeaturePerformanceTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun listWithHundredItemsScrollsToLastItemAndKeepsItInteractive() {
        val repository = HundredItemRepository()
        val viewModel = EquipmentViewModel(repository)
        composeRule.setContent {
            EquipmentFeatureHost(viewModel, header = {}, footer = {}, onStartCalibration = {})
        }

        composeRule.onNodeWithTag("equipment-list").performScrollToNode(
            hasContentDescription("Equipamento 100", substring = true),
        )
        composeRule.onNodeWithContentDescription("Equipamento 100", substring = true).assertIsDisplayed()
    }

    @Test
    fun everyVisibleClickableControlHasAnAccessibleName() {
        val viewModel = EquipmentViewModel(HundredItemRepository())
        composeRule.setContent {
            EquipmentFeatureHost(viewModel, header = {}, footer = {}, onStartCalibration = {})
        }
        composeRule.waitForIdle()

        val unnamed = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { node ->
            val descriptions = if (node.config.contains(SemanticsProperties.ContentDescription)) {
                node.config[SemanticsProperties.ContentDescription]
            } else emptyList()
            val text = if (node.config.contains(SemanticsProperties.Text)) {
                node.config[SemanticsProperties.Text]
            } else emptyList()
            descriptions.all { it.isBlank() } && text.all { it.text.isBlank() }
        }
        assertTrue("Clickable nodes without an accessible name: $unnamed", unnamed.isEmpty())
    }
}

private class HundredItemRepository : EquipmentRepository {
    private val data = MutableStateFlow(
        (1..100).map { index ->
            Equipment(
                id = "equipment-$index",
                type = EquipmentType.MIXER,
                displayName = "Equipamento $index",
                model = "M$index",
                sortOrder = index,
                createdAtEpochMillis = index.toLong(),
                updatedAtEpochMillis = index.toLong(),
            )
        },
    )

    override fun observeActive(systemId: String): Flow<List<Equipment>> = data
    override fun observeArchived(systemId: String): Flow<List<Equipment>> = data.map { emptyList() }
    override fun observe(equipmentId: String): Flow<Equipment?> = data.map { list -> list.firstOrNull { it.id == equipmentId } }
    override suspend fun initialize() = Unit
    override suspend fun create(draft: ValidatedEquipmentDraft): String = draft.creationToken
    override suspend fun update(equipmentId: String, draft: ValidatedEquipmentDraft) = Unit
    override suspend fun archive(equipmentId: String) = Unit
    override suspend fun restore(equipmentId: String) = Unit
}

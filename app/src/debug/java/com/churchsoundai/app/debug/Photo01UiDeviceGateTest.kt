package com.churchsoundai.app.debug

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollToNode
import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.repository.EquipmentRepository
import com.churchsoundai.app.domain.validation.ValidatedEquipmentDraft
import com.churchsoundai.app.feature.equipment.EquipmentFeatureHost
import com.churchsoundai.app.feature.equipment.EquipmentViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Same-APK Compose proofs for MIUI devices that reject a separate instrumentation APK. */
class Photo01UiDeviceGateTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<Photo01TestActivity>()

    @Test
    fun hundredItemListScrollsToLastInteractiveStableItem() {
        val viewModel = EquipmentViewModel(DeviceHundredItemRepository())
        composeRule.setContent {
            EquipmentFeatureHost(
                viewModel = viewModel,
                header = {},
                footer = {},
                onStartCalibration = {},
            )
        }

        composeRule.onNodeWithTag("equipment-list").performScrollToNode(
            hasContentDescription("Equipamento 100", substring = true),
        )
        composeRule.onNodeWithContentDescription("Equipamento 100", substring = true)
            .assertIsDisplayed()
            .assertHasClickAction()
    }

    @Test
    fun allVisibleClickableNodesExposeAnAccessibleName() {
        val viewModel = EquipmentViewModel(DeviceHundredItemRepository())
        composeRule.setContent {
            EquipmentFeatureHost(
                viewModel = viewModel,
                header = {},
                footer = {},
                onStartCalibration = {},
            )
        }
        composeRule.waitForIdle()

        val unnamed = composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { node ->
            val descriptions = if (node.config.contains(SemanticsProperties.ContentDescription)) {
                node.config[SemanticsProperties.ContentDescription]
            } else {
                emptyList()
            }
            val labels = if (node.config.contains(SemanticsProperties.Text)) {
                node.config[SemanticsProperties.Text]
            } else {
                emptyList()
            }
            descriptions.all(String::isBlank) && labels.all { it.text.isBlank() }
        }
        assertTrue("Unnamed clickables: $unnamed", unnamed.isEmpty())
    }
}

private class DeviceHundredItemRepository : EquipmentRepository {
    private val equipment = MutableStateFlow(
        (1..100).map { index ->
            Equipment(
                id = "device-ui-equipment-$index",
                type = EquipmentType.MIXER,
                displayName = "Equipamento $index",
                model = "M$index",
                sortOrder = index,
                createdAtEpochMillis = index.toLong(),
                updatedAtEpochMillis = index.toLong(),
            )
        },
    )

    override fun observeActive(systemId: String): Flow<List<Equipment>> = equipment
    override fun observeArchived(systemId: String): Flow<List<Equipment>> = equipment.map { emptyList() }
    override fun observe(equipmentId: String): Flow<Equipment?> =
        equipment.map { rows -> rows.firstOrNull { it.id == equipmentId } }

    override suspend fun initialize() = Unit
    override suspend fun create(draft: ValidatedEquipmentDraft): String = draft.creationToken
    override suspend fun update(equipmentId: String, draft: ValidatedEquipmentDraft) = Unit
    override suspend fun archive(equipmentId: String) = Unit
    override suspend fun restore(equipmentId: String) = Unit
}

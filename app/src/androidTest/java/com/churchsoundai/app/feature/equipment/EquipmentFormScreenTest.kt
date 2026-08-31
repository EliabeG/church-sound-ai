package com.churchsoundai.app.feature.equipment

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.assertTextContains
import androidx.compose.runtime.mutableStateOf
import com.churchsoundai.app.domain.model.EquipmentFormInput
import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentSpecification
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.model.SpecificationKind
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class EquipmentFormScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyFormShowsInlineValidationAndDoesNotClose() {
        var closed = false
        val errors = mutableStateOf<Map<com.churchsoundai.app.domain.validation.EquipmentField, String>>(emptyMap())
        composeRule.setContent {
            EquipmentFormScreen(
                equipment = null,
                isSaving = false,
                storageError = null,
                validationErrors = errors.value,
                savedEquipmentId = null,
                reloadToken = 0,
                canReload = false,
                onBack = { closed = true },
                onSave = {
                    errors.value = mapOf(com.churchsoundai.app.domain.validation.EquipmentField.DISPLAY_NAME to "Informe um nome.")
                },
                onSaveConsumed = {},
                onSaved = {},
                onReload = {},
                onClearError = { errors.value = errors.value - it },
                onClearFormFeedback = { errors.value = emptyMap() },
            )
        }

        composeRule.onNodeWithTag("equipment-form").performScrollToNode(hasTestTag("save-equipment"))
        composeRule.onNodeWithTag("save-equipment").performClick()
        composeRule.onNodeWithText("Informe um nome.").assertIsDisplayed()
        assertFalse(closed)
    }

    @Test
    fun validSaveClosesOnlyAfterRepositorySuccessCallback() {
        var savedInput: EquipmentFormInput? = null
        var closed = false
        val savedId = mutableStateOf<String?>(null)
        composeRule.setContent {
            EquipmentFormScreen(
                equipment = null,
                isSaving = false,
                storageError = null,
                validationErrors = emptyMap(),
                savedEquipmentId = savedId.value,
                reloadToken = 0,
                canReload = false,
                onBack = { closed = true },
                onSave = { input ->
                    savedInput = input
                    savedId.value = "new-id"
                },
                onSaveConsumed = { savedId.value = null },
                onSaved = { closed = true },
                onReload = {},
                onClearError = {},
                onClearFormFeedback = {},
            )
        }

        composeRule.onNodeWithTag("equipment-form").performScrollToNode(hasTestTag("equipment-name"))
        composeRule.onNodeWithTag("equipment-name").performTextInput("Mesa transmissão")
        composeRule.onNodeWithTag("equipment-form").performScrollToNode(hasTestTag("save-equipment"))
        composeRule.onNodeWithTag("save-equipment").performClick()

        composeRule.waitUntil { closed }
        assertTrue(savedInput?.displayName == "Mesa transmissão")
    }

    @Test
    fun formCreationTokenAndTypedValuesSurviveStateRestoration() {
        val restorationTester = StateRestorationTester(composeRule)
        var submitted: EquipmentFormInput? = null
        restorationTester.setContent {
            EquipmentFormScreen(
                equipment = null,
                isSaving = false,
                storageError = null,
                validationErrors = emptyMap(),
                savedEquipmentId = null,
                reloadToken = 0,
                canReload = false,
                onBack = {},
                onSave = { submitted = it },
                onSaveConsumed = {},
                onSaved = {},
                onReload = {},
                onClearError = {},
                onClearFormFeedback = {},
            )
        }
        composeRule.onNodeWithTag("equipment-form").performScrollToNode(hasTestTag("equipment-name"))
        composeRule.onNodeWithTag("equipment-name").performTextInput("Mesa restaurada")
        restorationTester.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithTag("equipment-form").performScrollToNode(hasTestTag("equipment-name"))
        composeRule.onNodeWithTag("equipment-name").assertTextContains("Mesa restaurada")
        composeRule.onNodeWithTag("equipment-form").performScrollToNode(hasTestTag("save-equipment"))
        composeRule.onNodeWithTag("save-equipment").performClick()
        assertTrue(submitted?.displayName == "Mesa restaurada")
        assertTrue(submitted?.creationToken?.isNotBlank() == true)
    }

    @Test
    fun categoryChangeWithIncompatibleDataRequiresExplicitConfirmation() {
        val mixer = Equipment(
            id = "mixer",
            type = EquipmentType.MIXER,
            displayName = "Mesa",
            specifications = listOf(
                EquipmentSpecification(kind = SpecificationKind.CHANNELS, numberValue = 12.0),
            ),
            createdAtEpochMillis = 1,
            updatedAtEpochMillis = 2,
        )
        composeRule.setContent {
            EquipmentFormScreen(
                equipment = mixer,
                isSaving = false,
                storageError = null,
                validationErrors = emptyMap(),
                savedEquipmentId = null,
                reloadToken = 0,
                canReload = false,
                onBack = {},
                onSave = {},
                onSaveConsumed = {},
                onSaved = {},
                onReload = {},
                onClearError = {},
                onClearFormFeedback = {},
            )
        }

        composeRule.onNodeWithTag("equipment-form").performScrollToNode(hasTestTag("equipment-category-selector"))
        composeRule.onNodeWithTag("equipment-category-selector").performClick()
        composeRule.onNodeWithTag("equipment-category-pa").performClick()
        composeRule.onNodeWithText("Alterar categoria?").assertIsDisplayed()
        composeRule.onNodeWithText("Canais", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Manter categoria").performClick()
        composeRule.onNodeWithTag("equipment-category-selector").assertIsDisplayed()
    }

    @Test
    fun editUsesReferenceSaveLabel() {
        val mixer = Equipment(
            id = "mixer",
            type = EquipmentType.MIXER,
            displayName = "Mesa",
            createdAtEpochMillis = 1,
            updatedAtEpochMillis = 2,
        )
        composeRule.setContent {
            EquipmentFormScreen(
                equipment = mixer,
                isSaving = false,
                storageError = null,
                validationErrors = emptyMap(),
                savedEquipmentId = null,
                reloadToken = 0,
                canReload = false,
                onBack = {},
                onSave = {},
                onSaveConsumed = {},
                onSaved = {},
                onReload = {},
                onClearError = {},
                onClearFormFeedback = {},
            )
        }

        composeRule.onNodeWithTag("equipment-form").performScrollToNode(hasText("Salvar Alterações"))
        composeRule.onNodeWithText("Salvar Alterações").assertIsDisplayed()
    }
}

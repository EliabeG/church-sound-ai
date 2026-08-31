package com.churchsoundai.app.domain.validation

import com.churchsoundai.app.domain.model.AmplificationMode
import com.churchsoundai.app.domain.model.EquipmentFormInput
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.model.SpecificationKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EquipmentValidatorTest {
    @Test
    fun validPa_acceptsBrazilianDecimalsAndBuildsTypedSpecifications() {
        val result = EquipmentValidator.validate(
            EquipmentFormInput(
                type = EquipmentType.PA,
                displayName = "  PA principal  ",
                manufacturer = "Oneal",
                model = "OPB-1660",
                quantity = "2",
                amplificationMode = AmplificationMode.ACTIVE_AND_PASSIVE,
                frequencyStartHz = "60",
                frequencyEndHz = "18000",
                powerRmsW = "230,5",
                impedanceOhm = "8",
                horizontalCoverageDegrees = "60",
                verticalCoverageDegrees = "40",
                driverSizeInches = "12",
            ),
        )

        assertTrue(result.isValid)
        assertEquals("PA principal", result.value?.displayName)
        assertEquals(2, result.value?.quantity)
        assertEquals(
            230.5,
            result.value?.specifications?.first { it.kind == SpecificationKind.POWER_RMS }?.numberValue ?: 0.0,
            0.0,
        )
    }

    @Test
    fun requiredAndBoundaryErrorsAreReturnedPerField() {
        val result = EquipmentValidator.validate(
            EquipmentFormInput(
                displayName = " ",
                quantity = "0",
                channels = "1000",
            ),
        )

        assertFalse(result.isValid)
        assertNull(result.value)
        assertTrue(EquipmentField.DISPLAY_NAME in result.errors)
        assertTrue(EquipmentField.QUANTITY in result.errors)
        assertTrue(EquipmentField.CHANNELS in result.errors)
    }

    @Test
    fun frequencyRangeRequiresBothEndsAndAscendingOrder() {
        val missingEnd = EquipmentValidator.validate(
            EquipmentFormInput(
                type = EquipmentType.SUBWOOFER,
                displayName = "Sub",
                frequencyStartHz = "45",
            ),
        )
        assertTrue(EquipmentField.FREQUENCY_END in missingEnd.errors)

        val descending = EquipmentValidator.validate(
            EquipmentFormInput(
                type = EquipmentType.SUBWOOFER,
                displayName = "Sub",
                frequencyStartHz = "120",
                frequencyEndHz = "50",
            ),
        )
        assertTrue(EquipmentField.FREQUENCY_END in descending.errors)
    }

    @Test
    fun irrelevantHiddenFieldsAreNeverPersistedAfterCategoryChange() {
        val result = EquipmentValidator.validate(
            EquipmentFormInput(
                type = EquipmentType.EQUALIZER,
                displayName = "Equalizador",
                bands = "15",
                powerRmsW = "abc",
                channels = "9999",
                amplificationMode = AmplificationMode.ACTIVE,
            ),
        )

        assertTrue(result.isValid)
        assertNull(result.value?.amplificationMode)
        assertEquals(listOf(SpecificationKind.BANDS), result.value?.specifications?.map { it.kind })
    }

    @Test
    fun nonFiniteOrOutOfRangeNumbersAreRejected() {
        val result = EquipmentValidator.validate(
            EquipmentFormInput(
                type = EquipmentType.PA,
                displayName = "PA",
                powerRmsW = "1e309",
                impedanceOhm = "0",
                horizontalCoverageDegrees = "361",
                verticalCoverageDegrees = "181",
            ),
        )

        assertFalse(result.isValid)
        assertTrue(EquipmentField.POWER_RMS in result.errors)
        assertTrue(EquipmentField.IMPEDANCE in result.errors)
        assertTrue(EquipmentField.HORIZONTAL_COVERAGE in result.errors)
        assertTrue(EquipmentField.VERTICAL_COVERAGE in result.errors)
    }

    @Test
    fun paCoverageMustBeProvidedAsACompletePair() {
        val missingVertical = EquipmentValidator.validate(
            EquipmentFormInput(
                type = EquipmentType.PA,
                displayName = "PA",
                horizontalCoverageDegrees = "60",
            ),
        )
        val missingHorizontal = EquipmentValidator.validate(
            EquipmentFormInput(
                type = EquipmentType.PA,
                displayName = "PA",
                verticalCoverageDegrees = "40",
            ),
        )

        assertTrue(EquipmentField.VERTICAL_COVERAGE in missingVertical.errors)
        assertTrue(EquipmentField.HORIZONTAL_COVERAGE in missingHorizontal.errors)
    }

    @Test
    fun imageMustBeADurableContentReference() {
        val invalid = EquipmentValidator.validate(
            EquipmentFormInput(displayName = "Mesa", imageUri = "file:///sdcard/temporary.jpg"),
        )
        val valid = EquipmentValidator.validate(
            EquipmentFormInput(displayName = "Mesa", imageUri = "content://media/external/images/42"),
        )

        assertTrue(EquipmentField.IMAGE in invalid.errors)
        assertTrue(valid.isValid)
        assertEquals("content://media/external/images/42", valid.value?.imageUri)
    }

    @Test
    fun invisibleAndBidirectionalControlOnlyNamesAreRejectedAndSafeTextIsNormalized() {
        val invisible = EquipmentValidator.validate(
            EquipmentFormInput(displayName = "\u200B\u200E\u202E\u2066"),
        )
        assertFalse(invisible.isValid)
        assertTrue(EquipmentField.DISPLAY_NAME in invisible.errors)

        val normalized = EquipmentValidator.validate(
            EquipmentFormInput(displayName = "  Mesa\u200B   Principal  "),
        )
        assertTrue(normalized.isValid)
        assertEquals("Mesa Principal", normalized.value?.displayName)
    }
}

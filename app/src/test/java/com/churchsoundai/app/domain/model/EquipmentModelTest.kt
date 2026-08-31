package com.churchsoundai.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EquipmentModelTest {
    @Test
    fun paDetailUsesTruthfulOrderedReferenceRowsAndBrazilianFormatting() {
        val equipment = equipment(
            type = EquipmentType.PA,
            amplificationMode = AmplificationMode.ACTIVE_AND_PASSIVE,
            quantity = 2,
            notes = "Driver de titânio",
            specifications = listOf(
                range(SpecificationKind.FREQUENCY_RESPONSE, 60.0, 18_000.0),
                scalar(SpecificationKind.POWER_RMS, 230.5),
                scalar(SpecificationKind.HORIZONTAL_COVERAGE, 60.0),
                scalar(SpecificationKind.VERTICAL_COVERAGE, 40.0),
                scalar(SpecificationKind.IMPEDANCE, 8.0),
                scalar(SpecificationKind.DRIVER_SIZE, 12.0),
            ),
        )

        assertEquals("Oneal OPB-1660 (Ativa + Passiva)", equipment.detailTitleWithAmplification)
        assertEquals(
            listOf(
                "Tipo" to "Caixa Ativa + Passiva 12\"",
                "Resposta de Frequência" to "60 Hz – 18 kHz",
                "Potência (RMS)" to "230,5 W",
                "Cobertura (H × V)" to "60° × 40°",
                "Impedância" to "8 Ω",
                "Quantidade" to "2",
                "Uso" to "Não informado",
                "Notas" to "Driver de titânio",
            ),
            equipment.displaySpecifications().map { it.label to it.value },
        )
    }

    @Test
    fun eachCategoryUsesOnlyItsSchemaAndMissingValuesAreExplicit() {
        val mixer = equipment(
            type = EquipmentType.MIXER,
            specifications = listOf(
                scalar(SpecificationKind.CHANNELS, 12.0),
                text(SpecificationKind.CONNECTION, "USB"),
            ),
        )
        val equalizer = equipment(
            type = EquipmentType.EQUALIZER,
            specifications = listOf(scalar(SpecificationKind.BANDS, 15.0)),
        )
        val monitor = equipment(type = EquipmentType.MONITOR)
        val subwoofer = equipment(type = EquipmentType.SUBWOOFER)

        assertEquals(listOf("Tipo", "Canais", "Conexão", "Uso", "Notas"), mixer.displaySpecifications().map { it.label })
        assertEquals("15", equalizer.displaySpecifications().first { it.label == "Bandas" }.value)
        assertEquals("Não informado", monitor.displaySpecifications().first { it.label == "Resposta de Frequência" }.value)
        assertFalse(subwoofer.displaySpecifications().any { it.label.contains("Cobertura") })
    }

    @Test
    fun formRoundTripIsLosslessAndNeverUsesScientificNotation() {
        val original = equipment(
            type = EquipmentType.PA,
            imageUri = "content://photos/pa-1",
            specifications = listOf(
                range(SpecificationKind.FREQUENCY_RESPONSE, 0.01, 100_000.0),
                scalar(SpecificationKind.POWER_RMS, 0.000001),
                scalar(SpecificationKind.HORIZONTAL_COVERAGE, 60.0),
                scalar(SpecificationKind.VERTICAL_COVERAGE, 40.0),
            ),
        )

        val form = EquipmentFormInput.from(original)

        assertEquals("0,01", form.frequencyStartHz)
        assertEquals("100000", form.frequencyEndHz)
        assertEquals("0,000001", form.powerRmsW)
        assertEquals(original.imageUri, form.imageUri)
        assertFalse(form.powerRmsW.contains('E', ignoreCase = true))
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicateSpecificationKindIsRejectedAsRecoverableIntegrityFailure() {
        equipment(
            type = EquipmentType.PA,
            specifications = listOf(
                scalar(SpecificationKind.POWER_RMS, 100.0),
                scalar(SpecificationKind.POWER_RMS, 200.0),
            ),
        ).specificationValues()
    }

    @Test
    fun categoryChangeListsAndClearsOnlyIncompatibleData() {
        val form = EquipmentFormInput(
            type = EquipmentType.PA,
            displayName = "PA",
            frequencyStartHz = "60",
            frequencyEndHz = "18000",
            powerRmsW = "230",
            horizontalCoverageDegrees = "60",
            verticalCoverageDegrees = "40",
            purpose = "Nave",
        )

        val discarded = form.categoryDataThatWouldBeDiscarded(EquipmentType.MIXER)
        assertTrue(discarded.contains("Resposta de frequência"))
        assertTrue(discarded.contains("Cobertura horizontal"))
        val changed = form.withEquipmentType(EquipmentType.MIXER)
        assertEquals("", changed.frequencyStartHz)
        assertEquals("", changed.horizontalCoverageDegrees)
        assertEquals("Nave", changed.purpose)
    }

    @Test
    fun speakerAmplificationAloneRequiresConfirmationBeforeChangingToMixer() {
        val form = EquipmentFormInput(
            type = EquipmentType.PA,
            displayName = "PA",
            amplificationMode = AmplificationMode.ACTIVE,
        )

        assertEquals(listOf("Amplificação"), form.categoryDataThatWouldBeDiscarded(EquipmentType.MIXER))
        assertEquals(null, form.withEquipmentType(EquipmentType.MIXER).amplificationMode)
    }

    private fun equipment(
        type: EquipmentType,
        amplificationMode: AmplificationMode? = null,
        quantity: Int = 1,
        notes: String? = null,
        imageUri: String? = null,
        specifications: List<EquipmentSpecification> = emptyList(),
    ) = Equipment(
        id = "equipment-${type.name}",
        type = type,
        displayName = type.displayName,
        manufacturer = "Oneal",
        model = "OPB-1660",
        quantity = quantity,
        amplificationMode = amplificationMode,
        specifications = specifications,
        notes = notes,
        imageUri = imageUri,
        createdAtEpochMillis = 1,
        updatedAtEpochMillis = 2,
    )

    private fun scalar(kind: SpecificationKind, value: Double) = EquipmentSpecification(
        id = kind.name,
        kind = kind,
        numberValue = value,
    )

    private fun range(kind: SpecificationKind, start: Double, end: Double) = EquipmentSpecification(
        id = kind.name,
        kind = kind,
        numberValue = start,
        secondaryNumberValue = end,
    )

    private fun text(kind: SpecificationKind, value: String) = EquipmentSpecification(
        id = kind.name,
        kind = kind,
        textValue = value,
    )
}

package com.churchsoundai.app.domain.validation

import com.churchsoundai.app.domain.model.AmplificationMode
import com.churchsoundai.app.domain.model.EquipmentFormInput
import com.churchsoundai.app.domain.model.EquipmentSpecSchema
import com.churchsoundai.app.domain.model.EquipmentSpecification
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.model.SpecificationKind
import java.text.Normalizer

enum class EquipmentField {
    DISPLAY_NAME,
    MANUFACTURER,
    MODEL,
    QUANTITY,
    FREQUENCY_START,
    FREQUENCY_END,
    POWER_RMS,
    IMPEDANCE,
    HORIZONTAL_COVERAGE,
    VERTICAL_COVERAGE,
    CHANNELS,
    BANDS,
    DRIVER_SIZE,
    CONNECTION,
    PURPOSE,
    NOTES,
    IMAGE,
}

data class ValidatedEquipmentDraft(
    val id: String?,
    val creationToken: String,
    val expectedUpdatedAtEpochMillis: Long?,
    val type: EquipmentType,
    val displayName: String,
    val manufacturer: String?,
    val model: String?,
    val quantity: Int,
    val amplificationMode: AmplificationMode?,
    val specifications: List<EquipmentSpecification>,
    val notes: String?,
    val imageUri: String?,
    val sortOrder: Int,
)

data class EquipmentValidationResult(
    val value: ValidatedEquipmentDraft?,
    val errors: Map<EquipmentField, String>,
) {
    val isValid: Boolean get() = value != null && errors.isEmpty()
}

object EquipmentValidator {
    private const val NAME_MAX = 80
    private const val SHORT_TEXT_MAX = 120
    private const val NOTES_MAX = 1_000

    fun validate(input: EquipmentFormInput): EquipmentValidationResult {
        val errors = linkedMapOf<EquipmentField, String>()

        val displayName = input.displayName.toSafeVisibleText()
        if (displayName.isEmpty()) errors[EquipmentField.DISPLAY_NAME] = "Informe um nome com caracteres visíveis."
        else if (displayName.length > NAME_MAX) errors[EquipmentField.DISPLAY_NAME] = "Use no máximo $NAME_MAX caracteres."

        val manufacturer = input.manufacturer.cleanOptional(EquipmentField.MANUFACTURER, NAME_MAX, errors)
        val model = input.model.cleanOptional(EquipmentField.MODEL, NAME_MAX, errors)
        val connection = input.connection.takeIf {
            input.type == EquipmentType.MIXER || input.type == EquipmentType.EQUALIZER
        }?.cleanOptional(EquipmentField.CONNECTION, SHORT_TEXT_MAX, errors)
        val purpose = input.purpose.cleanOptional(EquipmentField.PURPOSE, SHORT_TEXT_MAX, errors)
        val notes = input.notes.cleanOptional(EquipmentField.NOTES, NOTES_MAX, errors)
        val isSpeaker = EquipmentSpecSchema.isApplicable(SpecificationKind.FREQUENCY_RESPONSE, input.type)
        val imageUri = input.imageUri?.trim()?.takeIf(String::isNotEmpty)
        if (imageUri != null && (imageUri.length > 2_048 || !imageUri.substringBefore(':').equals("content", true))) {
            errors[EquipmentField.IMAGE] = "Escolha uma imagem válida pelo seletor do dispositivo."
        }

        val quantity = input.quantity.trim().toIntOrNull()
        if (quantity == null || quantity !in 1..99) {
            errors[EquipmentField.QUANTITY] = "Use um número inteiro entre 1 e 99."
        }

        val frequencyStart = input.frequencyStartHz.takeIf { isSpeaker }?.optionalNumber(
            EquipmentField.FREQUENCY_START, "Use uma frequência entre 0,01 e 100000 Hz.", errors,
        ) { it in 0.01..100_000.0 }
        val frequencyEnd = input.frequencyEndHz.takeIf { isSpeaker }?.optionalNumber(
            EquipmentField.FREQUENCY_END, "Use uma frequência entre 0,01 e 100000 Hz.", errors,
        ) { it in 0.01..100_000.0 }
        if (isSpeaker && ((frequencyStart == null) xor (frequencyEnd == null))) {
            if (frequencyStart == null && input.frequencyStartHz.isBlank()) {
                errors[EquipmentField.FREQUENCY_START] = "Informe o início e o fim da faixa."
            }
            if (frequencyEnd == null && input.frequencyEndHz.isBlank()) {
                errors[EquipmentField.FREQUENCY_END] = "Informe o início e o fim da faixa."
            }
        } else if (frequencyStart != null && frequencyEnd != null && frequencyStart >= frequencyEnd) {
            errors[EquipmentField.FREQUENCY_END] = "A frequência final deve ser maior que a inicial."
        }

        val power = input.powerRmsW.takeIf { isSpeaker }?.optionalNumber(
            EquipmentField.POWER_RMS, "Use potência RMS entre 0 e 100000 W.", errors,
        ) { it in 0.0..100_000.0 }
        val impedance = input.impedanceOhm.takeIf { isSpeaker }?.optionalNumber(
            EquipmentField.IMPEDANCE, "Use impedância entre 0,01 e 10000 Ω.", errors,
        ) { it in 0.01..10_000.0 }
        val horizontalCoverage = input.horizontalCoverageDegrees.takeIf { input.type == EquipmentType.PA }?.optionalNumber(
            EquipmentField.HORIZONTAL_COVERAGE, "Use cobertura entre 1° e 360°.", errors,
        ) { it in 1.0..360.0 }
        val verticalCoverage = input.verticalCoverageDegrees.takeIf { input.type == EquipmentType.PA }?.optionalNumber(
            EquipmentField.VERTICAL_COVERAGE, "Use cobertura entre 1° e 180°.", errors,
        ) { it in 1.0..180.0 }
        if (input.type == EquipmentType.PA && ((horizontalCoverage == null) xor (verticalCoverage == null))) {
            if (horizontalCoverage == null && input.horizontalCoverageDegrees.isBlank()) {
                errors[EquipmentField.HORIZONTAL_COVERAGE] = "Informe as coberturas horizontal e vertical."
            }
            if (verticalCoverage == null && input.verticalCoverageDegrees.isBlank()) {
                errors[EquipmentField.VERTICAL_COVERAGE] = "Informe as coberturas horizontal e vertical."
            }
        }
        val channels = input.channels.takeIf { input.type == EquipmentType.MIXER }?.optionalInteger(
            EquipmentField.CHANNELS, "Use um número inteiro entre 1 e 999.", errors, 1..999,
        )
        val bands = input.bands.takeIf { input.type == EquipmentType.EQUALIZER }?.optionalInteger(
            EquipmentField.BANDS, "Use um número inteiro entre 1 e 999.", errors, 1..999,
        )
        val driverSize = input.driverSizeInches.takeIf { isSpeaker }?.optionalNumber(
            EquipmentField.DRIVER_SIZE, "Use tamanho entre 0,1 e 100 polegadas.", errors,
        ) { it in 0.1..100.0 }

        if (errors.isNotEmpty() || quantity == null) return EquipmentValidationResult(null, errors)

        var order = 0
        val specifications = buildList {
            if (frequencyStart != null && frequencyEnd != null) add(
                EquipmentSpecification(
                    kind = SpecificationKind.FREQUENCY_RESPONSE,
                    numberValue = frequencyStart,
                    secondaryNumberValue = frequencyEnd,
                    sortOrder = order++,
                ),
            )
            power?.let { add(EquipmentSpecification(kind = SpecificationKind.POWER_RMS, numberValue = it, sortOrder = order++)) }
            impedance?.let { add(EquipmentSpecification(kind = SpecificationKind.IMPEDANCE, numberValue = it, sortOrder = order++)) }
            horizontalCoverage?.let { add(EquipmentSpecification(kind = SpecificationKind.HORIZONTAL_COVERAGE, numberValue = it, sortOrder = order++)) }
            verticalCoverage?.let { add(EquipmentSpecification(kind = SpecificationKind.VERTICAL_COVERAGE, numberValue = it, sortOrder = order++)) }
            channels?.let { add(EquipmentSpecification(kind = SpecificationKind.CHANNELS, numberValue = it.toDouble(), sortOrder = order++)) }
            bands?.let { add(EquipmentSpecification(kind = SpecificationKind.BANDS, numberValue = it.toDouble(), sortOrder = order++)) }
            driverSize?.let { add(EquipmentSpecification(kind = SpecificationKind.DRIVER_SIZE, numberValue = it, sortOrder = order++)) }
            connection?.let { add(EquipmentSpecification(kind = SpecificationKind.CONNECTION, textValue = it, sortOrder = order++)) }
            purpose?.let { add(EquipmentSpecification(kind = SpecificationKind.PURPOSE, textValue = it, sortOrder = order++)) }
        }

        return EquipmentValidationResult(
            value = ValidatedEquipmentDraft(
                id = input.id,
                creationToken = input.creationToken,
                expectedUpdatedAtEpochMillis = input.expectedUpdatedAtEpochMillis,
                type = input.type,
                displayName = displayName,
                manufacturer = manufacturer,
                model = model,
                quantity = quantity,
                amplificationMode = input.amplificationMode.takeIf { isSpeaker },
                specifications = specifications,
                notes = notes,
                imageUri = imageUri,
                sortOrder = input.sortOrder,
            ),
            errors = emptyMap(),
        )
    }

    private fun String.cleanOptional(
        field: EquipmentField,
        maxLength: Int,
        errors: MutableMap<EquipmentField, String>,
    ): String? {
        val clean = toSafeVisibleText()
        if (clean.length > maxLength) errors[field] = "Use no máximo $maxLength caracteres."
        return clean.ifBlank { null }
    }

    private fun String.toSafeVisibleText(): String = Normalizer.normalize(this, Normalizer.Form.NFKC)
        .filterNot { character ->
            when (Character.getType(character)) {
                Character.CONTROL.toInt(),
                Character.FORMAT.toInt(),
                Character.SURROGATE.toInt(),
                Character.PRIVATE_USE.toInt(),
                Character.UNASSIGNED.toInt(),
                -> true
                else -> false
            }
        }
        .trim()
        .replace(Regex("\\s+"), " ")

    private fun String.optionalNumber(
        field: EquipmentField,
        error: String,
        errors: MutableMap<EquipmentField, String>,
        validRange: (Double) -> Boolean,
    ): Double? {
        if (isBlank()) return null
        val value = trim().replace(',', '.').toDoubleOrNull()
        if (value == null || !value.isFinite() || !validRange(value)) errors[field] = error
        return value?.takeIf { it.isFinite() && validRange(it) }
    }

    private fun String.optionalInteger(
        field: EquipmentField,
        error: String,
        errors: MutableMap<EquipmentField, String>,
        range: IntRange,
    ): Int? {
        if (isBlank()) return null
        val value = trim().toIntOrNull()
        if (value == null || value !in range) errors[field] = error
        return value?.takeIf { it in range }
    }
}

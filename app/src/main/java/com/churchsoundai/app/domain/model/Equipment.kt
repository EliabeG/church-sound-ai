package com.churchsoundai.app.domain.model

import java.math.BigDecimal
import java.util.UUID

enum class EquipmentType(val displayName: String) {
    MIXER("Mesa de som"),
    EQUALIZER("Equalizador gráfico"),
    PA("PA principal"),
    MONITOR("Monitor / retorno"),
    SUBWOOFER("Subwoofer"),
}

enum class AmplificationMode(val displayName: String) {
    ACTIVE("Ativa"),
    PASSIVE("Passiva"),
    ACTIVE_AND_PASSIVE("Ativa + Passiva"),
}

enum class SpecificationKind(val label: String, val unit: String?) {
    FREQUENCY_RESPONSE("Resposta de frequência", "Hz"),
    POWER_RMS("Potência RMS", "W"),
    IMPEDANCE("Impedância", "Ω"),
    HORIZONTAL_COVERAGE("Cobertura horizontal", "°"),
    VERTICAL_COVERAGE("Cobertura vertical", "°"),
    CHANNELS("Canais", null),
    BANDS("Bandas", null),
    DRIVER_SIZE("Tamanho do falante", "\""),
    CONNECTION("Conexão", null),
    PURPOSE("Uso", null),
}

sealed interface EquipmentSpecValue {
    data class Scalar(val value: Double) : EquipmentSpecValue
    data class Range(val start: Double, val end: Double) : EquipmentSpecValue
    data class Text(val value: String) : EquipmentSpecValue
}

enum class EquipmentSpecShape { SCALAR, RANGE, TEXT }

data class EquipmentSpecDefinition(
    val kind: SpecificationKind,
    val shape: EquipmentSpecShape,
    val equipmentTypes: Set<EquipmentType>,
    val minimum: Double? = null,
    val maximum: Double? = null,
    val secondaryMinimum: Double? = null,
    val secondaryMaximum: Double? = null,
    val wholeNumber: Boolean = false,
)

/** One schema drives persistence validation, form composition and detail rendering. */
object EquipmentSpecSchema {
    private val speakers = setOf(EquipmentType.PA, EquipmentType.MONITOR, EquipmentType.SUBWOOFER)
    private val allTypes = EquipmentType.entries.toSet()

    private val definitions = listOf(
        EquipmentSpecDefinition(
            SpecificationKind.FREQUENCY_RESPONSE,
            EquipmentSpecShape.RANGE,
            speakers,
            minimum = 0.01,
            maximum = 100_000.0,
            secondaryMinimum = 0.01,
            secondaryMaximum = 100_000.0,
        ),
        EquipmentSpecDefinition(SpecificationKind.POWER_RMS, EquipmentSpecShape.SCALAR, speakers, 0.0, 100_000.0),
        EquipmentSpecDefinition(SpecificationKind.IMPEDANCE, EquipmentSpecShape.SCALAR, speakers, 0.01, 10_000.0),
        EquipmentSpecDefinition(
            SpecificationKind.HORIZONTAL_COVERAGE,
            EquipmentSpecShape.SCALAR,
            setOf(EquipmentType.PA),
            1.0,
            360.0,
        ),
        EquipmentSpecDefinition(
            SpecificationKind.VERTICAL_COVERAGE,
            EquipmentSpecShape.SCALAR,
            setOf(EquipmentType.PA),
            1.0,
            180.0,
        ),
        EquipmentSpecDefinition(
            SpecificationKind.CHANNELS,
            EquipmentSpecShape.SCALAR,
            setOf(EquipmentType.MIXER),
            1.0,
            999.0,
            wholeNumber = true,
        ),
        EquipmentSpecDefinition(
            SpecificationKind.BANDS,
            EquipmentSpecShape.SCALAR,
            setOf(EquipmentType.EQUALIZER),
            1.0,
            999.0,
            wholeNumber = true,
        ),
        EquipmentSpecDefinition(SpecificationKind.DRIVER_SIZE, EquipmentSpecShape.SCALAR, speakers, 0.1, 100.0),
        EquipmentSpecDefinition(
            SpecificationKind.CONNECTION,
            EquipmentSpecShape.TEXT,
            setOf(EquipmentType.MIXER, EquipmentType.EQUALIZER),
        ),
        EquipmentSpecDefinition(SpecificationKind.PURPOSE, EquipmentSpecShape.TEXT, allTypes),
    )

    private val byKind = definitions.associateBy(EquipmentSpecDefinition::kind)

    fun definitionsFor(type: EquipmentType): List<EquipmentSpecDefinition> = definitions.filter { type in it.equipmentTypes }

    fun definition(kind: SpecificationKind): EquipmentSpecDefinition = requireNotNull(byKind[kind])

    fun isApplicable(kind: SpecificationKind, type: EquipmentType): Boolean = type in definition(kind).equipmentTypes

    fun typedValue(specification: EquipmentSpecification): EquipmentSpecValue? {
        val definition = definition(specification.kind)
        val value = when (definition.shape) {
            EquipmentSpecShape.SCALAR -> {
                if (specification.textValue != null || specification.secondaryNumberValue != null) return null
                EquipmentSpecValue.Scalar(specification.numberValue ?: return null)
            }
            EquipmentSpecShape.RANGE -> {
                if (specification.textValue != null) return null
                EquipmentSpecValue.Range(
                    specification.numberValue ?: return null,
                    specification.secondaryNumberValue ?: return null,
                )
            }
            EquipmentSpecShape.TEXT -> {
                if (specification.numberValue != null || specification.secondaryNumberValue != null) return null
                EquipmentSpecValue.Text(specification.textValue?.takeIf(String::isNotBlank) ?: return null)
            }
        }
        return value.takeIf { isValueValid(definition, it) }
    }

    private fun isValueValid(definition: EquipmentSpecDefinition, value: EquipmentSpecValue): Boolean = when (value) {
        is EquipmentSpecValue.Scalar -> value.value.isFinite() &&
            definition.minimum?.let { value.value >= it } != false &&
            definition.maximum?.let { value.value <= it } != false &&
            (!definition.wholeNumber || value.value % 1.0 == 0.0)
        is EquipmentSpecValue.Range -> value.start.isFinite() && value.end.isFinite() && value.start < value.end &&
            definition.minimum?.let { value.start >= it } != false &&
            definition.maximum?.let { value.start <= it } != false &&
            definition.secondaryMinimum?.let { value.end >= it } != false &&
            definition.secondaryMaximum?.let { value.end <= it } != false
        is EquipmentSpecValue.Text -> value.value.isNotBlank()
    }
}

data class EquipmentSpecification(
    val id: String = UUID.randomUUID().toString(),
    val kind: SpecificationKind,
    val numberValue: Double? = null,
    val secondaryNumberValue: Double? = null,
    val textValue: String? = null,
    val sortOrder: Int = 0,
) {
    val label: String get() = kind.label
    val typedValue: EquipmentSpecValue? get() = EquipmentSpecSchema.typedValue(this)

    fun formattedValue(): String = when (val value = typedValue) {
        is EquipmentSpecValue.Range -> "${value.start.formatNumber()} Hz – ${formatFrequency(value.end)}"
        is EquipmentSpecValue.Scalar -> "${value.value.formatNumber()}${kind.unit?.let { " $it" }.orEmpty()}"
        is EquipmentSpecValue.Text -> value.value
        null -> "Não informado"
    }

    private fun formatFrequency(value: Double): String =
        if (value >= 1_000.0) "${(value / 1_000.0).formatNumber()} kHz" else "${value.formatNumber()} Hz"
}

data class EquipmentSpecificationConflict(
    val id: String,
    val specification: EquipmentSpecification,
    val reason: String,
)

data class Equipment(
    val id: String,
    val type: EquipmentType,
    val displayName: String,
    val manufacturer: String? = null,
    val model: String? = null,
    val quantity: Int = 1,
    val amplificationMode: AmplificationMode? = null,
    val specifications: List<EquipmentSpecification> = emptyList(),
    val specificationConflicts: List<EquipmentSpecificationConflict> = emptyList(),
    val notes: String? = null,
    val imageUri: String? = null,
    val sortOrder: Int = 0,
    val archivedAtEpochMillis: Long? = null,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
) {
    val title: String get() = displayName

    val description: String
        get() {
            val identity = listOfNotNull(manufacturer, model).joinToString(" ").trim()
            return when {
                quantity > 1 && identity.isNotBlank() -> "${quantity}x $identity"
                identity.isNotBlank() -> identity
                else -> summaryFromSpecifications() ?: type.displayName
            }
        }

    private fun summaryFromSpecifications(): String? = when (type) {
        EquipmentType.EQUALIZER -> scalar(SpecificationKind.BANDS)?.formatNumber()?.let { "$it Bandas" }
        EquipmentType.MIXER -> scalar(SpecificationKind.CHANNELS)?.formatNumber()?.let { "$it Canais" }
        EquipmentType.PA, EquipmentType.MONITOR, EquipmentType.SUBWOOFER ->
            scalar(SpecificationKind.DRIVER_SIZE)?.formatNumber()?.let { "Falante de $it\"" }
    }

    val detail: String? get() = amplificationMode?.displayName

    val detailTitle: String
        get() = listOfNotNull(manufacturer, model).joinToString(" ").trim().ifBlank { displayName }

    val detailTitleWithAmplification: String
        get() = buildString {
            append(detailTitle)
            amplificationMode?.let { append(" (${it.displayName})") }
        }

    /** Invalid/duplicate specifications are surfaced as recoverable data-integrity errors. */
    fun specificationValues(): Map<SpecificationKind, EquipmentSpecValue> {
        val duplicates = specifications.groupingBy(EquipmentSpecification::kind).eachCount().filterValues { it > 1 }
        require(duplicates.isEmpty()) { "Especificações duplicadas: ${duplicates.keys.joinToString()}" }
        return specifications.associate { specification ->
            require(EquipmentSpecSchema.isApplicable(specification.kind, type)) {
                "Especificação ${specification.kind} incompatível com $type"
            }
            specification.kind to requireNotNull(specification.typedValue) {
                "Formato inválido para ${specification.kind}"
            }
        }
    }

    fun displaySpecifications(): List<EquipmentDisplaySpecification> {
        val values = specificationValues()
        fun formatted(kind: SpecificationKind): String = specifications
            .firstOrNull { it.kind == kind }?.formattedValue() ?: "Não informado"
        fun text(kind: SpecificationKind): String = (values[kind] as? EquipmentSpecValue.Text)?.value ?: "Não informado"
        fun coverage(): String {
            val horizontal = (values[SpecificationKind.HORIZONTAL_COVERAGE] as? EquipmentSpecValue.Scalar)?.value
            val vertical = (values[SpecificationKind.VERTICAL_COVERAGE] as? EquipmentSpecValue.Scalar)?.value
            return if (horizontal != null && vertical != null) {
                "${horizontal.formatNumber()}° × ${vertical.formatNumber()}°"
            } else {
                "Não informado"
            }
        }

        return buildList {
            add(EquipmentDisplaySpecification("Tipo", detailTypeLabel(values)))
            when (type) {
                EquipmentType.MIXER -> {
                    add(EquipmentDisplaySpecification("Canais", formatted(SpecificationKind.CHANNELS)))
                    add(EquipmentDisplaySpecification("Conexão", text(SpecificationKind.CONNECTION)))
                }
                EquipmentType.EQUALIZER -> {
                    add(EquipmentDisplaySpecification("Bandas", formatted(SpecificationKind.BANDS)))
                    add(EquipmentDisplaySpecification("Conexão", text(SpecificationKind.CONNECTION)))
                }
                EquipmentType.PA -> {
                    add(EquipmentDisplaySpecification("Resposta de Frequência", formatted(SpecificationKind.FREQUENCY_RESPONSE)))
                    add(EquipmentDisplaySpecification("Potência (RMS)", formatted(SpecificationKind.POWER_RMS)))
                    add(EquipmentDisplaySpecification("Cobertura (H × V)", coverage()))
                    add(EquipmentDisplaySpecification("Impedância", formatted(SpecificationKind.IMPEDANCE)))
                }
                EquipmentType.MONITOR, EquipmentType.SUBWOOFER -> {
                    add(EquipmentDisplaySpecification("Resposta de Frequência", formatted(SpecificationKind.FREQUENCY_RESPONSE)))
                    add(EquipmentDisplaySpecification("Potência (RMS)", formatted(SpecificationKind.POWER_RMS)))
                    add(EquipmentDisplaySpecification("Impedância", formatted(SpecificationKind.IMPEDANCE)))
                }
            }
            if (quantity > 1) add(EquipmentDisplaySpecification("Quantidade", quantity.toString()))
            add(EquipmentDisplaySpecification("Uso", text(SpecificationKind.PURPOSE)))
            add(EquipmentDisplaySpecification("Notas", notes?.takeIf(String::isNotBlank) ?: "Não informado"))
        }
    }

    private fun detailTypeLabel(values: Map<SpecificationKind, EquipmentSpecValue>): String {
        val driver = (values[SpecificationKind.DRIVER_SIZE] as? EquipmentSpecValue.Scalar)?.value
        val base = when (type) {
            EquipmentType.PA -> "Caixa"
            EquipmentType.MONITOR -> "Monitor"
            EquipmentType.SUBWOOFER -> "Subwoofer"
            else -> type.displayName
        }
        return buildList {
            add(base)
            amplificationMode?.displayName?.let(::add)
            driver?.let { add("${it.formatNumber()}\"") }
        }.joinToString(" ")
    }

    private fun scalar(kind: SpecificationKind): Double? = specifications
        .firstOrNull { it.kind == kind }
        ?.typedValue
        ?.let { it as? EquipmentSpecValue.Scalar }
        ?.value
}

data class EquipmentDisplaySpecification(val label: String, val value: String)

data class EquipmentFormInput(
    val id: String? = null,
    /** Stable client-generated token makes create idempotent across recreation/process death. */
    val creationToken: String = UUID.randomUUID().toString(),
    val expectedUpdatedAtEpochMillis: Long? = null,
    val type: EquipmentType = EquipmentType.MIXER,
    val displayName: String = "",
    val manufacturer: String = "",
    val model: String = "",
    val quantity: String = "1",
    val amplificationMode: AmplificationMode? = null,
    val frequencyStartHz: String = "",
    val frequencyEndHz: String = "",
    val powerRmsW: String = "",
    val impedanceOhm: String = "",
    val horizontalCoverageDegrees: String = "",
    val verticalCoverageDegrees: String = "",
    val channels: String = "",
    val bands: String = "",
    val driverSizeInches: String = "",
    val connection: String = "",
    val purpose: String = "",
    val notes: String = "",
    val imageUri: String? = null,
    val sortOrder: Int = 0,
) {
    companion object {
        fun from(equipment: Equipment): EquipmentFormInput {
            val values = equipment.specificationValues()
            fun scalar(kind: SpecificationKind) = (values[kind] as? EquipmentSpecValue.Scalar)?.value?.formatNumber().orEmpty()
            fun rangeStart(kind: SpecificationKind) = (values[kind] as? EquipmentSpecValue.Range)?.start?.formatNumber().orEmpty()
            fun rangeEnd(kind: SpecificationKind) = (values[kind] as? EquipmentSpecValue.Range)?.end?.formatNumber().orEmpty()
            fun text(kind: SpecificationKind) = (values[kind] as? EquipmentSpecValue.Text)?.value.orEmpty()

            return EquipmentFormInput(
                id = equipment.id,
                creationToken = equipment.id,
                expectedUpdatedAtEpochMillis = equipment.updatedAtEpochMillis,
                type = equipment.type,
                displayName = equipment.displayName,
                manufacturer = equipment.manufacturer.orEmpty(),
                model = equipment.model.orEmpty(),
                quantity = equipment.quantity.toString(),
                amplificationMode = equipment.amplificationMode,
                frequencyStartHz = rangeStart(SpecificationKind.FREQUENCY_RESPONSE),
                frequencyEndHz = rangeEnd(SpecificationKind.FREQUENCY_RESPONSE),
                powerRmsW = scalar(SpecificationKind.POWER_RMS),
                impedanceOhm = scalar(SpecificationKind.IMPEDANCE),
                horizontalCoverageDegrees = scalar(SpecificationKind.HORIZONTAL_COVERAGE),
                verticalCoverageDegrees = scalar(SpecificationKind.VERTICAL_COVERAGE),
                channels = scalar(SpecificationKind.CHANNELS),
                bands = scalar(SpecificationKind.BANDS),
                driverSizeInches = scalar(SpecificationKind.DRIVER_SIZE),
                connection = text(SpecificationKind.CONNECTION),
                purpose = text(SpecificationKind.PURPOSE),
                notes = equipment.notes.orEmpty(),
                imageUri = equipment.imageUri,
                sortOrder = equipment.sortOrder,
            )
        }
    }
}

internal fun EquipmentFormInput.categoryDataThatWouldBeDiscarded(newType: EquipmentType): List<String> {
    if (newType == type) return emptyList()
    val retainedKinds = EquipmentSpecSchema.definitionsFor(newType).mapTo(mutableSetOf(), EquipmentSpecDefinition::kind)
    val populated = linkedMapOf(
        SpecificationKind.FREQUENCY_RESPONSE to (frequencyStartHz.isNotBlank() || frequencyEndHz.isNotBlank()),
        SpecificationKind.POWER_RMS to powerRmsW.isNotBlank(),
        SpecificationKind.IMPEDANCE to impedanceOhm.isNotBlank(),
        SpecificationKind.HORIZONTAL_COVERAGE to horizontalCoverageDegrees.isNotBlank(),
        SpecificationKind.VERTICAL_COVERAGE to verticalCoverageDegrees.isNotBlank(),
        SpecificationKind.CHANNELS to channels.isNotBlank(),
        SpecificationKind.BANDS to bands.isNotBlank(),
        SpecificationKind.DRIVER_SIZE to driverSizeInches.isNotBlank(),
        SpecificationKind.CONNECTION to connection.isNotBlank(),
        SpecificationKind.PURPOSE to purpose.isNotBlank(),
    )
    return buildList {
        addAll(populated.filter { (kind, hasValue) -> hasValue && kind !in retainedKinds }.keys.map(SpecificationKind::label))
        val newTypeSupportsAmplification = newType in setOf(EquipmentType.PA, EquipmentType.MONITOR, EquipmentType.SUBWOOFER)
        if (amplificationMode != null && !newTypeSupportsAmplification) add("Amplificação")
    }
}

internal fun EquipmentFormInput.withEquipmentType(newType: EquipmentType): EquipmentFormInput {
    val retainedKinds = EquipmentSpecSchema.definitionsFor(newType).mapTo(mutableSetOf(), EquipmentSpecDefinition::kind)
    val isSpeaker = newType in setOf(EquipmentType.PA, EquipmentType.MONITOR, EquipmentType.SUBWOOFER)
    return copy(
        type = newType,
        amplificationMode = amplificationMode.takeIf { isSpeaker },
        frequencyStartHz = frequencyStartHz.takeIf { SpecificationKind.FREQUENCY_RESPONSE in retainedKinds }.orEmpty(),
        frequencyEndHz = frequencyEndHz.takeIf { SpecificationKind.FREQUENCY_RESPONSE in retainedKinds }.orEmpty(),
        powerRmsW = powerRmsW.takeIf { SpecificationKind.POWER_RMS in retainedKinds }.orEmpty(),
        impedanceOhm = impedanceOhm.takeIf { SpecificationKind.IMPEDANCE in retainedKinds }.orEmpty(),
        horizontalCoverageDegrees = horizontalCoverageDegrees.takeIf { SpecificationKind.HORIZONTAL_COVERAGE in retainedKinds }.orEmpty(),
        verticalCoverageDegrees = verticalCoverageDegrees.takeIf { SpecificationKind.VERTICAL_COVERAGE in retainedKinds }.orEmpty(),
        channels = channels.takeIf { SpecificationKind.CHANNELS in retainedKinds }.orEmpty(),
        bands = bands.takeIf { SpecificationKind.BANDS in retainedKinds }.orEmpty(),
        driverSizeInches = driverSizeInches.takeIf { SpecificationKind.DRIVER_SIZE in retainedKinds }.orEmpty(),
        connection = connection.takeIf { SpecificationKind.CONNECTION in retainedKinds }.orEmpty(),
        purpose = purpose.takeIf { SpecificationKind.PURPOSE in retainedKinds }.orEmpty(),
    )
}

internal fun Double.formatNumber(): String {
    if (!isFinite()) return "Não informado"
    return BigDecimal.valueOf(this).stripTrailingZeros().toPlainString().replace('.', ',')
}

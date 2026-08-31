package com.churchsoundai.app.feature.equipment

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.churchsoundai.app.domain.model.AmplificationMode
import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentFormInput
import com.churchsoundai.app.domain.model.EquipmentSpecSchema
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.domain.model.SpecificationKind
import com.churchsoundai.app.domain.model.categoryDataThatWouldBeDiscarded
import com.churchsoundai.app.domain.model.withEquipmentType
import com.churchsoundai.app.domain.validation.EquipmentField

private val FormBackground = Color(0xFF04090D)
private val FormCard = Color(0xFF0D151B)
private val FormBorder = Color(0xFF2A3942)
private val FormPrimary = Color(0xFFF5F5F3)
private val FormSecondary = Color(0xFFA9A8AC)
private val FormAccent = Color(0xFF84DB2D)
private val FormError = Color(0xFFFF655D)

@Composable
fun EquipmentFormScreen(
    equipment: Equipment?,
    isSaving: Boolean,
    storageError: String?,
    validationErrors: Map<EquipmentField, String>,
    savedEquipmentId: String?,
    reloadToken: Int,
    canReload: Boolean,
    onBack: () -> Unit,
    onSave: (EquipmentFormInput) -> Unit,
    onSaveConsumed: () -> Unit,
    onSaved: (String) -> Unit,
    onReload: () -> Unit,
    onClearError: (EquipmentField) -> Unit,
    onClearFormFeedback: () -> Unit,
    onAcquireImageAccess: (String, (Boolean) -> Unit) -> Unit = { _, callback -> callback(true) },
    onReleaseImageAccess: (String) -> Unit = {},
) {
    val initial = remember(equipment?.id, equipment?.updatedAtEpochMillis, reloadToken) {
        equipment?.let(EquipmentFormInput::from) ?: EquipmentFormInput()
    }
    var form by rememberSaveable(equipment?.id, reloadToken, stateSaver = EquipmentFormInputSaver) {
        mutableStateOf(initial)
    }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var pendingTypeName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDiscardedFields by rememberSaveable { mutableStateOf("") }
    var imageSelectionError by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val dirty = form != initial

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val selectedUri = uri.toString()
            onAcquireImageAccess(selectedUri) { acquired ->
                if (acquired) {
                    form.imageUri
                        ?.takeIf { it != initial.imageUri && it != selectedUri }
                        ?.let(onReleaseImageAccess)
                    imageSelectionError = null
                    form = form.copy(imageUri = selectedUri)
                    onClearError(EquipmentField.IMAGE)
                    onClearFormFeedback()
                } else {
                    imageSelectionError = "Não foi possível manter acesso a esta imagem. Escolha outra foto."
                }
            }
        }
    }

    LaunchedEffect(savedEquipmentId) {
        if (savedEquipmentId != null) {
            onSaveConsumed()
            onSaved(savedEquipmentId)
        }
    }

    LaunchedEffect(storageError, validationErrors.hashCode()) {
        if (storageError != null || validationErrors.isNotEmpty()) listState.animateScrollToItem(0)
    }

    val requestBack = {
        when {
            isSaving -> Unit
            dirty -> confirmDiscard = true
            else -> onBack()
        }
    }
    BackHandler { requestBack() }

    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(
                colors = listOf(Color(0xFF102019), FormBackground),
                radius = 1_300f,
            ),
        ),
    ) {
        Column(Modifier.fillMaxSize()) {
            FormHeader(
                title = if (equipment == null) "Adicionar equipamento" else equipment.detailTitleWithAmplification,
                onBack = requestBack,
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).navigationBarsPadding().testTag("equipment-form"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (storageError != null || validationErrors.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FormMessage(storageError ?: "Revise os campos destacados antes de salvar.", FormError)
                            if (canReload) {
                                TextButton(
                                    onClick = onReload,
                                    modifier = Modifier.fillMaxWidth().height(52.dp),
                                ) { Text("Recarregar dados atuais", color = FormAccent, fontSize = 17.sp) }
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        EquipmentImage(
                            type = form.type,
                            imageUri = form.imageUri,
                            equipmentName = form.displayName.ifBlank { equipment?.displayName ?: form.type.displayName },
                            modifier = Modifier.fillMaxWidth().height(220.dp).padding(horizontal = 28.dp),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            TextButton(
                                onClick = { imagePicker.launch(arrayOf("image/*")) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Escolher imagem", color = FormAccent)
                            }
                            if (form.imageUri != null) {
                                TextButton(
                                    onClick = {
                                        form.imageUri?.takeIf { it != initial.imageUri }?.let(onReleaseImageAccess)
                                        form = form.copy(imageUri = null)
                                        imageSelectionError = null
                                        onClearError(EquipmentField.IMAGE)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Usar ilustração", color = FormSecondary) }
                            }
                        }
                        imageSelectionError?.let { FormMessage(it, FormError) }
                        validationErrors[EquipmentField.IMAGE]?.let { FormMessage(it, FormError) }
                    }
                }
                item {
                    FormSection("Identificação") {
                        EquipmentTypeSelector(form.type) { selectedType ->
                            val discardedFields = form.categoryDataThatWouldBeDiscarded(selectedType)
                            if (discardedFields.isEmpty()) {
                                form = form.withEquipmentType(selectedType)
                                onClearFormFeedback()
                            } else {
                                pendingTypeName = selectedType.name
                                pendingDiscardedFields = discardedFields.joinToString(", ")
                            }
                        }
                        FormField(
                            value = form.displayName,
                            onValueChange = { form = form.copy(displayName = it.take(81)); onClearError(EquipmentField.DISPLAY_NAME) },
                            label = "Nome no sistema",
                            error = validationErrors[EquipmentField.DISPLAY_NAME],
                            modifier = Modifier.testTag("equipment-name"),
                        )
                        FormField(
                            value = form.manufacturer,
                            onValueChange = { form = form.copy(manufacturer = it.take(81)); onClearError(EquipmentField.MANUFACTURER) },
                            label = "Fabricante (opcional)",
                            error = validationErrors[EquipmentField.MANUFACTURER],
                        )
                        FormField(
                            value = form.model,
                            onValueChange = { form = form.copy(model = it.take(81)); onClearError(EquipmentField.MODEL) },
                            label = "Modelo (opcional)",
                            error = validationErrors[EquipmentField.MODEL],
                        )
                        FormField(
                            value = form.quantity,
                            onValueChange = { form = form.copy(quantity = it.filter(Char::isDigit).take(2)); onClearError(EquipmentField.QUANTITY) },
                            label = "Quantidade",
                            error = validationErrors[EquipmentField.QUANTITY],
                            keyboardType = KeyboardType.Number,
                        )
                        if (form.type in setOf(EquipmentType.PA, EquipmentType.MONITOR, EquipmentType.SUBWOOFER)) {
                            AmplificationSelector(form.amplificationMode) {
                                form = form.copy(amplificationMode = it)
                            }
                        }
                    }
                }

                item {
                    FormSection("Especificações técnicas") {
                        EquipmentSpecSchema.definitionsFor(form.type).forEach { definition ->
                            when (definition.kind) {
                                SpecificationKind.FREQUENCY_RESPONSE -> {
                                    DecimalField(
                                        form.frequencyStartHz,
                                        "Início da resposta (Hz)",
                                        EquipmentField.FREQUENCY_START,
                                        validationErrors,
                                    ) { form = form.copy(frequencyStartHz = it); onClearError(EquipmentField.FREQUENCY_START) }
                                    DecimalField(
                                        form.frequencyEndHz,
                                        "Fim da resposta (Hz)",
                                        EquipmentField.FREQUENCY_END,
                                        validationErrors,
                                    ) { form = form.copy(frequencyEndHz = it); onClearError(EquipmentField.FREQUENCY_END) }
                                }
                                SpecificationKind.POWER_RMS -> DecimalField(
                                    form.powerRmsW, "Potência RMS (W)", EquipmentField.POWER_RMS, validationErrors,
                                ) { form = form.copy(powerRmsW = it); onClearError(EquipmentField.POWER_RMS) }
                                SpecificationKind.IMPEDANCE -> DecimalField(
                                    form.impedanceOhm, "Impedância (Ω)", EquipmentField.IMPEDANCE, validationErrors,
                                ) { form = form.copy(impedanceOhm = it); onClearError(EquipmentField.IMPEDANCE) }
                                SpecificationKind.HORIZONTAL_COVERAGE -> {
                                    DecimalField(
                                        form.horizontalCoverageDegrees,
                                        "Cobertura horizontal (°)",
                                        EquipmentField.HORIZONTAL_COVERAGE,
                                        validationErrors,
                                    ) {
                                        form = form.copy(horizontalCoverageDegrees = it)
                                        onClearError(EquipmentField.HORIZONTAL_COVERAGE)
                                    }
                                    DecimalField(
                                        form.verticalCoverageDegrees,
                                        "Cobertura vertical (°)",
                                        EquipmentField.VERTICAL_COVERAGE,
                                        validationErrors,
                                    ) {
                                        form = form.copy(verticalCoverageDegrees = it)
                                        onClearError(EquipmentField.VERTICAL_COVERAGE)
                                    }
                                }
                                SpecificationKind.VERTICAL_COVERAGE -> Unit
                                SpecificationKind.CHANNELS -> IntegerField(
                                    form.channels, "Canais", EquipmentField.CHANNELS, validationErrors,
                                ) { form = form.copy(channels = it); onClearError(EquipmentField.CHANNELS) }
                                SpecificationKind.BANDS -> IntegerField(
                                    form.bands, "Bandas", EquipmentField.BANDS, validationErrors,
                                ) { form = form.copy(bands = it); onClearError(EquipmentField.BANDS) }
                                SpecificationKind.DRIVER_SIZE -> DecimalField(
                                    form.driverSizeInches, "Falante (polegadas)", EquipmentField.DRIVER_SIZE, validationErrors,
                                ) { form = form.copy(driverSizeInches = it); onClearError(EquipmentField.DRIVER_SIZE) }
                                SpecificationKind.CONNECTION -> FormField(
                                    form.connection,
                                    { form = form.copy(connection = it.take(120)); onClearError(EquipmentField.CONNECTION) },
                                    "Conexão (opcional)",
                                    validationErrors[EquipmentField.CONNECTION],
                                    Modifier.testTag("equipment-field-connection"),
                                )
                                SpecificationKind.PURPOSE -> FormField(
                                    form.purpose,
                                    { form = form.copy(purpose = it.take(120)); onClearError(EquipmentField.PURPOSE) },
                                    "Uso no sistema (opcional)",
                                    validationErrors[EquipmentField.PURPOSE],
                                    Modifier.testTag("equipment-field-purpose"),
                                )
                            }
                        }
                    }
                }

                item {
                    FormSection("Observações") {
                        FormField(
                            form.notes,
                            { form = form.copy(notes = it.take(1_001)); onClearError(EquipmentField.NOTES) },
                            "Notas (opcional)",
                            validationErrors[EquipmentField.NOTES],
                            singleLine = false,
                            minLines = 3,
                        )
                    }
                }

                item {
                    FormPrimaryButton(
                        text = when {
                            isSaving -> "Salvando…"
                            equipment == null -> "Adicionar Equipamento"
                            else -> "Salvar Alterações"
                        },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("save-equipment"),
                    ) {
                        onSave(form)
                    }
                }
                item {
                    TextButton(
                        onClick = requestBack,
                        enabled = !isSaving,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text("Cancelar", color = FormSecondary, fontSize = 17.sp) }
                }
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Descartar alterações?") },
            text = { Text("As informações ainda não foram salvas.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        form.imageUri?.takeIf { it != initial.imageUri }?.let(onReleaseImageAccess)
                        confirmDiscard = false
                        onBack()
                    },
                ) { Text("Descartar", color = FormError) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("Continuar editando") }
            },
        )
    }

    pendingTypeName?.let { typeName ->
        val nextType = runCatching { EquipmentType.valueOf(typeName) }.getOrNull()
        if (nextType != null) {
            AlertDialog(
                onDismissRequest = {
                    pendingTypeName = null
                    pendingDiscardedFields = ""
                },
                title = { Text("Alterar categoria?") },
                text = {
                    Text(
                        "Ao mudar para ${nextType.displayName}, estes dados incompatíveis serão removidos: " +
                            pendingDiscardedFields.ifBlank { "nenhum" } + ".",
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            form = form.withEquipmentType(nextType)
                            pendingTypeName = null
                            pendingDiscardedFields = ""
                            onClearFormFeedback()
                        },
                    ) { Text("Alterar categoria", color = FormError) }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            pendingTypeName = null
                            pendingDiscardedFields = ""
                        },
                    ) { Text("Manter categoria", color = FormAccent) }
                },
            )
        }
    }
}

@Composable
private fun FormHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).semantics { contentDescription = "Voltar" }.clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Text("‹", color = FormAccent, fontSize = 48.sp, fontWeight = FontWeight.Light) }
        Text(
            title,
            Modifier.weight(1f),
            color = FormPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 27.sp,
        )
        Spacer(Modifier.width(52.dp))
    }
}

@Composable
private fun FormSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(FormCard)
            .border(1.dp, FormBorder, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, color = FormPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        content()
    }
}

@Composable
private fun EquipmentTypeSelector(selected: EquipmentType, onSelected: (EquipmentType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text("Categoria", color = FormSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(5.dp))
        Box {
            Row(
                Modifier.fillMaxWidth().height(56.dp).testTag("equipment-category-selector").clip(RoundedCornerShape(12.dp))
                    .border(1.dp, FormBorder, RoundedCornerShape(12.dp))
                    .semantics { contentDescription = "Categoria: ${selected.displayName}. Abrir opções" }
                    .clickable(role = Role.Button) { expanded = true }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(selected.displayName, Modifier.weight(1f), color = FormPrimary, fontSize = 16.sp)
                Text("⌄", color = FormAccent, fontSize = 24.sp)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                EquipmentType.entries.forEach { type ->
                    DropdownMenuItem(
                        modifier = Modifier.testTag("equipment-category-${type.name.lowercase()}"),
                        text = { Text(type.displayName) },
                        onClick = { onSelected(type); expanded = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun AmplificationSelector(selected: AmplificationMode?, onSelected: (AmplificationMode?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text("Amplificação", color = FormSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(5.dp))
        Box {
            Row(
                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp))
                    .border(1.dp, FormBorder, RoundedCornerShape(12.dp))
                    .semantics { contentDescription = "Amplificação: ${selected?.displayName ?: "Não se aplica"}. Abrir opções" }
                    .clickable(role = Role.Button) { expanded = true }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(selected?.displayName ?: "Não se aplica", Modifier.weight(1f), color = FormPrimary, fontSize = 16.sp)
                Text("⌄", color = FormAccent, fontSize = 24.sp)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text("Não se aplica") }, onClick = { onSelected(null); expanded = false })
                AmplificationMode.entries.forEach { mode ->
                    DropdownMenuItem(text = { Text(mode.displayName) }, onClick = { onSelected(mode); expanded = false })
                }
            }
        }
    }
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = singleLine,
        minLines = minLines,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = FormPrimary,
            unfocusedTextColor = FormPrimary,
            focusedBorderColor = FormAccent,
            unfocusedBorderColor = FormBorder,
            focusedLabelColor = FormAccent,
            unfocusedLabelColor = FormSecondary,
            cursorColor = FormAccent,
            errorTextColor = FormError,
            errorBorderColor = FormError,
            errorLabelColor = FormError,
        ),
    )
}

@Composable
private fun DecimalField(
    value: String,
    label: String,
    field: EquipmentField,
    errors: Map<EquipmentField, String>,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) = FormField(
    value = value,
    onValueChange = { onValueChange(it.filter { char -> char.isDigit() || char == ',' || char == '.' }.take(12)) },
    label = "$label (opcional)",
    error = errors[field],
    modifier = modifier.testTag("equipment-field-${field.name.lowercase()}"),
    keyboardType = KeyboardType.Decimal,
)

@Composable
private fun IntegerField(
    value: String,
    label: String,
    field: EquipmentField,
    errors: Map<EquipmentField, String>,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) = FormField(
    value = value,
    onValueChange = { onValueChange(it.filter(Char::isDigit).take(3)) },
    label = "$label (opcional)",
    error = errors[field],
    modifier = modifier.testTag("equipment-field-${field.name.lowercase()}"),
    keyboardType = KeyboardType.Number,
)

@Composable
private fun FormPrimaryButton(
    text: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier.fillMaxWidth().height(66.dp).clip(RoundedCornerShape(16.dp))
            .background(
                if (enabled) Brush.horizontalGradient(listOf(Color(0xFF4AA916), Color(0xFF78C82B), Color(0xFF55AE1B)))
                else Brush.horizontalGradient(listOf(Color(0xFF263226), Color(0xFF303A31))),
            )
            .border(1.dp, if (enabled) Color(0xFFA1F04D) else FormBorder, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = text
                if (enabled) onClick(action = { onClick(); true }) else disabled()
            },
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (enabled) Color.White else FormSecondary, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun FormMessage(message: String, color: Color) {
    Text(
        message,
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = .12f))
            .border(1.dp, color.copy(alpha = .65f), RoundedCornerShape(12.dp))
            .semantics { liveRegion = LiveRegionMode.Assertive }
            .padding(12.dp),
        color = color,
        fontSize = 14.sp,
    )
}

private val EquipmentFormInputSaver = Saver<EquipmentFormInput, Bundle>(
    save = { input ->
        Bundle().apply {
            putString("id", input.id)
            putString("creationToken", input.creationToken)
            input.expectedUpdatedAtEpochMillis?.let { putLong("expectedUpdatedAtEpochMillis", it) }
            putString("type", input.type.name)
            putString("displayName", input.displayName)
            putString("manufacturer", input.manufacturer)
            putString("model", input.model)
            putString("quantity", input.quantity)
            putString("amplificationMode", input.amplificationMode?.name)
            putString("frequencyStartHz", input.frequencyStartHz)
            putString("frequencyEndHz", input.frequencyEndHz)
            putString("powerRmsW", input.powerRmsW)
            putString("impedanceOhm", input.impedanceOhm)
            putString("horizontalCoverageDegrees", input.horizontalCoverageDegrees)
            putString("verticalCoverageDegrees", input.verticalCoverageDegrees)
            putString("channels", input.channels)
            putString("bands", input.bands)
            putString("driverSizeInches", input.driverSizeInches)
            putString("connection", input.connection)
            putString("purpose", input.purpose)
            putString("notes", input.notes)
            putString("imageUri", input.imageUri)
            putInt("sortOrder", input.sortOrder)
        }
    },
    restore = { state ->
        EquipmentFormInput(
            id = state.getString("id"),
            creationToken = state.getString("creationToken") ?: java.util.UUID.randomUUID().toString(),
            expectedUpdatedAtEpochMillis = state.takeIf { it.containsKey("expectedUpdatedAtEpochMillis") }
                ?.getLong("expectedUpdatedAtEpochMillis"),
            type = state.getString("type")?.let(EquipmentType::valueOf) ?: EquipmentType.MIXER,
            displayName = state.getString("displayName").orEmpty(),
            manufacturer = state.getString("manufacturer").orEmpty(),
            model = state.getString("model").orEmpty(),
            quantity = state.getString("quantity") ?: "1",
            amplificationMode = state.getString("amplificationMode")?.let(AmplificationMode::valueOf),
            frequencyStartHz = state.getString("frequencyStartHz").orEmpty(),
            frequencyEndHz = state.getString("frequencyEndHz").orEmpty(),
            powerRmsW = state.getString("powerRmsW").orEmpty(),
            impedanceOhm = state.getString("impedanceOhm").orEmpty(),
            horizontalCoverageDegrees = state.getString("horizontalCoverageDegrees").orEmpty(),
            verticalCoverageDegrees = state.getString("verticalCoverageDegrees").orEmpty(),
            channels = state.getString("channels").orEmpty(),
            bands = state.getString("bands").orEmpty(),
            driverSizeInches = state.getString("driverSizeInches").orEmpty(),
            connection = state.getString("connection").orEmpty(),
            purpose = state.getString("purpose").orEmpty(),
            notes = state.getString("notes").orEmpty(),
            imageUri = state.getString("imageUri"),
            sortOrder = state.getInt("sortOrder"),
        )
    },
)

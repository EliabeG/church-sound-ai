package com.churchsoundai.app.feature.equipment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.churchsoundai.app.EquipmentPhoto
import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentDisplaySpecification
import com.churchsoundai.app.domain.model.EquipmentType

private val Background = Color(0xFF04090D)
private val Card = Color(0xFF0D151B)
private val Border = Color(0xFF27343D)
private val Primary = Color(0xFFF5F5F3)
private val Secondary = Color(0xFFA9A8AC)
private val Accent = Color(0xFF84DB2D)
private val Error = Color(0xFFFF655D)

@Composable
fun EquipmentFeatureHost(
    viewModel: EquipmentViewModel,
    header: @Composable () -> Unit,
    footer: @Composable () -> Unit,
    onStartCalibration: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    when {
        state.route == EquipmentRoutes.ADD -> {
            EquipmentFormScreen(
                equipment = null,
                isSaving = state.isSaving,
                storageError = state.formStorageError,
                validationErrors = state.formErrors,
                savedEquipmentId = state.savedEquipmentId,
                reloadToken = state.formReloadToken,
                canReload = state.formCanReload,
                onBack = viewModel::closeDestination,
                onSave = viewModel::save,
                onSaveConsumed = viewModel::consumeSaveCompletion,
                onSaved = viewModel::openDetails,
                onReload = viewModel::reloadFormFromCurrent,
                onClearError = viewModel::clearFormError,
                onClearFormFeedback = viewModel::clearFormFeedback,
                onAcquireImageAccess = viewModel::acquireImageAccess,
                onReleaseImageAccess = viewModel::releaseImageAccessIfUnused,
            )
        }
        EquipmentRoutes.isEdit(state.route) -> {
            when (val routeState = state.routeState) {
                EquipmentRouteUiState.Idle,
                EquipmentRouteUiState.Loading,
                -> EquipmentRouteStateScreen(
                    title = "Carregando equipamento…",
                    message = "Lendo os dados salvos neste dispositivo.",
                    onBack = viewModel::closeDestination,
                )
                EquipmentRouteUiState.NotFound -> EquipmentRouteStateScreen(
                    title = "Equipamento indisponível",
                    message = "Este equipamento não existe mais ou foi removido definitivamente.",
                    actionLabel = "Tentar novamente",
                    onBack = viewModel::closeDestination,
                    onAction = viewModel::retryRoute,
                )
                is EquipmentRouteUiState.Failure -> EquipmentRouteStateScreen(
                    title = "Não foi possível abrir o equipamento",
                    message = routeState.message,
                    actionLabel = "Tentar novamente",
                    onBack = viewModel::closeDestination,
                    onAction = viewModel::retryRoute,
                )
                is EquipmentRouteUiState.Ready -> if (routeState.equipment.archivedAtEpochMillis != null) {
                    EquipmentRouteStateScreen(
                        title = "Equipamento arquivado",
                        message = "Restaure este equipamento antes de editar os dados.",
                        actionLabel = if (state.isRestoring) "Restaurando…" else "Restaurar",
                        actionEnabled = !state.isRestoring,
                        onBack = viewModel::closeDestination,
                        onAction = { viewModel.restore(routeState.equipment.id) },
                    )
                } else {
                    EquipmentFormScreen(
                        equipment = routeState.equipment,
                        isSaving = state.isSaving,
                        storageError = state.formStorageError,
                        validationErrors = state.formErrors,
                        savedEquipmentId = state.savedEquipmentId,
                        reloadToken = state.formReloadToken,
                        canReload = state.formCanReload,
                        onBack = viewModel::closeDestination,
                        onSave = viewModel::save,
                        onSaveConsumed = viewModel::consumeSaveCompletion,
                        onSaved = viewModel::openDetails,
                        onReload = viewModel::reloadFormFromCurrent,
                        onClearError = viewModel::clearFormError,
                        onClearFormFeedback = viewModel::clearFormFeedback,
                        onAcquireImageAccess = viewModel::acquireImageAccess,
                        onReleaseImageAccess = viewModel::releaseImageAccessIfUnused,
                    )
                }
            }
        }
        EquipmentRoutes.isDetail(state.route) -> {
            when (val routeState = state.routeState) {
                EquipmentRouteUiState.Idle,
                EquipmentRouteUiState.Loading,
                -> EquipmentRouteStateScreen(
                    title = "Carregando equipamento…",
                    message = "Lendo os dados salvos neste dispositivo.",
                    onBack = viewModel::closeDestination,
                )
                EquipmentRouteUiState.NotFound -> EquipmentRouteStateScreen(
                    title = "Equipamento indisponível",
                    message = "Este equipamento não existe mais ou foi removido definitivamente.",
                    actionLabel = "Tentar novamente",
                    onBack = viewModel::closeDestination,
                    onAction = viewModel::retryRoute,
                )
                is EquipmentRouteUiState.Failure -> EquipmentRouteStateScreen(
                    title = "Não foi possível abrir o equipamento",
                    message = routeState.message,
                    actionLabel = "Tentar novamente",
                    onBack = viewModel::closeDestination,
                    onAction = viewModel::retryRoute,
                )
                is EquipmentRouteUiState.Ready -> EquipmentDetailScreen(
                    item = routeState.equipment,
                    isRestoring = state.isRestoring,
                    isResolvingConflict = state.isResolvingConflict,
                    conflictResolutionError = state.conflictResolutionError,
                    onBack = viewModel::closeDestination,
                    onEdit = { viewModel.openEdit(routeState.equipment.id) },
                    onRestore = { viewModel.restore(routeState.equipment.id) },
                    onResolveConflict = { kind, selectedId ->
                        viewModel.resolveSpecificationConflict(routeState.equipment.id, kind, selectedId)
                    },
                )
            }
        }
        state.route == EquipmentRoutes.ARCHIVED -> {
            ArchivedEquipmentScreen(
                items = state.archivedEquipment,
                isRestoring = state.isRestoring,
                operationMessage = state.operationMessage,
                onBack = viewModel::closeDestination,
                onRestore = viewModel::restore,
            )
        }
        else -> EquipmentHomeScreen(
            state = state,
            header = header,
            footer = footer,
            onRetry = viewModel::retry,
            onAdd = viewModel::openAdd,
            onDetails = viewModel::openDetails,
            onEdit = viewModel::openEdit,
            onArchive = viewModel::archive,
            onOpenArchived = viewModel::openArchived,
            onUndo = viewModel::undoArchive,
            onDismissMessage = viewModel::clearOperationMessage,
            onStartCalibration = onStartCalibration,
        )
    }
}

@Composable
private fun EquipmentHomeScreen(
    state: EquipmentListUiState,
    header: @Composable () -> Unit,
    footer: @Composable () -> Unit,
    onRetry: () -> Unit,
    onAdd: () -> Unit,
    onDetails: (String) -> Unit,
    onEdit: (String) -> Unit,
    onArchive: (String) -> Unit,
    onOpenArchived: () -> Unit,
    onUndo: () -> Unit,
    onDismissMessage: () -> Unit,
    onStartCalibration: () -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val canCalibrate = state.equipment.any { it.type == EquipmentType.MIXER } &&
        state.equipment.any { it.type == EquipmentType.PA }
    val calibrationExplanation = when {
        state.equipment.none { it.type == EquipmentType.MIXER } -> "Cadastre uma mesa de som antes de iniciar."
        state.equipment.none { it.type == EquipmentType.PA } -> "Cadastre o PA principal antes de iniciar."
        else -> null
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(
                colors = listOf(Color(0xFF12202A), Background),
                center = Offset(600f, 420f),
                radius = 1_050f,
            ),
        ),
    ) {
        Column(Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier.weight(1f).testTag("equipment-list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    header()
                    Spacer(Modifier.height(18.dp))
                    SectionHeader(editing, onToggle = { editing = !editing })
                    Spacer(Modifier.height(10.dp))
                }

                when {
                    state.isLoading -> item { EquipmentStateCard("Carregando equipamentos…", "Lendo os dados salvos neste dispositivo.") }
                    state.errorMessage != null -> item {
                        EquipmentStateCard("Não foi possível abrir o sistema", state.errorMessage, "Tentar novamente", onRetry)
                    }
                    state.equipment.isEmpty() -> item {
                        EquipmentStateCard(
                            "Nenhum equipamento cadastrado",
                            "Adicione os equipamentos que fazem parte do sistema atual.",
                            "Adicionar equipamento",
                            onAdd,
                        )
                    }
                }

                items(state.equipment, key = { it.id }) { item ->
                    EquipmentCard(
                        item = item,
                        editing = editing,
                        onClick = { if (editing) onEdit(item.id) else onDetails(item.id) },
                        onRemove = { pendingDeleteId = item.id },
                    )
                }

                if (state.archivedEquipment.isNotEmpty()) {
                    item {
                        SecondaryActionButton(
                            text = "Arquivados (${state.archivedEquipment.size})",
                            description = "Abrir lixeira persistente com ${state.archivedEquipment.size} equipamentos",
                            onClick = onOpenArchived,
                        )
                    }
                }

                state.operationMessage?.let { message ->
                    item {
                        OperationBanner(
                            message = message,
                            canUndo = state.canUndo,
                            busy = state.isRestoring,
                            onUndo = onUndo,
                            onDismiss = onDismissMessage,
                        )
                    }
                }

                item {
                    PrimaryActionButton("＋  Adicionar Equipamento", "Adicionar equipamento", true, onAdd)
                    Spacer(Modifier.height(10.dp))
                    PrimaryActionButton(
                        text = "INICIAR CALIBRAÇÃO\nOtimize o som da sua igreja",
                        description = if (canCalibrate) "Iniciar calibração" else "Calibração indisponível. $calibrationExplanation",
                        enabled = canCalibrate,
                        onClick = onStartCalibration,
                    )
                    calibrationExplanation?.let {
                        Text(it, Modifier.fillMaxWidth().padding(top = 6.dp), color = Secondary, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                }
            }
            footer()
        }
    }

    pendingDeleteId?.let { equipmentId ->
        val item = state.equipment.firstOrNull { it.id == equipmentId }
        AlertDialog(
            onDismissRequest = { if (!state.isArchiving) pendingDeleteId = null },
            containerColor = Card,
            titleContentColor = Primary,
            textContentColor = Secondary,
            title = { Text("Remover equipamento?", color = Primary) },
            text = { Text("${item?.title ?: "Este equipamento"} irá para Arquivados e poderá ser restaurado a qualquer momento.", color = Secondary) },
            confirmButton = {
                AccessibleTextAction(
                    text = if (state.isArchiving) "Removendo…" else "Remover",
                    description = if (state.isArchiving) "Removendo equipamento" else "Confirmar remoção do equipamento",
                    enabled = !state.isArchiving,
                    color = Error,
                    onClick = { pendingDeleteId = null; onArchive(equipmentId) },
                )
            },
            dismissButton = {
                AccessibleTextAction(
                    text = "Cancelar",
                    description = "Cancelar remoção",
                    enabled = !state.isArchiving,
                    color = Accent,
                    onClick = { pendingDeleteId = null },
                )
            },
        )
    }
}

@Composable
private fun EquipmentCard(item: Equipment, editing: Boolean, onClick: () -> Unit, onRemove: () -> Unit) {
    val description = if (editing) "Editar ${item.title}. ${item.description}"
    else "Abrir detalhes de ${item.title}. ${item.description}"
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (item.detail == null) 98.dp else 112.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF101A21), Card, Color(0xFF0A1116))))
            .border(1.dp, Border, RoundedCornerShape(18.dp))
            .then(
                if (editing) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
                    .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = description
                    onClick(action = { onClick(); true })
                },
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (editing) {
            EquipmentSummary(
                item = item,
                modifier = Modifier.weight(1f).fillMaxSize().clickable(role = Role.Button, onClick = onClick)
                    .clearAndSetSemantics {
                        role = Role.Button
                        contentDescription = description
                        onClick(action = { onClick(); true })
                    },
            )
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onRemove)
                    .clearAndSetSemantics {
                        role = Role.Button
                        contentDescription = "Remover ${item.title}"
                        onClick(action = { onRemove(); true })
                    },
                contentAlignment = Alignment.Center,
            ) { Text("−", color = Error, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
        } else {
            EquipmentSummary(item = item, modifier = Modifier.weight(1f).fillMaxSize())
            Text("›", color = Secondary, fontSize = 34.sp)
        }
    }
}

@Composable
private fun EquipmentSummary(item: Equipment, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        EquipmentPhoto(item.type, Modifier.size(72.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = Primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(item.description, color = Secondary, fontSize = 17.sp)
            item.detail?.let { Text(it, color = Secondary, fontSize = 17.sp) }
        }
    }
}

@Composable
private fun ArchivedEquipmentScreen(
    items: List<Equipment>,
    isRestoring: Boolean,
    operationMessage: String?,
    onBack: () -> Unit,
    onRestore: (String) -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(Background).statusBarsPadding().navigationBarsPadding().padding(18.dp)) {
        FeatureHeader("Arquivados", onBack)
        Text(
            "Esta lixeira fica salva no dispositivo, inclusive após fechar ou reiniciar o app.",
            color = Secondary,
            fontSize = 14.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(14.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (items.isEmpty()) {
                item { EquipmentStateCard("Nenhum equipamento arquivado", "Os itens removidos aparecerão aqui.") }
            }
            items(items, key = { it.id }) { item ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 92.dp).clip(RoundedCornerShape(16.dp)).background(Card)
                        .border(1.dp, Border, RoundedCornerShape(16.dp)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = Primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(item.description, color = Secondary, fontSize = 15.sp)
                    }
                    AccessibleTextAction(
                        text = if (isRestoring) "Aguarde…" else "Restaurar",
                        description = "Restaurar ${item.title}",
                        enabled = !isRestoring,
                        color = Accent,
                        onClick = { onRestore(item.id) },
                    )
                }
            }
            operationMessage?.let { item { Text(it, color = Primary, fontSize = 14.sp) } }
        }
    }
}

@Composable
private fun EquipmentDetailScreen(
    item: Equipment,
    isRestoring: Boolean,
    isResolvingConflict: Boolean,
    conflictResolutionError: String?,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onRestore: () -> Unit,
    onResolveConflict: (String, String?) -> Unit,
) {
    BackHandler(onBack = onBack)
    Column(Modifier.fillMaxSize().background(Background)) {
        FeatureHeader(item.detailTitleWithAmplification, onBack)
        LazyColumn(
            Modifier.weight(1f).navigationBarsPadding().testTag("equipment-detail"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                EquipmentImage(
                    type = item.type,
                    imageUri = item.imageUri,
                    equipmentName = item.displayName,
                    modifier = Modifier.fillMaxWidth().height(260.dp).padding(24.dp, 8.dp),
                )
                if (item.archivedAtEpochMillis != null) {
                    EquipmentStateCard(
                        "Equipamento arquivado",
                        "Restaure este equipamento para voltar a usá-lo no sistema e no mapa.",
                        if (isRestoring) "Restaurando…" else "Restaurar",
                        onRestore,
                    )
                }
            }
            if (item.specificationConflicts.isNotEmpty()) {
                item {
                    EquipmentConflictRepairCard(
                        item = item,
                        isResolving = isResolvingConflict,
                        error = conflictResolutionError,
                        onResolve = onResolveConflict,
                    )
                }
            }
            items(item.displaySpecifications(), key = { it.label }) { specification -> SpecificationRow(specification) }
            if (item.archivedAtEpochMillis == null) {
                item { PrimaryActionButton("Editar Equipamento", "Editar dados de ${item.title}", true, onEdit) }
            }
        }
    }
}

@Composable
private fun EquipmentConflictRepairCard(
    item: Equipment,
    isResolving: Boolean,
    error: String?,
    onResolve: (String, String?) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF251D0C))
            .border(1.dp, Color(0xFFFFC247), RoundedCornerShape(16.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Revisão de dado legado", color = Color(0xFFFFD36A), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(
            "Uma versão anterior encontrou valores diferentes para o mesmo campo. Escolha qual valor deve permanecer.",
            color = Primary,
            fontSize = 14.sp,
        )
        item.specificationConflicts.groupBy { it.specification.kind }.forEach { (kind, conflicts) ->
            val current = item.specifications.firstOrNull { it.kind == kind }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(kind.label, color = Primary, fontWeight = FontWeight.SemiBold)
                AccessibleTextAction(
                    text = "Manter: ${current?.formattedValue() ?: "valor atual"}",
                    description = "Manter valor atual de ${kind.label}",
                    enabled = !isResolving,
                    color = Accent,
                    onClick = { onResolve(kind.name, null) },
                )
                conflicts.forEach { conflict ->
                    AccessibleTextAction(
                        text = "Usar: ${conflict.specification.formattedValue()}",
                        description = "Usar ${conflict.specification.formattedValue()} em ${kind.label}",
                        enabled = !isResolving,
                        color = Color(0xFFFFD36A),
                        onClick = { onResolve(kind.name, conflict.id) },
                    )
                }
            }
        }
        error?.let { Text(it, color = Error, fontSize = 14.sp) }
    }
}

@Composable
private fun SpecificationRow(specification: EquipmentDisplaySpecification) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 66.dp).clip(RoundedCornerShape(15.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF102019), Color(0xFF0D1718), Color(0xFF0B1419))))
            .border(1.dp, Border, RoundedCornerShape(15.dp)).padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = "${specification.label}: ${specification.value}" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(specification.label, Modifier.weight(1f), color = Accent, fontSize = 16.sp)
        Text(specification.value, Modifier.weight(1f), color = Primary, fontSize = 16.sp, textAlign = TextAlign.End)
    }
}

@Composable
private fun FeatureHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 62.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack)
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = "Voltar"
                    onClick(action = { onBack(); true })
                },
            contentAlignment = Alignment.Center,
        ) { Text("‹", color = Accent, fontSize = 46.sp) }
        Text(
            title,
            Modifier.weight(1f),
            color = Primary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 27.sp,
        )
        Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun EquipmentRouteStateScreen(
    title: String,
    message: String,
    actionLabel: String? = null,
    actionEnabled: Boolean = true,
    onBack: () -> Unit,
    onAction: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().background(Background).padding(20.dp), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EquipmentStateCard(
                title,
                message,
                actionLabel.takeIf { actionEnabled },
                onAction,
            )
            AccessibleTextAction("Voltar", "Voltar", true, Accent, onBack, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SectionHeader(editing: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(if (editing) "EDITAR SISTEMA" else "SISTEMA ATUAL", Modifier.weight(1f), color = Primary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            if (editing) "Concluir" else "Editar",
            Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onToggle)
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = if (editing) "Concluir edição" else "Editar sistema"
                    onClick(action = { onToggle(); true })
                }.padding(10.dp, 12.dp),
            color = Accent,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun EquipmentStateCard(
    title: String,
    detail: String,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card)
            .border(1.dp, Border, RoundedCornerShape(18.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, color = Primary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(detail, color = Secondary, fontSize = 15.sp, lineHeight = 20.sp)
        action?.let {
            Text(
                it,
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onAction)
                    .clearAndSetSemantics {
                        role = Role.Button
                        contentDescription = it
                        onClick(action = { onAction(); true })
                    }.padding(12.dp, 13.dp),
                color = Accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun OperationBanner(message: String, canUndo: Boolean, busy: Boolean, onUndo: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF142016))
            .border(1.dp, Color(0xFF42662B), RoundedCornerShape(14.dp)).padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, Modifier.weight(1f).padding(vertical = 12.dp), color = Primary, fontSize = 14.sp)
        if (canUndo) {
            Text(
                if (busy) "Aguarde…" else if (message.startsWith("Não foi possível desfazer")) "Tentar novamente" else "Desfazer",
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !busy, role = Role.Button, onClick = onUndo)
                    .clearAndSetSemantics {
                        role = Role.Button
                        contentDescription = "Desfazer remoção"
                        if (!busy) onClick(action = { onUndo(); true }) else disabled()
                    }.padding(10.dp, 14.dp),
                color = Accent,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            "×",
            Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDismiss)
                .clearAndSetSemantics {
                    role = Role.Button
                    contentDescription = "Fechar aviso"
                    onClick(action = { onDismiss(); true })
                }.padding(top = 8.dp),
            color = Secondary,
            textAlign = TextAlign.Center,
            fontSize = 27.sp,
        )
    }
}

@Composable
private fun PrimaryActionButton(text: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 66.dp).testTag(description.lowercase().replace(' ', '-'))
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (enabled) Brush.horizontalGradient(listOf(Color(0xFF3D8F16), Color(0xFF73C928), Color(0xFF4BA318)))
                else Brush.horizontalGradient(listOf(Color(0xFF263226), Color(0xFF303A31))),
            )
            .border(1.dp, if (enabled) Color(0xFFA4EF50) else Border, RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = description
                if (enabled) onClick(action = { onClick(); true }) else disabled()
            }.padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) Color.White else Secondary, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SecondaryActionButton(text: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(14.dp))
            .border(1.dp, Border, RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = description
                onClick(action = { onClick(); true })
            },
        contentAlignment = Alignment.Center,
    ) { Text(text, color = Accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun AccessibleTextAction(
    text: String,
    description: String,
    enabled: Boolean,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = description
                if (enabled) onClick(action = { onClick(); true }) else disabled()
            }.padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) color else Secondary, fontWeight = FontWeight.SemiBold)
    }
}

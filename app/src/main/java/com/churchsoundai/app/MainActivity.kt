package com.churchsoundai.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioDeviceCallback
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import kotlin.math.min
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.exp
import kotlinx.coroutines.delay
import com.churchsoundai.app.domain.model.Equipment
import com.churchsoundai.app.domain.model.EquipmentType
import com.churchsoundai.app.feature.equipment.EquipmentFeatureHost
import com.churchsoundai.app.feature.equipment.EquipmentViewModel
import com.churchsoundai.app.feature.equipment.routingSlot
import com.churchsoundai.app.audio.SignalGeneratorState
import com.churchsoundai.app.audio.TestSignal
import com.churchsoundai.app.audio.AudioAnalyzerState
import com.churchsoundai.app.audio.AudioAnalysisFrame
import com.churchsoundai.app.audio.LogSpectrumBand
import com.churchsoundai.app.audio.GainStagingEvaluator
import com.churchsoundai.app.audio.GainStagingSample
import com.churchsoundai.app.audio.GainStagingStatus
import com.churchsoundai.app.audio.FeedbackDetectionPhase
import com.churchsoundai.app.audio.FeedbackDetectionState
import com.churchsoundai.app.audio.GainStagingMode as AudioGainStagingMode
import com.churchsoundai.app.audio.VoiceAnalysisSample
import com.churchsoundai.app.audio.VoiceBandShare
import com.churchsoundai.app.audio.VoiceSupportAssessment
import com.churchsoundai.app.audio.VoiceSupportEvaluator
import com.churchsoundai.app.audio.VoiceSupportStatus
import com.churchsoundai.app.runtime.SoundRuntimeViewModel
import com.churchsoundai.app.runtime.MicrophoneKind
import com.churchsoundai.app.runtime.MicrophoneSelection
import com.churchsoundai.app.runtime.MeasurementPosition
import com.churchsoundai.app.runtime.AcousticMeasurement
import com.churchsoundai.app.runtime.ChurchSoundRuntimeState
import com.churchsoundai.app.runtime.Eq15Frequencies
import com.churchsoundai.app.runtime.EqBandGain
import com.churchsoundai.app.runtime.Eq15Settings
import com.churchsoundai.app.runtime.Eq15SaveState
import com.churchsoundai.app.runtime.SmartEqAdvisor
import com.churchsoundai.app.runtime.SmartEqConfidence
import com.churchsoundai.app.runtime.LiveSmartEqAdvisor
import com.churchsoundai.app.runtime.LiveSmartEqAnalysis
import com.churchsoundai.app.runtime.LiveSmartEqEvidence
import com.churchsoundai.app.runtime.LiveSmartEqReferenceMode
import com.churchsoundai.app.runtime.LiveSmartEqStatus
import com.churchsoundai.app.runtime.LiveSmartEqStabilizer
import com.churchsoundai.app.runtime.SpectrumBin
import com.churchsoundai.app.runtime.SoundProfileKind
import com.churchsoundai.app.runtime.ChannelEqSettings
import com.churchsoundai.app.runtime.CaptureStartState
import com.churchsoundai.app.runtime.FeedbackIncident
import com.churchsoundai.app.runtime.FeedbackSeverity
import com.churchsoundai.app.runtime.ParametricEqBand
import com.churchsoundai.app.runtime.CalibrationSaveState
import com.churchsoundai.app.runtime.GainStagingCaptureMode
import com.churchsoundai.app.runtime.GainStagingSession
import com.churchsoundai.app.runtime.GainStagingVerdict
import com.churchsoundai.app.runtime.GainStagingSaveState
import com.churchsoundai.app.runtime.InputLevelPersistenceState
import com.churchsoundai.app.runtime.CoverageAssessment
import com.churchsoundai.app.runtime.CoverageMapCalculator

private val AppBackground = Color(0xFF04090D)
private val CardBackground = Color(0xFF0D151B)
private val CardBorder = Color(0xFF27343D)
private val PrimaryText = Color(0xFFF5F5F3)
private val SecondaryText = Color(0xFFA9A8AC)
private val Accent = Color(0xFF84DB2D)
private val MainSignal = Color(0xFF70C62C)
private val MonitorSignal = Color(0xFF2F8CE6)
private val SubwooferSignal = Color(0xFFFFC72C)
private val ControlSignal = Color(0xFFB565C7)

class MainActivity : ComponentActivity() {
    private val equipmentViewModel: EquipmentViewModel by viewModels {
        val application = application as ChurchSoundApplication
        EquipmentViewModel.Factory(application.container.equipmentRepository)
    }
    private val soundRuntimeViewModel: SoundRuntimeViewModel by viewModels {
        val application = application as ChurchSoundApplication
        SoundRuntimeViewModel.Factory(
            application.container.runtimeRepository,
            application.container.audioEngine,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            ChurchSoundTheme {
                CompositionLocalProvider(LocalSoundRuntime provides soundRuntimeViewModel) {
                    ChurchSoundApp(equipmentViewModel)
                }
            }
        }
    }

    override fun onStop() {
        // Rotation and other configuration transitions must not tear down a live
        // measurement or generated signal. Real backgrounding still stops every
        // audio path so nothing can keep recording or playing unnoticed.
        if (!isChangingConfigurations) {
            soundRuntimeViewModel.stopAllAudio()
        }
        super.onStop()
    }
}

private val LocalSoundRuntime = staticCompositionLocalOf<SoundRuntimeViewModel> {
    error("SoundRuntimeViewModel não foi fornecido.")
}

@Composable
private fun rememberAudioPermissionAction(
    onDenied: () -> Unit = {},
    onGranted: () -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val currentAction by rememberUpdatedState(onGranted)
    val currentDeniedAction by rememberUpdatedState(onDenied)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) currentAction() else currentDeniedAction()
    }
    return {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            currentAction()
        } else {
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}

private val calibrationSteps = listOf(
    "Conteúdo do Sinal",
    "Níveis Iniciais",
    "PA Principal",
    "Subwoofer",
    "Integração PA + Sub",
    "Cobertura (7 pontos)",
    "Monitor (Retorno)",
    "Microfones",
    "Teste com Voz",
    "Teste com Música",
    "Ajustes Finais",
    "Relatório Final",
)

private val calibrationInstructions = listOf(
    "Conecte o sinal de teste à mesa.",
    "Ajuste o ganho e os níveis iniciais.",
    "Configure e confira o PA principal.",
    "Ajuste o nível e o corte do subwoofer.",
    "Integre o PA principal ao subwoofer.",
    "Faça a medição nos 7 pontos da igreja.",
    "Configure o monitor de retorno.",
    "Verifique os microfones do sistema.",
    "Faça um teste de inteligibilidade com voz.",
    "Faça um teste de equilíbrio com música.",
    "Revise e refine os ajustes finais.",
    "Confira e salve o relatório da calibração.",
)

private data class MeasurementPoint(val name: String, val horizontalPosition: Float)

private val measurementPoints = listOf(
    MeasurementPoint("Centro - Frente", .50f),
    MeasurementPoint("Esquerda - Frente", .32f),
    MeasurementPoint("Direita - Frente", .68f),
    MeasurementPoint("Centro - Meio", .50f),
    MeasurementPoint("Esquerda - Fundo", .27f),
    MeasurementPoint("Direita - Fundo", .73f),
    MeasurementPoint("Centro - Fundo", .50f),
)

private enum class PositionCheckIcon { EAR, TARGET, PHONE, SILENCE }

private enum class DiagnosticSeverity { OK, CRITICAL, WARNING }

private data class DiagnosticItem(
    val title: String,
    val action: String,
    val severity: DiagnosticSeverity,
)

private fun averageSpectrum(measurements: List<AcousticMeasurement>): List<SpectrumBin> {
    if (measurements.isEmpty()) return emptyList()
    val usableSize = measurements.minOfOrNull { it.spectrum.size } ?: return emptyList()
    return (0 until usableSize).mapNotNull { index ->
        val bins = measurements.mapNotNull { it.spectrum.getOrNull(index) }
        if (bins.isEmpty() || bins.any { !it.frequencyHz.isFinite() || !it.levelDb.isFinite() }) null
        else SpectrumBin(bins.map { it.frequencyHz }.average(), bins.map { it.levelDb }.average())
    }
}

/** Converts absolute dBFS spectrum energy into relative response around the measured mid-band. */
private fun normalizedResponse(points: List<SpectrumBin>): List<SpectrumBin> {
    val finite = points.filter { it.frequencyHz.isFinite() && it.levelDb.isFinite() && it.frequencyHz > 0.0 }
    if (finite.isEmpty()) return emptyList()
    val referenceValues = finite.filter { it.frequencyHz in 100.0..10_000.0 }.map { it.levelDb }
        .ifEmpty { finite.map { it.levelDb } }
    val reference = referenceValues.average()
    return finite.map { it.copy(levelDb = (it.levelDb - reference).coerceIn(-24.0, 12.0)) }
}

private fun spectrumValueAt(points: List<SpectrumBin>, frequencyHz: Double): Double? {
    val sorted = points.sortedBy(SpectrumBin::frequencyHz)
    if (sorted.isEmpty()) return null
    sorted.firstOrNull { it.frequencyHz >= frequencyHz }?.let { upper ->
        val upperIndex = sorted.indexOf(upper)
        if (upperIndex == 0) return upper.levelDb
        val lower = sorted[upperIndex - 1]
        val denominator = ln(upper.frequencyHz) - ln(lower.frequencyHz)
        if (denominator == 0.0) return upper.levelDb
        val ratio = ((ln(frequencyHz) - ln(lower.frequencyHz)) / denominator).coerceIn(0.0, 1.0)
        return lower.levelDb + (upper.levelDb - lower.levelDb) * ratio
    }
    return sorted.last().levelDb
}

private fun spectrumCurve(points: List<SpectrumBin>): (Float) -> Float = { t ->
    val hz = 20.0 * 1000.0.pow(t.toDouble())
    (spectrumValueAt(points, hz) ?: 0.0).toFloat()
}

private fun recommendedEqBands(measurements: List<AcousticMeasurement>): List<EqBandGain> {
    return SmartEqAdvisor.recommend(measurements).gains
}

private fun responseWithEq(response: List<SpectrumBin>, bands: List<EqBandGain>): List<SpectrumBin> =
    response.map { bin -> bin.copy(levelDb = bin.levelDb + (spectrumValueAt(bands.map { SpectrumBin(it.frequencyHz.toDouble(), it.gainDb) }, bin.frequencyHz) ?: 0.0)) }

private fun responseImprovementPercent(before: List<SpectrumBin>, after: List<SpectrumBin>): Int? {
    if (before.isEmpty() || before.size != after.size) return null
    val beforeError = before.map { abs(it.levelDb) }.average()
    val afterError = after.map { abs(it.levelDb) }.average()
    if (beforeError <= .0001) return 0
    return (((beforeError - afterError) / beforeError) * 100.0).roundToInt().coerceIn(-999, 100)
}

private fun usefulLowFrequencyRange(response: List<SpectrumBin>): Pair<Int, Int>? {
    val lows = response.filter { it.frequencyHz in 20.0..250.0 }
    val peak = lows.maxOfOrNull { it.levelDb } ?: return null
    val useful = lows.filter { it.levelDb >= peak - 10.0 }
    if (useful.isEmpty()) return null
    return useful.minOf { it.frequencyHz }.roundToInt() to useful.maxOf { it.frequencyHz }.roundToInt()
}

private fun spatialVariation(measurements: List<AcousticMeasurement>): Pair<Double, Double>? {
    if (measurements.size < 2) return null
    val size = measurements.minOf { it.spectrum.size }
    return (0 until size).mapNotNull { index ->
        val bins = measurements.map { it.spectrum[index] }
        if (bins.any { !it.levelDb.isFinite() }) null
        else bins.first().frequencyHz to (bins.maxOf { it.levelDb } - bins.minOf { it.levelDb })
    }.maxByOrNull { it.second }
}

private fun uniformityScore(measurements: List<AcousticMeasurement>): Int? {
    if (measurements.size < 2) return null
    val size = measurements.minOf { it.spectrum.size }
    val spreads = (0 until size).map { index ->
        val levels = measurements.map { it.spectrum[index].levelDb }
        levels.maxOrNull()!! - levels.minOrNull()!!
    }
    val averageSpread = spreads.average()
    return (100.0 - averageSpread * 8.0).roundToInt().coerceIn(0, 100)
}

private fun derivedDiagnosticItems(state: ChurchSoundRuntimeState): List<DiagnosticItem> {
    val response = normalizedResponse(averageSpectrum(state.measurements))
    val strongestPeak = response.maxByOrNull { it.levelDb }
    val deepestDip = response.minByOrNull { it.levelDb }
    val lowLimit = response.filter { it.frequencyHz <= 80.0 }.minByOrNull { it.levelDb }
    val variation = spatialVariation(state.measurements)
    val incident = state.feedbackIncidents.maxByOrNull { it.lastOccurredAtEpochMillis }
    fun frequency(value: Double?): String = value?.let(::formatFrequency) ?: "Sem dados"
    return listOf(
        if (strongestPeak == null) DiagnosticItem("Resposta média ainda não medida", "FAÇA OS PONTOS DE MEDIÇÃO", DiagnosticSeverity.WARNING)
        else DiagnosticItem("${frequency(strongestPeak.frequencyHz)} | ${formatSignedDb(strongestPeak.levelDb)}", "RECOMENDAÇÃO CALCULADA", if (strongestPeak.levelDb > 6.0) DiagnosticSeverity.WARNING else DiagnosticSeverity.OK),
        if (variation == null) DiagnosticItem("Variação entre pontos indisponível", "MEÇA AO MENOS 2 PONTOS", DiagnosticSeverity.WARNING)
        else DiagnosticItem("${frequency(variation.first)} | variação ${"%.1f".format(variation.second)} dB", if (variation.second > 10.0) "NÃO CORRIGIR APENAS COM EQ" else "COBERTURA CONSISTENTE", if (variation.second > 10.0) DiagnosticSeverity.CRITICAL else DiagnosticSeverity.OK),
        if (lowLimit == null) DiagnosticItem("Limite grave ainda não medido", "MEÇA A RESPOSTA DO SISTEMA", DiagnosticSeverity.WARNING)
        else DiagnosticItem("${frequency(lowLimit.frequencyHz)} | ${formatSignedDb(lowLimit.levelDb)}", if (lowLimit.levelDb < -10.0) "LIMITAÇÃO PROVÁVEL DO SISTEMA" else "GRAVES DENTRO DA RESPOSTA", if (lowLimit.levelDb < -10.0) DiagnosticSeverity.CRITICAL else DiagnosticSeverity.OK),
        state.crossover.crossoverHz?.let { hz ->
            DiagnosticItem("Crossover salvo | ${"%.0f".format(hz)} Hz", state.crossover.recommendedHz?.let { "ALVO ${"%.0f".format(it)} Hz" } ?: "AJUSTE MANUAL SALVO", DiagnosticSeverity.OK)
        } ?: DiagnosticItem("Crossover ainda não configurado", "CONFIGURE PA / SUB", DiagnosticSeverity.WARNING),
        if (incident == null) DiagnosticItem("Nenhuma microfonia registrada", "MONITORAMENTO SEM INCIDENTES", DiagnosticSeverity.OK)
        else DiagnosticItem("${frequency(incident.frequencyHz)} | ${incident.occurrences} ocorrência(s)", "VERIFICAR GANHO / CANAL", DiagnosticSeverity.WARNING),
    )
}

@Composable
private fun ChurchSoundTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = Accent,
            background = AppBackground,
            surface = CardBackground,
            onBackground = PrimaryText,
            onSurface = PrimaryText,
        ),
        content = content,
    )
}

@Composable
private fun ChurchSoundApp(equipmentViewModel: EquipmentViewModel) {
    val soundRuntime = LocalSoundRuntime.current
    val soundRuntimeState by soundRuntime.runtimeState.collectAsStateWithLifecycle()
    val savedChannelNames = soundRuntimeState.channelEqs.map { it.channelName }
    var splashVisible by rememberSaveable { mutableStateOf(true) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showMainMenu by rememberSaveable { mutableStateOf(false) }
    var microphoneCalibration by rememberSaveable { mutableStateOf(false) }
    var guidedCalibration by rememberSaveable { mutableStateOf(false) }
    var guidedCalibrationStep by rememberSaveable { mutableIntStateOf(1) }
    var coveragePositioning by rememberSaveable { mutableStateOf(false) }
    var coverageSummary by rememberSaveable { mutableStateOf(false) }
    var coverageComparison by rememberSaveable { mutableStateOf(false) }
    var coverageAverage by rememberSaveable { mutableStateOf(false) }
    var coverageDiagnostic by rememberSaveable { mutableStateOf(false) }
    var coverageIntegration by rememberSaveable { mutableStateOf(false) }
    var polarityPhase by rememberSaveable { mutableStateOf(false) }
    var eqRecommendations by rememberSaveable { mutableStateOf(false) }
    var equalizerEditor by rememberSaveable { mutableStateOf(false) }
    var beforeAfterComparison by rememberSaveable { mutableStateOf(false) }
    var subwooferDiagnostic by rememberSaveable { mutableStateOf(false) }
    var acousticNullsInfo by rememberSaveable { mutableStateOf(false) }
    var crossoverSetup by rememberSaveable { mutableStateOf(false) }
    var delayAlignment by rememberSaveable { mutableStateOf(false) }
    var subLevelSetup by rememberSaveable { mutableStateOf(false) }
    var microphoneAssetSelection by rememberSaveable { mutableStateOf(false) }
    var channelEq by rememberSaveable { mutableStateOf(false) }
    var selectedMicrophoneAsset by rememberSaveable { mutableIntStateOf(0) }
    var liveTool by rememberSaveable { mutableIntStateOf(0) }
    var systemPage by rememberSaveable { mutableIntStateOf(0) }
    var selectedProfile by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(splashVisible) {
        if (splashVisible) {
            delay(1900)
            splashVisible = false
        }
    }

    BackHandler(enabled = showMainMenu || channelEq || microphoneAssetSelection || subLevelSetup || delayAlignment || crossoverSetup || beforeAfterComparison || subwooferDiagnostic || acousticNullsInfo || equalizerEditor || eqRecommendations || polarityPhase || coverageIntegration || coverageDiagnostic || coverageAverage || coverageComparison || coverageSummary || coveragePositioning || guidedCalibration || selectedTab in 1..4) {
        if (showMainMenu) {
            showMainMenu = false
        } else if (channelEq) {
            channelEq = false
            microphoneAssetSelection = true
        } else if (microphoneAssetSelection) {
            microphoneAssetSelection = false
        } else if (subLevelSetup) {
            subLevelSetup = false
            delayAlignment = true
        } else if (delayAlignment) {
            delayAlignment = false
            crossoverSetup = true
        } else if (crossoverSetup) {
            crossoverSetup = false
        } else if (beforeAfterComparison) {
            beforeAfterComparison = false
        } else if (subwooferDiagnostic) {
            subwooferDiagnostic = false
        } else if (acousticNullsInfo) {
            acousticNullsInfo = false
        } else if (equalizerEditor) {
            equalizerEditor = false
        } else if (eqRecommendations) {
            eqRecommendations = false
        } else if (polarityPhase) {
            polarityPhase = false
        } else if (coverageIntegration) {
            coverageIntegration = false
        } else if (coverageDiagnostic) {
            coverageDiagnostic = false
        } else if (coverageAverage) {
            coverageAverage = false
        } else if (coverageComparison) {
            coverageComparison = false
        } else if (coverageSummary) {
            coverageSummary = false
        } else if (coveragePositioning) {
            coveragePositioning = false
        } else if (guidedCalibration) {
            guidedCalibration = false
        } else if (microphoneCalibration) {
            microphoneCalibration = false
        } else if (selectedTab == 3 && liveTool != 0) {
            liveTool = 0
        } else if (selectedTab == 4 && systemPage != 0) {
            systemPage = when (systemPage) {
                1, 2 -> 0
                3, 5 -> 2
                4 -> 3
                else -> 0
            }
        } else if (selectedTab == 2) {
            selectedTab = 0
        } else {
            selectedTab = 0
        }
    }

    if (splashVisible) {
        ChurchSoundSplashScreen()
        return
    }

    if (channelEq) {
        PastorChannelEqScreen(
            channelName = savedChannelNames.getOrNull(selectedMicrophoneAsset) ?: "Canal ${selectedMicrophoneAsset + 1}",
            onBack = {
                channelEq = false
                microphoneAssetSelection = true
            },
            onSave = {
                channelEq = false
                microphoneAssetSelection = false
            },
        )
        return
    }

    if (microphoneAssetSelection) {
        MicrophoneAssetSelectionScreen(
            channelNames = savedChannelNames,
            selectedIndex = selectedMicrophoneAsset,
            onSelect = { selectedMicrophoneAsset = it },
            onBack = { microphoneAssetSelection = false },
            onCalibrate = { channelEq = true },
            onCreateChannel = {
                val index = savedChannelNames.size
                val name = "Canal ${index + 1}"
                selectedMicrophoneAsset = index
                soundRuntime.saveChannelEq(ChannelEqSettings("canal-${index + 1}", name, null, emptyList(), System.currentTimeMillis()))
            },
        )
        return
    }

    if (subLevelSetup) {
        SubLevelSetupScreen(
            onBack = {
                subLevelSetup = false
                delayAlignment = true
            },
            onRetest = {
                subLevelSetup = false
                polarityPhase = true
            },
        )
        return
    }

    if (delayAlignment) {
        DelayAlignmentScreen(
            onBack = {
                delayAlignment = false
                crossoverSetup = true
            },
            onRetest = {
                delayAlignment = false
                subLevelSetup = true
            },
        )
        return
    }

    if (crossoverSetup) {
        CrossoverSetupScreen(
            onBack = { crossoverSetup = false },
            onSave = {
                crossoverSetup = false
                delayAlignment = true
            },
        )
        return
    }

    if (beforeAfterComparison) {
        BeforeAfterComparisonScreen(
            onBack = { beforeAfterComparison = false },
            onSaveDefault = { },
        )
        return
    }

    if (subwooferDiagnostic) {
        SubwooferDiagnosticScreen(
            onBack = { subwooferDiagnostic = false },
            onNext = {
                subwooferDiagnostic = false
                coverageIntegration = true
            },
        )
        return
    }

    if (acousticNullsInfo) {
        AcousticNullsInfoScreen(
            onBack = { acousticNullsInfo = false },
            onUnderstood = { acousticNullsInfo = false },
        )
        return
    }

    if (equalizerEditor) {
        EqualizerEditorScreen(
            onBack = { equalizerEditor = false },
            onSave = { beforeAfterComparison = true },
        )
        return
    }

    if (eqRecommendations) {
        EqRecommendationsScreen(
            onBack = { eqRecommendations = false },
            onApply = { equalizerEditor = true },
        )
        return
    }

    if (polarityPhase) {
        PolarityPhaseScreen(onBack = { polarityPhase = false })
        return
    }

    if (coverageIntegration) {
        PaSubIntegrationScreen(
            onBack = { coverageIntegration = false },
            onViewDetails = { crossoverSetup = true },
        )
        return
    }

    if (coverageDiagnostic) {
        SystemDiagnosticScreen(
            onBack = { coverageDiagnostic = false },
            onViewRecommendations = { eqRecommendations = true },
            onOpenIntegration = { coverageIntegration = true },
            onOpenSubwoofer = { subwooferDiagnostic = true },
            onOpenAcousticNulls = { acousticNullsInfo = true },
            onOpenChannelEq = { microphoneAssetSelection = true },
        )
        return
    }

    if (coverageAverage) {
        ChurchAverageResponseScreen(
            onBack = { coverageAverage = false },
            onAnalyze = { coverageDiagnostic = true },
        )
        return
    }

    if (coverageComparison) {
        MeasurementComparisonScreen(
            onBack = { coverageComparison = false },
            onViewAverage = { coverageAverage = true },
        )
        return
    }

    if (coverageSummary) {
        MeasurementPointsSummaryScreen(
            onBack = { coverageSummary = false },
            onViewResults = { coverageComparison = true },
        )
        return
    }

    if (coveragePositioning) {
        CoveragePositionScreen(
            onBack = { coveragePositioning = false },
            onComplete = {
                coveragePositioning = false
                guidedCalibrationStep = 7
                coverageSummary = true
            },
        )
        return
    }

    if (guidedCalibration) {
        GuidedCalibrationScreen(
            currentStep = guidedCalibrationStep,
            onCurrentStepChange = { guidedCalibrationStep = it },
            onBack = { guidedCalibration = false },
            onOpenCoverage = { coveragePositioning = true },
        )
        return
    }

    if (selectedTab == 1) {
        if (microphoneCalibration) {
            MicrophoneCalibrationScreen(
                onCancel = { microphoneCalibration = false },
                onComplete = {
                    microphoneCalibration = false
                    selectedTab = 2
                },
            )
        } else {
            MicrophoneSelectionScreen(
                onBack = { selectedTab = 0 },
                onStartCalibration = { microphoneCalibration = true },
            )
        }
        return
    }

    if (selectedTab == 2) {
        EqualizerEditorScreen(
            onBack = { selectedTab = 0 },
            onSave = { beforeAfterComparison = true },
        )
        return
    }

    if (selectedTab == 3) {
        when (liveTool) {
            1 -> SignalGeneratorScreen(onBack = { liveTool = 0 })
            2 -> GainStagingScreen(onBack = { liveTool = 0 }, onConfirm = { liveTool = 3 })
            3 -> VoiceIntelligibilityScreen(onBack = { liveTool = 0 }, onOpenFeedback = { liveTool = 4 })
            4 -> FeedbackDetectorScreen(onBack = { liveTool = 0 }, onOpenIncidents = { liveTool = 5 })
            5 -> FeedbackIncidentsScreen(onBack = { liveTool = 4 }, onViewReport = { liveTool = 8 })
            6 -> SplCoverageMapScreen(
                onBack = { liveTool = 0 },
                onViewDetails = { liveTool = 7 },
                onStartMeasurement = {
                    liveTool = 0
                    coveragePositioning = true
                },
            )
            7 -> SplLevelsScreen(onBack = { liveTool = 0 }, onOpenHistory = { liveTool = 9 })
            8 -> FeedbackIncidentReportScreen(onBack = { liveTool = 5 })
            9 -> InputLevelHistoryScreen(onBack = { liveTool = 7 })
            else -> LiveToolsScreen(onBack = { selectedTab = 0 }, onOpenTool = { liveTool = it })
        }
        return
    }

    if (selectedTab == 4) {
        when (systemPage) {
            1 -> RoutingMapScreen(
                equipmentViewModel = equipmentViewModel,
                onBack = { systemPage = 0 },
                onOpenEquipment = { equipmentId ->
                    equipmentViewModel.openDetails(equipmentId)
                    selectedTab = 0
                    systemPage = 0
                },
            )
            2 -> SoundConfigurationScreen(
                onBack = { systemPage = 0 },
                onOpenHistory = { systemPage = 5 },
                onOpenHelp = { systemPage = 3 },
            )
            3 -> HelpSupportScreen(onBack = { systemPage = 2 }, onOpenAbout = { systemPage = 4 })
            4 -> AboutAppScreen(onBack = { systemPage = 3 })
            5 -> FinalReportScreen(onBack = { systemPage = 2 })
            else -> ProfilesScreen(
                selectedProfile = selectedProfile,
                onSelectProfile = { selectedProfile = it },
                onBack = { selectedTab = 0 },
                onOpenSystem = { systemPage = 1 },
                onManageProfiles = { systemPage = 2 },
            )
        }
        return
    }

    EquipmentFeatureHost(
        viewModel = equipmentViewModel,
        header = {
            AppHeader(
                onMenu = { showMainMenu = true },
                onSettings = { selectedTab = 4; systemPage = 2 },
            )
        },
        footer = {
            BottomNavigation(
                selected = selectedTab,
                onSelected = {
                    selectedTab = it
                    if (it == 3) liveTool = 0
                    if (it == 4) systemPage = 0
                },
            )
        },
        onStartCalibration = {
            guidedCalibrationStep = 1
            guidedCalibration = true
        },
    )
    if (showMainMenu) {
        MainMenuOverlay(
            onDismiss = { showMainMenu = false },
            onNavigate = { tab, page ->
                selectedTab = tab
                systemPage = page
                showMainMenu = false
            },
        )
    }
}

@Composable
private fun AppHeader(onMenu: () -> Unit, onSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(label = "Abrir menu", onClick = onMenu) { MenuGlyph() }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Church Sound AI",
                color = PrimaryText,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
            )
            Text(
                text = "Assistente de Sonorização",
                color = SecondaryText,
                fontSize = 15.sp,
            )
        }
        RoundIconButton(label = "Configurações", onClick = onSettings) { SettingsGlyph() }
    }
}

@Composable
private fun RoundIconButton(
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = label
                onClick(action = { onClick(); true })
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun MainMenuOverlay(
    onDismiss: () -> Unit,
    onNavigate: (tab: Int, page: Int) -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = .84f)),
    ) {
        Column(
            Modifier.fillMaxHeight().fillMaxWidth(.86f).background(Color(0xFF071016))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
                .statusBarsPadding().navigationBarsPadding().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Church Sound AI", Modifier.weight(1f), color = PrimaryText, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text(
                    "×",
                    Modifier.size(48.dp).clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Fechar menu", onClick = onDismiss)
                        .clearAndSetSemantics {
                            role = Role.Button
                            contentDescription = "Fechar menu"
                            onClick(action = { onDismiss(); true })
                        },
                    color = Accent,
                    textAlign = TextAlign.Center,
                    fontSize = 34.sp,
                )
            }
            Text("NAVEGAÇÃO", color = SecondaryText, fontSize = 13.sp, letterSpacing = 1.sp)
            MenuNavigationItem("Início") { onNavigate(0, 0) }
            MenuNavigationItem("Perfis e sistema") { onNavigate(4, 0) }
            MenuNavigationItem("Mapa de roteamento") { onNavigate(4, 1) }
            MenuNavigationItem("Configurações") { onNavigate(4, 2) }
            MenuNavigationItem("Ajuda e suporte") { onNavigate(4, 3) }
            MenuNavigationItem("Sobre o app") { onNavigate(4, 4) }
        }
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(.14f).align(Alignment.CenterEnd).clickable(
                role = Role.Button,
                onClickLabel = "Fechar menu",
                onClick = onDismiss,
            ).clearAndSetSemantics {
                role = Role.Button
                contentDescription = "Fechar menu"
                onClick(action = { onDismiss(); true })
            },
        )
    }
}

@Composable
private fun MenuNavigationItem(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = label
                onClick(action = { onClick(); true })
            }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = PrimaryText, fontSize = 17.sp)
        Text("›", color = Accent, fontSize = 30.sp)
    }
}

@Composable
private fun GuidedCalibrationScreen(
    currentStep: Int,
    onCurrentStepChange: (Int) -> Unit,
    onBack: () -> Unit,
    onOpenCoverage: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF102118), Color(0xFF071116), AppBackground),
                    center = Offset(530f, 470f),
                    radius = 1150f,
                ),
            )
            .border(1.dp, Accent.copy(alpha = .55f), RoundedCornerShape(26.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        val advance = {
            when {
                currentStep == 6 -> onOpenCoverage()
                currentStep < calibrationSteps.size -> onCurrentStepChange(currentStep + 1)
                else -> onBack()
            }
        }

        Column(Modifier.fillMaxSize()) {
            GuidedCalibrationHeader(onBack = onBack, compact = landscape)
            if (landscape) {
                GuidedCalibrationLandscapeContent(
                    currentStep = currentStep,
                    onSelectStep = onCurrentStepChange,
                    onNext = advance,
                )
            } else {
                GuidedCalibrationPortraitContent(
                    currentStep = currentStep,
                    onSelectStep = onCurrentStepChange,
                    onNext = advance,
                )
            }
        }
    }
}

@Composable
private fun GuidedCalibrationHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 45.dp else 54.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .width(if (compact) 250.dp else 220.dp)
                .height(if (compact) 40.dp else 46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xA6081116))
                .border(1.dp, Accent.copy(alpha = .48f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "09 - Passo a Passo",
                color = PrimaryText,
                fontSize = if (compact) 18.sp else 19.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ColumnScope.GuidedCalibrationPortraitContent(
    currentStep: Int,
    onSelectStep: (Int) -> Unit,
    onNext: () -> Unit,
) {
    Spacer(Modifier.height(18.dp))
    Text(
        text = "CALIBRAÇÃO",
        color = PrimaryText,
        fontSize = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = .2.sp,
    )
    Spacer(Modifier.height(6.dp))
    Text(
        text = "Etapa $currentStep de ${calibrationSteps.size}",
        color = Accent,
        fontSize = 23.sp,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(14.dp))
    Text(
        text = calibrationInstructions[currentStep - 1],
        color = PrimaryText.copy(alpha = .82f),
        fontSize = 19.sp,
        lineHeight = 25.sp,
    )
    Spacer(Modifier.height(17.dp))
    GuidedStepList(
        steps = calibrationSteps,
        startIndex = 1,
        currentStep = currentStep,
        onSelectStep = onSelectStep,
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        compact = false,
    )
    Spacer(Modifier.height(15.dp))
    GuidedNextButton(
        text = if (currentStep == calibrationSteps.size) "Concluir" else "Próximo",
        onClick = onNext,
        compact = false,
    )
}

@Composable
private fun GuidedCalibrationLandscapeContent(
    currentStep: Int,
    onSelectStep: (Int) -> Unit,
    onNext: () -> Unit,
) {
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(.34f)
                .fillMaxHeight()
                .padding(vertical = 8.dp),
        ) {
            Text("CALIBRAÇÃO", color = PrimaryText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Etapa $currentStep de ${calibrationSteps.size}",
                color = Accent,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = calibrationInstructions[currentStep - 1],
                color = PrimaryText.copy(alpha = .82f),
                fontSize = 18.sp,
                lineHeight = 25.sp,
            )
            Spacer(Modifier.weight(1f))
            GuidedNextButton(
                text = if (currentStep == calibrationSteps.size) "Concluir" else "Próximo",
                onClick = onNext,
                compact = true,
            )
        }
        Row(
            modifier = Modifier
                .weight(.66f)
                .fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GuidedStepList(
                steps = calibrationSteps.take(6),
                startIndex = 1,
                currentStep = currentStep,
                onSelectStep = onSelectStep,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                compact = true,
            )
            GuidedStepList(
                steps = calibrationSteps.drop(6),
                startIndex = 7,
                currentStep = currentStep,
                onSelectStep = onSelectStep,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                compact = true,
            )
        }
    }
}

@Composable
private fun GuidedStepList(
    steps: List<String>,
    startIndex: Int,
    currentStep: Int,
    onSelectStep: (Int) -> Unit,
    modifier: Modifier,
    compact: Boolean,
) {
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xB5081116))
            .border(1.dp, CardBorder, RoundedCornerShape(12.dp)),
    ) {
        val rowHeight = maxHeight / steps.size
        Column(Modifier.fillMaxSize()) {
            steps.forEachIndexed { localIndex, label ->
                val stepNumber = startIndex + localIndex
                GuidedStepRow(
                    number = stepNumber,
                    label = label,
                    selected = stepNumber == currentStep,
                    completed = stepNumber < currentStep,
                    onClick = { onSelectStep(stepNumber) },
                    height = rowHeight,
                    compact = compact,
                )
            }
        }
    }
}

@Composable
private fun GuidedStepRow(
    number: Int,
    label: String,
    selected: Boolean,
    completed: Boolean,
    onClick: () -> Unit,
    height: Dp,
    compact: Boolean,
) {
    val shape = RoundedCornerShape(if (selected) 11.dp else 0.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .then(
                if (selected) {
                    Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF102714), Color(0xFF16361A), Color(0xFF102117)),
                            ),
                            shape,
                        )
                        .border(1.dp, Accent.copy(alpha = .82f), shape)
                } else {
                    Modifier.border(.5.dp, CardBorder.copy(alpha = .75f))
                },
            )
            .clickable(role = Role.Button, onClickLabel = "Abrir etapa $number", onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(if (compact) 45.dp else 52.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 29.dp else 31.dp)
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected || completed) Accent else SecondaryText.copy(alpha = .62f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = number.toString(),
                    color = if (selected || completed) Accent else SecondaryText,
                    fontSize = if (compact) 14.sp else 16.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
        Box(
            Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(if (selected) Accent.copy(alpha = .58f) else CardBorder),
        )
        Text(
            text = label,
            color = if (selected) PrimaryText else PrimaryText.copy(alpha = .9f),
            fontSize = if (compact) 15.sp else 18.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = if (compact) 10.dp else 13.dp),
            maxLines = 1,
        )
        if (selected) {
            SelectionIndicator(selected = true, compact = true)
            Spacer(Modifier.width(if (compact) 9.dp else 12.dp))
        } else if (completed) {
            Text("✓", color = Accent, fontSize = if (compact) 18.sp else 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(if (compact) 10.dp else 14.dp))
        }
    }
}

@Composable
private fun GuidedNextButton(text: String, onClick: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 54.dp else 60.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF56BA18), Color(0xFF7DD02C), Color(0xFF57B91B)),
                ),
            )
            .border(1.dp, Color(0xFF9DF349), RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun GuidedBackGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 25.dp else 28.dp)) {
        val stroke = if (compact) 2.8f else 3.2f
        drawLine(
            color = PrimaryText,
            start = Offset(size.width * .18f, center.y),
            end = Offset(size.width * .85f, center.y),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        val arrow = Path().apply {
            moveTo(size.width * .18f, center.y)
            lineTo(size.width * .46f, size.height * .22f)
            moveTo(size.width * .18f, center.y)
            lineTo(size.width * .46f, size.height * .78f)
        }
        drawPath(arrow, PrimaryText, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun CoveragePositionScreen(onBack: () -> Unit, onComplete: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val savePending by runtime.measurementSaving.collectAsStateWithLifecycle()
    var pointIndex by rememberSaveable {
        mutableIntStateOf(
            MeasurementPosition.entries.indexOfFirst { runtimeState.measurement(it) == null }
                .takeIf { it >= 0 } ?: 0,
        )
    }
    var checks by rememberSaveable { mutableStateOf(List(4) { false }) }
    var measuring by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    val point = measurementPoints[pointIndex]
    val finishMeasurement = {
        if (!savePending) {
            runtime.saveMeasurement(MeasurementPosition.entries[pointIndex])
        }
    }

    // Repository state is the durable acknowledgement. This also reconciles a rotation or
    // process recreation that happens after commit but before a UI callback could run.
    LaunchedEffect(savePending, measuring, pointIndex, runtimeState.measurements) {
        if (measuring && !savePending && runtimeState.measurement(MeasurementPosition.entries[pointIndex]) != null) {
            runtime.stopSignal()
            measuring = false
            if (pointIndex < measurementPoints.lastIndex) {
                pointIndex += 1
                checks = List(4) { false }
            } else {
                onComplete()
            }
        }
    }
    val requestAndStart = rememberAudioPermissionAction(
        onDenied = { permissionDenied = true },
    ) {
        permissionDenied = false
        runtime.startCapture()
        measuring = true
    }

    BackHandler(enabled = measuring) {
        if (!savePending) {
            runtime.stopCapture()
            runtime.stopSignal()
            measuring = false
        }
    }

    if (measuring) {
        MeasurementInProgressScreen(
            onCancel = {
                if (!savePending) {
                    runtime.stopCapture()
                    runtime.stopSignal()
                    measuring = false
                }
            },
            saving = savePending,
            onComplete = finishMeasurement,
        )
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF111A10), Color(0xFF061015), AppBackground),
                    center = Offset(520f, 720f),
                    radius = 1260f,
                ),
            )
            .border(1.dp, Color(0xFFC6D646).copy(alpha = .72f), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            CoverageHeader(onBack = onBack, compact = landscape)
            if (permissionDenied) {
                Text(
                    "Permissão do microfone negada. Toque novamente após liberar em Ajustes.",
                    color = Color(0xFFFFB143),
                    fontSize = if (landscape) 12.sp else 14.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
            if (landscape) {
                CoverageLandscapeContent(
                    pointIndex = pointIndex,
                    point = point,
                    checks = checks,
                    onToggleCheck = { index -> checks = checks.mapIndexed { i, value -> if (i == index) !value else value } },
                    onNext = requestAndStart,
                )
            } else {
                CoveragePortraitContent(
                    pointIndex = pointIndex,
                    point = point,
                    checks = checks,
                    onToggleCheck = { index -> checks = checks.mapIndexed { i, value -> if (i == index) !value else value } },
                    onNext = requestAndStart,
                )
            }
        }
    }
}

@Composable
private fun CoverageHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 44.dp else 54.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "POSICIONE O CELULAR",
            modifier = Modifier.align(Alignment.Center),
            color = PrimaryText,
            fontSize = if (compact) 21.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ColumnScope.CoveragePortraitContent(
    pointIndex: Int,
    point: MeasurementPoint,
    checks: List<Boolean>,
    onToggleCheck: (Int) -> Unit,
    onNext: () -> Unit,
) {
    Spacer(Modifier.height(9.dp))
    CoveragePointTitle(pointIndex = pointIndex, pointName = point.name, compact = false)
    Spacer(Modifier.height(7.dp))
    PositionIllustration(
        point = point,
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
    )
    Spacer(Modifier.height(8.dp))
    PositionChecklist(
        checks = checks,
        onToggleCheck = onToggleCheck,
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        compact = false,
    )
    Spacer(Modifier.height(14.dp))
    NextMeasurementPointButton(
        finalPoint = pointIndex == measurementPoints.lastIndex,
        enabled = checks.all { it },
        onClick = onNext,
        compact = false,
    )
}

@Composable
private fun CoverageLandscapeContent(
    pointIndex: Int,
    point: MeasurementPoint,
    checks: List<Boolean>,
    onToggleCheck: (Int) -> Unit,
    onNext: () -> Unit,
) {
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(.62f)
                .fillMaxHeight(),
        ) {
            CoveragePointTitle(pointIndex = pointIndex, pointName = point.name, compact = true)
            Spacer(Modifier.height(4.dp))
            PositionIllustration(
                point = point,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
        Column(
            modifier = Modifier
                .weight(.38f)
                .fillMaxHeight()
                .padding(top = 8.dp),
        ) {
            Text(
                text = "CONFIRA A POSIÇÃO",
                color = PrimaryText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(12.dp))
            PositionChecklist(
                checks = checks,
                onToggleCheck = onToggleCheck,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                compact = true,
            )
            Spacer(Modifier.height(14.dp))
            NextMeasurementPointButton(
                finalPoint = pointIndex == measurementPoints.lastIndex,
                enabled = checks.all { it },
                onClick = onNext,
                compact = true,
            )
        }
    }
}

@Composable
private fun CoveragePointTitle(pointIndex: Int, pointName: String, compact: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Ponto ${pointIndex + 1} de ${measurementPoints.size}",
            color = Accent,
            fontSize = if (compact) 18.sp else 20.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = pointName,
            color = PrimaryText,
            fontSize = if (compact) 22.sp else 23.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PositionIllustration(point: MeasurementPoint, modifier: Modifier = Modifier) {
    val scene = ImageBitmap.imageResource(id = R.drawable.church_measurement_scene)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = scene,
            contentDescription = "Vista da igreja para posicionamento do celular",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            filterQuality = FilterQuality.High,
        )
        Canvas(Modifier.fillMaxSize()) {
            val markerX = size.width * point.horizontalPosition
            val phoneHeight = size.height * .35f
            val phoneWidth = phoneHeight * .48f
            val phoneTop = size.height * .43f
            val phoneLeft = markerX - phoneWidth / 2f
            val targetY = size.height * .84f

            drawCircle(Accent.copy(alpha = .12f), size.height * .19f, Offset(markerX, targetY))
            drawCircle(
                Accent.copy(alpha = .8f),
                size.height * .15f,
                Offset(markerX, targetY),
                style = Stroke(3.2f),
            )
            drawCircle(
                Accent.copy(alpha = .9f),
                size.height * .10f,
                Offset(markerX, targetY),
                style = Stroke(3.2f),
            )

            val stageY = size.height * .27f
            var dashY = phoneTop
            while (dashY > stageY) {
                drawLine(
                    color = Accent,
                    start = Offset(markerX, dashY),
                    end = Offset(markerX, (dashY - size.height * .018f).coerceAtLeast(stageY)),
                    strokeWidth = 3.5f,
                    cap = StrokeCap.Round,
                )
                dashY -= size.height * .034f
            }
            drawCircle(Accent.copy(alpha = .25f), size.height * .035f, Offset(markerX, stageY))
            drawCircle(Accent, size.height * .018f, Offset(markerX, stageY))

            drawRoundRect(
                color = Color(0xE5071116),
                topLeft = Offset(phoneLeft, phoneTop),
                size = Size(phoneWidth, phoneHeight),
                cornerRadius = CornerRadius(phoneWidth * .14f),
            )
            drawRoundRect(
                color = Color(0xFF57D9F4),
                topLeft = Offset(phoneLeft, phoneTop),
                size = Size(phoneWidth, phoneHeight),
                cornerRadius = CornerRadius(phoneWidth * .14f),
                style = Stroke(3.2f),
            )
            drawLine(
                color = Color(0xFF8BDFF0),
                start = Offset(markerX - phoneWidth * .16f, phoneTop + phoneHeight * .9f),
                end = Offset(markerX + phoneWidth * .16f, phoneTop + phoneHeight * .9f),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )

            val arrowBottom = targetY + size.height * .02f
            val arrowTop = phoneTop + phoneHeight * .48f
            drawLine(
                color = Color.White,
                start = Offset(markerX, arrowBottom),
                end = Offset(markerX, arrowTop + size.height * .03f),
                strokeWidth = 8f,
                cap = StrokeCap.Round,
            )
            val arrowHead = Path().apply {
                moveTo(markerX, arrowTop)
                lineTo(markerX - size.height * .035f, arrowTop + size.height * .06f)
                lineTo(markerX + size.height * .035f, arrowTop + size.height * .06f)
                close()
            }
            drawPath(arrowHead, Color.White)
        }
    }
}

@Composable
private fun PositionChecklist(
    checks: List<Boolean>,
    onToggleCheck: (Int) -> Unit,
    modifier: Modifier,
    compact: Boolean,
) {
    val rows = listOf(
        Triple("Altura da orelha", PositionCheckIcon.EAR, checks[0]),
        Triple("Ponto indicado do protocolo", PositionCheckIcon.TARGET, checks[1]),
        Triple("Saída do celular ligada ao PA", PositionCheckIcon.PHONE, checks[2]),
        Triple("Ganhos fixos e sem outros sons", PositionCheckIcon.SILENCE, checks[3]),
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xC30C161B))
            .border(1.dp, Color(0xFF334239), RoundedCornerShape(14.dp)),
    ) {
        rows.forEachIndexed { index, row ->
            PositionChecklistRow(
                label = row.first,
                icon = row.second,
                checked = row.third,
                onClick = { onToggleCheck(index) },
                modifier = Modifier.weight(1f),
                compact = compact,
            )
        }
    }
}

@Composable
private fun PositionChecklistRow(
    label: String,
    icon: PositionCheckIcon,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    compact: Boolean,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .border(.5.dp, CardBorder.copy(alpha = .9f))
            .clickable(role = Role.Checkbox, onClickLabel = label, onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PositionChecklistGlyph(icon = icon, checked = checked, compact = compact)
        Spacer(Modifier.width(if (compact) 11.dp else 14.dp))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = PrimaryText.copy(alpha = if (checked) .96f else .86f),
            fontSize = if (compact) 15.sp else 17.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        PositionCheckIndicator(checked = checked, compact = compact)
    }
}

@Composable
private fun PositionChecklistGlyph(icon: PositionCheckIcon, checked: Boolean, compact: Boolean) {
    val color = if (checked) Accent else SecondaryText
    Canvas(Modifier.size(if (compact) 30.dp else 34.dp)) {
        val stroke = if (compact) 2.1f else 2.4f
        drawCircle(color.copy(alpha = .95f), size.minDimension * .44f, center, style = Stroke(stroke))
        when (icon) {
            PositionCheckIcon.EAR -> {
                val ear = Path().apply {
                    moveTo(size.width * .58f, size.height * .28f)
                    cubicTo(size.width * .33f, size.height * .18f, size.width * .27f, size.height * .55f, size.width * .43f, size.height * .61f)
                    cubicTo(size.width * .58f, size.height * .66f, size.width * .43f, size.height * .81f, size.width * .35f, size.height * .7f)
                }
                drawPath(ear, color, style = Stroke(stroke, cap = StrokeCap.Round))
                drawCircle(color, size.width * .055f, Offset(size.width * .52f, size.height * .45f), style = Stroke(stroke))
            }
            PositionCheckIcon.TARGET -> {
                drawCircle(color, size.width * .16f, center, style = Stroke(stroke))
                drawLine(color, Offset(center.x, size.height * .17f), Offset(center.x, size.height * .34f), stroke, StrokeCap.Round)
                drawLine(color, Offset(center.x, size.height * .66f), Offset(center.x, size.height * .83f), stroke, StrokeCap.Round)
                drawLine(color, Offset(size.width * .17f, center.y), Offset(size.width * .34f, center.y), stroke, StrokeCap.Round)
                drawLine(color, Offset(size.width * .66f, center.y), Offset(size.width * .83f, center.y), stroke, StrokeCap.Round)
            }
            PositionCheckIcon.PHONE -> {
                drawRoundRect(
                    color,
                    Offset(size.width * .36f, size.height * .22f),
                    Size(size.width * .3f, size.height * .56f),
                    CornerRadius(size.width * .045f),
                    style = Stroke(stroke),
                )
                drawCircle(color, size.width * .025f, Offset(center.x, size.height * .7f))
            }
            PositionCheckIcon.SILENCE -> {
                val speaker = Path().apply {
                    moveTo(size.width * .25f, size.height * .45f)
                    lineTo(size.width * .4f, size.height * .45f)
                    lineTo(size.width * .55f, size.height * .32f)
                    lineTo(size.width * .55f, size.height * .68f)
                    lineTo(size.width * .4f, size.height * .55f)
                    lineTo(size.width * .25f, size.height * .55f)
                    close()
                }
                drawPath(speaker, color, style = Stroke(stroke, join = StrokeJoin.Round))
                drawLine(color, Offset(size.width * .27f, size.height * .28f), Offset(size.width * .73f, size.height * .72f), stroke, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun PositionCheckIndicator(checked: Boolean, compact: Boolean) {
    Canvas(Modifier.size(if (compact) 28.dp else 31.dp)) {
        if (!checked) drawCircle(SecondaryText.copy(alpha = .2f), size.minDimension * .46f, center)
        val color = if (checked) Accent else PrimaryText.copy(alpha = .78f)
        val check = Path().apply {
            moveTo(size.width * .22f, size.height * .52f)
            lineTo(size.width * .42f, size.height * .7f)
            lineTo(size.width * .78f, size.height * .31f)
        }
        drawPath(check, color, style = Stroke(if (compact) 3f else 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun NextMeasurementPointButton(finalPoint: Boolean, enabled: Boolean, onClick: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 54.dp else 62.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Brush.horizontalGradient(if (enabled) listOf(Color(0xFF58B61B), Color(0xFF7BC929), Color(0xFF58B11A)) else listOf(Color(0xFF28322C), Color(0xFF303A33))))
            .border(1.dp, Color(0xFF9AE846), RoundedCornerShape(13.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (finalPoint) "✓" else "→",
            color = if (enabled) Color.White else SecondaryText,
            fontSize = if (compact) 25.sp else 29.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = if (finalPoint) "Concluir Cobertura" else "Próximo Ponto",
            color = if (enabled) Color.White else SecondaryText,
            fontSize = if (compact) 18.sp else 21.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun MeasurementInProgressScreen(onCancel: () -> Unit, saving: Boolean, onComplete: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    val generatorState by runtime.generatorState.collectAsStateWithLifecycle()
    val captureStartState by runtime.captureStartState.collectAsStateWithLifecycle()
    val runtimeMessage by runtime.message.collectAsStateWithLifecycle()
    val frame = (analyzerState as? AudioAnalyzerState.Running)?.frame
    val signalRunning = (generatorState as? SignalGeneratorState.Running)?.config?.let {
        it.signal == TestSignal.PinkNoise && it.coverageCoded &&
            abs(it.levelDbFs - CoverageMapCalculator.REQUIRED_SIGNAL_LEVEL_DBFS.toFloat()) < .1f
    } == true
    var elapsedSeconds by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect((analyzerState as? AudioAnalyzerState.Running)?.sessionId) {
        if (analyzerState is AudioAnalyzerState.Running && !signalRunning) {
            delay(2_000)
            runtime.beginCoverageStimulus()
        }
    }

    LaunchedEffect(analyzerState, signalRunning) {
        while (analyzerState is AudioAnalyzerState.Running && signalRunning) {
            delay(1000)
            elapsedSeconds += 1
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0D1A22), AppBackground),
                    center = Offset(540f, 660f),
                    radius = 1350f,
                ),
            )
            .border(1.dp, Color(0xFF465159), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            MeasurementHeader(onBack = onCancel, compact = landscape)
            val failureMessage = when {
                analyzerState is AudioAnalyzerState.Failed -> (analyzerState as AudioAnalyzerState.Failed).failure.userMessage
                generatorState is SignalGeneratorState.Failed -> (generatorState as SignalGeneratorState.Failed).failure.userMessage
                captureStartState is CaptureStartState.Error -> (captureStartState as CaptureStartState.Error).reason
                else -> runtimeMessage
            }
            failureMessage?.let {
                Text(it, color = Color(0xFFFFB143), fontSize = if (landscape) 11.sp else 13.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
            if (landscape) {
                MeasurementLandscapeContent(
                    elapsedSeconds = elapsedSeconds,
                    spectrum = frame?.spectrum.orEmpty(),
                    inputLevelDbfs = frame?.rmsDbFs?.takeIf { signalRunning },
                    saving = saving,
                    onCancel = onCancel,
                    onComplete = onComplete,
                )
            } else {
                MeasurementPortraitContent(
                    elapsedSeconds = elapsedSeconds,
                    spectrum = frame?.spectrum.orEmpty(),
                    inputLevelDbfs = frame?.rmsDbFs?.takeIf { signalRunning },
                    saving = saving,
                    onCancel = onCancel,
                    onComplete = onComplete,
                )
            }
        }
    }
}

@Composable
private fun MeasurementHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 45.dp else 58.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "MEDIÇÃO EM ANDAMENTO",
            modifier = Modifier.align(Alignment.Center),
            color = PrimaryText,
            fontSize = if (compact) 20.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ColumnScope.MeasurementPortraitContent(
    elapsedSeconds: Int,
    spectrum: List<LogSpectrumBand>,
    inputLevelDbfs: Float?,
    saving: Boolean,
    onCancel: () -> Unit,
    onComplete: () -> Unit,
) {
    Spacer(Modifier.height(11.dp))
    MeasurementStatusRow(
        elapsedSeconds = elapsedSeconds,
        canComplete = !saving && elapsedSeconds >= 8 && inputLevelDbfs != null && inputLevelDbfs > -90f,
        saving = saving,
        onComplete = onComplete,
        compact = false,
    )
    Spacer(Modifier.height(10.dp))
    LiveSpectrumChart(
        spectrum = spectrum,
        compact = false,
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
    )
    Spacer(Modifier.height(15.dp))
    InputLevelCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp),
        compact = false,
        inputLevelDbfs = inputLevelDbfs,
    )
    Spacer(Modifier.height(16.dp))
    CancelMeasurementButton(onClick = onCancel, compact = false)
}

@Composable
private fun MeasurementLandscapeContent(
    elapsedSeconds: Int,
    spectrum: List<LogSpectrumBand>,
    inputLevelDbfs: Float?,
    saving: Boolean,
    onCancel: () -> Unit,
    onComplete: () -> Unit,
) {
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        LiveSpectrumChart(
            spectrum = spectrum,
            compact = true,
            modifier = Modifier
                .weight(.64f)
                .fillMaxHeight(),
        )
        Column(
            modifier = Modifier
                .weight(.36f)
                .fillMaxHeight(),
        ) {
            MeasurementStatusRow(
                elapsedSeconds = elapsedSeconds,
                canComplete = !saving && elapsedSeconds >= 8 && inputLevelDbfs != null && inputLevelDbfs > -90f,
                saving = saving,
                onComplete = onComplete,
                compact = true,
            )
            Spacer(Modifier.height(14.dp))
            InputLevelCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                compact = true,
                inputLevelDbfs = inputLevelDbfs,
            )
            Spacer(Modifier.height(14.dp))
            CancelMeasurementButton(onClick = onCancel, compact = true)
        }
    }
}

@Composable
private fun MeasurementStatusRow(elapsedSeconds: Int, canComplete: Boolean, saving: Boolean, onComplete: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .height(if (compact) 44.dp else 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x1FFF3F87))
                .border(1.dp, Color(0xFF9D2F59), RoundedCornerShape(12.dp))
                .padding(horizontal = if (compact) 13.dp else 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 20.dp else 23.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFFF4E79)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(if (compact) 6.dp else 7.dp)
                        .background(Color(0xFF4A1025), CircleShape),
                )
            }
            Spacer(Modifier.width(9.dp))
            Text(
                text = "Ao vivo",
                color = Color(0xFFFF5A96),
                fontSize = if (compact) 16.sp else 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.weight(1f))
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    enabled = canComplete,
                    role = Role.Button,
                    onClickLabel = "Concluir medição",
                    onClick = onComplete,
                )
                .padding(horizontal = 6.dp),
            horizontalAlignment = Alignment.End,
        ) {
            val minutes = elapsedSeconds / 60
            val seconds = elapsedSeconds % 60
            Text(
                text = "%02d:%02d".format(minutes, seconds),
                color = if (canComplete) PrimaryText else SecondaryText,
                fontSize = if (compact) 24.sp else 27.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = when {
                    saving -> "Salvando…"
                    canComplete -> "Toque para concluir"
                    else -> "Capturando…"
                },
                color = SecondaryText,
                fontSize = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun LiveSpectrumChart(spectrum: List<LogSpectrumBand>, compact: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .background(Color(0xA9071117))
            .padding(if (compact) 5.dp else 7.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = density
            val left = if (compact) 42f * d else 39f * d
            val right = size.width - 7f * d
            val top = if (compact) 18f * d else 21f * d
            val bottom = size.height - if (compact) 34f * d else 38f * d
            val plotWidth = right - left
            val plotHeight = bottom - top
            fun dbY(db: Float): Float = top + ((12f - db) / 30f) * plotHeight
            fun frequencyX(hz: Float): Float {
                val normalized = ln((hz / 20f).toDouble()) / ln(1000.0)
                return left + plotWidth * normalized.toFloat()
            }

            drawRoundRect(
                color = Color(0xFF071116),
                topLeft = Offset(left, top),
                size = Size(plotWidth, plotHeight),
                cornerRadius = CornerRadius(8f * d),
            )
            drawRoundRect(
                color = Color(0xFF35424B),
                topLeft = Offset(left, top),
                size = Size(plotWidth, plotHeight),
                cornerRadius = CornerRadius(8f * d),
                style = Stroke(1f * d),
            )

            val yTicks = listOf(12f, 6f, 0f, -6f, -12f, -18f)
            yTicks.forEach { db ->
                val y = dbY(db)
                drawLine(Color(0xFF29353D), Offset(left, y), Offset(right, y), 1f * d)
            }
            val xTicks = listOf(20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f, 20000f)
            val minorTicks = listOf(
                30f, 40f, 60f, 70f, 80f, 90f, 150f, 300f, 400f, 600f, 700f,
                800f, 900f, 1500f, 3000f, 4000f, 6000f, 7000f, 8000f, 9000f, 15000f,
            )
            minorTicks.forEach { hz ->
                val x = frequencyX(hz)
                drawLine(Color(0xFF1B2931), Offset(x, top), Offset(x, bottom), .75f * d)
            }
            xTicks.forEach { hz ->
                val x = frequencyX(hz)
                drawLine(Color(0xFF27353D), Offset(x, top), Offset(x, bottom), 1f * d)
            }

            val visibleSpectrum = spectrum.filter { it.centerFrequencyHz in 20f..20_000f }
            val slotWidth = plotWidth / visibleSpectrum.size.coerceAtLeast(1)
            val barWidth = slotWidth * .72f
            visibleSpectrum.forEachIndexed { index, band ->
                val value = band.levelDbFs.coerceIn(-60f, 0f) / 60f * 18f
                val x = left + slotWidth * index + (slotWidth - barWidth) / 2f
                val y = dbY(value)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFF4C9B), Color(0xFFB6266B), Color(0x663C1230)),
                        startY = y,
                        endY = bottom,
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, bottom - y),
                    cornerRadius = CornerRadius(barWidth * .25f),
                )
                drawLine(
                    Color(0xFFFF87BA),
                    Offset(x + barWidth * .25f, y + 1.5f * d),
                    Offset(x + barWidth * .75f, y + 1.5f * d),
                    1.2f * d,
                    StrokeCap.Round,
                )
            }

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = PrimaryText.copy(alpha = .9f).toArgb()
                textSize = (if (compact) 9.5f else 10.5f) * d
            }
            yTicks.forEach { db ->
                paint.textAlign = android.graphics.Paint.Align.RIGHT
                val label = if (db > 0) "+${db.toInt()}" else db.toInt().toString()
                nativeCanvas.drawText(label, left - 6f * d, dbY(db) + 4f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.CENTER
            xTicks.forEach { hz ->
                val label = when (hz) {
                    1000f -> "1k"
                    2000f -> "2k"
                    5000f -> "5k"
                    10000f -> "10k"
                    20000f -> "20k"
                    else -> hz.toInt().toString()
                }
                nativeCanvas.drawText(label, frequencyX(hz), bottom + 18f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.LEFT
            nativeCanvas.drawText("dB", 2f * d, top - 7f * d, paint)
            paint.textAlign = android.graphics.Paint.Align.RIGHT
            nativeCanvas.drawText("Hz", right, bottom + 32f * d, paint)
        }
    }
}

@Composable
private fun InputLevelCard(modifier: Modifier, compact: Boolean, inputLevelDbfs: Float?) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 14.dp else 16.dp))
            .background(Color(0xC10B141A))
            .border(1.dp, Color(0xFF2F3B43), RoundedCornerShape(if (compact) 14.dp else 16.dp))
            .padding(horizontal = if (compact) 14.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Nível de Entrada",
                modifier = Modifier.weight(1f),
                color = PrimaryText,
                fontSize = if (compact) 16.sp else 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = inputLevelDbfs?.let { "%.1f dBFS".format(it) } ?: "— dBFS",
                color = Color(0xFFE14F91),
                fontSize = if (compact) 20.sp else 23.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(if (compact) 13.dp else 17.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 20.dp else 23.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            repeat(22) { index ->
                val normalized = (((inputLevelDbfs ?: -60f) + 60f) / 60f).coerceIn(0f, 1f)
                val active = index < (normalized * 22f).roundToInt()
                val color = when {
                    !active -> Color(0xFF303941)
                    index < 8 -> Color(0xFF169222)
                    index < 14 -> Color(0xFFE0C922)
                    else -> Color(0xFFF39A20)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(color),
                )
            }
        }
        Spacer(Modifier.height(if (compact) 7.dp else 9.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("-60", "-48", "-36", "-24", "-12", "0", "dBFS").forEachIndexed { index, label ->
                Text(
                    text = label,
                    modifier = if (index == 6) Modifier else Modifier.weight(1f),
                    color = SecondaryText,
                    fontSize = if (compact) 10.sp else 11.sp,
                    textAlign = if (index == 6) TextAlign.End else TextAlign.Start,
                )
            }
        }
    }
}

@Composable
private fun CancelMeasurementButton(onClick: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 56.dp else 68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xD20D151A))
            .border(1.dp, Color(0xFF334048), RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(if (compact) 19.dp else 22.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFFD64D8A)),
        )
        Spacer(Modifier.width(13.dp))
        Text(
            text = "Cancelar",
            color = Color(0xFFE05A97),
            fontSize = if (compact) 20.sp else 22.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun MeasurementPointsSummaryScreen(onBack: () -> Unit, onViewResults: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val completedIndices = runtimeState.measurements.map { it.position.index - 1 }.toSet()
    var selectedPoint by remember { mutableIntStateOf(1) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0C1B20), AppBackground),
                    center = Offset(530f, 620f),
                    radius = 1320f,
                ),
            )
            .border(1.dp, Accent.copy(alpha = .72f), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            MeasurementPointsHeader(onBack = onBack, compact = landscape)
            if (landscape) {
                MeasurementPointsLandscapeContent(
                    selectedPoint = selectedPoint,
                    completedIndices = completedIndices,
                    onSelectPoint = { selectedPoint = it },
                    onViewResults = onViewResults,
                )
            } else {
                MeasurementPointsPortraitContent(
                    selectedPoint = selectedPoint,
                    completedIndices = completedIndices,
                    onSelectPoint = { selectedPoint = it },
                    onViewResults = onViewResults,
                )
            }
        }
    }
}

@Composable
private fun MeasurementPointsHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 46.dp else 58.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "PONTOS DE MEDIÇÃO",
            modifier = Modifier.align(Alignment.Center),
            color = PrimaryText,
            fontSize = if (compact) 21.sp else 23.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ColumnScope.MeasurementPointsPortraitContent(
    selectedPoint: Int,
    completedIndices: Set<Int>,
    onSelectPoint: (Int) -> Unit,
    onViewResults: () -> Unit,
) {
    Spacer(Modifier.height(20.dp))
    MeasurementPointsList(
        points = measurementPoints,
        startIndex = 0,
        selectedPoint = selectedPoint,
        completedIndices = completedIndices,
        onSelectPoint = onSelectPoint,
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        compact = false,
    )
    Spacer(Modifier.height(17.dp))
    ViewMeasurementResultsButton(onClick = onViewResults, compact = false)
}

@Composable
private fun MeasurementPointsLandscapeContent(
    selectedPoint: Int,
    completedIndices: Set<Int>,
    onSelectPoint: (Int) -> Unit,
    onViewResults: () -> Unit,
) {
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(.7f)
                .fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MeasurementPointsList(
                points = measurementPoints.take(4),
                startIndex = 0,
                selectedPoint = selectedPoint,
                completedIndices = completedIndices,
                onSelectPoint = onSelectPoint,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                compact = true,
            )
            MeasurementPointsList(
                points = measurementPoints.drop(4),
                startIndex = 4,
                selectedPoint = selectedPoint,
                completedIndices = completedIndices,
                onSelectPoint = onSelectPoint,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                compact = true,
            )
        }
        Column(
            modifier = Modifier
                .weight(.3f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SummaryChartGlyph(compact = false)
            Spacer(Modifier.height(15.dp))
            Text(
                text = "${completedIndices.size} de 7 pontos\nmedidos com sucesso",
                color = PrimaryText,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(22.dp))
            ViewMeasurementResultsButton(onClick = onViewResults, compact = true)
        }
    }
}

@Composable
private fun MeasurementPointsList(
    points: List<MeasurementPoint>,
    startIndex: Int,
    selectedPoint: Int,
    completedIndices: Set<Int>,
    onSelectPoint: (Int) -> Unit,
    modifier: Modifier,
    compact: Boolean,
) {
    BoxWithConstraints(modifier = modifier) {
        val spacing = if (compact) 8.dp else 9.dp
        val rowHeight = (maxHeight - spacing * (points.size - 1)) / points.size
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            points.forEachIndexed { localIndex, point ->
                val pointIndex = startIndex + localIndex
                MeasurementPointSummaryRow(
                    pointNumber = pointIndex + 1,
                    pointName = point.name,
                    selected = pointIndex == selectedPoint,
                    reference = pointIndex == 0,
                    completed = pointIndex in completedIndices,
                    onClick = { onSelectPoint(pointIndex) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight),
                    compact = compact,
                )
            }
        }
    }
}

@Composable
private fun MeasurementPointSummaryRow(
    pointNumber: Int,
    pointName: String,
    selected: Boolean,
    reference: Boolean,
    completed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    compact: Boolean,
) {
    val ringColor = when {
        reference -> Accent
        selected -> Color(0xFF39C8FF)
        else -> SecondaryText.copy(alpha = .88f)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0B171C), Color(0xFF0D1A20), Color(0xFF091318)),
                ),
            )
            .border(1.dp, Color(0xFF26363D), RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .clickable(role = Role.Button, onClickLabel = "Selecionar ponto $pointNumber", onClick = onClick)
            .padding(horizontal = if (compact) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 39.dp else 45.dp)
                .border(if (selected || reference) 1.8.dp else 1.3.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = pointNumber.toString(),
                color = ringColor,
                fontSize = if (compact) 18.sp else 21.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.width(if (compact) 14.dp else 18.dp))
        Text(
            text = pointName,
            modifier = Modifier.weight(1f),
            color = PrimaryText,
            fontSize = if (compact) 16.sp else 19.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        if (completed) SummaryCompletedCheck(compact = compact)
    }
}

@Composable
private fun SummaryCompletedCheck(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 34.dp else 39.dp)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF8BDA31), Color(0xFF4BAA18)),
                center = Offset(size.width * .35f, size.height * .3f),
                radius = size.minDimension * .72f,
            ),
            radius = size.minDimension / 2f,
            center = center,
        )
        val check = Path().apply {
            moveTo(size.width * .25f, size.height * .51f)
            lineTo(size.width * .43f, size.height * .68f)
            lineTo(size.width * .76f, size.height * .32f)
        }
        drawPath(check, Color.White, style = Stroke(if (compact) 3.1f else 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun ViewMeasurementResultsButton(onClick: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 58.dp else 68.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF59B41B), Color(0xFF79C52B), Color(0xFF58AE1B)),
                ),
            )
            .border(1.dp, Color(0xFF9CE74B), RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SummaryChartGlyph(compact = true)
        Spacer(Modifier.width(if (compact) 11.dp else 16.dp))
        Text(
            text = "Ver Resultados",
            color = Color.White,
            fontSize = if (compact) 18.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SummaryChartGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 28.dp else 42.dp)) {
        val stroke = if (compact) 2.2f else 2.8f
        drawRect(
            color = Color.White,
            topLeft = Offset(size.width * .12f, size.height * .57f),
            size = Size(size.width * .18f, size.height * .31f),
            style = Stroke(stroke),
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(size.width * .41f, size.height * .23f),
            size = Size(size.width * .18f, size.height * .65f),
            style = Stroke(stroke),
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(size.width * .7f, size.height * .45f),
            size = Size(size.width * .18f, size.height * .43f),
        )
    }
}

private val comparisonColors = listOf(
    Color(0xFFFF2E2E),
    Color(0xFFFF6A14),
    Color(0xFFFFD21A),
    Color(0xFF70B92B),
    Color(0xFF23D0E8),
    Color(0xFF3479F6),
    Color(0xFF8C46E8),
)

@Composable
private fun MeasurementComparisonScreen(onBack: () -> Unit, onViewAverage: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val series = runtimeState.measurements.sortedBy { it.position.index }.map { measurement ->
        val mean = measurement.spectrum.map { it.levelDb }.average().takeIf(Double::isFinite) ?: 0.0
        measurement.spectrum.map { it.copy(levelDb = it.levelDb - mean) }
    }
    val statistics = comparisonStatistics(series.flatten())
    var visibleSeries by remember { mutableStateOf(List(7) { true }) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0C1B22), AppBackground),
                    center = Offset(540f, 650f),
                    radius = 1380f,
                ),
            )
            .border(1.dp, Color(0xFF465159), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            MeasurementComparisonHeader(onBack = onBack, compact = landscape)
            if (landscape) {
                MeasurementComparisonLandscapeContent(
                    visibleSeries = visibleSeries,
                    series = series,
                    statistics = statistics,
                    onToggleSeries = { index ->
                        visibleSeries = visibleSeries.mapIndexed { i, visible -> if (i == index) !visible else visible }
                    },
                    onViewAverage = onViewAverage,
                )
            } else {
                MeasurementComparisonPortraitContent(
                    visibleSeries = visibleSeries,
                    series = series,
                    statistics = statistics,
                    onToggleSeries = { index ->
                        visibleSeries = visibleSeries.mapIndexed { i, visible -> if (i == index) !visible else visible }
                    },
                    onViewAverage = onViewAverage,
                )
            }
        }
    }
}

@Composable
private fun MeasurementComparisonHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 45.dp else 58.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "COMPARAÇÃO DOS 7 PONTOS",
            modifier = Modifier.align(Alignment.Center),
            color = PrimaryText,
            fontSize = if (compact) 18.sp else 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ColumnScope.MeasurementComparisonPortraitContent(
    visibleSeries: List<Boolean>,
    series: List<List<com.churchsoundai.app.runtime.SpectrumBin>>,
    statistics: ComparisonStatistics,
    onToggleSeries: (Int) -> Unit,
    onViewAverage: () -> Unit,
) {
    Spacer(Modifier.height(10.dp))
    ComparisonLegend(
        visibleSeries = visibleSeries,
        onToggleSeries = onToggleSeries,
        compact = false,
    )
    Spacer(Modifier.height(8.dp))
    MeasurementComparisonChart(
        visibleSeries = visibleSeries,
        series = series,
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        compact = false,
    )
    Spacer(Modifier.height(14.dp))
    ComparisonStatsCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(144.dp),
        compact = false,
        statistics = statistics,
    )
    Spacer(Modifier.height(14.dp))
    ViewAverageButton(onClick = onViewAverage, compact = false)
}

@Composable
private fun MeasurementComparisonLandscapeContent(
    visibleSeries: List<Boolean>,
    series: List<List<com.churchsoundai.app.runtime.SpectrumBin>>,
    statistics: ComparisonStatistics,
    onToggleSeries: (Int) -> Unit,
    onViewAverage: () -> Unit,
) {
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(.68f)
                .fillMaxHeight(),
        ) {
            ComparisonLegend(
                visibleSeries = visibleSeries,
                onToggleSeries = onToggleSeries,
                compact = true,
            )
            Spacer(Modifier.height(5.dp))
            MeasurementComparisonChart(
                visibleSeries = visibleSeries,
                series = series,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                compact = true,
            )
        }
        Column(
            modifier = Modifier
                .weight(.32f)
                .fillMaxHeight(),
        ) {
            ComparisonStatsCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                compact = true,
                statistics = statistics,
            )
            Spacer(Modifier.height(12.dp))
            ViewAverageButton(onClick = onViewAverage, compact = true)
        }
    }
}

@Composable
private fun ComparisonLegend(
    visibleSeries: List<Boolean>,
    onToggleSeries: (Int) -> Unit,
    compact: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 36.dp else 42.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        comparisonColors.forEachIndexed { index, color ->
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(
                        role = Role.Checkbox,
                        onClickLabel = "Exibir ponto ${index + 1}",
                        onClick = { onToggleSeries(index) },
                    )
                    .padding(horizontal = if (compact) 3.dp else 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 18.dp else 20.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (visibleSeries[index]) color else Color.Transparent)
                        .border(1.dp, color, RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (visibleSeries[index]) LegendCheckGlyph(compact = compact)
                }
                Spacer(Modifier.width(if (compact) 4.dp else 5.dp))
                Text(
                    text = (index + 1).toString(),
                    color = PrimaryText.copy(alpha = if (visibleSeries[index]) .94f else .55f),
                    fontSize = if (compact) 13.sp else 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun LegendCheckGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 12.dp else 14.dp)) {
        val check = Path().apply {
            moveTo(size.width * .2f, size.height * .51f)
            lineTo(size.width * .42f, size.height * .72f)
            lineTo(size.width * .82f, size.height * .26f)
        }
        drawPath(check, Color(0xFF071015), style = Stroke(if (compact) 2.2f else 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun MeasurementComparisonChart(
    visibleSeries: List<Boolean>,
    series: List<List<com.churchsoundai.app.runtime.SpectrumBin>>,
    modifier: Modifier,
    compact: Boolean,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .background(Color(0xB0071117))
            .padding(if (compact) 5.dp else 7.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = density
            val left = if (compact) 40f * d else 41f * d
            val right = size.width - 7f * d
            val top = if (compact) 12f * d else 14f * d
            val bottom = size.height - if (compact) 35f * d else 41f * d
            val plotWidth = right - left
            val plotHeight = bottom - top
            fun dbY(db: Float): Float = top + ((15f - db) / 33f) * plotHeight
            fun frequencyX(hz: Float): Float {
                val normalized = ln((hz / 20f).toDouble()) / ln(1000.0)
                return left + plotWidth * normalized.toFloat()
            }

            drawRoundRect(
                color = Color(0xFF071116),
                topLeft = Offset(left, top),
                size = Size(plotWidth, plotHeight),
                cornerRadius = CornerRadius(8f * d),
            )
            drawRoundRect(
                color = Color(0xFF35434B),
                topLeft = Offset(left, top),
                size = Size(plotWidth, plotHeight),
                cornerRadius = CornerRadius(8f * d),
                style = Stroke(1f * d),
            )

            val yTicks = listOf(12f, 6f, 0f, -6f, -12f, -18f)
            yTicks.forEach { db ->
                val y = dbY(db)
                drawLine(
                    color = if (db == 0f) PrimaryText.copy(alpha = .75f) else Color(0xFF29363D),
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = if (db == 0f) 1.1f * d else .8f * d,
                    pathEffect = if (db == 0f) PathEffect.dashPathEffect(floatArrayOf(5f * d, 5f * d)) else null,
                )
            }
            val xTicks = listOf(20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f, 20000f)
            val minorTicks = listOf(
                30f, 40f, 60f, 70f, 80f, 90f, 150f, 300f, 400f, 600f, 700f,
                800f, 900f, 1500f, 3000f, 4000f, 6000f, 7000f, 8000f, 9000f, 15000f,
            )
            minorTicks.forEach { hz ->
                val x = frequencyX(hz)
                drawLine(Color(0xFF1B2930), Offset(x, top), Offset(x, bottom), .65f * d)
            }
            xTicks.forEach { hz ->
                val x = frequencyX(hz)
                drawLine(Color(0xFF28353C), Offset(x, top), Offset(x, bottom), .85f * d)
            }

            comparisonColors.forEachIndexed { seriesIndex, color ->
                val spectrum = series.getOrNull(seriesIndex).orEmpty().filter { it.frequencyHz in 20.0..20_000.0 }
                if (visibleSeries[seriesIndex] && spectrum.size >= 2) {
                    val path = Path()
                    spectrum.forEachIndexed { index, bin ->
                        val x = frequencyX(bin.frequencyHz.toFloat())
                        val y = dbY(bin.levelDb.toFloat().coerceIn(-18f, 12f))
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = color.copy(alpha = .16f),
                        style = Stroke(if (compact) 4f * d else 5f * d, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(if (compact) 1.45f * d else 1.65f * d, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = PrimaryText.copy(alpha = .88f).toArgb()
                textSize = (if (compact) 9.2f else 10.3f) * d
            }
            yTicks.forEach { db ->
                paint.textAlign = android.graphics.Paint.Align.RIGHT
                val label = if (db > 0) "+${db.toInt()}" else db.toInt().toString()
                nativeCanvas.drawText(label, left - 6f * d, dbY(db) + 4f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.CENTER
            xTicks.forEach { hz ->
                val label = when (hz) {
                    1000f -> "1k"
                    2000f -> "2k"
                    5000f -> "5k"
                    10000f -> "10k"
                    20000f -> "20k"
                    else -> hz.toInt().toString()
                }
                nativeCanvas.drawText(label, frequencyX(hz), bottom + 18f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.LEFT
            nativeCanvas.drawText("dB", 2f * d, top + 4f * d, paint)
            paint.textAlign = android.graphics.Paint.Align.CENTER
            nativeCanvas.drawText("Hz", left + plotWidth / 2f, bottom + 34f * d, paint)
        }
    }
}

private data class ComparisonStatistics(
    val averageDb: Double?,
    val maximumDb: Double?,
    val maximumHz: Double?,
    val minimumDb: Double?,
    val minimumHz: Double?,
)

private fun comparisonStatistics(points: List<com.churchsoundai.app.runtime.SpectrumBin>): ComparisonStatistics {
    val valid = points.filter { it.frequencyHz.isFinite() && it.levelDb.isFinite() }
    return ComparisonStatistics(
        averageDb = valid.map { it.levelDb }.average().takeIf { valid.isNotEmpty() },
        maximumDb = valid.maxByOrNull { it.levelDb }?.levelDb,
        maximumHz = valid.maxByOrNull { it.levelDb }?.frequencyHz,
        minimumDb = valid.minByOrNull { it.levelDb }?.levelDb,
        minimumHz = valid.minByOrNull { it.levelDb }?.frequencyHz,
    )
}

private fun formatSignedDb(value: Double?): String = value?.let { "%+.1f dB".format(it) } ?: "—"
private fun formatFrequency(value: Double?): String = value?.let { if (it >= 1_000) "%.1f kHz".format(it / 1_000) else "%.0f Hz".format(it) } ?: "Sem dados"

@Composable
private fun ComparisonStatsCard(modifier: Modifier, compact: Boolean, statistics: ComparisonStatistics) {
    if (compact) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(15.dp))
                .background(Color(0xC00B151A))
                .border(1.dp, Color(0xFF344149), RoundedCornerShape(15.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            ComparisonCompactStat("MÉDIA GERAL", formatSignedDb(statistics.averageDb), "20 Hz – 20 kHz", Accent, Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(1.dp).background(CardBorder))
            ComparisonCompactStat("MÁXIMO", formatSignedDb(statistics.maximumDb), formatFrequency(statistics.maximumHz), Accent, Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(1.dp).background(CardBorder))
            ComparisonCompactStat("MÍNIMO", formatSignedDb(statistics.minimumDb), formatFrequency(statistics.minimumHz), Color(0xFFFF3B37), Modifier.weight(1f))
        }
    } else {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xC00B151A))
                .border(1.dp, Color(0xFF344149), RoundedCornerShape(16.dp))
                .padding(vertical = 16.dp),
        ) {
            ComparisonStat("MÉDIA GERAL", formatSignedDb(statistics.averageDb), "20 Hz – 20 kHz", Accent, Modifier.weight(1f))
            Box(Modifier.width(1.dp).fillMaxHeight().background(CardBorder))
            ComparisonStat("MÁXIMO", formatSignedDb(statistics.maximumDb), formatFrequency(statistics.maximumHz), Accent, Modifier.weight(1f))
            Box(Modifier.width(1.dp).fillMaxHeight().background(CardBorder))
            ComparisonStat("MÍNIMO", formatSignedDb(statistics.minimumDb), formatFrequency(statistics.minimumHz), Color(0xFFFF3B37), Modifier.weight(1f))
        }
    }
}

@Composable
private fun ComparisonStat(
    label: String,
    value: String,
    note: String,
    valueColor: Color,
    modifier: Modifier,
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = SecondaryText, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
        Text(value, color = valueColor, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(note, color = SecondaryText, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ComparisonCompactStat(
    label: String,
    value: String,
    note: String,
    valueColor: Color,
    modifier: Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = SecondaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            Text(note, color = SecondaryText, fontSize = 10.sp)
        }
        Text(value, color = valueColor, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ViewAverageButton(onClick: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 56.dp else 66.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF5AAC1C), Color(0xFF79BD2D), Color(0xFF58A91B)),
                ),
            )
            .border(1.dp, Color(0xFF93DC46), RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SummaryChartGlyph(compact = true)
        Spacer(Modifier.width(14.dp))
        Text(
            text = "Ver Média",
            color = Color.White,
            fontSize = if (compact) 18.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ChurchAverageResponseScreen(onBack: () -> Unit, onAnalyze: () -> Unit) {
    val runtimeState by LocalSoundRuntime.current.runtimeState.collectAsStateWithLifecycle()
    val response = remember(runtimeState.measurements) {
        normalizedResponse(averageSpectrum(runtimeState.measurements))
    }
    val uniformity = remember(runtimeState.measurements) { uniformityScore(runtimeState.measurements) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0B1B22), AppBackground),
                    center = Offset(540f, 650f),
                    radius = 1380f,
                ),
            )
            .border(1.dp, Color(0xFF465159), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            ChurchAverageResponseHeader(onBack = onBack, compact = landscape)
            if (landscape) {
                ChurchAverageLandscapeContent(response, uniformity, onAnalyze)
            } else {
                ChurchAveragePortraitContent(response, uniformity, onAnalyze)
            }
        }
    }
}

@Composable
private fun ChurchAverageResponseHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 45.dp else 58.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "RESPOSTA MÉDIA DA IGREJA",
            modifier = Modifier.align(Alignment.Center),
            color = PrimaryText,
            fontSize = if (compact) 18.sp else 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ColumnScope.ChurchAveragePortraitContent(response: List<SpectrumBin>, uniformity: Int?, onAnalyze: () -> Unit) {
    Spacer(Modifier.height(13.dp))
    AverageResponseChart(
        response = response,
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        compact = false,
    )
    Spacer(Modifier.height(16.dp))
    UniformityCard(
        score = uniformity,
        modifier = Modifier
            .fillMaxWidth()
            .height(142.dp),
        compact = false,
    )
    Spacer(Modifier.height(16.dp))
    AnalyzeAverageButton(onClick = onAnalyze, compact = false)
}

@Composable
private fun ChurchAverageLandscapeContent(response: List<SpectrumBin>, uniformity: Int?, onAnalyze: () -> Unit) {
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AverageResponseChart(
            response = response,
            modifier = Modifier
                .weight(.69f)
                .fillMaxHeight(),
            compact = true,
        )
        Column(
            modifier = Modifier
                .weight(.31f)
                .fillMaxHeight(),
        ) {
            UniformityCard(
                score = uniformity,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                compact = true,
            )
            Spacer(Modifier.height(14.dp))
            AnalyzeAverageButton(onClick = onAnalyze, compact = true)
        }
    }
}

@Composable
private fun AverageResponseChart(response: List<SpectrumBin>, modifier: Modifier, compact: Boolean) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 15.dp else 17.dp))
            .background(Color(0xB2071117))
            .border(1.dp, Color(0xFF344149), RoundedCornerShape(if (compact) 15.dp else 17.dp))
            .padding(if (compact) 5.dp else 7.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = density
            val left = if (compact) 42f * d else 42f * d
            val right = size.width - 7f * d
            val top = if (compact) 43f * d else 48f * d
            val bottom = size.height - if (compact) 35f * d else 41f * d
            val plotWidth = right - left
            val plotHeight = bottom - top
            fun dbY(db: Float): Float = top + ((12f - db) / 30f) * plotHeight
            fun frequencyX(hz: Float): Float {
                val normalized = ln((hz / 20f).toDouble()) / ln(1000.0)
                return left + plotWidth * normalized.toFloat()
            }

            drawRect(Color(0xFF071116), Offset(left, top), Size(plotWidth, plotHeight))
            drawRect(Color(0xFF3A464D), Offset(left, top), Size(plotWidth, plotHeight), style = Stroke(1f * d))

            val yTicks = listOf(12f, 6f, 0f, -6f, -12f, -18f)
            yTicks.forEach { db ->
                val y = dbY(db)
                drawLine(Color(0xFF2A373E), Offset(left, y), Offset(right, y), .8f * d)
            }
            val xTicks = listOf(20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f, 20000f)
            val minorTicks = listOf(
                30f, 40f, 60f, 70f, 80f, 90f, 150f, 300f, 400f, 600f, 700f,
                800f, 900f, 1500f, 3000f, 4000f, 6000f, 7000f, 8000f, 9000f, 15000f,
            )
            minorTicks.forEach { hz ->
                drawLine(Color(0xFF1B2930), Offset(frequencyX(hz), top), Offset(frequencyX(hz), bottom), .65f * d)
            }
            xTicks.forEach { hz ->
                drawLine(Color(0xFF2A373E), Offset(frequencyX(hz), top), Offset(frequencyX(hz), bottom), .85f * d)
            }

            val activePath = Path()
            val targetPath = Path().apply {
                moveTo(left, dbY(0f))
                lineTo(right, dbY(0f))
            }
            val areaPath = Path().apply { moveTo(left, bottom) }
            val chartPoints = response.filter { it.frequencyHz in 20.0..20_000.0 }
            chartPoints.forEachIndexed { index, bin ->
                val x = frequencyX(bin.frequencyHz.toFloat())
                val activeY = dbY(bin.levelDb.toFloat().coerceIn(-18f, 12f))
                if (index == 0) {
                    activePath.moveTo(x, activeY)
                    areaPath.lineTo(x, activeY)
                } else {
                    activePath.lineTo(x, activeY)
                    areaPath.lineTo(x, activeY)
                }
            }
            if (chartPoints.size >= 2) {
                areaPath.lineTo(chartPoints.last().let { frequencyX(it.frequencyHz.toFloat()) }, bottom)
                areaPath.close()
                drawPath(areaPath, Brush.verticalGradient(listOf(Color(0x332FC9FF), Color.Transparent), startY = top, endY = bottom))
                drawPath(activePath, Color(0xFF5BD4FF).copy(alpha = .18f), style = Stroke(if (compact) 5f * d else 6f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(activePath, Color(0xFF5BD4FF), style = Stroke(if (compact) 2f * d else 2.2f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawPath(
                targetPath,
                Color(0xFF77B8EB),
                style = Stroke(
                    width = if (compact) 1.6f * d else 1.8f * d,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * d, 5f * d)),
                ),
            )

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = PrimaryText.copy(alpha = .9f).toArgb()
                textSize = (if (compact) 9.3f else 10.4f) * d
            }
            yTicks.forEach { db ->
                paint.textAlign = android.graphics.Paint.Align.RIGHT
                val label = if (db > 0) "+${db.toInt()}" else db.toInt().toString()
                nativeCanvas.drawText(label, left - 6f * d, dbY(db) + 4f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.CENTER
            xTicks.forEach { hz ->
                val label = when (hz) {
                    1000f -> "1k"
                    2000f -> "2k"
                    5000f -> "5k"
                    10000f -> "10k"
                    20000f -> "20k"
                    else -> hz.toInt().toString()
                }
                nativeCanvas.drawText(label, frequencyX(hz), bottom + 18f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.LEFT
            nativeCanvas.drawText("dB", 3f * d, top - 23f * d, paint)
            paint.textAlign = android.graphics.Paint.Align.CENTER
            nativeCanvas.drawText("Hz", left + plotWidth / 2f, bottom + 34f * d, paint)
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = if (compact) 8.dp else 10.dp, end = if (compact) 9.dp else 11.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
        ) {
            AverageLegendItem(label = "Média medida", color = Color(0xFF5BD4FF), dashed = false, compact = compact)
            AverageLegendItem(label = "Referência 0 dB", color = Color(0xFF77B8EB), dashed = true, compact = compact)
        }
        if (response.isEmpty()) {
            Text("Conclua medições para gerar a resposta média.", Modifier.align(Alignment.Center).padding(28.dp), color = SecondaryText, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun AverageLegendItem(label: String, color: Color, dashed: Boolean, compact: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(width = if (compact) 31.dp else 35.dp, height = 10.dp)) {
            if (dashed) {
                val segment = size.width / 5f
                repeat(3) { index ->
                    val start = segment * index * 2f
                    drawLine(color, Offset(start, center.y), Offset((start + segment).coerceAtMost(size.width), center.y), 3f, StrokeCap.Round)
                }
            } else {
                drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), 3.5f, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(label, color = PrimaryText, fontSize = if (compact) 13.sp else 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun UniformityCard(score: Int?, modifier: Modifier, compact: Boolean) {
    val label = when {
        score == null -> "Sem dados"
        score >= 85 -> "Excelente"
        score >= 70 -> "Boa"
        score >= 50 -> "Regular"
        else -> "Crítica"
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xC00B151A))
            .border(1.dp, Color(0xFF344149), RoundedCornerShape(16.dp))
            .padding(horizontal = if (compact) 15.dp else 17.dp, vertical = if (compact) 15.dp else 17.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Uniformidade Geral",
                modifier = Modifier.weight(1f),
                color = PrimaryText,
                fontSize = if (compact) 17.sp else 19.sp,
                fontWeight = FontWeight.Medium,
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = score?.let { "$it%" } ?: "—",
                    color = Accent,
                    fontSize = if (compact) 33.sp else 38.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = label,
                    color = Accent,
                    fontSize = if (compact) 15.sp else 17.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        Spacer(Modifier.height(if (compact) 17.dp else 19.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color(0xFF253038)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth((score ?: 0).coerceIn(0, 100) / 100f)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF6BC520), Color(0xFF85D72E), Color(0xFF69BE21)),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun AnalyzeAverageButton(onClick: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 57.dp else 67.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF5AAC1C), Color(0xFF79BD2D), Color(0xFF58A91B)),
                ),
            )
            .border(1.dp, Color(0xFF93DC46), RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnalyzeChartGlyph(compact = compact)
        Spacer(Modifier.width(14.dp))
        Text(
            text = "Analisar",
            color = Color.White,
            fontSize = if (compact) 19.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AnalyzeChartGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 28.dp else 32.dp)) {
        val stroke = if (compact) 2f else 2.4f
        val barWidth = size.width * .13f
        listOf(.63f, .43f, .57f).forEachIndexed { index, topFraction ->
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(size.width * (.12f + index * .25f), size.height * topFraction),
                size = Size(barWidth, size.height * (.87f - topFraction)),
                cornerRadius = CornerRadius(barWidth * .25f),
            )
        }
        val line = Path().apply {
            moveTo(size.width * .12f, size.height * .42f)
            lineTo(size.width * .36f, size.height * .24f)
            lineTo(size.width * .58f, size.height * .37f)
            lineTo(size.width * .82f, size.height * .16f)
        }
        drawPath(line, Color.White, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        listOf(
            Offset(size.width * .12f, size.height * .42f),
            Offset(size.width * .36f, size.height * .24f),
            Offset(size.width * .58f, size.height * .37f),
            Offset(size.width * .82f, size.height * .16f),
        ).forEach { drawCircle(Color.White, size.width * .045f, it) }
    }
}

@Composable
private fun SystemDiagnosticScreen(
    onBack: () -> Unit,
    onViewRecommendations: () -> Unit,
    onOpenIntegration: () -> Unit,
    onOpenSubwoofer: () -> Unit,
    onOpenAcousticNulls: () -> Unit,
    onOpenChannelEq: () -> Unit,
) {
    val runtimeState by LocalSoundRuntime.current.runtimeState.collectAsStateWithLifecycle()
    val diagnosticItems = remember(runtimeState.revision) { derivedDiagnosticItems(runtimeState) }
    var selectedItem by remember { mutableIntStateOf(-1) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0B1A1F), AppBackground),
                    center = Offset(520f, 650f),
                    radius = 1380f,
                ),
            )
            .border(1.dp, Accent.copy(alpha = .72f), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            SystemDiagnosticHeader(onBack = onBack, compact = landscape)
            if (landscape) {
                SystemDiagnosticLandscapeContent(
                    diagnosticItems = diagnosticItems,
                    selectedItem = selectedItem,
                    onSelectItem = { index ->
                        selectedItem = index
                        when (index) {
                            1 -> onOpenAcousticNulls()
                            2 -> onOpenSubwoofer()
                            3 -> onOpenIntegration()
                            4 -> onOpenChannelEq()
                        }
                    },
                    onViewRecommendations = onViewRecommendations,
                )
            } else {
                SystemDiagnosticPortraitContent(
                    diagnosticItems = diagnosticItems,
                    selectedItem = selectedItem,
                    onSelectItem = { index ->
                        selectedItem = index
                        when (index) {
                            1 -> onOpenAcousticNulls()
                            2 -> onOpenSubwoofer()
                            3 -> onOpenIntegration()
                            4 -> onOpenChannelEq()
                        }
                    },
                    onViewRecommendations = onViewRecommendations,
                )
            }
        }
    }
}

@Composable
private fun SystemDiagnosticHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 45.dp else 58.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "DIAGNÓSTICO DO SISTEMA",
            modifier = Modifier.align(Alignment.Center),
            color = PrimaryText,
            fontSize = if (compact) 19.sp else 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ColumnScope.SystemDiagnosticPortraitContent(
    diagnosticItems: List<DiagnosticItem>,
    selectedItem: Int,
    onSelectItem: (Int) -> Unit,
    onViewRecommendations: () -> Unit,
) {
    Spacer(Modifier.height(14.dp))
    DiagnosticItemsList(
        diagnosticItems = diagnosticItems,
        selectedItem = selectedItem,
        onSelectItem = onSelectItem,
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        compact = false,
    )
    Spacer(Modifier.height(13.dp))
    DiagnosticInformationCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
        compact = false,
    )
    Spacer(Modifier.height(14.dp))
    ViewRecommendationsButton(onClick = onViewRecommendations, compact = false)
}

@Composable
private fun SystemDiagnosticLandscapeContent(
    diagnosticItems: List<DiagnosticItem>,
    selectedItem: Int,
    onSelectItem: (Int) -> Unit,
    onViewRecommendations: () -> Unit,
) {
    Spacer(Modifier.height(7.dp))
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DiagnosticItemsList(
            diagnosticItems = diagnosticItems,
            selectedItem = selectedItem,
            onSelectItem = onSelectItem,
            modifier = Modifier
                .weight(.65f)
                .fillMaxHeight(),
            compact = true,
        )
        Column(
            modifier = Modifier
                .weight(.35f)
                .fillMaxHeight(),
        ) {
            DiagnosticInformationCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                compact = true,
            )
            Spacer(Modifier.height(13.dp))
            ViewRecommendationsButton(onClick = onViewRecommendations, compact = true)
        }
    }
}

@Composable
private fun DiagnosticItemsList(
    diagnosticItems: List<DiagnosticItem>,
    selectedItem: Int,
    onSelectItem: (Int) -> Unit,
    modifier: Modifier,
    compact: Boolean,
) {
    BoxWithConstraints(modifier = modifier) {
        val spacing = if (compact) 7.dp else 9.dp
        val rowHeight = (maxHeight - spacing * (diagnosticItems.size - 1)) / diagnosticItems.size
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            diagnosticItems.forEachIndexed { index, item ->
                DiagnosticItemCard(
                    item = item,
                    selected = index == selectedItem,
                    onClick = { onSelectItem(index) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight),
                    compact = compact,
                )
            }
        }
    }
}

@Composable
private fun DiagnosticItemCard(
    item: DiagnosticItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    compact: Boolean,
) {
    val accentColor = when (item.severity) {
        DiagnosticSeverity.OK -> Accent
        DiagnosticSeverity.CRITICAL -> Color(0xFFFF3D38)
        DiagnosticSeverity.WARNING -> Color(0xFFFFD425)
    }
    val backgroundColors = when (item.severity) {
        DiagnosticSeverity.OK -> listOf(Color(0xFF122113), Color(0xFF0D1D15), Color(0xFF0B1714))
        DiagnosticSeverity.CRITICAL -> listOf(Color(0xFF25100F), Color(0xFF1C0D0D), Color(0xFF160B0C))
        DiagnosticSeverity.WARNING -> listOf(Color(0xFF211E0C), Color(0xFF19180C), Color(0xFF12150E))
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .background(Brush.horizontalGradient(backgroundColors))
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = accentColor.copy(alpha = if (selected) 1f else .7f),
                shape = RoundedCornerShape(if (compact) 13.dp else 15.dp),
            )
            .clickable(role = Role.Button, onClickLabel = item.title, onClick = onClick)
            .padding(horizontal = if (compact) 13.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DiagnosticStatusGlyph(severity = item.severity, compact = compact)
        Spacer(Modifier.width(if (compact) 13.dp else 16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = item.title,
                color = PrimaryText,
                fontSize = if (compact) 15.sp else 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
            Text(
                text = item.action,
                color = accentColor,
                fontSize = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        DiagnosticChevron(color = accentColor, compact = compact)
    }
}

@Composable
private fun DiagnosticStatusGlyph(severity: DiagnosticSeverity, compact: Boolean) {
    val accentColor = when (severity) {
        DiagnosticSeverity.OK -> Accent
        DiagnosticSeverity.CRITICAL -> Color(0xFFFF3D38)
        DiagnosticSeverity.WARNING -> Color(0xFFFFD425)
    }
    Canvas(Modifier.size(if (compact) 38.dp else 43.dp)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 1f), accentColor.copy(alpha = .72f)),
                center = Offset(size.width * .35f, size.height * .3f),
                radius = size.minDimension * .72f,
            ),
            radius = size.minDimension / 2f,
            center = center,
        )
        when (severity) {
            DiagnosticSeverity.OK -> {
                val check = Path().apply {
                    moveTo(size.width * .25f, size.height * .51f)
                    lineTo(size.width * .43f, size.height * .68f)
                    lineTo(size.width * .76f, size.height * .32f)
                }
                drawPath(check, Color(0xFF10200D), style = Stroke(if (compact) 3.1f else 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            DiagnosticSeverity.CRITICAL -> {
                drawLine(Color(0xFF2A0B0B), Offset(size.width * .3f, size.height * .3f), Offset(size.width * .7f, size.height * .7f), if (compact) 3.2f else 3.7f, StrokeCap.Round)
                drawLine(Color(0xFF2A0B0B), Offset(size.width * .7f, size.height * .3f), Offset(size.width * .3f, size.height * .7f), if (compact) 3.2f else 3.7f, StrokeCap.Round)
            }
            DiagnosticSeverity.WARNING -> {
                drawLine(Color(0xFF2B2405), Offset(center.x, size.height * .25f), Offset(center.x, size.height * .57f), if (compact) 3.1f else 3.5f, StrokeCap.Round)
                drawCircle(Color(0xFF2B2405), size.width * .045f, Offset(center.x, size.height * .72f))
            }
        }
    }
}

@Composable
private fun DiagnosticChevron(color: Color, compact: Boolean) {
    Canvas(Modifier.size(if (compact) 22.dp else 25.dp)) {
        val path = Path().apply {
            moveTo(size.width * .35f, size.height * .2f)
            lineTo(size.width * .68f, size.height * .5f)
            lineTo(size.width * .35f, size.height * .8f)
        }
        drawPath(path, color, style = Stroke(if (compact) 2.6f else 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun DiagnosticInformationCard(modifier: Modifier, compact: Boolean) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xC10B151A))
            .border(1.dp, Color(0xFF344149), RoundedCornerShape(15.dp))
            .padding(horizontal = if (compact) 15.dp else 16.dp, vertical = if (compact) 14.dp else 15.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 37.dp else 41.dp)
                .border(1.5.dp, Accent.copy(alpha = .8f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("i", color = Accent, fontSize = if (compact) 22.sp else 25.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.width(if (compact) 13.dp else 15.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Sobre o diagnóstico",
                color = PrimaryText,
                fontSize = if (compact) 16.sp else 17.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Os itens em vermelho indicam problemas críticos que devem ser corrigidos antes de continuar com a equalização. Itens em amarelo são alertas que podem impactar o resultado.",
                color = SecondaryText,
                fontSize = if (compact) 12.sp else 12.5.sp,
                lineHeight = if (compact) 16.sp else 17.sp,
            )
        }
    }
}

@Composable
private fun ViewRecommendationsButton(onClick: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 57.dp else 67.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF5AAC1C), Color(0xFF79BD2D), Color(0xFF58A91B)),
                ),
            )
            .border(1.dp, Color(0xFF93DC46), RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SummaryChartGlyph(compact = true)
        Spacer(Modifier.width(14.dp))
        Text(
            text = "Ver Recomendações",
            color = Color.White,
            fontSize = if (compact) 18.sp else 21.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private enum class EqRecommendationAction {
    NEUTRAL,
    UP_WARNING,
    DOWN_WARNING,
    DOWN_ACCENT,
    SLIDERS,
    DUAL_ARROWS,
    TARGET,
}

private data class EqRecommendation(
    val frequency: String,
    val adjustment: String,
    val gains: String,
    val action: EqRecommendationAction,
)

private fun eqRecommendationRows(bands: List<EqBandGain>, measurementCount: Int): List<EqRecommendation> = bands.map { band ->
    val gain = band.gainDb
    EqRecommendation(
        frequency = formatFrequency(band.frequencyHz.toDouble()),
        adjustment = if (measurementCount == 0) "—" else "${if (gain > 0) "+" else ""}${"%.1f".format(gain)} dB",
        gains = measurementCount.toString(),
        action = when {
            measurementCount == 0 || abs(gain) < .01 -> EqRecommendationAction.NEUTRAL
            gain > 0 -> EqRecommendationAction.UP_WARNING
            else -> EqRecommendationAction.DOWN_ACCENT
        },
    )
}

@Composable
private fun EqRecommendationsScreen(onBack: () -> Unit, onApply: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val saveState by runtime.eq15SaveState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { runtime.clearEq15SaveState() }
    val smartRecommendation = remember(runtimeState.measurements) { SmartEqAdvisor.recommend(runtimeState.measurements) }
    val recommended = smartRecommendation.gains
    val rows = remember(recommended, smartRecommendation.measurementCount) { eqRecommendationRows(recommended, smartRecommendation.measurementCount) }
    val hasMeasurements = smartRecommendation.applicable
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0B1A21), AppBackground),
                    center = Offset(520f, 620f),
                    radius = 1380f,
                ),
            )
            .border(1.dp, Color(0xFF89925D).copy(alpha = .62f), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 14.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            EqRecommendationsHeader(onBack = onBack, compact = landscape)
            Spacer(Modifier.height(if (landscape) 6.dp else 10.dp))
            SmartEqEvidenceCard(smartRecommendation.confidence, smartRecommendation.measurementCount, smartRecommendation.summary, landscape)
            Spacer(Modifier.height(if (landscape) 6.dp else 10.dp))
            EqRecommendationsTable(
                rows = rows,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                compact = landscape,
            )
            Spacer(Modifier.height(if (landscape) 8.dp else 13.dp))
            EqSaveFeedback(saveState, runtime::retryEq15Save, runtime::restorePreviousEq15, landscape)
            ApplyEqRecommendationsButton(
                onClick = {
                    runtime.saveSmartEq15(smartRecommendation, onSaved = onApply)
                },
                compact = landscape,
                enabled = hasMeasurements && saveState !is Eq15SaveState.Saving,
            )
        }
    }
}

@Composable
private fun EqSaveFeedback(state: Eq15SaveState, retry: () -> Unit, restore: () -> Unit, compact: Boolean) {
    when (state) {
        Eq15SaveState.Idle -> Unit
        Eq15SaveState.Saving -> Text("Salvando ajuste no app…", color = SecondaryText, fontSize = if (compact) 11.sp else 13.sp)
        Eq15SaveState.Saved -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ajuste salvo no app. Copie os valores para o equalizador físico.", color = Accent, modifier = Modifier.weight(1f), fontSize = if (compact) 11.sp else 13.sp)
            TextButton(onClick = restore) { Text("Desfazer", color = PrimaryText) }
        }
        Eq15SaveState.Restored -> Text("Ajuste anterior restaurado.", color = Accent, fontSize = if (compact) 11.sp else 13.sp)
        is Eq15SaveState.Error -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Falha ao salvar: ${state.reason}", color = Color(0xFFFF756A), modifier = Modifier.weight(1f), fontSize = if (compact) 11.sp else 13.sp)
            TextButton(onClick = retry) { Text("Tentar novamente", color = Accent) }
        }
    }
}

@Composable
private fun SmartEqEvidenceCard(confidence: SmartEqConfidence, count: Int, summary: String, compact: Boolean) {
    val color = when (confidence) {
        SmartEqConfidence.HIGH -> Accent
        SmartEqConfidence.MEDIUM -> Color(0xFFFFC247)
        SmartEqConfidence.LOW -> Color(0xFFFF9B52)
        SmartEqConfidence.INSUFFICIENT -> Color(0xFFFF756A)
    }
    val label = when (confidence) {
        SmartEqConfidence.HIGH -> "CONFIANÇA ALTA"
        SmartEqConfidence.MEDIUM -> "CONFIANÇA MÉDIA"
        SmartEqConfidence.LOW -> "CONFIANÇA BAIXA"
        SmartEqConfidence.INSUFFICIENT -> "EVIDÊNCIA INSUFICIENTE"
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xB70B171C))
            .border(1.dp, color.copy(alpha = .7f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = if (compact) 7.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = color, fontWeight = FontWeight.Bold, fontSize = if (compact) 12.sp else 14.sp)
            Text(summary, color = SecondaryText, fontSize = if (compact) 11.sp else 13.sp, maxLines = 2)
        }
        Text("$count/7 pontos", color = PrimaryText, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EqRecommendationsHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 45.dp else 58.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "RECOMENDAÇÕES DE EQ (15 BANDAS)",
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = if (compact) 42.dp else 35.dp),
            color = PrimaryText,
            fontSize = if (compact) 18.sp else 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun EqRecommendationsTable(rows: List<EqRecommendation>, modifier: Modifier, compact: Boolean) {
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .background(Color(0xB707141A))
            .border(1.dp, Color(0xFF445047), RoundedCornerShape(if (compact) 13.dp else 15.dp)),
    ) {
        val headerHeight = if (compact) 34.dp else 42.dp
        val availableRowHeight = (maxHeight - headerHeight) / rows.size
        val rowHeight = maxOf(if (compact) 27.dp else 31.dp, minOf(if (compact) 33.dp else 38.dp, availableRowHeight))
        Column(Modifier.fillMaxSize()) {
            EqRecommendationsTableHeader(height = headerHeight, compact = compact)
            Box(Modifier.fillMaxWidth().height(1.dp).background(CardBorder))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                items(rows, key = { it.frequency }) { recommendation ->
                    EqRecommendationTableRow(
                        recommendation = recommendation,
                        height = rowHeight,
                        compact = compact,
                    )
                    Box(Modifier.fillMaxWidth().height(.5.dp).background(CardBorder.copy(alpha = .85f)))
                }
            }
        }
    }
}

@Composable
private fun EqRecommendationsTableHeader(height: Dp, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(Color(0x620B171C))
            .padding(horizontal = if (compact) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EqTableCell("Frequência", Modifier.weight(1.6f), header = true, compact = compact)
        EqTableCell("Ajuste", Modifier.weight(1.1f), header = true, compact = compact, align = TextAlign.Center)
        EqTableCell("Pontos", Modifier.weight(.85f), header = true, compact = compact, align = TextAlign.Center)
        EqTableCell("Ação", Modifier.weight(.7f), header = true, compact = compact, align = TextAlign.Center)
    }
}

@Composable
private fun EqRecommendationTableRow(
    recommendation: EqRecommendation,
    height: Dp,
    compact: Boolean,
) {
    val hasAdjustment = recommendation.adjustment != "0 dB"
    val valueColor = if (hasAdjustment) Accent else PrimaryText
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .padding(horizontal = if (compact) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EqTableCell(
            text = recommendation.frequency,
            modifier = Modifier.weight(1.6f),
            compact = compact,
            bold = true,
        )
        EqTableCell(
            text = recommendation.adjustment,
            modifier = Modifier.weight(1.1f),
            compact = compact,
            color = valueColor,
            align = TextAlign.Center,
        )
        EqTableCell(
            text = recommendation.gains,
            modifier = Modifier.weight(.85f),
            compact = compact,
            color = if (recommendation.gains == "0") PrimaryText else Accent,
            align = TextAlign.Center,
        )
        Box(
            modifier = Modifier.weight(.7f),
            contentAlignment = Alignment.Center,
        ) {
            EqRecommendationActionGlyph(action = recommendation.action, compact = compact)
        }
    }
}

@Composable
private fun EqTableCell(
    text: String,
    modifier: Modifier,
    compact: Boolean,
    header: Boolean = false,
    bold: Boolean = false,
    color: Color = PrimaryText,
    align: TextAlign = TextAlign.Start,
) {
    Text(
        text = text,
        modifier = modifier,
        color = if (header) SecondaryText else color,
        fontSize = if (header) {
            if (compact) 12.sp else 13.sp
        } else {
            if (compact) 12.5.sp else 14.sp
        },
        fontWeight = when {
            header -> FontWeight.SemiBold
            bold -> FontWeight.Bold
            else -> FontWeight.Normal
        },
        textAlign = align,
        maxLines = 1,
    )
}

@Composable
private fun EqRecommendationActionGlyph(action: EqRecommendationAction, compact: Boolean) {
    val orange = Color(0xFFFFB215)
    val actionColor = when (action) {
        EqRecommendationAction.NEUTRAL -> SecondaryText.copy(alpha = .9f)
        EqRecommendationAction.DOWN_ACCENT, EqRecommendationAction.SLIDERS, EqRecommendationAction.TARGET -> Accent
        else -> orange
    }
    Canvas(Modifier.size(if (compact) 21.dp else 24.dp)) {
        val stroke = if (compact) 2f else 2.4f
        fun drawUpArrow(centerX: Float) {
            drawLine(actionColor, Offset(centerX, size.height * .82f), Offset(centerX, size.height * .22f), stroke, StrokeCap.Round)
            drawLine(actionColor, Offset(centerX, size.height * .22f), Offset(centerX - size.width * .18f, size.height * .43f), stroke, StrokeCap.Round)
            drawLine(actionColor, Offset(centerX, size.height * .22f), Offset(centerX + size.width * .18f, size.height * .43f), stroke, StrokeCap.Round)
        }
        fun drawDownArrow(centerX: Float) {
            drawLine(actionColor, Offset(centerX, size.height * .18f), Offset(centerX, size.height * .78f), stroke, StrokeCap.Round)
            drawLine(actionColor, Offset(centerX, size.height * .78f), Offset(centerX - size.width * .18f, size.height * .57f), stroke, StrokeCap.Round)
            drawLine(actionColor, Offset(centerX, size.height * .78f), Offset(centerX + size.width * .18f, size.height * .57f), stroke, StrokeCap.Round)
        }
        when (action) {
            EqRecommendationAction.NEUTRAL -> drawCircle(actionColor, size.minDimension * .31f, style = Stroke(stroke))
            EqRecommendationAction.UP_WARNING -> drawUpArrow(center.x)
            EqRecommendationAction.DOWN_WARNING, EqRecommendationAction.DOWN_ACCENT -> drawDownArrow(center.x)
            EqRecommendationAction.SLIDERS -> {
                drawLine(actionColor, Offset(size.width * .32f, size.height * .17f), Offset(size.width * .32f, size.height * .83f), stroke, StrokeCap.Round)
                drawLine(actionColor, Offset(size.width * .7f, size.height * .17f), Offset(size.width * .7f, size.height * .83f), stroke, StrokeCap.Round)
                drawCircle(actionColor, size.width * .105f, Offset(size.width * .32f, size.height * .56f))
                drawCircle(actionColor, size.width * .105f, Offset(size.width * .7f, size.height * .43f))
            }
            EqRecommendationAction.DUAL_ARROWS -> {
                drawDownArrow(size.width * .31f)
                drawUpArrow(size.width * .72f)
            }
            EqRecommendationAction.TARGET -> {
                drawCircle(actionColor, size.minDimension * .31f, style = Stroke(stroke))
                drawCircle(actionColor, size.minDimension * .105f)
            }
        }
    }
}

@Composable
private fun ApplyEqRecommendationsButton(onClick: () -> Unit, compact: Boolean, enabled: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 55.dp else 66.dp)
            .clip(RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .background(
                Brush.horizontalGradient(
                    if (enabled) listOf(Color(0xFF77B528), Color(0xFF91BD35), Color(0xFF76AA22))
                    else listOf(Color(0xFF263027), Color(0xFF30382F), Color(0xFF263027)),
                ),
            )
            .border(1.dp, Color(0xFF9BD33D), RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Revisar e salvar ajuste no app", onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ApplyEqSlidersGlyph(compact = compact)
        Spacer(Modifier.width(if (compact) 11.dp else 14.dp))
        Text(
            text = if (enabled) "Revisar e salvar no app" else "Complete 7 medições válidas",
            color = Color.White,
            fontSize = if (compact) 18.sp else 20.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ApplyEqSlidersGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 27.dp else 31.dp)) {
        val stroke = if (compact) 1.8f else 2.1f
        listOf(.24f, .5f, .76f).forEachIndexed { index, x ->
            drawLine(Color.White, Offset(size.width * x, size.height * .12f), Offset(size.width * x, size.height * .88f), stroke, StrokeCap.Round)
            val knobY = listOf(.58f, .31f, .66f)[index]
            drawCircle(Color.White, size.width * .09f, Offset(size.width * x, size.height * knobY))
        }
    }
}

private val equalizerFrequencies = listOf(
    "25", "40", "63", "100", "160", "250", "400", "630", "1k", "1.6k", "2.5k", "4k", "6.3k", "10k", "16k",
)

internal fun manualEqValuesAfterEdit(
    wasManual: Boolean,
    visibleValues: List<Float>,
    persistedValues: List<Float>,
    editedIndex: Int,
    editedValue: Float,
): List<Float> {
    require(visibleValues.size == persistedValues.size && editedIndex in visibleValues.indices)
    val base = if (wasManual) visibleValues else persistedValues
    return base.mapIndexed { index, old -> if (index == editedIndex) editedValue else old }
}

@Composable
private fun EqualizerEditorScreen(onBack: () -> Unit, onSave: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val saveState by runtime.eq15SaveState.collectAsStateWithLifecycle()
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    val captureStartState by runtime.captureStartState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { runtime.clearEq15SaveState() }
    var listening by remember { mutableStateOf(false) }
    var referenceMode by rememberSaveable { mutableStateOf(LiveSmartEqReferenceMode.PROGRAM_MATERIAL) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var capturedFrames by remember { mutableStateOf<List<AudioAnalysisFrame>>(emptyList()) }
    // Four 250 ms publications require one continuous second of identical guidance.
    // The graph remains live during this dwell, but random pink-noise fluctuations cannot
    // become an operator instruction after only two frames.
    val liveStabilizer = remember { LiveSmartEqStabilizer(dwellPublications = 4) }
    var baselineFrames by remember { mutableStateOf<List<AudioAnalysisFrame>>(emptyList()) }
    var baselineLevelDbFs by remember { mutableStateOf<Double?>(null) }
    var baselineReady by remember { mutableStateOf(false) }
    var externalStimulusStartedAtNanos by remember { mutableStateOf<Long?>(null) }
    var captureSessionId by remember { mutableStateOf<Long?>(null) }
    var captureInputFingerprint by remember { mutableStateOf<String?>(null) }
    val runningAnalyzer = analyzerState as? AudioAnalyzerState.Running
    val liveFrame = runningAnalyzer?.frame
    var liveAnalysis by remember { mutableStateOf(LiveSmartEqAdvisor.analyze(emptyList())) }
    val expectedResponse = liveAnalysis.response?.expectedDb?.map(Double::toFloat).orEmpty()
    val realResponse = liveAnalysis.response?.measuredDb?.map(Double::toFloat).orEmpty()
    var manualMode by rememberSaveable { mutableStateOf(false) }
    var values by remember(runtimeState.eq15.updatedAtEpochMillis) {
        mutableStateOf(
            if (runtimeState.eq15.updatedAtEpochMillis != null) runtimeState.eq15.bands.map { it.gainDb.toFloat() }
            else Eq15Frequencies.neutral().map { it.gainDb.toFloat() },
        )
    }
    val requestAndStart = rememberAudioPermissionAction(onDenied = {
        permissionDenied = true
        listening = false
    }) {
        permissionDenied = false
        capturedFrames = emptyList()
        baselineFrames = emptyList()
        baselineLevelDbFs = null
        baselineReady = false
        externalStimulusStartedAtNanos = null
        captureSessionId = null
        captureInputFingerprint = null
        liveAnalysis = LiveSmartEqAdvisor.analyze(emptyList())
        liveStabilizer.reset()
        listening = true
        if (referenceMode == LiveSmartEqReferenceMode.PROGRAM_MATERIAL) {
            externalStimulusStartedAtNanos = System.nanoTime()
        }
        runtime.selectMicrophoneAndStartCapture(
            selection = MicrophoneSelection(
                kind = MicrophoneKind.INTERNAL,
                deviceId = "android-internal-microphone",
                displayName = "Microfone interno",
                sampleRateHz = 48_000,
                bitDepth = 16,
                rawCaptureSupported = false,
            ),
            preferredInputDeviceId = null,
        )
    }

    LaunchedEffect(listening, runningAnalyzer?.sessionId, runningAnalyzer?.input) {
        if (!listening || runningAnalyzer == null) return@LaunchedEffect
        val inputFingerprint = listOf(
            runningAnalyzer.input.deviceId,
            runningAnalyzer.input.deviceType,
            runningAnalyzer.input.audioSource,
            runningAnalyzer.input.unprocessedCapture,
            runningAnalyzer.input.activePreprocessing.sorted().joinToString("|"),
        ).joinToString("\u001f")
        if (captureSessionId != runningAnalyzer.sessionId || captureInputFingerprint != inputFingerprint) {
            captureSessionId = runningAnalyzer.sessionId
            captureInputFingerprint = inputFingerprint
            capturedFrames = emptyList()
            baselineFrames = emptyList()
            baselineLevelDbFs = null
            baselineReady = false
            // Program material starts as soon as this concrete capture session is ready.
            // Keeping this null made every frame look like baseline data, so the live
            // analyzer could never leave WAITING after the microphone was opened.
            externalStimulusStartedAtNanos =
                if (referenceMode == LiveSmartEqReferenceMode.PROGRAM_MATERIAL) System.nanoTime() else null
            liveAnalysis = LiveSmartEqAdvisor.analyze(emptyList())
            liveStabilizer.reset()
        }
    }
    LaunchedEffect(liveFrame?.capturedAtNanos, listening) {
        val frame = liveFrame ?: return@LaunchedEffect
        if (listening && capturedFrames.lastOrNull()?.capturedAtNanos != frame.capturedAtNanos) {
            val stimulusStart = externalStimulusStartedAtNanos
            if (stimulusStart == null || frame.capturedAtNanos < stimulusStart) {
                if (!baselineReady) {
                    val nextBaseline = LiveSmartEqAdvisor.appendAmbientBaselineFrame(baselineFrames, frame)
                    baselineFrames = nextBaseline
                    LiveSmartEqAdvisor.ambientBaselineDbFs(nextBaseline)?.let { fixedBaseline ->
                        // Freeze the ambient measurement before the user switches on the
                        // external pink/white source. Do not let that source leak into it.
                        baselineLevelDbFs = fixedBaseline
                        baselineReady = true
                    }
                }
            } else {
                val lastTimestamp = capturedFrames.lastOrNull()?.capturedAtNanos
                if (lastTimestamp != null && frame.capturedAtNanos <= lastTimestamp) {
                    capturedFrames = emptyList()
                    liveStabilizer.reset()
                    liveAnalysis = LiveSmartEqAdvisor.analyze(emptyList())
                } else {
                    val windowStart = frame.capturedAtNanos - LiveSmartEqAdvisor.rollingWindowNanos(referenceMode)
                    capturedFrames = (capturedFrames + frame)
                        .filter { it.capturedAtNanos >= windowStart }
                        .takeLast(LiveSmartEqAdvisor.maximumRollingFrames(referenceMode))
                }
            }
        }
    }
    LaunchedEffect(listening) {
        while (listening) {
            val analyzer = analyzerState as? AudioAnalyzerState.Running
            val stimulusStart = externalStimulusStartedAtNanos
            val evidence = if (analyzer != null && stimulusStart != null && analyzer.sessionId == captureSessionId) {
                LiveSmartEqEvidence(
                    nowNanos = System.nanoTime(),
                    analyzerSessionId = analyzer.sessionId,
                    stimulusStartedAtNanos = stimulusStart,
                    codedPinkNoise = false,
                    externalOutput = false,
                    manualExternalPinkNoise = referenceMode != LiveSmartEqReferenceMode.PROGRAM_MATERIAL,
                    referenceMode = referenceMode,
                    unprocessedInput = analyzer.input.unprocessedCapture,
                    activePreprocessing = analyzer.input.activePreprocessing,
                    baselineRmsDbFs = baselineLevelDbFs,
                )
            } else null
            val rawAnalysis = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                LiveSmartEqAdvisor.analyze(capturedFrames, evidence)
            }
            liveAnalysis = liveStabilizer.update(rawAnalysis)
            delay(250)
        }
    }
    LaunchedEffect(liveAnalysis.gains, liveAnalysis.ready, liveAnalysis.actionable, manualMode) {
        if (!manualMode) {
            values = if (liveAnalysis.ready) liveAnalysis.gains.map { it.gainDb.toFloat() }
            else Eq15Frequencies.neutral().map { it.gainDb.toFloat() }
        }
    }
    LaunchedEffect(analyzerState, captureStartState) {
        if (analyzerState is AudioAnalyzerState.Failed || captureStartState is CaptureStartState.Error) listening = false
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                listening = false
                runtime.stopCapture()
                runtime.stopSignal()
                capturedFrames = emptyList()
                baselineFrames = emptyList()
                baselineLevelDbFs = null
                baselineReady = false
                externalStimulusStartedAtNanos = null
                liveStabilizer.reset()
                liveAnalysis = LiveSmartEqAdvisor.analyze(emptyList())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runtime.stopCapture()
            runtime.stopSignal()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0A1A21), AppBackground),
                    center = Offset(520f, 540f),
                    radius = 1380f,
                ),
            )
            .border(1.dp, Color(0xFF33464F), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 14.dp),
    ) {
        val landscape = maxWidth > maxHeight
        val livePanelContent: @Composable (Modifier) -> Unit = { panelModifier ->
            LiveSmartEqPanel(
                modifier = panelModifier,
                analysis = liveAnalysis,
                listening = listening,
                referenceMode = referenceMode,
                captureSummary = runningAnalyzer?.let {
                    val peak = it.frame?.dominantFrequencyHz?.takeIf(Float::isFinite)?.roundToInt()
                    "${it.input.deviceName} • ${it.input.audioSourceName} • ${(it.frame?.sampleRateHz ?: 48_000) / 1_000} kHz" +
                        // A dominant FFT bin is useful for tones and program material, but
                        // is intentionally random for broadband pink/white noise.
                        if (referenceMode == LiveSmartEqReferenceMode.PROGRAM_MATERIAL && peak != null) " • pico $peak Hz" else ""
                },
                baselineReady = baselineReady,
                stimulusStarted = externalStimulusStartedAtNanos != null,
                permissionDenied = permissionDenied,
                failure = (captureStartState as? CaptureStartState.Error)?.reason
                    ?: (analyzerState as? AudioAnalyzerState.Failed)?.failure?.userMessage,
                compact = landscape,
                onModeChange = { selectedMode ->
                    listening = false
                    runtime.stopCapture()
                    referenceMode = selectedMode
                    baselineReady = false
                    baselineFrames = emptyList()
                    baselineLevelDbFs = null
                    externalStimulusStartedAtNanos = null
                    capturedFrames = emptyList()
                    liveStabilizer.reset()
                    liveAnalysis = LiveSmartEqAdvisor.analyze(emptyList())
                },
                onToggle = {
                    when {
                        !listening -> requestAndStart()
                        externalStimulusStartedAtNanos != null -> {
                            listening = false
                            runtime.stopCapture()
                        }
                        baselineReady -> {
                            capturedFrames = emptyList()
                            externalStimulusStartedAtNanos = System.nanoTime()
                            liveStabilizer.reset()
                            liveAnalysis = LiveSmartEqAdvisor.analyze(emptyList())
                        }
                        else -> {
                            listening = false
                            baselineReady = false
                            baselineFrames = emptyList()
                            baselineLevelDbFs = null
                            runtime.stopCapture()
                        }
                    }
                },
                onUseDraft = {
                    if (liveAnalysis.actionable) {
                        listening = false
                        runtime.stopCapture()
                        runtime.stopSignal()
                        values = liveAnalysis.gains.map { it.gainDb.toFloat() }
                        manualMode = true
                    }
                },
            )
        }
        val graphContent: @Composable (Modifier) -> Unit = { graphModifier ->
            EqualizerBandsGraph(
                values = values,
                expectedResponse = expectedResponse,
                realResponse = realResponse,
                expectedLabel = when (referenceMode) {
                    LiveSmartEqReferenceMode.PROGRAM_MATERIAL -> "Esperada (estimada)"
                    LiveSmartEqReferenceMode.PINK_NOISE -> "Esperada • rosa −3 dB/oit."
                    LiveSmartEqReferenceMode.WHITE_NOISE -> "Esperada • branco plano"
                },
                realLabel = when {
                    liveAnalysis.ready -> "Microfone • janela validada"
                    liveAnalysis.status == LiveSmartEqStatus.LISTENING -> "Microfone • validando"
                    else -> "Microfone • não validado"
                },
                onValueChange = { index, value ->
                    val editable = manualEqValuesAfterEdit(
                        wasManual = manualMode,
                        visibleValues = values,
                        persistedValues = runtimeState.eq15.bands.map { it.gainDb.toFloat() },
                        editedIndex = index,
                        editedValue = value,
                    )
                    manualMode = true
                    values = editable
                },
                modifier = graphModifier,
                compact = landscape,
            )
        }
        Column(Modifier.fillMaxSize()) {
            EqualizerEditorHeader(onBack = onBack, compact = landscape)
            Spacer(Modifier.height(if (landscape) 4.dp else 9.dp))
            EqualizerModeTabs(
                manualMode = manualMode,
                onRecommended = {
                    manualMode = false
                    values = if (liveAnalysis.ready) liveAnalysis.gains.map { it.gainDb.toFloat() }
                    else Eq15Frequencies.neutral().map { it.gainDb.toFloat() }
                },
                onManual = {
                    manualMode = true
                    listening = false
                    runtime.stopCapture()
                    runtime.stopSignal()
                    values = runtimeState.eq15.bands.map { it.gainDb.toFloat() }
                },
                compact = landscape,
            )
            if (landscape && !manualMode) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    livePanelContent(Modifier.weight(.47f).fillMaxHeight())
                    graphContent(Modifier.weight(.53f).fillMaxHeight())
                }
            } else {
                if (!manualMode) {
                    Spacer(Modifier.height(9.dp))
                    livePanelContent(Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(if (landscape) 10.dp else 14.dp))
                graphContent(Modifier.fillMaxWidth().weight(1f))
            }
            if (!(landscape && listening && !manualMode)) {
                Spacer(Modifier.height(if (landscape) 10.dp else 14.dp))
                EqSaveFeedback(saveState, runtime::retryEq15Save, runtime::restorePreviousEq15, landscape)
                SaveEqualizerButton(
                    saved = saveState is Eq15SaveState.Saved,
                    compact = landscape,
                    enabled = manualMode,
                    onClick = {
                        runtime.saveEq15(
                            Eq15Frequencies.values.mapIndexed { index, frequency -> EqBandGain(frequency, values[index].toDouble()) },
                            onSaved = onSave,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun LiveSmartEqPanel(
    modifier: Modifier = Modifier,
    analysis: LiveSmartEqAnalysis,
    listening: Boolean,
    referenceMode: LiveSmartEqReferenceMode,
    captureSummary: String?,
    baselineReady: Boolean,
    stimulusStarted: Boolean,
    permissionDenied: Boolean,
    failure: String?,
    compact: Boolean,
    onModeChange: (LiveSmartEqReferenceMode) -> Unit,
    onToggle: () -> Unit,
    onUseDraft: () -> Unit,
) {
    val referenceSelected = referenceMode != LiveSmartEqReferenceMode.PROGRAM_MATERIAL
    val referenceName = when (referenceMode) {
        LiveSmartEqReferenceMode.PINK_NOISE -> "ruído rosa"
        LiveSmartEqReferenceMode.WHITE_NOISE -> "ruído branco"
        LiveSmartEqReferenceMode.PROGRAM_MATERIAL -> "áudio atual"
    }
    val statusColor = when {
        permissionDenied || failure != null || analysis.status in setOf(
            LiveSmartEqStatus.CLIPPING,
            LiveSmartEqStatus.UNVERIFIED,
            LiveSmartEqStatus.UNSTABLE,
            LiveSmartEqStatus.STALE,
        ) -> Color(0xFFFF756A)
        analysis.ready -> Accent
        else -> Color(0xFFFFC247)
    }
    val message = when {
        permissionDenied -> "Permita o microfone para iniciar a análise."
        failure != null -> failure
        !referenceSelected && !listening && analysis.status == LiveSmartEqStatus.WAITING -> "Toque em Ouvir ao vivo."
        referenceMode == LiveSmartEqReferenceMode.PINK_NOISE && !listening ->
            "Desligue o ruído rosa e toque em Medir ambiente."
        referenceSelected && listening && !stimulusStarted && baselineReady -> "Ambiente medido. Ligue o $referenceName no outro aparelho e confirme."
        referenceSelected && listening && !stimulusStarted -> "Medindo o ambiente com $referenceName desligado…"
        else -> analysis.message
    }
    val actionText = when {
        !listening && !referenceSelected -> "Ouvir ao vivo"
        !listening && referenceMode == LiveSmartEqReferenceMode.PINK_NOISE -> "Medir ambiente"
        !listening -> "Medir ambiente"
        stimulusStarted -> "Parar"
        baselineReady -> "Referência ligada"
        else -> "Cancelar"
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0xC60A1419))
            .border(1.dp, statusColor.copy(alpha = .65f), RoundedCornerShape(13.dp))
            .semantics {
                liveRegion = LiveRegionMode.Polite
                stateDescription = message
            }
            .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 8.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 32.dp else 36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF101A1F)),
        ) {
            listOf(
                LiveSmartEqReferenceMode.PROGRAM_MATERIAL to "Ao vivo",
                LiveSmartEqReferenceMode.PINK_NOISE to "Rosa",
                LiveSmartEqReferenceMode.WHITE_NOISE to "Branco",
            ).forEach { (mode, label) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (referenceMode == mode) Color(0xFF23451E) else Color.Transparent)
                        .clickable(enabled = !listening, role = Role.Tab, onClickLabel = label) { onModeChange(mode) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (referenceMode == mode) Accent else SecondaryText, fontSize = if (compact) 10.sp else 11.sp)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        analysis.ready && listening && !referenceSelected -> "AO VIVO • AUMENTE / DIMINUA"
                        analysis.ready && listening && referenceMode == LiveSmartEqReferenceMode.PINK_NOISE ->
                            "AO VIVO • ROSA MANUAL • SOMENTE CORTES"
                        analysis.ready && listening -> "AO VIVO • REFERÊNCIA • AUMENTE / DIMINUA"
                        analysis.ready -> "RESULTADO PAUSADO • NÃO CALIBRADO"
                        else -> "ANÁLISE INTELIGENTE AO VIVO"
                    },
                    color = statusColor,
                    fontSize = if (compact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(message, color = PrimaryText, fontSize = if (compact) 11.sp else 12.sp, maxLines = 2)
                if (captureSummary != null) {
                    Text(captureSummary, color = SecondaryText, fontSize = if (compact) 9.sp else 10.sp, maxLines = 1)
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (stimulusStarted) Color(0xFF4B241F) else Color(0xFF21451C))
                    .border(1.dp, if (stimulusStarted) Color(0xFFFF756A) else Accent, RoundedCornerShape(9.dp))
                    .clickable(role = Role.Button, onClickLabel = actionText, onClick = onToggle)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                Text(actionText, color = Color.White, fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (analysis.ready) {
            if (analysis.detectedToneHz != null && analysis.detectedToneBandHz != null) {
                val detectedHz = analysis.detectedToneHz.roundToInt()
                val band = analysis.detectedToneBandHz
                val bandLabel = if (band >= 1_000) {
                    val khz = band / 1_000.0
                    "${if (khz % 1.0 == 0.0) khz.toInt() else khz} kHz"
                } else "$band Hz"
                Text(
                    "TOM DETECTADO: $detectedHz Hz → banda $bandLabel",
                    color = Color(0xFF38D7FF),
                    fontSize = if (compact) 11.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            val priorities = analysis.priorityAdvice
            if (priorities.isEmpty()) {
                Text(
                    if (referenceMode == LiveSmartEqReferenceMode.PINK_NOISE) {
                        "Nenhum corte confirmado acima de 4 dB. Quedas ficam apenas no gráfico e exigem outro ponto."
                    } else {
                        "Nenhuma correção maior que 0,5 dB."
                    },
                    color = Accent,
                    fontSize = if (compact) 11.sp else 12.sp,
                    fontWeight = FontWeight.Normal,
                )
            } else {
                priorities.take(if (compact) 2 else 3).forEach { item ->
                    Text("• ${item.instruction}", color = PrimaryText, fontSize = if (compact) 11.sp else 12.sp, fontWeight = FontWeight.Medium)
                }
                val visibleCount = if (compact) 2 else 3
                if (priorities.size > visibleCount) {
                    Text("+ ${priorities.size - visibleCount} ajuste(s) na curva", color = SecondaryText, fontSize = if (compact) 10.sp else 11.sp)
                }
                if (analysis.actionable) Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF21451C))
                        .border(1.dp, Accent, RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClickLabel = "Usar como rascunho manual", onClick = onUseDraft)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    Text("Usar como rascunho manual", color = Color.White, fontSize = if (compact) 10.sp else 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Text(
                if (referenceMode == LiveSmartEqReferenceMode.PINK_NOISE) {
                    "Ligue o ruído rosa externo e analise. A curva é ao vivo; cortes só aparecem após validação."
                } else if (referenceSelected) "1. Meça o ambiente. 2. Ligue o $referenceName no outro aparelho. As indicações mudam continuamente em tempo real."
                else "Compara a curva esperada estimada com o que o microfone ouve e indica, ao vivo, o que aumentar ou diminuir.",
                color = SecondaryText,
                fontSize = if (compact) 10.sp else 11.sp,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun EqualizerEditorHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 45.dp else 58.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "EQUALIZADOR DE 15 BANDAS",
            modifier = Modifier.align(Alignment.Center),
            color = PrimaryText,
            fontSize = if (compact) 20.sp else 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun EqualizerModeTabs(
    manualMode: Boolean,
    onRecommended: () -> Unit,
    onManual: () -> Unit,
    compact: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 42.dp else 47.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(Color(0xBC0C1419))
            .border(1.dp, CardBorder.copy(alpha = .85f), RoundedCornerShape(11.dp)),
    ) {
        EqualizerModeTab(
            text = "Recomendado",
            selected = !manualMode,
            onClick = onRecommended,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            compact = compact,
        )
        EqualizerModeTab(
            text = "Manual",
            selected = manualMode,
            onClick = onManual,
            modifier = Modifier.weight(1f).fillMaxHeight(),
            compact = compact,
        )
    }
}

@Composable
private fun EqualizerModeTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    compact: Boolean,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .then(
                if (selected) {
                    Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF173613), Color(0xFF173D17), Color(0xFF122F13)),
                            ),
                        )
                        .border(1.dp, Accent.copy(alpha = .7f), RoundedCornerShape(11.dp))
                } else {
                    Modifier
                },
            )
            .clickable(role = Role.Tab, onClickLabel = text, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) Accent else SecondaryText,
            fontSize = if (compact) 17.sp else 16.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun EqualizerBandsGraph(
    values: List<Float>,
    expectedResponse: List<Float>,
    realResponse: List<Float>,
    expectedLabel: String,
    realLabel: String,
    onValueChange: (Int, Float) -> Unit,
    modifier: Modifier,
    compact: Boolean,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 15.dp else 17.dp))
            .background(Color(0xAD071217))
            .border(1.dp, Color(0xFF35434B), RoundedCornerShape(if (compact) 15.dp else 17.dp))
            .padding(if (compact) 5.dp else 7.dp),
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(values, compact) {
                    fun update(position: Offset) {
                        val d = density
                        val left = (if (compact) 39f else 30f) * d
                        val right = size.width - (if (compact) 55f else 39f) * d
                        val top = (if (compact) 22f else 27f) * d
                        val bottom = size.height - (if (compact) 42f else 46f) * d
                        val step = (right - left) / (values.size - 1)
                        val index = ((position.x - left) / step).roundToInt().coerceIn(values.indices)
                        val gain = (12f - ((position.y - top) / (bottom - top)) * 24f).coerceIn(-12f, 12f)
                        onValueChange(index, (gain * 2f).roundToInt() / 2f)
                    }
                    detectDragGestures(
                        onDragStart = ::update,
                        onDrag = { change, _ -> update(change.position) },
                    )
                },
        ) {
            val d = density
            val left = if (compact) 39f * d else 30f * d
            val right = size.width - if (compact) 55f * d else 39f * d
            val top = if (compact) 22f * d else 27f * d
            val bottom = size.height - if (compact) 42f * d else 46f * d
            val plotWidth = right - left
            val plotHeight = bottom - top
            val step = plotWidth / (values.size - 1)
            fun dbY(db: Float): Float = top + ((12f - db) / 24f) * plotHeight
            val points = values.mapIndexed { index, value ->
                Offset(left + index * step, dbY(value.coerceIn(-12f, 12f)))
            }

            listOf(12f, 6f, 0f, -6f, -12f).forEach { db ->
                val y = dbY(db)
                drawLine(
                    color = if (db == 0f) Color(0xFF607066) else Color(0xFF46534F),
                    start = Offset(left - 11f * d, y),
                    end = Offset(right, y),
                    strokeWidth = if (db == 0f) 1f * d else .75f * d,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * d, 4f * d)),
                )
            }

            fun responsePath(response: List<Float>): Path? {
                if (response.size != values.size) return null
                return Path().apply {
                    response.forEachIndexed { index, value ->
                        val x = left + index * step
                        val y = dbY(value.coerceIn(-12f, 12f))
                        if (index == 0) moveTo(x, y) else lineTo(x, y)
                    }
                }
            }
            responsePath(expectedResponse)?.let { path ->
                drawPath(
                    path,
                    Color(0xFFFFC247),
                    style = Stroke(1.8f * d, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f * d, 4f * d))),
                )
            }
            responsePath(realResponse)?.let { path ->
                drawPath(path, Color(0xFF38D7FF).copy(alpha = .2f), style = Stroke(6f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, Color(0xFF38D7FF), style = Stroke(2.2f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            points.forEach { point ->
                drawLine(
                    color = Color(0xFF464A49),
                    start = Offset(point.x, top + 3f * d),
                    end = Offset(point.x, bottom - 4f * d),
                    strokeWidth = 2.2f * d,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Accent.copy(alpha = .16f),
                    start = Offset(point.x, bottom - 4f * d),
                    end = point,
                    strokeWidth = 7f * d,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color(0xFF68D712),
                    start = Offset(point.x, bottom - 4f * d),
                    end = point,
                    strokeWidth = 2.6f * d,
                    cap = StrokeCap.Round,
                )
            }

            fun buildCurve(): Path = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (index in 1 until points.size) {
                    val previous = points[index - 1]
                    val current = points[index]
                    val half = (current.x - previous.x) / 2f
                    cubicTo(
                        previous.x + half,
                        previous.y,
                        current.x - half,
                        current.y,
                        current.x,
                        current.y,
                    )
                }
            }

            val fillPath = buildCurve().apply {
                lineTo(points.last().x, bottom)
                lineTo(points.first().x, bottom)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Accent.copy(alpha = .25f), Accent.copy(alpha = .03f)),
                    startY = points.minOf { it.y },
                    endY = bottom,
                ),
            )
            val curve = buildCurve()
            drawPath(
                path = curve,
                color = Accent.copy(alpha = .15f),
                style = Stroke(5f * d, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                path = curve,
                color = PrimaryText.copy(alpha = .62f),
                style = Stroke(1.1f * d, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            points.forEach { point ->
                drawCircle(Color.White.copy(alpha = .13f), radius = if (compact) 9.5f * d else 8f * d, center = point)
                drawCircle(Color.White, radius = if (compact) 7.2f * d else 6.1f * d, center = point)
            }

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val labelPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = PrimaryText.copy(alpha = .9f).toArgb()
                textSize = (if (compact) 10f else 8.5f) * d
                textAlign = android.graphics.Paint.Align.CENTER
            }
            points.forEachIndexed { index, point ->
                nativeCanvas.drawText(equalizerFrequencies[index], point.x, bottom + 18f * d, labelPaint)
                labelPaint.color = SecondaryText.toArgb()
                labelPaint.textSize = (if (compact) 8.6f else 7.3f) * d
                nativeCanvas.drawText("Hz", point.x, bottom + 31f * d, labelPaint)
                labelPaint.color = PrimaryText.copy(alpha = .9f).toArgb()
                labelPaint.textSize = (if (compact) 10f else 8.5f) * d
            }

            val axisPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = PrimaryText.toArgb()
                textSize = (if (compact) 10.5f else 9.5f) * d
                textAlign = android.graphics.Paint.Align.RIGHT
            }
            listOf(12f, 6f, 0f, -6f, -12f).forEach { db ->
                val label = when {
                    db > 0 -> "+${db.toInt()}"
                    else -> db.toInt().toString()
                }
                nativeCanvas.drawText(label, left - 17f * d, dbY(db) + 3.5f * d, axisPaint)
            }

            fun drawDbBadge(text: String, y: Float, color: Color, widthDp: Float) {
                val badgeWidth = widthDp * d
                val badgeHeight = (if (compact) 24f else 22f) * d
                val badgeLeft = right + 5f * d
                drawRoundRect(
                    color = Color(0xE60C1418),
                    topLeft = Offset(badgeLeft, y - badgeHeight / 2f),
                    size = Size(badgeWidth, badgeHeight),
                    cornerRadius = CornerRadius(6f * d),
                )
                drawRoundRect(
                    color = CardBorder,
                    topLeft = Offset(badgeLeft, y - badgeHeight / 2f),
                    size = Size(badgeWidth, badgeHeight),
                    cornerRadius = CornerRadius(6f * d),
                    style = Stroke(.8f * d),
                )
                nativeCanvas.drawText(
                    text,
                    badgeLeft + badgeWidth / 2f,
                    y + 3.3f * d,
                    android.graphics.Paint().apply {
                        isAntiAlias = true
                        this.color = color.toArgb()
                        textSize = (if (compact) 9.5f else 8.2f) * d
                        textAlign = android.graphics.Paint.Align.CENTER
                    },
                )
            }
            drawDbBadge("+12 dB", dbY(12f) + 10f * d, Accent, if (compact) 43f else 32f)
            drawDbBadge("0 dB", dbY(0f), PrimaryText, if (compact) 36f else 29f)
            drawDbBadge("-12 dB", dbY(-12f) - 10f * d, Color(0xFFFF4A3F), if (compact) 43f else 32f)

            val dbBadgeWidth = if (compact) 34f * d else 27f * d
            val dbBadgeHeight = if (compact) 25f * d else 22f * d
            drawRoundRect(
                color = Color(0xE60C1418),
                topLeft = Offset(left - 7f * d, top - 8f * d),
                size = Size(dbBadgeWidth, dbBadgeHeight),
                cornerRadius = CornerRadius(6f * d),
            )
            nativeCanvas.drawText(
                "dB",
                left - 7f * d + dbBadgeWidth / 2f,
                top - 8f * d + dbBadgeHeight * .68f,
                android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = Accent.toArgb()
                    textSize = (if (compact) 10.5f else 9f) * d
                    textAlign = android.graphics.Paint.Align.CENTER
                },
            )
        }
        if (expectedResponse.size == values.size && realResponse.size == values.size) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("— $expectedLabel", color = Color(0xFFFFC247), fontSize = if (compact) 9.sp else 10.sp)
                Text("— $realLabel", color = Color(0xFF38D7FF), fontSize = if (compact) 9.sp else 10.sp)
            }
        }
    }
}

@Composable
private fun SaveEqualizerButton(saved: Boolean, compact: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 55.dp else 66.dp)
            .clip(RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .background(
                Brush.horizontalGradient(
                    if (enabled) listOf(Color(0xFF6DAA28), Color(0xFF88B52E), Color(0xFF6EA524))
                    else listOf(Color(0xFF303A35), Color(0xFF39443E), Color(0xFF303A35)),
                ),
            )
            .border(1.dp, if (enabled) Color(0xFF92C934) else CardBorder, RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Salvar EQ", onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaveEqualizerGlyph(compact = compact)
        Spacer(Modifier.width(if (compact) 12.dp else 14.dp))
        Text(
            text = if (saved) "EQ Salvo" else "Salvar EQ",
            color = if (enabled) Color.White else SecondaryText,
            fontSize = if (compact) 20.sp else 21.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SaveEqualizerGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 27.dp else 30.dp)) {
        val stroke = if (compact) 1.8f else 2.1f
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * .15f, size.height * .1f),
            size = Size(size.width * .7f, size.height * .8f),
            cornerRadius = CornerRadius(size.width * .07f),
            style = Stroke(stroke),
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(size.width * .3f, size.height * .12f),
            size = Size(size.width * .38f, size.height * .25f),
            style = Stroke(stroke),
        )
        drawCircle(Color.White, size.width * .16f, Offset(center.x, size.height * .68f), style = Stroke(stroke))
    }
}

private data class DemoChartCurve(
    val label: String,
    val color: Color,
    val valueAt: (Float) -> Float,
    val fill: Boolean = false,
)

private fun beforeResponse(t: Float): Float {
    val td = t.toDouble()
    val bass = -8.0 + 15.2 * (1.0 - exp(-td * 15.0))
    val slope = -4.7 * td
    val mids = sin(td * 32.0) * 1.0 + sin(td * 77.0 + .4) * .55
    val dip = -2.4 * exp(-((td - .6) / .06) * ((td - .6) / .06))
    val high = if (t > .82f) -4.0 * ((td - .82) / .18) else 0.0
    return (bass + slope + mids + dip + high).toFloat().coerceIn(-17.5f, 11.5f)
}

private fun afterResponse(t: Float): Float {
    val td = t.toDouble()
    val bass = -5.0 + 9.3 * (1.0 - exp(-td * 13.0))
    val ripple = sin(td * 28.0 + .6) * .55 + sin(td * 71.0) * .25
    val dip = -1.4 * exp(-((td - .6) / .07) * ((td - .6) / .07))
    val high = if (t > .82f) -3.5 * ((td - .82) / .18) else 0.0
    return (bass + ripple + dip + high).toFloat().coerceIn(-17.5f, 11.5f)
}

private fun subwooferDiagnosticResponse(t: Float): Float {
    val td = t.toDouble()
    val rise = -15.0 + 22.3 * (1.0 - exp(-td * 9.5))
    val ripple = sin(td * 31.0) * 1.1 + sin(td * 79.0 + .5) * .55
    val highDrop = if (t > .62f) -14.5 * ((td - .62) / .38) else 0.0
    return (rise + ripple + highDrop).toFloat().coerceIn(-17.5f, 11.5f)
}

private fun acousticNullResponse(t: Float, offset: Float): Float {
    val td = t.toDouble()
    val base = 3.2 + offset + sin(td * 23.0 + offset) * 1.1 + sin(td * 61.0) * .65
    val nullDip = -18.0 * exp(-((td - .52) / .034) * ((td - .52) / .034))
    val high = sin(td * 91.0 + offset * .4) * .8
    return (base + nullDip + high).toFloat().coerceIn(-23.5f, 11.5f)
}

@Composable
private fun DemoFrequencyChart(
    curves: List<DemoChartCurve>,
    modifier: Modifier,
    compact: Boolean,
    minDb: Float = -18f,
    maxDb: Float = 12f,
    showLegend: Boolean = false,
    annotateNull: Boolean = false,
    cyanZeroLine: Boolean = false,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 14.dp else 16.dp))
            .background(Color(0xAE071217))
            .border(1.dp, Color(0xFF344149), RoundedCornerShape(if (compact) 14.dp else 16.dp))
            .padding(if (compact) 5.dp else 7.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = density
            val left = if (compact) 44f * d else 38f * d
            val right = size.width - 8f * d
            val top = (if (showLegend) {
                if (compact) 38f else 48f
            } else {
                if (compact) 22f else 28f
            }) * d
            val bottom = size.height - (if (compact) 34f else 39f) * d
            val plotWidth = right - left
            val plotHeight = bottom - top
            fun dbY(db: Float): Float = top + ((maxDb - db) / (maxDb - minDb)) * plotHeight
            fun frequencyX(hz: Float): Float {
                val normalized = ln((hz / 20f).toDouble()) / ln(1000.0)
                return left + plotWidth * normalized.toFloat()
            }

            val yTicks = if (minDb <= -24f) listOf(12f, 0f, -12f, -24f) else listOf(12f, 6f, 0f, -6f, -12f, -18f)
            yTicks.filter { it in minDb..maxDb }.forEach { db ->
                val y = dbY(db)
                drawLine(
                    color = if (db == 0f && cyanZeroLine) Color(0xFF43D7F8) else Color(0xFF27353D),
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = if (db == 0f) 1.1f * d else .75f * d,
                    pathEffect = if (db == 0f) PathEffect.dashPathEffect(floatArrayOf(5f * d, 5f * d)) else null,
                )
            }
            val xTicks = listOf(20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f, 20000f)
            val minorTicks = listOf(30f, 40f, 60f, 70f, 80f, 90f, 150f, 300f, 400f, 600f, 700f, 800f, 1500f, 3000f, 4000f, 6000f, 7000f, 8000f, 15000f)
            minorTicks.forEach { hz ->
                val x = frequencyX(hz)
                drawLine(Color(0xFF17252D), Offset(x, top), Offset(x, bottom), .65f * d)
            }
            xTicks.forEach { hz ->
                val x = frequencyX(hz)
                drawLine(Color(0xFF26343C), Offset(x, top), Offset(x, bottom), .85f * d)
            }

            fun curvePath(curve: DemoChartCurve): Path = Path().apply {
                repeat(121) { index ->
                    val t = index / 120f
                    val x = left + plotWidth * t
                    val y = dbY(curve.valueAt(t).coerceIn(minDb, maxDb))
                    if (index == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            curves.forEach { curve ->
                val path = curvePath(curve)
                if (curve.fill) {
                    val fillPath = curvePath(curve).apply {
                        lineTo(right, bottom)
                        lineTo(left, bottom)
                        close()
                    }
                    drawPath(
                        fillPath,
                        Brush.verticalGradient(
                            listOf(curve.color.copy(alpha = .22f), curve.color.copy(alpha = .02f)),
                            startY = top,
                            endY = bottom,
                        ),
                    )
                }
                drawPath(path, curve.color.copy(alpha = .15f), style = Stroke(5f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, curve.color, style = Stroke(if (compact) 1.6f * d else 1.8f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            if (annotateNull) {
                val nullX = left + plotWidth * .52f
                val nullY = dbY(-22.5f)
                drawCircle(Color(0xFFFF2F27), 27f * d, Offset(nullX, nullY), style = Stroke(2.3f * d))
                drawLine(
                    Color(0xFFFFC21C),
                    Offset(nullX + 15f * d, nullY - 16f * d),
                    Offset(left + plotWidth * .76f, dbY(-1f)),
                    1.7f * d,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * d, 4f * d)),
                )
            }

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = PrimaryText.copy(alpha = .9f).toArgb()
                textSize = (if (compact) 9.2f else 10.1f) * d
            }
            yTicks.filter { it in minDb..maxDb }.forEach { db ->
                paint.textAlign = android.graphics.Paint.Align.RIGHT
                val label = if (db > 0) "+${db.toInt()}" else db.toInt().toString()
                nativeCanvas.drawText(label, left - 6f * d, dbY(db) + 3.5f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.CENTER
            xTicks.forEach { hz ->
                val label = when (hz) {
                    1000f -> "1k"
                    2000f -> "2k"
                    5000f -> "5k"
                    10000f -> "10k"
                    20000f -> "20k"
                    else -> hz.toInt().toString()
                }
                nativeCanvas.drawText(label, frequencyX(hz), bottom + 18f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.LEFT
            nativeCanvas.drawText("dB", 3f * d, top - 9f * d, paint)
            paint.textAlign = android.graphics.Paint.Align.CENTER
            nativeCanvas.drawText("Hz", left + plotWidth / 2f, bottom + 33f * d, paint)

            if (showLegend) {
                paint.textAlign = android.graphics.Paint.Align.LEFT
                paint.textSize = (if (compact) 10f else 12f) * d
                curves.forEachIndexed { index, curve ->
                    val x = left + index * (if (compact) 90f else 98f) * d
                    val y = if (compact) 14f * d else 18f * d
                    drawRect(curve.color, Offset(x, y), Size(13f * d, 13f * d))
                    nativeCanvas.drawText(curve.label, x + 21f * d, y + 11f * d, paint)
                }
            }
        }
        if (curves.isEmpty()) {
            Text(
                "Sem medição disponível",
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                color = SecondaryText,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BeforeAfterComparisonScreen(onBack: () -> Unit, onSaveDefault: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val validation = remember(runtimeState.measurements, runtimeState.eq15) { SmartEqAdvisor.validateAfter(runtimeState.eq15, runtimeState.measurements) }
    val sourceMeasurements = remember(runtimeState.measurements, runtimeState.eq15.sourceMeasurementIds) {
        if (runtimeState.eq15.sourceMeasurementIds.isEmpty()) runtimeState.measurements
        else runtimeState.measurements.filter { it.id in runtimeState.eq15.sourceMeasurementIds }
    }
    val before = remember(sourceMeasurements, runtimeState.eq15.sourceResponse) {
        if (sourceMeasurements.isEmpty()) runtimeState.eq15.sourceResponse else normalizedResponse(averageSpectrum(sourceMeasurements))
    }
    val measuredAfter = remember(runtimeState.measurements, validation) {
        validation?.let { result -> normalizedResponse(averageSpectrum(runtimeState.measurements.filter { it.coverageSessionId == result.afterSessionId })) }
    }
    val estimatedAfter = remember(before, runtimeState.eq15) { responseWithEq(before, runtimeState.eq15.bands) }
    val after = measuredAfter ?: estimatedAfter
    val improvement = validation?.improvementPercent ?: responseImprovementPercent(before, estimatedAfter)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF0A1A20), AppBackground), Offset(520f, 600f), 1380f))
            .border(1.dp, Color(0xFF3B4B53), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 14.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            SimpleResultHeader("MEDIÇÃO / ESTIMATIVA DE EQ", onBack, landscape)
            Spacer(Modifier.height(if (landscape) 6.dp else 12.dp))
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                    BeforeAfterChart(before, after, validation != null, Modifier.weight(.68f).fillMaxHeight(), true)
                    Column(Modifier.weight(.32f).fillMaxHeight()) {
                        ImprovementCard(improvement, validation != null, Modifier.weight(1f).fillMaxWidth(), true)
                        Spacer(Modifier.height(12.dp))
                        SaveAsDefaultButton({ runtime.saveOrUpdateProfile("Padrão", SoundProfileKind.CUSTOM); onSaveDefault() }, true)
                    }
                }
            } else {
                BeforeAfterChart(before, after, validation != null, Modifier.fillMaxWidth().weight(1f), false)
                Spacer(Modifier.height(14.dp))
                ImprovementCard(improvement, validation != null, Modifier.fillMaxWidth().height(105.dp), false)
                Spacer(Modifier.height(14.dp))
                SaveAsDefaultButton({ runtime.saveOrUpdateProfile("Padrão", SoundProfileKind.CUSTOM); onSaveDefault() }, false)
            }
        }
    }
}

@Composable
private fun BeforeAfterChart(before: List<SpectrumBin>, after: List<SpectrumBin>, measuredAfter: Boolean, modifier: Modifier, compact: Boolean) {
    DemoFrequencyChart(
        curves = listOf(
            DemoChartCurve("Medição", Color(0xFFFF352F), spectrumCurve(before)),
            DemoChartCurve(if (measuredAfter) "Pós-medição real" else "Estimativa matemática", Accent, spectrumCurve(after)),
        ),
        modifier = modifier,
        compact = compact,
        showLegend = true,
    )
}

@Composable
private fun ImprovementCard(improvement: Int?, measured: Boolean, modifier: Modifier, compact: Boolean) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xB909151A))
            .border(1.dp, CardBorder, RoundedCornerShape(15.dp))
            .padding(horizontal = if (compact) 16.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(if (compact) 48.dp else 54.dp).border(1.dp, Accent.copy(alpha = .45f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) { SummaryChartGlyph(compact = false) }
        Spacer(Modifier.width(16.dp))
        Text(if (measured) "Melhoria pós-medição" else "Estimativa — refaça as 7 medições", color = PrimaryText, fontSize = if (compact) 18.sp else 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(improvement?.let { "${if (it > 0) "+" else ""}$it%" } ?: "Sem dados", color = if ((improvement ?: 0) >= 0) Accent else Color(0xFFFF4A3F), fontSize = if (compact) 28.sp else 31.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(9.dp))
        Text("↑", color = Accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SaveAsDefaultButton(onClick: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().height(if (compact) 58.dp else 67.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF67A922), Color(0xFF83B82C), Color(0xFF69A923))))
            .border(1.dp, Color(0xFF93CF39), RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClickLabel = "Salvar como Padrão", onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaveEqualizerGlyph(compact = compact)
        Spacer(Modifier.width(14.dp))
        Text("Salvar como Padrão", color = Color.White, fontSize = if (compact) 19.sp else 21.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SimpleResultHeader(title: String, onBack: () -> Unit, compact: Boolean) {
    Box(Modifier.fillMaxWidth().height(if (compact) 45.dp else 58.dp)) {
        Box(
            Modifier.size(if (compact) 42.dp else 48.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) { GuidedBackGlyph(compact) }
        Text(
            title,
            Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = if (compact) 48.dp else 52.dp),
            color = PrimaryText,
            fontSize = if (compact) 20.sp else if (title.length > 22) 13.sp else 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun SubwooferDiagnosticScreen(onBack: () -> Unit, onNext: () -> Unit) {
    val runtimeState by LocalSoundRuntime.current.runtimeState.collectAsStateWithLifecycle()
    val response = remember(runtimeState.measurements) { normalizedResponse(averageSpectrum(runtimeState.measurements)) }
    val usefulRange = remember(response) { usefulLowFrequencyRange(response) }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF081922), AppBackground), Offset(520f, 560f), 1380f))
            .statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 18.dp).padding(top = 8.dp, bottom = 14.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            SimpleResultHeader("DIAGNÓSTICO DO SUBWOOFER", onBack, landscape)
            Spacer(Modifier.height(if (landscape) 6.dp else 12.dp))
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                    SubwooferResponseChart(response, Modifier.weight(.64f).fillMaxHeight(), true)
                    Column(Modifier.weight(.36f).fillMaxHeight()) {
                        UsefulRangeCard(usefulRange, Modifier.fillMaxWidth().weight(.7f), true)
                        Spacer(Modifier.height(10.dp))
                        SubwooferWarningCard(usefulRange, Modifier.fillMaxWidth().weight(1.2f), true)
                        Spacer(Modifier.height(10.dp))
                        NextIntegrationButton(onNext, true)
                    }
                }
            } else {
                SubwooferResponseChart(response, Modifier.fillMaxWidth().weight(1f), false)
                Spacer(Modifier.height(13.dp))
                UsefulRangeCard(usefulRange, Modifier.fillMaxWidth().height(112.dp), false)
                Spacer(Modifier.height(13.dp))
                SubwooferWarningCard(usefulRange, Modifier.fillMaxWidth().height(169.dp), false)
                Spacer(Modifier.height(14.dp))
                NextIntegrationButton(onNext, false)
            }
        }
    }
}

@Composable
private fun SubwooferResponseChart(response: List<SpectrumBin>, modifier: Modifier, compact: Boolean) {
    DemoFrequencyChart(
        if (response.isEmpty()) emptyList() else listOf(DemoChartCurve("Graves medidos", Color(0xFF45D8FF), spectrumCurve(response), fill = true)),
        modifier, compact, cyanZeroLine = true,
    )
}

@Composable
private fun UsefulRangeCard(range: Pair<Int, Int>?, modifier: Modifier, compact: Boolean) {
    Column(
        modifier.clip(RoundedCornerShape(15.dp)).background(Color(0xB509151A)).border(1.dp, CardBorder, RoundedCornerShape(15.dp))
            .padding(horizontal = if (compact) 17.dp else 19.dp, vertical = if (compact) 13.dp else 17.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Faixa útil detectada", color = SecondaryText, fontSize = if (compact) 16.sp else 18.sp)
        Spacer(Modifier.height(8.dp))
        Text(range?.let { "${it.first} Hz - ${it.second} Hz" } ?: "Sem medição", color = Color(0xFF35C8F5), fontSize = if (compact) 26.sp else 29.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SubwooferWarningCard(range: Pair<Int, Int>?, modifier: Modifier, compact: Boolean) {
    Row(
        modifier.clip(RoundedCornerShape(15.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF251011), Color(0xFF1B0D0E))))
            .border(1.dp, Color(0xFFCF302E), RoundedCornerShape(15.dp)).padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CrossoverWarningGlyph(compact)
        Spacer(Modifier.width(15.dp))
        Text(
            when {
                range == null -> "Ainda não existe medição suficiente para avaliar a faixa grave."
                range.first > 35 -> "O sistema medido perde resposta abaixo de ${range.first} Hz.\n\nNão tente compensar uma limitação física com ganho excessivo de EQ."
                else -> "A resposta grave medida alcança ${range.first} Hz. Confirme o resultado ouvindo o sistema em volume seguro."
            },
            color = PrimaryText,
            fontSize = if (compact) 15.sp else 17.sp,
            lineHeight = if (compact) 20.sp else 24.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun NextIntegrationButton(onClick: () -> Unit, compact: Boolean) {
    Box(
        Modifier.fillMaxWidth().height(if (compact) 57.dp else 67.dp).clip(RoundedCornerShape(15.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF54BC16), Color(0xFF75D220), Color(0xFF52B815))))
            .border(1.dp, Color(0xFF8BE83A), RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClickLabel = "Próximo: Integração", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("Próximo: Integração", color = Color.White, fontSize = if (compact) 19.sp else 21.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AcousticNullsInfoScreen(onBack: () -> Unit, onUnderstood: () -> Unit) {
    val runtimeState by LocalSoundRuntime.current.runtimeState.collectAsStateWithLifecycle()
    val responses = remember(runtimeState.measurements) {
        runtimeState.measurements.take(3).map { it.position.displayName to normalizedResponse(it.spectrum) }
    }
    val variation = remember(runtimeState.measurements) { spatialVariation(runtimeState.measurements) }
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF0A1A20), AppBackground), Offset(520f, 600f), 1380f))
            .border(1.dp, Color(0xFF3C4A4F), RoundedCornerShape(24.dp))
            .statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 18.dp).padding(top = 8.dp, bottom = 14.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            SimpleResultHeader("NÃO CORRIGIR RUÍDOS ACÚSTICOS", onBack, landscape)
            Spacer(Modifier.height(if (landscape) 6.dp else 11.dp))
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(15.dp)) {
                    Column(Modifier.weight(.64f).fillMaxHeight()) {
                        AcousticStatusCard(variation, true)
                        Spacer(Modifier.height(8.dp))
                        Text("Descrição Detalhada", color = PrimaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(7.dp))
                        AcousticNullsChart(responses, Modifier.fillMaxWidth().weight(1f), true)
                    }
                    Column(Modifier.weight(.36f).fillMaxHeight()) {
                        AcousticExplanationCard(variation, Modifier.fillMaxWidth().weight(1f), true)
                        Spacer(Modifier.height(11.dp))
                        UnderstoodButton(onUnderstood, true)
                    }
                }
            } else {
                AcousticStatusCard(variation, false)
                Spacer(Modifier.height(14.dp))
                Text("Descrição Detalhada", color = PrimaryText, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(9.dp))
                AcousticNullsChart(responses, Modifier.fillMaxWidth().weight(1f), false)
                Spacer(Modifier.height(13.dp))
                AcousticExplanationCard(variation, Modifier.fillMaxWidth().height(164.dp), false)
                Spacer(Modifier.height(14.dp))
                UnderstoodButton(onUnderstood, false)
            }
        }
    }
}

@Composable
private fun AcousticStatusCard(variation: Pair<Double, Double>?, compact: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(if (compact) 48.dp else 57.dp).clip(RoundedCornerShape(14.dp))
            .background(Color(0xB608151A)).border(1.dp, Accent.copy(alpha = .65f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PolarityStatusGlyph(true, compact)
        Spacer(Modifier.width(13.dp))
        Text(
            when {
                variation == null -> "Aguardando medições comparáveis"
                variation.second > 10.0 -> "Variação localizada detectada"
                else -> "Sem variação crítica detectada"
            },
            color = PrimaryText,
            fontSize = if (compact) 17.sp else 18.sp,
            modifier = Modifier.weight(1f),
        )
        DiagnosticChevron(SecondaryText, compact)
    }
}

@Composable
private fun AcousticNullsChart(responses: List<Pair<String, List<SpectrumBin>>>, modifier: Modifier, compact: Boolean) {
    val colors = listOf(Accent, Color(0xFFFF322C), Color(0xFFFFC21C))
    DemoFrequencyChart(
        curves = responses.mapIndexed { index, item -> DemoChartCurve(item.first, colors[index % colors.size], spectrumCurve(item.second)) },
        modifier = modifier,
        compact = compact,
        minDb = -24f,
        showLegend = responses.isNotEmpty(),
    )
}

@Composable
private fun AcousticExplanationCard(variation: Pair<Double, Double>?, modifier: Modifier, compact: Boolean) {
    Column(
        modifier.clip(RoundedCornerShape(15.dp)).background(Color(0xB509151A)).border(1.dp, Color(0xFF4A514E), RoundedCornerShape(15.dp))
            .padding(horizontal = if (compact) 16.dp else 18.dp, vertical = if (compact) 14.dp else 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            buildAnnotatedString {
                append("Maior diferença entre posições: ")
                withStyle(SpanStyle(color = Accent, fontWeight = FontWeight.Bold)) {
                    append(variation?.let { "${"%.1f".format(it.second)} dB em ${formatFrequency(it.first)}" } ?: "sem dados")
                }
            },
            color = PrimaryText,
            fontSize = if (compact) 16.sp else 17.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(if (compact) 12.dp else 15.dp))
        Text(
            when {
                variation == null -> "Meça pelo menos duas posições para comparar."
                variation.second > 10.0 -> "Pode existir cancelamento ou falta de cobertura localizada."
                else -> "A variação espacial está dentro de uma faixa moderada."
            },
            color = PrimaryText,
            fontSize = if (compact) 14.sp else 16.sp,
        )
        Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append("Aumentar o EQ ") }
                withStyle(SpanStyle(color = Color(0xFFFF3E35), fontWeight = FontWeight.Bold)) { append("NÃO") }
                withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) { append(" resolverá ou pode piorar.") }
            },
            color = SecondaryText,
            fontSize = if (compact) 13.sp else 15.sp,
        )
    }
}

@Composable
private fun UnderstoodButton(onClick: () -> Unit, compact: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(if (compact) 58.dp else 67.dp).clip(RoundedCornerShape(15.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF65A925), Color(0xFF82B92D), Color(0xFF69A723))))
            .border(1.dp, Color(0xFF91CF3C), RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClickLabel = "Entendi", onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PolarityStatusGlyph(true, compact)
        Spacer(Modifier.width(13.dp))
        Text("Entendi", color = Color.White, fontSize = if (compact) 20.sp else 22.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ChurchSoundSplashScreen() {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .border(1.dp, Accent.copy(alpha = .65f), RoundedCornerShape(30.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(if (landscape) 22.dp else 28.dp))
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF10191D), Color(0xFF050A0D)),
                        Offset(maxWidth.value * 1.1f, maxHeight.value * .9f),
                        if (landscape) 1400f else 1050f,
                    ),
                )
                .border(1.dp, Color(0xFF30383D), RoundedCornerShape(if (landscape) 22.dp else 28.dp)),
        ) {
            if (landscape) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 68.dp, vertical = 35.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(70.dp),
                ) {
                    SplashMessage(Modifier.weight(.46f), true)
                    SplashWaveform(Modifier.weight(.54f).height(220.dp), true)
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 34.dp, vertical = 68.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SplashMessage(Modifier.fillMaxWidth(), false)
                    Spacer(Modifier.height(76.dp))
                    SplashWaveform(Modifier.fillMaxWidth().height(235.dp), false)
                    Spacer(Modifier.weight(1f))
                }
            }
            Row(
                Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SplashInfoGlyph()
                Spacer(Modifier.width(10.dp))
                Text("v${BuildConfig.VERSION_NAME}", color = SecondaryText, fontSize = if (landscape) 14.sp else 16.sp)
                Spacer(Modifier.width(22.dp))
                SplashSettingsGlyph()
            }
        }
    }
}

@Composable
private fun SplashMessage(modifier: Modifier, compact: Boolean) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Church Sound AI",
            color = PrimaryText,
            fontSize = if (compact) 25.sp else 27.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (compact) 24.dp else 34.dp))
        Text(
            "Ferramentas de áudio para",
            color = SecondaryText,
            fontSize = if (compact) 18.sp else 22.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "servir com mais clareza.",
            color = PrimaryText,
            fontSize = if (compact) 20.sp else 23.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun SplashWaveform(modifier: Modifier, compact: Boolean) {
    Canvas(modifier) {
        val heights = listOf(.05f, .09f, .17f, .32f, .57f, .35f, .19f, .1f, .15f, .36f, .53f, .9f, .52f, .38f, .19f, .09f, .14f, .29f, .65f, .28f, .14f, .08f, .12f, .35f, .6f, .32f, .16f, .08f, .05f)
        val usable = size.width * .89f
        val spacing = usable / (heights.size - 1)
        val start = (size.width - usable) / 2f
        heights.forEachIndexed { index, fraction ->
            val x = start + spacing * index
            val h = size.height * fraction * if (compact) .82f else .68f
            drawLine(
                color = Color(0xFFB3F300),
                start = Offset(x, center.y - h / 2f),
                end = Offset(x, center.y + h / 2f),
                strokeWidth = (if (compact) 4.2f else 4.7f) * density,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFF5A8E0D).copy(alpha = .23f),
                start = Offset(x, center.y + h / 2f + 5f * density),
                end = Offset(x, center.y + h / 2f + h * .42f),
                strokeWidth = 3f * density,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun SplashInfoGlyph() {
    Canvas(Modifier.size(25.dp)) {
        drawCircle(SecondaryText, size.minDimension * .43f, center, style = Stroke(1.5f * density))
        drawCircle(SecondaryText, 1.2f * density, Offset(center.x, size.height * .31f))
        drawLine(SecondaryText, Offset(center.x, size.height * .43f), Offset(center.x, size.height * .69f), 1.7f * density, StrokeCap.Round)
    }
}

@Composable
private fun SplashSettingsGlyph() {
    Canvas(Modifier.size(31.dp)) {
        drawCircle(SecondaryText, size.minDimension * .31f, center, style = Stroke(1.8f * density))
        drawCircle(SecondaryText, size.minDimension * .1f, center, style = Stroke(1.8f * density))
        repeat(8) { index ->
            val angle = Math.PI * index / 4.0
            val inner = size.minDimension * .35f
            val outer = size.minDimension * .47f
            drawLine(
                SecondaryText,
                Offset(center.x + kotlin.math.cos(angle).toFloat() * inner, center.y + sin(angle).toFloat() * inner),
                Offset(center.x + kotlin.math.cos(angle).toFloat() * outer, center.y + sin(angle).toFloat() * outer),
                2f * density,
                StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun MicrophoneAssetSelectionScreen(
    channelNames: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onBack: () -> Unit,
    onCalibrate: () -> Unit,
    onCreateChannel: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF081922), AppBackground), Offset(520f, 650f), 1380f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(if (landscape) 44.dp else 61.dp)) {
                Box(
                    Modifier.size(if (landscape) 40.dp else 48.dp).clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                        .align(Alignment.CenterStart),
                    contentAlignment = Alignment.Center,
                ) { GuidedBackGlyph(landscape) }
                Text(
                    "ASSET/CANAL DE MICROFONE",
                    Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 50.dp),
                    color = PrimaryText,
                    fontSize = if (landscape) 17.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(if (landscape) 7.dp else 14.dp))
            if (landscape) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        channelNames.take(4).forEachIndexed { index, name ->
                            ChannelAssetCard(name, selectedIndex == index, true, Modifier.weight(1f)) { onSelect(index) }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        channelNames.drop(4).forEachIndexed { offset, name ->
                            val index = offset + 4
                            ChannelAssetCard(name, selectedIndex == index, true, Modifier.weight(1f)) { onSelect(index) }
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (channelNames.isEmpty()) {
                        EmptyRuntimeCard("Nenhum canal salvo", "Crie um canal real e depois salve o HPF ou a banda paramétrica nele.", false, Modifier.fillMaxWidth())
                    }
                    channelNames.forEachIndexed { index, name ->
                        ChannelAssetCard(name, selectedIndex == index, false, Modifier.weight(1f)) { onSelect(index) }
                    }
                }
            }
            Spacer(Modifier.height(if (landscape) 10.dp else 15.dp))
            IntegrationActionButton(if (channelNames.isEmpty()) "Criar Canal" else "Ajustar Canal Selecionado", if (channelNames.isEmpty()) onCreateChannel else onCalibrate, landscape)
        }
    }
}

@Composable
private fun ChannelAssetCard(name: String, selected: Boolean, compact: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 14.dp else 16.dp))
            .background(
                if (selected) Brush.horizontalGradient(listOf(Color(0xFF163413), Color(0xFF0B1715), Color(0xFF0A1216)))
                else Brush.horizontalGradient(listOf(Color(0xFF0B141A), Color(0xFF101923), Color(0xFF0B141A))),
            )
            .border(
                1.dp,
                if (selected) Accent else CardBorder,
                RoundedCornerShape(if (compact) 14.dp else 16.dp),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 14.dp else 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(if (compact) 40.dp else 47.dp)
                .clip(RoundedCornerShape(if (compact) 12.dp else 14.dp))
                .background(if (selected) Brush.radialGradient(listOf(Color(0xFFA7F347), Color(0xFF64BD25))) else Brush.linearGradient(listOf(Color(0xFF111B22), Color(0xFF0B1318))))
                .border(1.dp, if (selected) Accent else SecondaryText, RoundedCornerShape(if (compact) 12.dp else 14.dp)),
            contentAlignment = Alignment.Center,
        ) { ChannelMicrophoneGlyph(if (selected) Color(0xFF061006) else SecondaryText, compact) }
        Spacer(Modifier.width(if (compact) 14.dp else 18.dp))
        Text(
            name,
            color = PrimaryText,
            fontSize = if (compact) 17.sp else 21.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
        Spacer(Modifier.weight(1f))
        if (selected) ChannelChevronGlyph(compact)
    }
}

@Composable
private fun ChannelMicrophoneGlyph(color: Color, compact: Boolean) {
    Canvas(Modifier.size(if (compact) 24.dp else 29.dp)) {
        val stroke = 2f * density
        drawRoundRect(
            color,
            Offset(size.width * .34f, size.height * .08f),
            Size(size.width * .32f, size.height * .52f),
            CornerRadius(size.width * .16f),
            style = Stroke(stroke),
        )
        val cradle = Path().apply {
            moveTo(size.width * .19f, size.height * .44f)
            quadraticTo(size.width * .19f, size.height * .73f, center.x, size.height * .73f)
            quadraticTo(size.width * .81f, size.height * .73f, size.width * .81f, size.height * .44f)
        }
        drawPath(cradle, color, style = Stroke(stroke, cap = StrokeCap.Round))
        drawLine(color, Offset(center.x, size.height * .73f), Offset(center.x, size.height * .9f), stroke)
        drawLine(color, Offset(size.width * .34f, size.height * .9f), Offset(size.width * .66f, size.height * .9f), stroke, StrokeCap.Round)
    }
}

@Composable
private fun ChannelChevronGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 22.dp else 27.dp)) {
        val p = Path().apply {
            moveTo(size.width * .31f, size.height * .16f)
            lineTo(size.width * .68f, center.y)
            lineTo(size.width * .31f, size.height * .84f)
        }
        drawPath(p, Accent, style = Stroke(2.3f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun channelFilterResponse(filter: String, frequencyHz: Int, gainDb: Int): (Float) -> Float = { t ->
    val hz = 20.0 * 1000.0.pow(t.toDouble())
    when (filter) {
        "HPF" -> if (hz >= frequencyHz) 0f else (12.0 * (ln(hz / frequencyHz) / ln(2.0))).toFloat().coerceAtLeast(-12f)
        else -> {
            val distanceOctaves = ln(hz / frequencyHz) / ln(2.0)
            (gainDb * exp(-0.5 * (distanceOctaves / .7) * (distanceOctaves / .7))).toFloat().coerceIn(-12f, 12f)
        }
    }
}

@Composable
private fun PastorChannelEqScreen(channelName: String, onBack: () -> Unit, onSave: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val channelId = remember(channelName) { channelName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-') }
    val persisted = runtimeState.channelEqs.firstOrNull { it.channelId == channelId }
    var gainDb by rememberSaveable(persisted?.updatedAtEpochMillis) { mutableIntStateOf(persisted?.bands?.firstOrNull()?.gainDb?.roundToInt() ?: 0) }
    var frequencyHz by rememberSaveable(persisted?.updatedAtEpochMillis) { mutableIntStateOf((persisted?.highPassHz ?: persisted?.bands?.firstOrNull()?.frequencyHz ?: 100.0).roundToInt()) }
    val filters = listOf("HPF", "Bell")
    var filterIndex by rememberSaveable(persisted?.updatedAtEpochMillis) { mutableIntStateOf(if (persisted?.highPassHz != null) 0 else 1) }
    val saveChannel = {
        runtime.saveChannelEq(
            ChannelEqSettings(
                channelId = channelId,
                channelName = channelName,
                highPassHz = frequencyHz.toDouble().takeIf { filters[filterIndex] == "HPF" },
                bands = if (filters[filterIndex] == "Bell") listOf(ParametricEqBand(frequencyHz.toDouble(), gainDb.toDouble(), 1.0)) else emptyList(),
                updatedAtEpochMillis = System.currentTimeMillis(),
            ),
        )
        onSave()
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF071A17), AppBackground), Offset(500f, 700f), 1420f))
            .border(1.dp, Accent.copy(alpha = .5f), RoundedCornerShape(25.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            ChannelEqHeader(onBack, landscape)
            Spacer(Modifier.height(if (landscape) 5.dp else 10.dp))
            Text(
                "EQ DO CANAL - ${channelName.substringBefore(" (").uppercase()}",
                Modifier.fillMaxWidth(),
                color = PrimaryText,
                fontSize = if (landscape) 18.sp else 21.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(if (landscape) 8.dp else 17.dp))
            if (landscape) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    PastorEqChart(filters[filterIndex], frequencyHz, gainDb, Modifier.weight(.63f).fillMaxHeight(), true)
                    Column(Modifier.weight(.37f).fillMaxHeight()) {
                        PastorEqControlCard(
                            filters[filterIndex], frequencyHz, gainDb, true,
                            onFilterClick = { filterIndex = (filterIndex + 1) % filters.size },
                            onFrequencyClick = { frequencyHz = if (frequencyHz >= 10_000) 40 else (frequencyHz * 1.25).roundToInt() },
                            onGainClick = { gainDb = if (gainDb >= 12) -12 else gainDb + 1 },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                        Spacer(Modifier.height(10.dp))
                        IntegrationActionButton("Salvar no app", saveChannel, true)
                    }
                }
            } else {
                PastorEqChart(filters[filterIndex], frequencyHz, gainDb, Modifier.fillMaxWidth().weight(1f), false)
                Spacer(Modifier.height(15.dp))
                PastorEqControlCard(
                    filters[filterIndex], frequencyHz, gainDb, false,
                    onFilterClick = { filterIndex = (filterIndex + 1) % filters.size },
                    onFrequencyClick = { frequencyHz = if (frequencyHz >= 10_000) 40 else (frequencyHz * 1.25).roundToInt() },
                    onGainClick = { gainDb = if (gainDb >= 12) -12 else gainDb + 1 },
                    modifier = Modifier.fillMaxWidth().height(170.dp),
                )
                Spacer(Modifier.height(18.dp))
                IntegrationActionButton("Salvar no app", saveChannel, false)
            }
        }
    }
}

@Composable
private fun ChannelEqHeader(onBack: () -> Unit, compact: Boolean) {
    Box(Modifier.fillMaxWidth().height(if (compact) 42.dp else 54.dp)) {
        Box(
            Modifier.size(if (compact) 39.dp else 45.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) { GuidedBackGlyph(compact) }
        Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
            ChannelBrandWaveGlyph(compact)
            Spacer(Modifier.width(9.dp))
            Text("church sound ", color = SecondaryText, fontSize = if (compact) 15.sp else 16.sp, fontWeight = FontWeight.SemiBold)
            Text("AI", color = Accent, fontSize = if (compact) 15.sp else 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ChannelBrandWaveGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 29.dp else 34.dp)) {
        val heights = listOf(.38f, .72f, .94f, .63f, .31f)
        heights.forEachIndexed { index, fraction ->
            val x = size.width * (.12f + index * .19f)
            drawLine(Accent, Offset(x, center.y - size.height * fraction * .35f), Offset(x, center.y + size.height * fraction * .35f), 2f * density, StrokeCap.Round)
        }
    }
}

@Composable
private fun PastorEqChart(filter: String, frequencyHz: Int, gainDb: Int, modifier: Modifier, compact: Boolean) {
    DemoFrequencyChart(
        curves = listOf(DemoChartCurve("Configuração", Color(0xFFB6F735), channelFilterResponse(filter, frequencyHz, gainDb), fill = true)),
        modifier = modifier,
        compact = compact,
        minDb = -12f,
        maxDb = 12f,
        cyanZeroLine = true,
    )
}

@Composable
private fun PastorEqControlCard(
    filter: String,
    frequencyHz: Int,
    gainDb: Int,
    compact: Boolean,
    onFilterClick: () -> Unit,
    onFrequencyClick: () -> Unit,
    onGainClick: () -> Unit,
    modifier: Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .background(Color(0xBD071216))
            .border(1.dp, Color(0xFF35462F), RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .padding(horizontal = if (compact) 15.dp else 20.dp, vertical = if (compact) 10.dp else 14.dp),
    ) {
        Column(Modifier.align(Alignment.CenterStart).fillMaxHeight(), verticalArrangement = Arrangement.SpaceAround) {
            Text(filter, color = PrimaryText, fontSize = if (compact) 17.sp else 22.sp, fontWeight = FontWeight.Bold)
            Box(Modifier.width(if (compact) 105.dp else 130.dp).height(1.dp).background(CardBorder))
            Text("$frequencyHz Hz", color = PrimaryText, fontSize = if (compact) 17.sp else 22.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            Modifier
                .align(Alignment.Center)
                .size(if (compact) 108.dp else 132.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFF163B17), Color(0xFF071411))))
                .border(1.dp, Accent.copy(alpha = .55f), CircleShape)
                .clickable(role = Role.Button, onClick = onGainClick),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ChannelBrandWaveGlyph(true)
                Text(if (gainDb >= 0) "+$gainDb" else gainDb.toString(), color = Accent, fontSize = if (compact) 30.sp else 37.sp, fontWeight = FontWeight.Bold)
                Text("dB", color = Accent, fontSize = if (compact) 14.sp else 17.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(Modifier.align(Alignment.CenterEnd).fillMaxHeight(), verticalArrangement = Arrangement.SpaceAround) {
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onFilterClick), contentAlignment = Alignment.Center) { ChannelChevronGlyph(compact) }
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onFrequencyClick), contentAlignment = Alignment.Center) { ChannelChevronGlyph(compact) }
        }
    }
}

@Composable
private fun CrossoverSetupScreen(onBack: () -> Unit, onSave: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val response = remember(runtimeState.measurements) { normalizedResponse(averageSpectrum(runtimeState.measurements)) }
    val usefulRange = remember(response) { usefulLowFrequencyRange(response) }
    val calculatedRecommendation = usefulRange?.let { ((it.first + it.second) / 2).coerceIn(40, 200) }
    var crossoverHz by rememberSaveable(runtimeState.crossover.updatedAtEpochMillis) {
        mutableIntStateOf(runtimeState.crossover.crossoverHz?.roundToInt() ?: calculatedRecommendation ?: 80)
    }
    val save = {
        runtime.saveCrossover(crossoverHz.toDouble(), calculatedRecommendation?.toDouble())
        onSave()
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF081A23), AppBackground),
                    Offset(520f, 620f),
                    1380f,
                ),
            )
            .border(1.dp, Color(0xFF48545A), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            IntegrationSetupHeader("CROSSOVER", onBack, landscape)
            if (landscape) {
                Spacer(Modifier.height(7.dp))
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                ) {
                    CrossoverValues(
                        crossoverHz = crossoverHz,
                        measuredRange = usefulRange,
                        calculatedRecommendation = calculatedRecommendation,
                        compact = true,
                        modifier = Modifier.weight(.43f).fillMaxHeight(),
                    )
                    Column(
                        Modifier.weight(.57f).fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CrossoverRangeSlider(
                            crossoverHz = crossoverHz,
                            onValueChange = { crossoverHz = it },
                            compact = true,
                        )
                        Spacer(Modifier.height(14.dp))
                        IntegrationActionButton("Salvar no app", save, true)
                    }
                }
            } else {
                Spacer(Modifier.height(28.dp))
                CrossoverValues(
                    crossoverHz = crossoverHz,
                    measuredRange = usefulRange,
                    calculatedRecommendation = calculatedRecommendation,
                    compact = false,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                CrossoverRangeSlider(
                    crossoverHz = crossoverHz,
                    onValueChange = { crossoverHz = it },
                    compact = false,
                )
                Spacer(Modifier.height(46.dp))
                IntegrationActionButton("Salvar no app", save, false)
            }
        }
    }
}

@Composable
private fun IntegrationSetupHeader(title: String, onBack: () -> Unit, compact: Boolean) {
    Box(Modifier.fillMaxWidth().height(if (compact) 44.dp else 58.dp)) {
        Box(
            Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact)
        }
        Text(
            title,
            modifier = Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 52.dp),
            color = PrimaryText,
            fontSize = if (compact) 18.sp else if (title.length > 22) 14.sp else 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun CrossoverValues(crossoverHz: Int, measuredRange: Pair<Int, Int>?, calculatedRecommendation: Int?, compact: Boolean, modifier: Modifier) {
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Região de Crossover",
                color = SecondaryText,
                fontSize = if (compact) 17.sp else 21.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(if (compact) 5.dp else 12.dp))
            Text(
                measuredRange?.let { "${it.first} Hz - ${it.second} Hz" } ?: "Sem medição",
                color = Color(0xFF35B8FC),
                fontSize = if (compact) 30.sp else 37.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Box(
            Modifier
                .fillMaxWidth(if (compact) .88f else .96f)
                .height(1.dp)
                .background(Color(0xFF3B4A53)),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (calculatedRecommendation != null) "Crossover calculado" else "Crossover selecionado",
                color = SecondaryText,
                fontSize = if (compact) 17.sp else 21.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(if (compact) 4.dp else 10.dp))
            Text(
                "$crossoverHz Hz",
                color = PrimaryText,
                fontSize = if (compact) 38.sp else 50.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun CrossoverRangeSlider(
    crossoverHz: Int,
    onValueChange: (Int) -> Unit,
    compact: Boolean,
) {
    val marks = listOf(40, 60, 80, 100, 120, 140, 160, 180, 200)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            marks.forEach { mark ->
                Text(
                    mark.toString(),
                    modifier = Modifier.weight(1f),
                    color = SecondaryText,
                    fontSize = if (compact) 10.sp else 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Slider(
            value = crossoverHz.toFloat(),
            onValueChange = { value -> onValueChange((value / 10f).roundToInt() * 10) },
            valueRange = 40f..200f,
            steps = 15,
            colors = integrationSliderColors(),
            thumb = { IntegrationSliderThumb(compact) },
        )
        Row(Modifier.fillMaxWidth()) {
            Text("40 Hz", color = SecondaryText, fontSize = if (compact) 12.sp else 14.sp)
            Spacer(Modifier.weight(1f))
            Text("200 Hz", color = SecondaryText, fontSize = if (compact) 12.sp else 14.sp)
        }
    }
}

@Composable
private fun DelayAlignmentScreen(onBack: () -> Unit, onRetest: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    var currentTenths by rememberSaveable(runtimeState.delay.updatedAtEpochMillis) { mutableIntStateOf(((runtimeState.delay.currentDelayMs ?: 0.0) * 10).roundToInt()) }
    var recommendedTenths by rememberSaveable(runtimeState.delay.updatedAtEpochMillis) { mutableIntStateOf(((runtimeState.delay.recommendedDelayMs ?: 0.0) * 10).roundToInt()) }
    val save = {
        runtime.saveDelay(currentTenths / 10.0, recommendedTenths / 10.0)
        onRetest()
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF081922), AppBackground), Offset(520f, 650f), 1380f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            IntegrationSetupHeader("25 - Delay (Alinhamento)", onBack, landscape)
            Spacer(Modifier.height(if (landscape) 8.dp else 18.dp))
            if (landscape) {
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    DelayValueCard(
                        "Delay Atual",
                        currentTenths,
                        -400..200,
                        onValueChange = { currentTenths = it },
                        compact = true,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    DelayValueCard(
                        "Delay Recomendado",
                        recommendedTenths,
                        -100..100,
                        onValueChange = { recommendedTenths = it },
                        compact = true,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            } else {
                DelayValueCard(
                    "Delay Atual",
                    currentTenths,
                    -400..200,
                    onValueChange = { currentTenths = it },
                    compact = false,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                Spacer(Modifier.height(14.dp))
                DelayValueCard(
                    "Delay Recomendado",
                    recommendedTenths,
                    -100..100,
                    onValueChange = { recommendedTenths = it },
                    compact = false,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
            Spacer(Modifier.height(if (landscape) 12.dp else 22.dp))
            IntegrationActionButton("Salvar alinhamento", save, landscape)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun DelayValueCard(
    title: String,
    valueTenths: Int,
    rangeTenths: IntRange,
    onValueChange: (Int) -> Unit,
    compact: Boolean,
    modifier: Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .background(Color(0xB9081116))
            .border(1.dp, Color(0xFF2B3638), RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .padding(horizontal = if (compact) 18.dp else 24.dp, vertical = if (compact) 10.dp else 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Text(
            title,
            color = Color(0xFFB4B09A),
            fontSize = if (compact) 17.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "${valueTenths / 10f} ms",
            color = PrimaryText,
            fontSize = if (compact) 32.sp else 42.sp,
            fontWeight = FontWeight.Medium,
        )
        Slider(
            value = valueTenths.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = rangeTenths.first.toFloat()..rangeTenths.last.toFloat(),
            colors = integrationSliderColors(),
            thumb = { IntegrationSliderThumb(compact) },
        )
        Row(Modifier.fillMaxWidth()) {
            Text(
                "${rangeTenths.first / 10} ms",
                color = SecondaryText,
                fontSize = if (compact) 12.sp else 15.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "${rangeTenths.last / 10} ms",
                color = SecondaryText,
                fontSize = if (compact) 12.sp else 15.sp,
            )
        }
    }
}

@Composable
private fun SubLevelSetupScreen(onBack: () -> Unit, onRetest: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    var currentTenths by rememberSaveable(runtimeState.subLevel.updatedAtEpochMillis) { mutableIntStateOf(((runtimeState.subLevel.currentLevelDb ?: 0.0) * 10).roundToInt()) }
    var recommendedTenths by rememberSaveable(runtimeState.subLevel.updatedAtEpochMillis) { mutableIntStateOf(((runtimeState.subLevel.recommendedLevelDb ?: 0.0) * 10).roundToInt()) }
    val save = {
        runtime.saveSubLevel(currentTenths / 10.0, recommendedTenths / 10.0)
        onRetest()
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF081922), AppBackground), Offset(520f, 650f), 1380f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            IntegrationSetupHeader("NÍVEL DO SUB", onBack, landscape)
            Spacer(Modifier.height(if (landscape) 8.dp else 18.dp))
            if (landscape) {
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SubLevelCard(
                        "Nível Atual",
                        currentTenths,
                        onValueChange = { currentTenths = it },
                        current = true,
                        compact = true,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                    SubLevelCard(
                        "Recomendado",
                        recommendedTenths,
                        onValueChange = { recommendedTenths = it },
                        current = false,
                        compact = true,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            } else {
                SubLevelCard(
                    "Nível Atual",
                    currentTenths,
                    onValueChange = { currentTenths = it },
                    current = true,
                    compact = false,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
                Spacer(Modifier.height(14.dp))
                SubLevelCard(
                    "Recomendado",
                    recommendedTenths,
                    onValueChange = { recommendedTenths = it },
                    current = false,
                    compact = false,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
            Spacer(Modifier.height(if (landscape) 12.dp else 22.dp))
            IntegrationActionButton("Salvar nível", save, landscape)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun SubLevelCard(
    title: String,
    valueTenths: Int,
    onValueChange: (Int) -> Unit,
    current: Boolean,
    compact: Boolean,
    modifier: Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .background(Color(0xB9081116))
            .border(1.dp, Color(0xFF40515B), RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .padding(horizontal = if (compact) 18.dp else 24.dp, vertical = if (compact) 10.dp else 18.dp),
    ) {
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SubLevelKindGlyph(current, compact)
                Spacer(Modifier.width(10.dp))
                Text(
                    title,
                    color = SecondaryText,
                    fontSize = if (compact) 17.sp else 21.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (current) {
                    Spacer(Modifier.weight(1f))
                    SubLevelCheckGlyph(compact)
                }
            }
            Text(
                "${valueTenths / 10f} dB",
                color = Color(0xFF92E829),
                fontSize = if (compact) 32.sp else 43.sp,
                fontWeight = FontWeight.Medium,
            )
            Slider(
                value = valueTenths.toFloat(),
                onValueChange = { onValueChange(it.roundToInt()) },
                valueRange = -60f..60f,
                colors = integrationSliderColors(),
                thumb = { IntegrationSliderThumb(compact) },
            )
            Row(Modifier.fillMaxWidth()) {
                Text("-6 dB", color = SecondaryText, fontSize = if (compact) 12.sp else 15.sp)
                Spacer(Modifier.weight(1f))
                Text("+6 dB", color = SecondaryText, fontSize = if (compact) 12.sp else 15.sp)
            }
        }
    }
}

@Composable
private fun SubLevelKindGlyph(current: Boolean, compact: Boolean) {
    Canvas(Modifier.size(if (compact) 27.dp else 34.dp)) {
        val c = Accent
        if (current) {
            val widths = listOf(.2f, .42f, .64f, .86f)
            widths.forEachIndexed { index, x ->
                val top = size.height * (0.64f - index * .13f)
                drawLine(c, Offset(size.width * x, size.height * .82f), Offset(size.width * x, top), 2.2f * density, StrokeCap.Round)
            }
        } else {
            drawCircle(c, size.minDimension * .28f, center, style = Stroke(2f * density))
            drawCircle(c, size.minDimension * .08f, center)
            drawLine(c, Offset(center.x, 0f), Offset(center.x, size.height * .22f), 2f * density)
            drawLine(c, Offset(center.x, size.height), Offset(center.x, size.height * .78f), 2f * density)
            drawLine(c, Offset(0f, center.y), Offset(size.width * .22f, center.y), 2f * density)
            drawLine(c, Offset(size.width, center.y), Offset(size.width * .78f, center.y), 2f * density)
        }
    }
}

@Composable
private fun SubLevelCheckGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 33.dp else 42.dp)) {
        drawCircle(Color(0xFF4DBB2A), size.minDimension * .42f, center)
        drawCircle(Accent, size.minDimension * .48f, center, style = Stroke(1.5f * density))
        val p = Path().apply {
            moveTo(size.width * .31f, size.height * .52f)
            lineTo(size.width * .45f, size.height * .66f)
            lineTo(size.width * .72f, size.height * .36f)
        }
        drawPath(p, Color.White, style = Stroke(2.3f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun integrationSliderColors() = SliderDefaults.colors(
    thumbColor = Color(0xFF78D326),
    activeTrackColor = Color(0xFF8DE83B),
    inactiveTrackColor = Color(0xFF30383E),
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

@Composable
private fun IntegrationSliderThumb(compact: Boolean) {
    Box(
        Modifier
            .size(if (compact) 25.dp else 29.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(Color(0xFF8CE63A), Color(0xFF63BE23)),
                ),
            )
            .border(2.dp, Color.White, CircleShape),
    )
}

@Composable
private fun IntegrationActionButton(text: String, onClick: () -> Unit, compact: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(if (compact) 56.dp else 68.dp)
            .clip(RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF5EB91B), Color(0xFF7DC42B), Color(0xFF58AD19))))
            .border(1.dp, Color(0xFF9AE746), RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = Color.White,
            fontSize = if (compact) 18.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PaSubIntegrationScreen(onBack: () -> Unit, onViewDetails: () -> Unit) {
    val runtimeState by LocalSoundRuntime.current.runtimeState.collectAsStateWithLifecycle()
    val response = remember(runtimeState.measurements) { normalizedResponse(averageSpectrum(runtimeState.measurements)) }
    val range = remember(response) { usefulLowFrequencyRange(response) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF091A22), AppBackground),
                    center = Offset(530f, 650f),
                    radius = 1380f,
                ),
            )
            .border(1.dp, Color(0xFF46616B), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            PaSubIntegrationHeader(onBack = onBack, compact = landscape)
            if (landscape) {
                PaSubIntegrationLandscapeContent(response, range, runtimeState.crossover.crossoverHz, onViewDetails)
            } else {
                PaSubIntegrationPortraitContent(response, range, runtimeState.crossover.crossoverHz, onViewDetails)
            }
        }
    }
}

@Composable
private fun PaSubIntegrationHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 45.dp else 58.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "INTEGRAÇÃO PA • SUBWOOFER",
            modifier = Modifier.align(Alignment.Center),
            color = PrimaryText,
            fontSize = if (compact) 18.sp else 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ColumnScope.PaSubIntegrationPortraitContent(response: List<SpectrumBin>, range: Pair<Int, Int>?, crossoverHz: Double?, onViewDetails: () -> Unit) {
    Spacer(Modifier.height(13.dp))
    PaSubIntegrationChart(
        response = response,
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        compact = false,
    )
    Spacer(Modifier.height(16.dp))
    CrossoverWarningCard(
        range = range,
        crossoverHz = crossoverHz,
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
        compact = false,
    )
    Spacer(Modifier.height(16.dp))
    ViewIntegrationDetailsButton(onClick = onViewDetails, compact = false)
}

@Composable
private fun PaSubIntegrationLandscapeContent(response: List<SpectrumBin>, range: Pair<Int, Int>?, crossoverHz: Double?, onViewDetails: () -> Unit) {
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PaSubIntegrationChart(
            response = response,
            modifier = Modifier
                .weight(.69f)
                .fillMaxHeight(),
            compact = true,
        )
        Column(
            modifier = Modifier
                .weight(.31f)
                .fillMaxHeight(),
        ) {
            CrossoverWarningCard(
                range = range,
                crossoverHz = crossoverHz,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                compact = true,
            )
            Spacer(Modifier.height(14.dp))
            ViewIntegrationDetailsButton(onClick = onViewDetails, compact = true)
        }
    }
}

private fun paIntegrationDb(t: Float): Float {
    val td = t.toDouble()
    val bassDelta = (td - .16) / .105
    val bass = 6.1 * exp(-(bassDelta * bassDelta))
    val midDelta = (td - .61) / .16
    val midLift = 2.2 * exp(-(midDelta * midDelta))
    val highDrop = if (t > .72f) -5.1 * ((td - .72) / .28) else 0.0
    val ripple = sin(td * 36.0) * .55 + sin(td * 79.0 + .4) * .28
    return (-2.2 + bass + midLift + ripple + highDrop).toFloat().coerceIn(-17.5f, 11.5f)
}

private fun subIntegrationDb(t: Float): Float {
    val td = t.toDouble()
    val rise = -10.2 + 10.1 * (1.0 - exp(-td * 12.0))
    val crossoverDelta = (td - .21) / .06
    val crossoverLift = .65 * exp(-(crossoverDelta * crossoverDelta))
    val ripple = sin(td * 31.0 + 1.2) * .35
    val highDrop = if (t > .76f) -4.2 * ((td - .76) / .24) else 0.0
    return (rise + crossoverLift + ripple + highDrop).toFloat().coerceIn(-17.5f, 11.5f)
}

private fun sumIntegrationDb(t: Float): Float {
    val td = t.toDouble()
    val bassDelta = (td - .15) / .105
    val bass = 5.0 * exp(-(bassDelta * bassDelta))
    val midDelta = (td - .62) / .16
    val midLift = 2.0 * exp(-(midDelta * midDelta))
    val cancellationDelta = (td - .2) / .035
    val cancellation = -2.0 * exp(-(cancellationDelta * cancellationDelta))
    val highDrop = if (t > .72f) -4.0 * ((td - .72) / .28) else 0.0
    val ripple = sin(td * 34.0 + .55) * .42 + sin(td * 73.0) * .18
    return (-3.0 + bass + midLift + cancellation + ripple + highDrop).toFloat().coerceIn(-17.5f, 11.5f)
}

@Composable
private fun PaSubIntegrationChart(response: List<SpectrumBin>, modifier: Modifier, compact: Boolean) {
    val series = if (response.isEmpty()) emptyList() else listOf(
        Triple("SISTEMA MEDIDO", Color(0xFFFFC21C), spectrumCurve(response)),
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 15.dp else 17.dp))
            .background(Color(0xB2071117))
            .border(1.dp, Color(0xFF126177), RoundedCornerShape(if (compact) 15.dp else 17.dp))
            .padding(if (compact) 5.dp else 7.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = density
            val left = 42f * d
            val right = size.width - 7f * d
            val top = if (compact) 60f * d else 68f * d
            val bottom = size.height - if (compact) 35f * d else 41f * d
            val plotWidth = right - left
            val plotHeight = bottom - top
            fun dbY(db: Float): Float = top + ((12f - db) / 30f) * plotHeight
            fun frequencyX(hz: Float): Float {
                val normalized = ln((hz / 20f).toDouble()) / ln(1000.0)
                return left + plotWidth * normalized.toFloat()
            }

            drawRect(Color(0xFF071116), Offset(left, top), Size(plotWidth, plotHeight))
            drawRect(Color(0xFF3A464D), Offset(left, top), Size(plotWidth, plotHeight), style = Stroke(1f * d))
            val yTicks = listOf(12f, 6f, 0f, -6f, -12f, -18f)
            yTicks.forEach { db ->
                val y = dbY(db)
                drawLine(
                    color = if (db == 0f) PrimaryText.copy(alpha = .78f) else Color(0xFF29363D),
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = if (db == 0f) 1.1f * d else .8f * d,
                    pathEffect = if (db == 0f) PathEffect.dashPathEffect(floatArrayOf(5f * d, 5f * d)) else null,
                )
            }
            val xTicks = listOf(20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f, 20000f)
            val minorTicks = listOf(
                30f, 40f, 60f, 70f, 80f, 90f, 150f, 300f, 400f, 600f, 700f,
                800f, 900f, 1500f, 3000f, 4000f, 6000f, 7000f, 8000f, 9000f, 15000f,
            )
            minorTicks.forEach { hz ->
                drawLine(Color(0xFF1B2930), Offset(frequencyX(hz), top), Offset(frequencyX(hz), bottom), .65f * d)
            }
            xTicks.forEach { hz ->
                drawLine(Color(0xFF2A373E), Offset(frequencyX(hz), top), Offset(frequencyX(hz), bottom), .85f * d)
            }

            series.forEach { (_, color, valueAt) ->
                val path = Path()
                repeat(97) { index ->
                    val t = index / 96f
                    val x = left + plotWidth * t
                    val y = dbY(valueAt(t))
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, color.copy(alpha = .16f), style = Stroke(5f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, color, style = Stroke(if (compact) 1.6f * d else 1.8f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = PrimaryText.copy(alpha = .9f).toArgb()
                textSize = (if (compact) 9.3f else 10.4f) * d
            }
            yTicks.forEach { db ->
                paint.textAlign = android.graphics.Paint.Align.RIGHT
                val label = if (db > 0) "+${db.toInt()}" else db.toInt().toString()
                nativeCanvas.drawText(label, left - 6f * d, dbY(db) + 4f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.CENTER
            xTicks.forEach { hz ->
                val label = when (hz) {
                    1000f -> "1k"
                    2000f -> "2k"
                    5000f -> "5k"
                    10000f -> "10k"
                    20000f -> "20k"
                    else -> hz.toInt().toString()
                }
                nativeCanvas.drawText(label, frequencyX(hz), bottom + 18f * d, paint)
            }
            paint.textAlign = android.graphics.Paint.Align.LEFT
            nativeCanvas.drawText("dB", 3f * d, top - 42f * d, paint)
            paint.textAlign = android.graphics.Paint.Align.CENTER
            nativeCanvas.drawText("Hz", left + plotWidth / 2f, bottom + 34f * d, paint)
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = if (compact) 9.dp else 11.dp, end = if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        ) {
            series.forEach { (label, color, _) ->
                AverageLegendItem(label = label, color = color, dashed = false, compact = compact)
            }
        }
        if (series.isEmpty()) {
            Text("Sem medição conjunta disponível", Modifier.align(Alignment.Center).padding(24.dp), color = SecondaryText, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun CrossoverWarningCard(range: Pair<Int, Int>?, crossoverHz: Double?, modifier: Modifier, compact: Boolean) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(15.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF241014), Color(0xFF1C1011), Color(0xFF1A0D0F)),
                ),
            )
            .border(1.dp, Color(0xFFD32E37).copy(alpha = .85f), RoundedCornerShape(15.dp))
            .padding(horizontal = if (compact) 14.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CrossoverWarningGlyph(compact = compact)
        Spacer(Modifier.width(if (compact) 14.dp else 17.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = range?.let { "Faixa grave útil: ${it.first} - ${it.second} Hz" } ?: "Faixa grave ainda não medida",
                color = PrimaryText,
                fontSize = if (compact) 14.sp else 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(Modifier.height(if (compact) 5.dp else 8.dp))
            Text(
                text = crossoverHz?.let { "Crossover salvo no app: ${"%.0f".format(it)} Hz. A separação PA/SUB exige medições individuais." }
                    ?: "Configure o crossover depois de medir o sistema. A tela não inventa separação entre PA e SUB.",
                color = SecondaryText,
                fontSize = if (compact) 13.sp else 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun CrossoverWarningGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 43.dp else 50.dp)) {
        val triangle = Path().apply {
            moveTo(center.x, size.height * .08f)
            lineTo(size.width * .94f, size.height * .88f)
            quadraticTo(size.width * .98f, size.height * .96f, size.width * .84f, size.height * .96f)
            lineTo(size.width * .16f, size.height * .96f)
            quadraticTo(size.width * .02f, size.height * .96f, size.width * .06f, size.height * .88f)
            close()
        }
        drawPath(
            triangle,
            Brush.verticalGradient(listOf(Color(0xFFFFC533), Color(0xFFFF9725))),
        )
        drawLine(Color(0xFF241405), Offset(center.x, size.height * .34f), Offset(center.x, size.height * .63f), 4f, StrokeCap.Round)
        drawCircle(Color(0xFF241405), size.width * .045f, Offset(center.x, size.height * .79f))
    }
}

@Composable
private fun ViewIntegrationDetailsButton(onClick: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 57.dp else 67.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF5AAC1C), Color(0xFF79BD2D), Color(0xFF58A91B)),
                ),
            )
            .border(1.dp, Color(0xFF93DC46), RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SummaryChartGlyph(compact = true)
        Spacer(Modifier.width(14.dp))
        Text(
            text = "Ver Detalhes",
            color = Color.White,
            fontSize = if (compact) 19.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private data class PolarityTestResult(
    val name: String,
    val status: String,
    val correct: Boolean?,
)

private val polarityTestResults = listOf(
    PolarityTestResult("PA Esquerda", "Não testado", null),
    PolarityTestResult("PA Direita", "Não testado", null),
    PolarityTestResult("Subwoofer", "Não testado", null),
)

private enum class PolarityNavigationIcon { SIGNAL, POLARITY, CALIBRATION, SETTINGS }

@Composable
private fun PolarityPhaseScreen(onBack: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val generatorState by runtime.generatorState.collectAsStateWithLifecycle()
    val fontScale = LocalDensity.current.fontScale
    val signalRunning = generatorState is SignalGeneratorState.Running || generatorState is SignalGeneratorState.Starting
    DisposableEffect(Unit) { onDispose { runtime.stopSignal() } }
    val toggleSignal = {
        if (signalRunning) runtime.stopSignal() else runtime.startSignal(TestSignal.Polarity(), -18f)
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF0A1A21), AppBackground),
                    center = Offset(500f, 650f),
                    radius = 1380f,
                ),
            )
            .border(1.dp, Color(0xFF49606A), RoundedCornerShape(24.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 10.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            PolarityPhaseHeader(onBack = onBack, compact = landscape)
            if (fontScale > 1.3f) {
                PolarityPhaseScrollableContent(signalRunning, toggleSignal)
            } else if (landscape) {
                PolarityPhaseLandscapeContent(signalRunning, toggleSignal)
            } else {
                PolarityPhasePortraitContent(signalRunning, toggleSignal)
            }
            Spacer(Modifier.height(if (landscape) 8.dp else 12.dp))
            PolarityBottomNavigation(compact = landscape)
        }
    }
}

@Composable
private fun ColumnScope.PolarityPhaseScrollableContent(
    signalRunning: Boolean,
    onToggleSignal: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "Teste de Polaridade",
                color = PrimaryText.copy(alpha = .88f),
                fontSize = 19.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        items(polarityTestResults, key = { it.name }) { result ->
            PolarityResultCard(
                result = result,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp),
                compact = false,
            )
        }
        item {
            PolarityCorrectionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 137.dp),
                compact = false,
            )
        }
        item { PolarityInstructionsButton(signalRunning, onToggleSignal, compact = false) }
    }
}

@Composable
private fun PolarityPhaseHeader(onBack: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 45.dp else 58.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 42.dp else 48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack)
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center,
        ) {
            GuidedBackGlyph(compact = compact)
        }
        Text(
            text = "POLARIDADE / FASE",
            modifier = Modifier.align(Alignment.Center),
            color = PrimaryText,
            fontSize = if (compact) 19.sp else 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ColumnScope.PolarityPhasePortraitContent(signalRunning: Boolean, onToggleSignal: () -> Unit) {
    Spacer(Modifier.height(12.dp))
    Text(
        text = "Teste de Polaridade",
        color = PrimaryText.copy(alpha = .88f),
        fontSize = 19.sp,
        fontWeight = FontWeight.Medium,
    )
    Spacer(Modifier.height(16.dp))
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        polarityTestResults.forEach { result ->
            PolarityResultCard(
                result = result,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp),
                compact = false,
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    PolarityCorrectionCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(137.dp),
        compact = false,
    )
    Spacer(Modifier.weight(1f))
    PolarityInstructionsButton(signalRunning, onToggleSignal, compact = false)
}

@Composable
private fun ColumnScope.PolarityPhaseLandscapeContent(signalRunning: Boolean, onToggleSignal: () -> Unit) {
    Spacer(Modifier.height(6.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(.58f)
                .fillMaxHeight(),
        ) {
            Text(
                text = "Teste de Polaridade",
                color = PrimaryText.copy(alpha = .88f),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(7.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                polarityTestResults.forEach { result ->
                    PolarityResultCard(
                        result = result,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        compact = true,
                    )
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(.42f)
                .fillMaxHeight(),
        ) {
            PolarityCorrectionCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                compact = true,
            )
            Spacer(Modifier.height(8.dp))
            PolarityInstructionsButton(signalRunning, onToggleSignal, compact = true)
        }
    }
}

@Composable
private fun PolarityResultCard(
    result: PolarityTestResult,
    modifier: Modifier,
    compact: Boolean,
) {
    val statusColor = when (result.correct) {
        true -> Accent
        false -> Color(0xFFFF4437)
        null -> SecondaryText
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 12.dp else 14.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF0B171C), Color(0xFF0D181D), Color(0xFF091419)),
                ),
            )
            .border(1.dp, CardBorder.copy(alpha = .92f), RoundedCornerShape(if (compact) 12.dp else 14.dp))
            ,
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(2.dp)
                .background(statusColor),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 12.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PolaritySpeakerWaveGlyph(correct = result.correct, compact = compact)
            Spacer(Modifier.width(if (compact) 10.dp else 13.dp))
            Text(
                text = result.name,
                modifier = Modifier.weight(1f),
                color = PrimaryText,
                fontSize = if (compact) 15.sp else 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Text(
                text = result.status,
                color = statusColor,
                fontSize = if (compact) 13.sp else 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
            PolarityStatusGlyph(correct = result.correct, compact = compact)
            Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
            DiagnosticChevron(color = statusColor, compact = compact)
        }
    }
}

@Composable
private fun PolaritySpeakerWaveGlyph(correct: Boolean?, compact: Boolean) {
    val waveColor = when (correct) { true -> Accent; false -> Color(0xFFFF4437); null -> SecondaryText }
    Canvas(
        Modifier.size(
            width = if (compact) 74.dp else 84.dp,
            height = if (compact) 39.dp else 48.dp,
        ),
    ) {
        val stroke = if (compact) 1.4f else 1.6f
        val speakerLeft = size.width * .02f
        val speakerRight = size.width * .34f
        drawRoundRect(
            color = Accent.copy(alpha = .82f),
            topLeft = Offset(speakerLeft, size.height * .04f),
            size = Size(speakerRight - speakerLeft, size.height * .87f),
            cornerRadius = CornerRadius(size.width * .03f),
            style = Stroke(stroke),
        )
        drawCircle(
            color = Accent.copy(alpha = .88f),
            radius = size.height * .155f,
            center = Offset((speakerLeft + speakerRight) / 2f, size.height * .63f),
            style = Stroke(stroke),
        )
        drawCircle(
            color = Accent.copy(alpha = .88f),
            radius = size.height * .07f,
            center = Offset((speakerLeft + speakerRight) / 2f, size.height * .25f),
            style = Stroke(stroke),
        )
        drawLine(Accent.copy(alpha = .75f), Offset(size.width * .08f, size.height * .96f), Offset(size.width * .29f, size.height * .96f), stroke)

        val wave = Path().apply {
            moveTo(size.width * .42f, center.y)
            lineTo(size.width * .48f, center.y)
            lineTo(size.width * .52f, center.y - size.height * .08f)
            lineTo(size.width * .56f, center.y + size.height * .09f)
            lineTo(size.width * .61f, center.y - size.height * .34f)
            lineTo(size.width * .66f, center.y + size.height * .29f)
            lineTo(size.width * .71f, center.y - size.height * .47f)
            lineTo(size.width * .76f, center.y + size.height * .40f)
            lineTo(size.width * .81f, center.y - size.height * .24f)
            lineTo(size.width * .86f, center.y + size.height * .16f)
            lineTo(size.width * .91f, center.y - size.height * .08f)
            lineTo(size.width * .97f, center.y)
        }
        drawPath(wave, waveColor, style = Stroke(if (compact) 1.7f else 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun PolarityStatusGlyph(correct: Boolean?, compact: Boolean) {
    val statusColor = when (correct) { true -> Accent; false -> Color(0xFFFF4437); null -> SecondaryText }
    Canvas(Modifier.size(if (compact) 24.dp else 28.dp)) {
        drawCircle(statusColor, radius = size.minDimension * .45f, style = Stroke(if (compact) 1.8f else 2.1f))
        if (correct == true) {
            val check = Path().apply {
                moveTo(size.width * .27f, size.height * .51f)
                lineTo(size.width * .44f, size.height * .67f)
                lineTo(size.width * .75f, size.height * .33f)
            }
            drawPath(check, statusColor, style = Stroke(if (compact) 2f else 2.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else if (correct == false) {
            drawLine(statusColor, Offset(size.width * .33f, size.height * .33f), Offset(size.width * .67f, size.height * .67f), if (compact) 2f else 2.3f, StrokeCap.Round)
            drawLine(statusColor, Offset(size.width * .67f, size.height * .33f), Offset(size.width * .33f, size.height * .67f), if (compact) 2f else 2.3f, StrokeCap.Round)
        } else {
            drawLine(statusColor, Offset(size.width * .3f, center.y), Offset(size.width * .7f, center.y), if (compact) 2f else 2.3f, StrokeCap.Round)
        }
    }
}

@Composable
private fun PolarityCorrectionCard(modifier: Modifier, compact: Boolean) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .background(Color(0xC30A151A))
            .border(1.dp, CardBorder, RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .padding(horizontal = if (compact) 13.dp else 15.dp, vertical = if (compact) 10.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PolarityInfoGlyph(compact = compact)
        Spacer(Modifier.width(if (compact) 11.dp else 14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Procedimento necessário",
                color = PrimaryText,
                fontSize = if (compact) 16.sp else 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Spacer(Modifier.height(if (compact) 5.dp else 9.dp))
            Text(
                text = "Reproduza o pulso de teste e confirme cada caixa com um medidor de polaridade ou conexão de referência.",
                color = SecondaryText,
                fontSize = if (compact) 12.sp else 14.sp,
                lineHeight = if (compact) 16.sp else 19.sp,
                maxLines = 3,
            )
        }
        Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
        PolarityCorrectionDiagram(compact = compact)
    }
}

@Composable
private fun PolarityInfoGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 35.dp else 40.dp)) {
        drawCircle(Accent.copy(alpha = .85f), radius = size.minDimension * .45f, style = Stroke(if (compact) 1.7f else 2f))
        drawCircle(Accent, radius = size.width * .045f, center = Offset(center.x, size.height * .29f))
        drawLine(Accent, Offset(center.x, size.height * .43f), Offset(center.x, size.height * .71f), if (compact) 2f else 2.3f, StrokeCap.Round)
        drawLine(Accent, Offset(size.width * .42f, size.height * .71f), Offset(size.width * .58f, size.height * .71f), if (compact) 2f else 2.3f, StrokeCap.Round)
    }
}

@Composable
private fun PolarityCorrectionDiagram(compact: Boolean) {
    Canvas(
        Modifier.size(
            width = if (compact) 118.dp else 104.dp,
            height = if (compact) 67.dp else 79.dp,
        ),
    ) {
        val outline = SecondaryText.copy(alpha = .72f)
        val red = Color(0xFFFF4437)
        val stroke = if (compact) 1.5f else 1.8f
        drawRoundRect(
            color = outline,
            topLeft = Offset(0f, size.height * .19f),
            size = Size(size.width * .41f, size.height * .68f),
            cornerRadius = CornerRadius(size.width * .025f),
            style = Stroke(stroke),
        )
        drawCircle(outline, size.height * .22f, Offset(size.width * .205f, size.height * .54f), style = Stroke(stroke))
        drawCircle(outline, size.height * .08f, Offset(size.width * .205f, size.height * .54f), style = Stroke(stroke))
        drawLine(outline, Offset(size.width * .45f, size.height * .54f), Offset(size.width * .65f, size.height * .54f), stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)))
        drawCircle(outline, size.width * .025f, Offset(size.width * .61f, size.height * .54f))
        drawCircle(outline, size.height * .27f, Offset(size.width * .81f, size.height * .54f), style = Stroke(stroke))
        val wave = Path().apply {
            moveTo(size.width * .69f, size.height * .54f)
            lineTo(size.width * .75f, size.height * .54f)
            lineTo(size.width * .79f, size.height * .35f)
            lineTo(size.width * .84f, size.height * .73f)
            lineTo(size.width * .88f, size.height * .54f)
            lineTo(size.width * .94f, size.height * .54f)
        }
        drawPath(wave, red, style = Stroke(if (compact) 1.7f else 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawContext.canvas.nativeCanvas.drawText(
            "180°",
            size.width * .80f,
            size.height * .14f,
            android.graphics.Paint().apply {
                isAntiAlias = true
                color = red.toArgb()
                textSize = (if (compact) 9.5f else 11f) * density
                textAlign = android.graphics.Paint.Align.CENTER
            },
        )
    }
}

@Composable
private fun PolarityInstructionsButton(running: Boolean, onClick: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 55.dp else 70.dp)
            .clip(RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF5AAA19), Color(0xFF79BD2D), Color(0xFF58A91B)),
                ),
            )
            .border(1.dp, Color(0xFF90DA3D), RoundedCornerShape(if (compact) 13.dp else 15.dp))
            .clickable(role = Role.Button, onClickLabel = if (running) "Parar sinal" else "Iniciar sinal", onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PolarityRefreshGlyph(compact = compact)
        Spacer(Modifier.width(if (compact) 11.dp else 15.dp))
        Text(
            text = if (running) "Parar sinal de polaridade" else "Iniciar sinal de polaridade",
            color = Color.White,
            fontSize = if (compact) 18.sp else 21.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PolarityRefreshGlyph(compact: Boolean) {
    Canvas(Modifier.size(if (compact) 26.dp else 31.dp)) {
        val stroke = if (compact) 2.2f else 2.6f
        drawArc(
            color = Color.White,
            startAngle = -48f,
            sweepAngle = 285f,
            useCenter = false,
            topLeft = Offset(size.width * .13f, size.height * .13f),
            size = Size(size.width * .74f, size.height * .74f),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )
        val arrow = Path().apply {
            moveTo(size.width * .76f, size.height * .10f)
            lineTo(size.width * .88f, size.height * .28f)
            lineTo(size.width * .67f, size.height * .29f)
        }
        drawPath(arrow, Color.White, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun PolarityBottomNavigation(compact: Boolean) {
    val items = listOf(
        Triple("Sinal", PolarityNavigationIcon.SIGNAL, false),
        Triple("Polaridade", PolarityNavigationIcon.POLARITY, true),
        Triple("Calibração", PolarityNavigationIcon.CALIBRATION, false),
        Triple("Configurações", PolarityNavigationIcon.SETTINGS, false),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 60.dp else 78.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xA9071116))
            .border(1.dp, CardBorder.copy(alpha = .8f), RoundedCornerShape(15.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { (label, icon, selected) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = if (compact) 5.dp else 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                PolarityNavigationGlyph(icon = icon, selected = selected, compact = compact)
                Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                Text(
                    text = label,
                    color = if (selected) Accent else SecondaryText.copy(alpha = .75f),
                    fontSize = if (compact) 10.sp else 11.sp,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun PolarityNavigationGlyph(
    icon: PolarityNavigationIcon,
    selected: Boolean,
    compact: Boolean,
) {
    val color = if (selected) Accent else SecondaryText.copy(alpha = .72f)
    Canvas(Modifier.size(if (compact) 27.dp else 31.dp)) {
        val stroke = if (compact) 1.6f else 1.9f
        when (icon) {
            PolarityNavigationIcon.SIGNAL -> {
                val wave = Path().apply {
                    moveTo(size.width * .04f, center.y)
                    lineTo(size.width * .18f, center.y)
                    lineTo(size.width * .28f, size.height * .33f)
                    lineTo(size.width * .39f, size.height * .69f)
                    lineTo(size.width * .51f, size.height * .12f)
                    lineTo(size.width * .62f, size.height * .83f)
                    lineTo(size.width * .75f, size.height * .38f)
                    lineTo(size.width * .84f, center.y)
                    lineTo(size.width * .97f, center.y)
                }
                drawPath(wave, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            PolarityNavigationIcon.POLARITY -> {
                drawCircle(color, size.minDimension * .31f, style = Stroke(stroke))
                drawCircle(color, size.minDimension * .12f, style = Stroke(stroke))
                drawCircle(color, size.minDimension * .05f)
                listOf(0f, 90f, 180f, 270f).forEach { angle ->
                    val radians = Math.toRadians(angle.toDouble())
                    drawLine(
                        color,
                        Offset(center.x + kotlin.math.cos(radians).toFloat() * size.width * .38f, center.y + sin(radians).toFloat() * size.height * .38f),
                        Offset(center.x + kotlin.math.cos(radians).toFloat() * size.width * .46f, center.y + sin(radians).toFloat() * size.height * .46f),
                        stroke,
                        StrokeCap.Round,
                    )
                }
            }
            PolarityNavigationIcon.CALIBRATION -> {
                listOf(.28f, .52f, .76f).forEachIndexed { index, x ->
                    drawLine(color, Offset(size.width * x, size.height * .08f), Offset(size.width * x, size.height * .92f), stroke, StrokeCap.Round)
                    val y = listOf(.35f, .68f, .28f)[index]
                    drawRoundRect(
                        color,
                        Offset(size.width * (x - .07f), size.height * y),
                        Size(size.width * .14f, size.height * .18f),
                        CornerRadius(size.width * .04f),
                    )
                }
            }
            PolarityNavigationIcon.SETTINGS -> {
                drawCircle(color, size.minDimension * .31f, style = Stroke(stroke * 2.8f))
                drawCircle(AppBackground, size.minDimension * .12f)
                listOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f).forEach { angle ->
                    val radians = Math.toRadians(angle.toDouble())
                    drawLine(
                        color,
                        Offset(center.x + kotlin.math.cos(radians).toFloat() * size.width * .33f, center.y + sin(radians).toFloat() * size.height * .33f),
                        Offset(center.x + kotlin.math.cos(radians).toFloat() * size.width * .46f, center.y + sin(radians).toFloat() * size.height * .46f),
                        stroke * 2f,
                        StrokeCap.Round,
                    )
                }
            }
        }
    }
}

private enum class MicrophoneSource { INTERNAL, USB_C, AUDIO_INTERFACE }

private data class MicrophoneChoice(
    val source: MicrophoneSource,
    val title: String,
    val subtitle: String,
    val available: Boolean,
    val selection: MicrophoneSelection,
)

private fun discoverMicrophoneChoices(context: Context): List<MicrophoneChoice> {
    val devices = context.getSystemService(AudioManager::class.java)
        .getDevices(AudioManager.GET_DEVICES_INPUTS)
    fun external(type: Int): AudioDeviceInfo? = devices.firstOrNull { it.type == type }
    val builtIn = external(AudioDeviceInfo.TYPE_BUILTIN_MIC)
    val usb = external(AudioDeviceInfo.TYPE_USB_HEADSET)
    val audioInterface = external(AudioDeviceInfo.TYPE_USB_DEVICE) ?: external(AudioDeviceInfo.TYPE_USB_ACCESSORY)
    fun choice(
        source: MicrophoneSource,
        title: String,
        kind: MicrophoneKind,
        device: AudioDeviceInfo?,
        internal: Boolean = false,
    ): MicrophoneChoice {
        val available = internal || device != null
        val productName = device?.productName?.toString()?.takeIf(String::isNotBlank)
        return MicrophoneChoice(
            source = source,
            title = title,
            subtitle = when {
                internal -> "Este dispositivo"
                productName != null -> productName
                else -> "Não conectado"
            },
            available = available,
            selection = MicrophoneSelection(
                kind = kind,
                deviceId = device?.let { "android-audio-device-${it.id}" }
                    ?: if (internal) "android-internal-microphone" else "android-audio-device--1",
                displayName = productName ?: title,
                sampleRateHz = 48_000,
                bitDepth = 16,
                rawCaptureSupported = false,
            ),
        )
    }
    return listOf(
        choice(MicrophoneSource.INTERNAL, "Microfone Interno", MicrophoneKind.INTERNAL, builtIn, internal = true),
        choice(MicrophoneSource.USB_C, "Microfone USB-C/Externo", MicrophoneKind.USB, usb),
        choice(MicrophoneSource.AUDIO_INTERFACE, "Interface de Áudio", MicrophoneKind.AUDIO_INTERFACE, audioInterface),
    )
}

@Composable
private fun rememberMicrophoneChoices(context: Context): List<MicrophoneChoice> {
    val audioManager = remember(context) { context.getSystemService(AudioManager::class.java) }
    var deviceRevision by remember { mutableIntStateOf(0) }
    DisposableEffect(audioManager) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) { deviceRevision += 1 }
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) { deviceRevision += 1 }
        }
        audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        onDispose { audioManager.unregisterAudioDeviceCallback(callback) }
    }
    return remember(context, deviceRevision) { discoverMicrophoneChoices(context) }
}

@Composable
private fun MicrophoneSelectionScreen(
    onBack: () -> Unit,
    onStartCalibration: () -> Unit,
) {
    val context = LocalContext.current
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val microphoneChoices = rememberMicrophoneChoices(context)
    var pendingChoice by remember { mutableStateOf<MicrophoneChoice?>(null) }
    val selectedSource = when (runtimeState.microphone?.kind) {
        MicrophoneKind.USB -> MicrophoneSource.USB_C
        MicrophoneKind.AUDIO_INTERFACE -> MicrophoneSource.AUDIO_INTERFACE
        else -> MicrophoneSource.INTERNAL
    }
    val selectedChoice = microphoneChoices.first { it.source == selectedSource }
    val configured = runtimeState.microphoneCalibration?.microphoneDeviceId == runtimeState.microphone?.deviceId
    val beginCalibration = rememberAudioPermissionAction {
        val persistedSelection = runtimeState.microphone
            ?.takeIf { selectedChoice.source == MicrophoneSource.INTERNAL && it.kind == MicrophoneKind.INTERNAL }
            ?: selectedChoice.selection
        val preferredDeviceId = selectedChoice.selection.deviceId.removePrefix("android-audio-device-").toIntOrNull()
        runtime.selectMicrophoneAndStartCapture(persistedSelection, preferredDeviceId, onStartCalibration)
    }
    val requestSelection: (MicrophoneSource) -> Unit = { source ->
        microphoneChoices.firstOrNull { it.source == source && it.available }?.let { choice ->
            if (choice.selection.deviceId != runtimeState.microphone?.deviceId &&
                (runtimeState.microphoneCalibration != null || runtimeState.measurements.isNotEmpty())
            ) pendingChoice = choice else runtime.selectMicrophone(choice.selection)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF10212A), AppBackground),
                    center = Offset(520f, 430f),
                    radius = 1250f,
                ),
            ),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            MicrophoneHeader(onBack = onBack, compact = landscape)
            if (landscape) {
                MicrophoneLandscapeContent(
                    selectedSource = selectedSource,
                    configured = configured,
                    canConfigure = selectedChoice.available,
                    choices = microphoneChoices,
                    selection = runtimeState.microphone ?: selectedChoice.selection,
                    onSelect = requestSelection,
                    onConfigure = beginCalibration,
                )
            } else {
                MicrophonePortraitContent(
                    selectedSource = selectedSource,
                    configured = configured,
                    canConfigure = selectedChoice.available,
                    choices = microphoneChoices,
                    selection = runtimeState.microphone ?: selectedChoice.selection,
                    onSelect = requestSelection,
                    onConfigure = beginCalibration,
                )
            }
        }
    }
    pendingChoice?.let { choice ->
        AlertDialog(
            onDismissRequest = { pendingChoice = null },
            title = { Text("Trocar microfone?") },
            text = { Text("A calibração e as medições atuais pertencem ao microfone selecionado. Para evitar misturar dados incompatíveis, elas serão removidas ao confirmar a troca.") },
            confirmButton = {
                TextButton(onClick = {
                    runtime.selectMicrophone(choice.selection, clearDependentData = true)
                    pendingChoice = null
                }) { Text("Trocar e limpar dados") }
            },
            dismissButton = { TextButton(onClick = { pendingChoice = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun MicrophoneHeader(onBack: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = if (compact) 10.dp else 14.dp)
            .height(if (compact) 46.dp else 54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(label = "Voltar", onClick = onBack) { DetailBackGlyph() }
        Text(
            text = "05 - Seleção do Microfone",
            modifier = Modifier.weight(1f),
            color = PrimaryText,
            fontSize = if (compact) 17.sp else 19.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.width(46.dp))
    }
}

@Composable
private fun MicrophonePortraitContent(
    selectedSource: MicrophoneSource,
    configured: Boolean,
    canConfigure: Boolean,
    choices: List<MicrophoneChoice>,
    selection: MicrophoneSelection,
    onSelect: (MicrophoneSource) -> Unit,
    onConfigure: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { MicrophonePageTitle() }
        items(choices, key = { it.source }) { choice ->
            MicrophoneChoiceCard(
                choice = choice,
                selected = choice.source == selectedSource,
                onSelect = { onSelect(choice.source) },
            )
        }
        item { MicrophoneInformationCard(compact = false, selection = selection) }
        item {
            ConfigureMicrophoneButton(
                configured = configured,
                enabled = canConfigure,
                onClick = onConfigure,
            )
        }
    }
}

@Composable
private fun MicrophoneLandscapeContent(
    selectedSource: MicrophoneSource,
    configured: Boolean,
    canConfigure: Boolean,
    choices: List<MicrophoneChoice>,
    selection: MicrophoneSelection,
    onSelect: (MicrophoneSource) -> Unit,
    onConfigure: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            modifier = Modifier.weight(1.08f),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            MicrophonePageTitle(compact = true)
            choices.forEach { choice ->
                MicrophoneChoiceCard(
                    choice = choice,
                    selected = choice.source == selectedSource,
                    compact = true,
                    onSelect = { onSelect(choice.source) },
                )
            }
        }
        Column(
            modifier = Modifier.weight(.92f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MicrophoneInformationCard(
                compact = true,
                selection = selection,
                modifier = Modifier.weight(1f),
            )
            ConfigureMicrophoneButton(
                configured = configured,
                enabled = canConfigure,
                compact = true,
                onClick = onConfigure,
            )
        }
    }
}

@Composable
private fun MicrophonePageTitle(compact: Boolean = false) {
    Text(
        text = "MICROFONE DE MEDIÇÃO",
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (compact) 2.dp else 4.dp, bottom = if (compact) 1.dp else 6.dp),
        color = PrimaryText,
        fontSize = if (compact) 18.sp else 23.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = .2.sp,
    )
}

@Composable
private fun MicrophoneChoiceCard(
    choice: MicrophoneChoice,
    selected: Boolean,
    onSelect: () -> Unit,
    compact: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 70.dp else 98.dp)
            .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
            .background(
                if (selected) {
                    Brush.horizontalGradient(
                        listOf(Color(0xFF122419), Color(0xFF101A19), Color(0xFF172616)),
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(Color(0xFF101920), Color(0xFF0B1318)),
                    )
                },
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Accent.copy(alpha = .82f) else CardBorder,
                shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
            )
            .clickable(
                enabled = choice.available,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(horizontal = if (compact) 13.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 48.dp else 58.dp)
                .clip(CircleShape)
                .then(
                    if (choice.source == MicrophoneSource.INTERNAL) {
                        Modifier.border(
                            1.5.dp,
                            if (selected) Accent.copy(alpha = .75f) else SecondaryText,
                            CircleShape,
                        )
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            MicrophoneSourceGlyph(
                source = choice.source,
                color = if (selected) Accent else SecondaryText,
                compact = compact,
            )
        }
        Spacer(Modifier.width(if (compact) 12.dp else 17.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = choice.title,
                color = PrimaryText,
                fontSize = if (compact) 16.sp else 18.sp,
                lineHeight = if (compact) 19.sp else 21.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
            )
            Text(
                text = choice.subtitle,
                color = if (selected) SecondaryText else SecondaryText.copy(alpha = .82f),
                fontSize = if (compact) 12.sp else 15.sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(10.dp))
        SelectionIndicator(selected = selected, compact = compact)
    }
}

@Composable
private fun MicrophoneInformationCard(
    compact: Boolean,
    selection: MicrophoneSelection,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .background(Color(0xB90B1419))
            .border(1.dp, CardBorder, RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .padding(if (compact) 14.dp else 16.dp),
    ) {
        Text(
            text = "Informações",
            color = PrimaryText,
            fontSize = if (compact) 18.sp else 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(if (compact) 8.dp else 14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (compact) 12.dp else 14.dp))
                .background(Color(0xFF0E181E))
                .border(1.dp, Color(0xFF1F2D35), RoundedCornerShape(if (compact) 12.dp else 14.dp))
                .padding(horizontal = if (compact) 12.dp else 14.dp),
        ) {
            MicrophoneInfoRow("Amostragem", "${selection.sampleRateHz / 1_000} kHz", compact)
            MicrophoneInfoDivider()
            MicrophoneInfoRow("Formato", selection.bitDepth?.let { "PCM $it bits" } ?: "Informado pelo Android", compact)
            MicrophoneInfoDivider()
            MicrophoneInfoRow("Captura", if (selection.rawCaptureSupported) "RAW" else "AudioRecord Android", compact)
        }
    }
}

@Composable
private fun MicrophoneInfoRow(label: String, value: String, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 48.dp else 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = SecondaryText,
            fontSize = if (compact) 12.sp else 14.sp,
            maxLines = 2,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1.25f),
            color = PrimaryText,
            fontSize = if (compact) 12.sp else 14.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 2,
        )
    }
}

@Composable
private fun MicrophoneInfoDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(0xFF26343B)),
    )
}

@Composable
private fun ConfigureMicrophoneButton(
    configured: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 54.dp else 64.dp)
            .clip(RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .background(
                Brush.horizontalGradient(
                    if (enabled) listOf(Color(0xFF4DAF18), Color(0xFF77C72C), Color(0xFF4E9D21)) else listOf(Color(0xFF28332C), Color(0xFF303A33)),
                ),
            )
            .border(1.dp, Color(0xFF9CED45), RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = when { !enabled -> "Dispositivo indisponível"; configured -> "Recalibrar"; else -> "Configurar" },
            color = if (enabled) Color.White else SecondaryText,
            fontSize = if (compact) 18.sp else 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun MicrophoneCalibrationScreen(
    onCancel: () -> Unit,
    onComplete: () -> Unit,
) {
    val runtime = LocalSoundRuntime.current
    var elapsedSeconds by rememberSaveable { mutableIntStateOf(0) }
    val cancelCapture = {
        runtime.stopCapture()
        onCancel()
    }
    val finishCapture = {
        runtime.saveMicrophoneCalibration(onSaved = onComplete)
    }
    LaunchedEffect(Unit) {
        while (elapsedSeconds < 10) {
            delay(1_000)
            elapsedSeconds += 1
        }
        finishCapture()
    }
    DisposableEffect(Unit) { onDispose { runtime.stopCapture() } }
    val pulseTransition = rememberInfiniteTransition(label = "calibrationPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = .18f,
        targetValue = .48f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "calibrationGlow",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF10212A), AppBackground),
                    center = Offset(540f, 540f),
                    radius = 1350f,
                ),
            ),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            CalibrationHeader(onCancel = cancelCapture, compact = landscape)
            if (landscape) {
                CalibrationLandscapeContent(
                    pulse = pulse,
                    elapsedSeconds = elapsedSeconds,
                    onCancel = cancelCapture,
                    onComplete = finishCapture,
                )
            } else {
                CalibrationPortraitContent(
                    pulse = pulse,
                    elapsedSeconds = elapsedSeconds,
                    onCancel = cancelCapture,
                    onComplete = finishCapture,
                )
            }
        }
    }
}

@Composable
private fun CalibrationHeader(onCancel: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = if (compact) 10.dp else 14.dp)
            .height(if (compact) 46.dp else 54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(label = "Voltar", onClick = onCancel) { DetailBackGlyph() }
        Text(
            text = "06 - Calibração do Microfone",
            modifier = Modifier.weight(1f),
            color = PrimaryText,
            fontSize = if (compact) 17.sp else 19.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.width(46.dp))
    }
}

@Composable
private fun CalibrationPortraitContent(
    pulse: Float,
    elapsedSeconds: Int,
    onCancel: () -> Unit,
    onComplete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "CALIBRAÇÃO DO MICROFONE",
            color = PrimaryText,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(30.dp))
        Text(
            text = "Passo 1 de 3",
            color = Accent,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Coloque o celular em um\nambiente silencioso.",
            color = PrimaryText,
            fontSize = 20.sp,
            lineHeight = 25.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(26.dp))
        CalibrationMicrophoneOrb(orbSize = 260.dp, pulse = pulse)
        Spacer(Modifier.height(26.dp))
        Text(
            text = "Capturando ruído de referência...",
            color = PrimaryText,
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        CalibrationProgress(compact = false, elapsedSeconds = elapsedSeconds, onSave = onComplete)
        Spacer(Modifier.weight(1f))
        CancelCalibrationButton(onClick = onCancel, compact = false)
    }
}

@Composable
private fun CalibrationLandscapeContent(
    pulse: Float,
    elapsedSeconds: Int,
    onCancel: () -> Unit,
    onComplete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1.05f),
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = "CALIBRAÇÃO DO\nMICROFONE",
                color = PrimaryText,
                fontSize = 20.sp,
                lineHeight = 23.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(20.dp))
            Text("Passo 1 de 3", color = Accent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(11.dp))
            Text(
                text = "Coloque o celular em um\nambiente silencioso.",
                color = PrimaryText,
                fontSize = 16.sp,
                lineHeight = 21.sp,
            )
        }

        CalibrationMicrophoneOrb(orbSize = 224.dp, pulse = pulse)

        Column(
            modifier = Modifier.weight(.95f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Capturando ruído\nde referência...",
                color = PrimaryText,
                fontSize = 17.sp,
                lineHeight = 21.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            CalibrationProgress(compact = true, elapsedSeconds = elapsedSeconds, onSave = onComplete)
            Spacer(Modifier.height(32.dp))
            CancelCalibrationButton(onClick = onCancel, compact = true)
        }
    }
}

@Composable
private fun CalibrationMicrophoneOrb(orbSize: Dp, pulse: Float) {
    Box(
        modifier = Modifier.size(orbSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.minDimension * .43f
            drawCircle(
                color = Accent.copy(alpha = pulse * .10f),
                radius = radius * 1.16f,
                center = center,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Accent.copy(alpha = pulse),
                        Color(0xFF173219).copy(alpha = .84f),
                        Color(0xFF08120E),
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
            drawCircle(
                color = Accent,
                radius = radius,
                center = center,
                style = Stroke(width = size.minDimension * .012f),
            )
        }
        CalibrationMicrophoneGlyph(Modifier.size(orbSize * .34f))
    }
}

@Composable
private fun CalibrationMicrophoneGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val lineColor = Color(0xFFE7FFB8)
        drawRoundRect(
            color = lineColor,
            topLeft = Offset(size.width * .34f, size.height * .08f),
            size = Size(size.width * .32f, size.height * .51f),
            cornerRadius = CornerRadius(size.width * .18f),
            style = Stroke(size.width * .055f),
        )
        drawArc(
            color = lineColor,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(size.width * .19f, size.height * .27f),
            size = Size(size.width * .62f, size.height * .53f),
            style = Stroke(size.width * .055f, cap = StrokeCap.Round),
        )
        drawLine(
            lineColor,
            Offset(center.x, size.height * .79f),
            Offset(center.x, size.height * .91f),
            size.width * .055f,
            StrokeCap.Round,
        )
        drawLine(
            lineColor,
            Offset(size.width * .34f, size.height * .92f),
            Offset(size.width * .66f, size.height * .92f),
            size.width * .055f,
            StrokeCap.Round,
        )
    }
}

@Composable
private fun CalibrationProgress(compact: Boolean, elapsedSeconds: Int, onSave: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = elapsedSeconds >= 10, role = Role.Button, onClickLabel = "Salvar calibração", onClick = onSave)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(if (compact) 14.dp else 16.dp)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF10181E))
                .border(1.dp, Color(0xFF26343C), RoundedCornerShape(50)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((elapsedSeconds / 10f).coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF79D635), Color(0xFF58BD1A)),
                        ),
                    ),
            )
        }
        Spacer(Modifier.width(if (compact) 12.dp else 16.dp))
        Text(
            text = "$elapsedSeconds/10 s",
            color = PrimaryText,
            fontSize = if (compact) 16.sp else 18.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun CancelCalibrationButton(onClick: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 52.dp else 64.dp)
            .clip(RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .background(Color(0xE60D151A))
            .border(1.dp, CardBorder, RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Cancelar",
            color = PrimaryText,
            fontSize = if (compact) 18.sp else 21.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun MicrophoneResponseScreen(onBack: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val calibrationSaveState by runtime.calibrationSaveState.collectAsStateWithLifecycle()
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    var nowNanos by remember { mutableStateOf(System.nanoTime()) }
    val rawLiveFrame = (analyzerState as? AudioAnalyzerState.Running)?.frame
    val liveFrame = rawLiveFrame?.takeIf { nowNanos - it.capturedAtNanos <= 2_000_000_000L }
    val frameIsStale = rawLiveFrame != null && liveFrame == null
    val clipping = liveFrame?.peakDbFs?.let { it >= -0.5f } == true
    val liveResponsePoints = liveFrame?.spectrum.orEmpty().map {
        FrequencyPoint(it.centerFrequencyHz, it.levelDbFs)
    }
    val responsePoints = liveResponsePoints
    val saved = runtimeState.microphoneCalibration != null
    var observedFrameCount by remember { mutableIntStateOf(0) }
    var lastObservedFrameNanos by remember { mutableStateOf<Long?>(null) }
    var captureHadClipping by remember { mutableStateOf(false) }
    var confirmCalibrationReplacement by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    val requestAndStart = rememberAudioPermissionAction(
        onDenied = { permissionDenied = true },
    ) {
        if (runtime.calibrationSaveState.value is CalibrationSaveState.Saving) return@rememberAudioPermissionAction
        permissionDenied = false
        observedFrameCount = 0
        lastObservedFrameNanos = null
        captureHadClipping = false
        runtime.clearCalibrationSaveState()
        runtime.startCapture()
    }

    LaunchedEffect(liveFrame?.capturedAtNanos) {
        liveFrame?.capturedAtNanos?.let { capturedAt ->
            if (lastObservedFrameNanos != capturedAt) {
                lastObservedFrameNanos = capturedAt
                observedFrameCount += 1
                if (liveFrame.peakDbFs >= -0.5f) captureHadClipping = true
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowNanos = System.nanoTime()
            delay(500)
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (runtime.calibrationSaveState.value !is CalibrationSaveState.Saving) requestAndStart()
                }
                Lifecycle.Event.ON_PAUSE -> runtime.stopCapture()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runtime.stopCapture()
        }
    }

    LaunchedEffect(calibrationSaveState) {
        if (calibrationSaveState is CalibrationSaveState.Saved) {
            runtime.clearCalibrationSaveState()
            onBack()
        }
    }

    val captureStatus = if (permissionDenied) {
        "Permissão negada — toque para abrir Ajustes"
    } else if (calibrationSaveState is CalibrationSaveState.Error) {
        (calibrationSaveState as CalibrationSaveState.Error).reason
    } else if (calibrationSaveState is CalibrationSaveState.Saving) {
        "Salvando calibração…"
    } else if (captureHadClipping) {
        "CLIPPING — reduza ou afaste a fonte sonora"
    } else if (frameIsStale) {
        "Captura sem novos dados — toque para reiniciar"
    } else when (val state = analyzerState) {
        AudioAnalyzerState.Idle -> "Aguardando microfone"
        is AudioAnalyzerState.Starting -> "Iniciando microfone…"
        is AudioAnalyzerState.Running -> if (state.frame == null) "Capturando…" else "ESPECTRO AO VIVO"
        is AudioAnalyzerState.Failed -> "${state.failure.userMessage} Toque para tentar novamente."
    }
    val statusAction: (() -> Unit)? = when {
        permissionDenied -> {
            {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
        analyzerState is AudioAnalyzerState.Failed || frameIsStale || captureHadClipping -> requestAndStart
        calibrationSaveState is CalibrationSaveState.Error -> requestAndStart
        else -> null
    }
    val canSaveLiveCapture = runtimeState.microphone != null &&
        liveFrame != null &&
        !captureHadClipping &&
        liveFrame.rmsDbFs > -100f &&
        observedFrameCount >= 20 &&
        calibrationSaveState !is CalibrationSaveState.Saving
    val statusIsError = permissionDenied ||
        captureHadClipping ||
        frameIsStale ||
        analyzerState is AudioAnalyzerState.Failed ||
        calibrationSaveState is CalibrationSaveState.Error
    val saveLiveCalibration = {
        if (runtimeState.microphoneCalibration != null && runtimeState.measurements.isNotEmpty()) {
            confirmCalibrationReplacement = true
        } else {
            runtime.saveMicrophoneCalibration()
        }
    }

    if (confirmCalibrationReplacement) {
        AlertDialog(
            onDismissRequest = { confirmCalibrationReplacement = false },
            title = { Text("Atualizar calibração?") },
            text = {
                Text(
                    "As medições existentes dependem da calibração anterior. Para evitar resultados misturados, elas serão removidas antes de salvar a nova calibração.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCalibrationReplacement = false
                        runtime.saveMicrophoneCalibration(clearMeasurements = true)
                    },
                ) { Text("Atualizar e limpar medições", color = Accent) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCalibrationReplacement = false }) {
                    Text("Cancelar", color = SecondaryText)
                }
            },
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF10212A), AppBackground),
                    center = Offset(600f, 520f),
                    radius = 1450f,
                ),
            ),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            MicrophoneResponseHeader(onBack = onBack, compact = landscape)
            if (landscape) {
                MicrophoneResponseLandscapeContent(
                    saved = saved,
                    points = responsePoints,
                    captureStatus = captureStatus,
                    inputLevelDbfs = liveFrame?.rmsDbFs,
                    dominantFrequencyHz = liveFrame?.dominantFrequencyHz,
                    clipping = statusIsError,
                    onStatusAction = statusAction,
                    canSave = canSaveLiveCapture,
                    observedFrameCount = observedFrameCount,
                    saving = calibrationSaveState is CalibrationSaveState.Saving,
                    onSave = saveLiveCalibration,
                )
            } else {
                MicrophoneResponsePortraitContent(
                    saved = saved,
                    points = responsePoints,
                    captureStatus = captureStatus,
                    inputLevelDbfs = liveFrame?.rmsDbFs,
                    dominantFrequencyHz = liveFrame?.dominantFrequencyHz,
                    clipping = statusIsError,
                    onStatusAction = statusAction,
                    canSave = canSaveLiveCapture,
                    observedFrameCount = observedFrameCount,
                    saving = calibrationSaveState is CalibrationSaveState.Saving,
                    onSave = saveLiveCalibration,
                )
            }
        }
    }
}

@Composable
private fun MicrophoneResponseHeader(onBack: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = if (compact) 10.dp else 14.dp)
            .height(if (compact) 48.dp else 58.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(label = "Voltar", onClick = onBack) { DetailBackGlyph() }
        Text(
            text = "RESPOSTA DO MICROFONE",
            modifier = Modifier.weight(1f),
            color = PrimaryText,
            fontSize = if (compact) 18.sp else 21.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            letterSpacing = .2.sp,
        )
        Spacer(Modifier.width(46.dp))
    }
}

@Composable
private fun MicrophoneResponsePortraitContent(
    saved: Boolean,
    points: List<FrequencyPoint>,
    captureStatus: String,
    inputLevelDbfs: Float?,
    dominantFrequencyHz: Float?,
    clipping: Boolean,
    onStatusAction: (() -> Unit)?,
    canSave: Boolean,
    observedFrameCount: Int,
    saving: Boolean,
    onSave: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LiveSpectrumStatus(
                    captureStatus = captureStatus,
                    inputLevelDbfs = inputLevelDbfs,
                    dominantFrequencyHz = dominantFrequencyHz,
                    compact = false,
                    clipping = clipping,
                    onAction = onStatusAction,
                )
                FrequencyResponseChart(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(382.dp),
                    compact = false,
                    points = points,
                )
            }
        }
        item { FrequencyConfidenceCard(compact = false, points = points) }
        item { SaveCalibrationButton(saved, canSave, observedFrameCount, saving, onSave, false) }
    }
}

@Composable
private fun MicrophoneResponseLandscapeContent(
    saved: Boolean,
    points: List<FrequencyPoint>,
    captureStatus: String,
    inputLevelDbfs: Float?,
    dominantFrequencyHz: Float?,
    clipping: Boolean,
    onStatusAction: (() -> Unit)?,
    canSave: Boolean,
    observedFrameCount: Int,
    saving: Boolean,
    onSave: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 18.dp, top = 5.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(
            modifier = Modifier.weight(1.38f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LiveSpectrumStatus(
                captureStatus = captureStatus,
                inputLevelDbfs = inputLevelDbfs,
                dominantFrequencyHz = dominantFrequencyHz,
                compact = true,
                clipping = clipping,
                onAction = onStatusAction,
            )
            FrequencyResponseChart(
                modifier = Modifier.fillMaxWidth().weight(1f),
                compact = true,
                points = points,
            )
        }
        Column(
            modifier = Modifier
                .weight(.82f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FrequencyConfidenceCard(
                compact = true,
                points = points,
                modifier = Modifier.weight(1f),
            )
            SaveCalibrationButton(
                saved = saved,
                enabled = canSave,
                observedFrameCount = observedFrameCount,
                saving = saving,
                onClick = onSave,
                compact = true,
            )
        }
    }
}

private data class FrequencyPoint(val hz: Float, val db: Float)

@Composable
private fun LiveSpectrumStatus(
    captureStatus: String,
    inputLevelDbfs: Float?,
    dominantFrequencyHz: Float?,
    compact: Boolean,
    clipping: Boolean,
    onAction: (() -> Unit)?,
) {
    val statusColor = when {
        clipping -> Color(0xFFFF4949)
        inputLevelDbfs != null -> Accent
        else -> SecondaryText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 11.dp else 13.dp))
            .background(Color(0xC40A1712))
            .border(1.dp, Accent.copy(alpha = .62f), RoundedCornerShape(if (compact) 11.dp else 13.dp))
            .clickable(enabled = onAction != null, role = Role.Button) { onAction?.invoke() }
            .padding(horizontal = if (compact) 11.dp else 13.dp, vertical = if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(if (compact) 8.dp else 10.dp)
                .clip(CircleShape)
                .background(statusColor),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = captureStatus,
            modifier = Modifier.weight(1f),
            color = statusColor,
            fontSize = if (compact) 11.sp else 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        inputLevelDbfs?.let {
            Text(
                text = "${"%.1f".format(it)} dBFS",
                color = PrimaryText,
                fontSize = if (compact) 11.sp else 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        dominantFrequencyHz?.let {
            Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
            Text(
                text = formatFrequency(it.toDouble()),
                color = Color(0xFF52D9FF),
                fontSize = if (compact) 11.sp else 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun FrequencyResponseChart(modifier: Modifier, compact: Boolean, points: List<FrequencyPoint>) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 16.dp else 18.dp))
            .background(Color(0x9C071015))
            .border(1.dp, Color(0xFF273740), RoundedCornerShape(if (compact) 16.dp else 18.dp))
            .padding(if (compact) 6.dp else 8.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val d = density
            val left = if (compact) 44f * d else 48f * d
            val right = size.width - 8f * d
            val top = if (compact) 19f * d else 24f * d
            val bottom = size.height - if (compact) 34f * d else 40f * d
            val plotWidth = right - left
            val plotHeight = bottom - top

            fun frequencyX(hz: Float): Float {
                val normalized = ln((hz / 20f).toDouble()) / ln(1000.0)
                return left + plotWidth * normalized.toFloat()
            }

            fun dbY(db: Float): Float = top + ((0f - db) / 120f) * plotHeight

            drawRoundRect(
                color = Color(0xFF091319),
                topLeft = Offset(left, top),
                size = Size(plotWidth, plotHeight),
                cornerRadius = CornerRadius(8f * d),
            )
            drawRoundRect(
                color = Color(0xFF34434B),
                topLeft = Offset(left, top),
                size = Size(plotWidth, plotHeight),
                cornerRadius = CornerRadius(8f * d),
                style = Stroke(1f * d),
            )

            val yTicks = listOf(0f, -20f, -40f, -60f, -80f, -100f, -120f)
            yTicks.forEach { db ->
                val y = dbY(db)
                drawLine(Color(0xFF26343B), Offset(left, y), Offset(right, y), 1f * d)
            }

            val xTicks = listOf(20f, 50f, 100f, 200f, 500f, 1000f, 2000f, 5000f, 10000f, 20000f)
            val minorTicks = listOf(
                30f, 40f, 60f, 70f, 80f, 90f, 150f, 300f, 400f, 600f, 700f, 800f, 900f,
                1500f, 3000f, 4000f, 6000f, 7000f, 8000f, 9000f, 15000f,
            )
            minorTicks.forEach { hz ->
                val x = frequencyX(hz)
                drawLine(Color(0xFF1D2B32), Offset(x, top), Offset(x, bottom), .75f * d)
            }
            xTicks.forEach { hz ->
                val x = frequencyX(hz)
                drawLine(Color(0xFF2A3940), Offset(x, top), Offset(x, bottom), 1f * d)
            }

            val chartPoints = points
                .filter { it.hz in 20f..20_000f && it.db.isFinite() }
                .map { Offset(frequencyX(it.hz), dbY(it.db.coerceIn(-120f, 0f))) }
            if (chartPoints.size < 2) return@Canvas
            val linePath = Path().apply {
                moveTo(chartPoints.first().x, chartPoints.first().y)
                chartPoints.drop(1).forEach { lineTo(it.x, it.y) }
            }
            val areaPath = Path().apply {
                moveTo(chartPoints.first().x, bottom)
                lineTo(chartPoints.first().x, chartPoints.first().y)
                chartPoints.drop(1).forEach { lineTo(it.x, it.y) }
                lineTo(chartPoints.last().x, bottom)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Accent.copy(alpha = .13f), Color.Transparent),
                    startY = top,
                    endY = bottom,
                ),
            )
            drawPath(linePath, Accent.copy(alpha = .18f), style = Stroke(6f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(linePath, Accent, style = Stroke(1.6f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))

            val nativeCanvas = drawContext.canvas.nativeCanvas
            val labelPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = PrimaryText.copy(alpha = .86f).toArgb()
                textSize = (if (compact) 9.5f else 10.5f) * d
            }
            yTicks.forEach { db ->
                labelPaint.textAlign = android.graphics.Paint.Align.RIGHT
                val label = if (db > 0) "+${db.toInt()}" else db.toInt().toString()
                nativeCanvas.drawText(label, left - 7f * d, dbY(db) + 4f * d, labelPaint)
            }
            labelPaint.textAlign = android.graphics.Paint.Align.CENTER
            xTicks.forEach { hz ->
                val label = when (hz) {
                    1000f -> "1k"
                    2000f -> "2k"
                    5000f -> "5k"
                    10000f -> "10k"
                    20000f -> "20k"
                    else -> hz.toInt().toString()
                }
                nativeCanvas.drawText(label, frequencyX(hz), bottom + 17f * d, labelPaint)
            }
            labelPaint.textAlign = android.graphics.Paint.Align.LEFT
            nativeCanvas.drawText("dBFS", 4f * d, top - 6f * d, labelPaint)
            labelPaint.textAlign = android.graphics.Paint.Align.RIGHT
            nativeCanvas.drawText("Hz", right, bottom + 31f * d, labelPaint)
        }
    }
}

@Composable
private fun FrequencyConfidenceCard(
    compact: Boolean,
    points: List<FrequencyPoint>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .background(Color(0xC40C151A))
            .border(1.dp, CardBorder, RoundedCornerShape(if (compact) 15.dp else 18.dp))
            .padding(horizontal = if (compact) 14.dp else 16.dp, vertical = if (compact) 10.dp else 14.dp),
    ) {
        Text(
            text = "Sinal por Faixa",
            color = PrimaryText,
            fontSize = if (compact) 16.sp else 19.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(if (compact) 5.dp else 8.dp))
        ConfidenceRow("Graves (20 - 120 Hz)", confidenceFor(points, 20f, 120f), compact)
        MicrophoneInfoDivider()
        ConfidenceRow("Médios (120 Hz - 4 kHz)", confidenceFor(points, 120f, 4_000f), compact)
        MicrophoneInfoDivider()
        ConfidenceRow("Agudos (4 - 20 kHz)", confidenceFor(points, 4_000f, 20_000f), compact)
    }
}

private fun confidenceFor(points: List<FrequencyPoint>, minimum: Float, maximum: Float): String {
    val levels = points.filter { it.hz in minimum..maximum && it.db.isFinite() }.map(FrequencyPoint::db)
    val peak = levels.maxOrNull() ?: return "Sem dados"
    return when {
        peak >= -35f -> "Forte"
        peak >= -60f -> "Detectado"
        peak >= -85f -> "Fraco"
        else -> "Sem sinal"
    }
}

@Composable
private fun ConfidenceRow(label: String, reliability: String, compact: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 46.dp else 58.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = PrimaryText,
            fontSize = if (compact) 12.sp else 15.sp,
            maxLines = 1,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = reliability,
            color = Accent,
            fontSize = if (compact) 13.sp else 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SaveCalibrationButton(
    saved: Boolean,
    enabled: Boolean,
    observedFrameCount: Int,
    saving: Boolean,
    onClick: () -> Unit,
    compact: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 54.dp else 66.dp)
            .clip(RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .background(
                Brush.horizontalGradient(
                    if (enabled) listOf(Color(0xFF4DAD18), Color(0xFF77C72C), Color(0xFF58AD22))
                    else listOf(Color(0xFF27322D), Color(0xFF303B34)),
                ),
            )
            .border(1.dp, Color(0xFF9AE743), RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SaveGlyph()
        Spacer(Modifier.width(12.dp))
        Text(
            text = when {
                saving -> "SALVANDO…"
                !enabled -> "CAPTURANDO ${observedFrameCount.coerceAtMost(20)}/20"
                saved -> "ATUALIZAR CALIBRAÇÃO"
                else -> "SALVAR CALIBRAÇÃO"
            },
            color = if (enabled) Color.White else SecondaryText,
            fontSize = if (compact) 17.sp else 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SaveGlyph() {
    Canvas(Modifier.size(27.dp)) {
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * .14f, size.height * .08f),
            size = Size(size.width * .72f, size.height * .84f),
            cornerRadius = CornerRadius(size.width * .06f),
            style = Stroke(size.width * .075f),
        )
        drawRect(
            color = Color.White,
            topLeft = Offset(size.width * .31f, size.height * .12f),
            size = Size(size.width * .36f, size.height * .25f),
            style = Stroke(size.width * .06f),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(size.width * .27f, size.height * .57f),
            size = Size(size.width * .46f, size.height * .27f),
            cornerRadius = CornerRadius(size.width * .04f),
            style = Stroke(size.width * .06f),
        )
    }
}

private enum class SignalType(val label: String) {
    PINK_NOISE("Ruído Rosa"),
    SWEEP("Sweep 20 Hz - 20 kHz"),
    SINE("Tom Senoidal"),
    WHITE_NOISE("Ruído Branco"),
    IMPULSE("Impulso"),
    POLARITY("Polaridade (Teste)"),
}

private data class LiveToolDescriptor(val title: String, val subtitle: String)

private val liveTools = listOf(
    LiveToolDescriptor("Gerador de Sinal", "Ruído rosa, sweep e tons de teste"),
    LiveToolDescriptor("Gain Staging / Ajudar", "Ajuste ganho, fader e master"),
    LiveToolDescriptor("Inteligibilidade da Voz", "Atividade vocal provável e balanço espectral"),
    LiveToolDescriptor("Detector de Microfonia", "Identifique frequências de feedback"),
    LiveToolDescriptor("Incidentes", "Histórico das frequências detectadas"),
    LiveToolDescriptor("Cobertura Relativa", "Compare 7 pontos reais em dBFS"),
    LiveToolDescriptor("Níveis de Entrada", "Acompanhe o microfone em dBFS"),
)

@Composable
private fun LiveToolsScreen(onBack: () -> Unit, onOpenTool: (Int) -> Unit) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF102219), AppBackground), Offset(520f, 520f), 1350f))
            .border(1.dp, Accent.copy(alpha = .48f), RoundedCornerShape(28.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            LiveScreenHeader("AO VIVO", onBack, landscape)
            Text(
                "Ferramentas de monitoramento e ajuste",
                color = SecondaryText,
                fontSize = if (landscape) 14.sp else 18.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(if (landscape) 10.dp else 24.dp))
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LazyColumn(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(bottom = 6.dp),
                    ) {
                        items(listOf(0, 1, 2, 3)) { index ->
                            LiveToolCard(liveTools[index], index, true, Modifier.height(75.dp)) { onOpenTool(index + 1) }
                        }
                    }
                    LazyColumn(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(bottom = 6.dp),
                    ) {
                        items(listOf(4, 5, 6)) { index ->
                            LiveToolCard(liveTools[index], index, true, Modifier.height(75.dp)) { onOpenTool(index + 1) }
                        }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(liveTools.indices.toList()) { index ->
                        LiveToolCard(liveTools[index], index, false, Modifier.height(104.dp)) { onOpenTool(index + 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveToolCard(
    tool: LiveToolDescriptor,
    index: Int,
    compact: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(if (compact) 15.dp else 20.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF12251D), CardBackground)))
            .border(1.dp, if (index == 3) Color(0xFF8C342F) else Color(0xFF385134), RoundedCornerShape(if (compact) 15.dp else 20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 18.dp else 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiveToolGlyph(index, compact)
        Spacer(Modifier.width(if (compact) 16.dp else 20.dp))
        Column(Modifier.weight(1f)) {
            Text(tool.title, color = PrimaryText, fontSize = if (compact) 18.sp else 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(tool.subtitle, color = SecondaryText, fontSize = if (compact) 13.sp else 16.sp)
        }
        Text("›", color = if (index == 3) Color(0xFFFF4D48) else Accent, fontSize = if (compact) 38.sp else 44.sp)
    }
}

@Composable
private fun LiveToolGlyph(index: Int, compact: Boolean) {
    val color = if (index == 3) Color(0xFFFF4D48) else Accent
    Canvas(
        Modifier
            .size(if (compact) 52.dp else 64.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(color.copy(alpha = .09f))
            .border(1.dp, color.copy(alpha = .42f), RoundedCornerShape(15.dp)),
    ) {
        when (index) {
            0 -> repeat(5) { i ->
                val h = size.height * listOf(.28f, .55f, .82f, .55f, .28f)[i]
                val x = size.width * (.22f + i * .14f)
                drawLine(color, Offset(x, center.y - h / 2f), Offset(x, center.y + h / 2f), 2.1f * density, StrokeCap.Round)
            }
            1 -> repeat(3) { i ->
                val x = size.width * (.28f + i * .22f)
                drawLine(color, Offset(x, size.height * .2f), Offset(x, size.height * .8f), 1.8f * density)
                val y = size.height * listOf(.37f, .62f, .46f)[i]
                drawCircle(color, 4f * density, Offset(x, y))
            }
            2 -> {
                drawArc(color, 205f, 130f, false, Offset(size.width * .17f, size.height * .17f), Size(size.width * .66f, size.height * .66f), style = Stroke(2.2f * density, cap = StrokeCap.Round))
                drawCircle(color, size.minDimension * .07f, center)
            }
            else -> {
                val p = Path().apply {
                    moveTo(size.width * .16f, center.y)
                    lineTo(size.width * .31f, center.y)
                    lineTo(size.width * .39f, size.height * .3f)
                    lineTo(size.width * .5f, size.height * .72f)
                    lineTo(size.width * .61f, size.height * .28f)
                    lineTo(size.width * .7f, center.y)
                    lineTo(size.width * .84f, center.y)
                }
                drawPath(p, color, style = Stroke(2.3f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
private fun LiveScreenHeader(title: String, onBack: () -> Unit, compact: Boolean, color: Color = PrimaryText) {
    Row(
        Modifier.fillMaxWidth().height(if (compact) 49.dp else 72.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(if (compact) 42.dp else 52.dp).clip(RoundedCornerShape(14.dp))
                .semantics { contentDescription = "Voltar" }
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { GuidedBackGlyph(compact) }
        Text(
            title,
            Modifier.weight(1f),
            color = color,
            fontSize = if (compact) 18.sp else 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Spacer(Modifier.width(if (compact) 42.dp else 52.dp))
    }
}

@Composable
private fun GainStagingScreen(onBack: () -> Unit, onConfirm: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    val saveState by runtime.gainStagingSaveState.collectAsStateWithLifecycle()
    val captureStartState by runtime.captureStartState.collectAsStateWithLifecycle()
    val running = analyzerState as? AudioAnalyzerState.Running
    val frame = running?.frame
    var samples by remember { mutableStateOf<List<GainStagingSample>>(emptyList()) }
    var sampleSessionId by remember { mutableStateOf<Long?>(null) }
    var captureHadClipping by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var channelLabel by rememberSaveable { mutableStateOf("") }
    var gain by rememberSaveable { mutableStateOf<Float?>(null) }
    var fader by rememberSaveable { mutableStateOf<Float?>(null) }
    var master by rememberSaveable { mutableStateOf<Float?>(null) }
    // These attestations describe physical conditions that can change whenever capture stops.
    // Deliberately do not save them across process recreation or a new analyzer session.
    var representativeSourceConfirmed by remember { mutableStateOf(false) }
    var safeOutputConfirmed by remember { mutableStateOf(false) }
    var pflDirectOutConfirmed by remember { mutableStateOf(false) }
    var captureRequestPending by remember { mutableStateOf(false) }
    var nowNanos by remember { mutableStateOf(System.nanoTime()) }
    val selectedMicrophone = runtimeState.microphone
    val captureMode = if (selectedMicrophone?.kind == MicrophoneKind.AUDIO_INTERFACE) {
        AudioGainStagingMode.ELECTRICAL_INTERFACE
    } else {
        AudioGainStagingMode.ACOUSTIC_REFERENCE
    }
    val permissionAction = rememberAudioPermissionAction(
        onDenied = {
            permissionDenied = true
            captureRequestPending = false
        },
    ) {
        permissionDenied = false
        runtime.clearGainStagingSaveState()
        runtime.startGainStagingCapture()
    }
    val requestAndStart: () -> Unit = request@{
        if (captureRequestPending || captureStartState is CaptureStartState.Pending) return@request
        captureRequestPending = true
        captureHadClipping = false
        samples = emptyList()
        sampleSessionId = null
        representativeSourceConfirmed = false
        safeOutputConfirmed = false
        pflDirectOutConfirmed = false
        runtime.clearCaptureStartState()
        permissionAction()
    }
    val ensureCaptureStarted: () -> Unit = {
        val permissionGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!captureRequestPending && captureStartState !is CaptureStartState.Pending &&
            analyzerState !is AudioAnalyzerState.Running &&
            analyzerState !is AudioAnalyzerState.Starting &&
            saveState !is GainStagingSaveState.Saving && saveState !is GainStagingSaveState.Saved &&
            (!permissionDenied || permissionGranted)
        ) requestAndStart()
    }
    val currentEnsureCaptureStarted by rememberUpdatedState(ensureCaptureStarted)
    LaunchedEffect(Unit) {
        while (true) {
            nowNanos = System.nanoTime()
            delay(250)
        }
    }
    LaunchedEffect(running?.sessionId, frame?.capturedAtNanos) {
        frame?.let { current ->
            val session = running.sessionId
            if (sampleSessionId != session) {
                sampleSessionId = session
                samples = emptyList()
                captureHadClipping = false
                representativeSourceConfirmed = false
                safeOutputConfirmed = false
                pflDirectOutConfirmed = false
            }
            if (current.rmsDbFs.isFinite() && current.peakDbFs.isFinite()) {
                if (current.peakDbFs >= -.5f) captureHadClipping = true
                val sample = GainStagingSample(current.capturedAtNanos, current.rmsDbFs, current.peakDbFs)
                val windowStart = current.capturedAtNanos - 5_000_000_000L
                samples = (samples.filter { it.capturedAtNanos >= windowStart } + sample)
                    .distinctBy(GainStagingSample::capturedAtNanos)
                    .sortedBy(GainStagingSample::capturedAtNanos)
            }
        }
    }
    LaunchedEffect(analyzerState) {
        if (analyzerState is AudioAnalyzerState.Running || analyzerState is AudioAnalyzerState.Failed) {
            captureRequestPending = false
        }
    }
    LaunchedEffect(captureStartState) {
        if (captureStartState is CaptureStartState.Error) captureRequestPending = false
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> currentEnsureCaptureStarted()
                Lifecycle.Event.ON_PAUSE -> {
                    captureRequestPending = false
                    runtime.stopCapture()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            currentEnsureCaptureStarted()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runtime.stopCapture()
        }
    }
    LaunchedEffect(saveState) {
        if (saveState is GainStagingSaveState.Saved) {
            runtime.clearGainStagingSaveState()
            onConfirm()
        }
    }
    val assessment = GainStagingEvaluator.evaluate(samples, nowNanos, captureMode)
    val effectiveAssessment = if (captureHadClipping && assessment.status != GainStagingStatus.STALE) {
        assessment.copy(status = GainStagingStatus.CLIPPING)
    } else assessment
    val electricalCaptureTrusted = running?.input?.unprocessedCapture == true &&
        running.input.activePreprocessing.isEmpty()
    val measurementReady = when (captureMode) {
        AudioGainStagingMode.ACOUSTIC_REFERENCE -> effectiveAssessment.status == GainStagingStatus.REFERENCE_READY
        AudioGainStagingMode.ELECTRICAL_INTERFACE ->
            effectiveAssessment.status == GainStagingStatus.TARGET && electricalCaptureTrusted
    }
    val canSave = !permissionDenied && running != null && selectedMicrophone != null && measurementReady &&
        channelLabel.trim().isNotEmpty() && gain != null && fader != null && master != null &&
        representativeSourceConfirmed && safeOutputConfirmed &&
        (captureMode != AudioGainStagingMode.ELECTRICAL_INTERFACE || pflDirectOutConfirmed) &&
        saveState !is GainStagingSaveState.Saving
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF0D1C18), AppBackground), Offset(520f, 900f), 1500f))
            .border(1.dp, Accent.copy(alpha = .42f), RoundedCornerShape(29.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            LiveScreenHeader("GAIN STAGING / AJUDAR", onBack, landscape)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(if (landscape) 10.dp else 14.dp),
            ) {
                item {
                    GainStagingTruthCard(
                        running = running,
                        analyzerState = analyzerState,
                        commandPending = captureStartState is CaptureStartState.Pending,
                        commandFailure = (captureStartState as? CaptureStartState.Error)?.reason,
                        mode = captureMode,
                        pflDirectOutConfirmed = pflDirectOutConfirmed,
                        assessment = effectiveAssessment,
                        permissionDenied = permissionDenied,
                        compact = landscape,
                        onRetry = requestAndStart,
                        onOpenSettings = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        },
                    )
                }
                item {
                    OutlinedTextField(
                        value = channelLabel,
                        onValueChange = { channelLabel = it.take(120) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Canal / fonte verificada") },
                        supportingText = { Text("Ex.: Pastor (Púlpito). Este nome será salvo no histórico.") },
                    )
                }
                item {
                    OperatorConsoleCard(
                        gain = gain,
                        fader = fader,
                        master = master,
                        compact = landscape,
                        onGainChange = { gain = it },
                        onFaderChange = { fader = it },
                        onMasterChange = { master = it },
                    )
                }
                item {
                    GainStagingConfirmationsCard(
                        electrical = captureMode == AudioGainStagingMode.ELECTRICAL_INTERFACE,
                        representativeSourceConfirmed = representativeSourceConfirmed,
                        safeOutputConfirmed = safeOutputConfirmed,
                        pflDirectOutConfirmed = pflDirectOutConfirmed,
                        compact = landscape,
                        onRepresentativeSourceChange = { representativeSourceConfirmed = it },
                        onSafeOutputChange = { safeOutputConfirmed = it },
                        onPflDirectOutChange = { pflDirectOutConfirmed = it },
                    )
                }
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF11191D),
                        shape = RoundedCornerShape(18.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SubwooferSignal.copy(alpha = .55f)),
                    ) {
                        Text(
                            "Segurança: comece com a saída baixa, evite feedback e reduza imediatamente se houver clipping. " +
                                "O app não lê nem move os controles físicos da mesa.",
                            modifier = Modifier.padding(16.dp),
                            color = PrimaryText,
                            fontSize = if (landscape) 13.sp else 14.sp,
                        )
                    }
                }
                if (saveState is GainStagingSaveState.Error) {
                    item {
                        val reason = (saveState as GainStagingSaveState.Error).reason
                        Text(reason, color = Color(0xFFFF625A), fontSize = 14.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                item {
                    LivePrimaryButton(
                        text = when {
                            saveState is GainStagingSaveState.Saving -> "Salvando verificação…"
                            captureMode == AudioGainStagingMode.ELECTRICAL_INTERFACE -> "Salvar nível validado"
                            else -> "Salvar verificação manual"
                        },
                        compact = landscape,
                        enabled = canSave,
                    ) {
                        val input = running?.input ?: return@LivePrimaryButton
                        val microphone = selectedMicrophone ?: return@LivePrimaryButton
                        val currentGain = gain ?: return@LivePrimaryButton
                        val currentFader = fader ?: return@LivePrimaryButton
                        val currentMaster = master ?: return@LivePrimaryButton
                        runtime.saveGainStagingSession(
                            GainStagingSession(
                                id = UUID.randomUUID().toString(),
                                channelLabel = channelLabel.trim(),
                                mode = if (captureMode == AudioGainStagingMode.ELECTRICAL_INTERFACE) {
                                    GainStagingCaptureMode.ELECTRICAL_INTERFACE
                                } else GainStagingCaptureMode.ACOUSTIC_REFERENCE,
                                microphoneDeviceId = microphone.deviceId,
                                actualInputDeviceId = input.deviceId,
                                actualInputDeviceType = input.deviceType,
                                inputDeviceName = input.deviceName,
                                audioSourceName = input.audioSourceName,
                                unprocessedCapture = input.unprocessedCapture,
                                activePreprocessing = input.activePreprocessing,
                                sampleRateHz = frame?.sampleRateHz ?: microphone.sampleRateHz,
                                measuredAtEpochMillis = System.currentTimeMillis(),
                                durationMillis = effectiveAssessment.durationMillis,
                                frameCount = effectiveAssessment.frameCount,
                                averageRmsDbfs = effectiveAssessment.averageRmsDbFs!!.toDouble(),
                                maximumPeakDbfs = effectiveAssessment.maximumPeakDbFs!!.toDouble(),
                                minimumRmsDbfs = effectiveAssessment.minimumRmsDbFs!!.toDouble(),
                                maximumRmsDbfs = effectiveAssessment.maximumRmsDbFs!!.toDouble(),
                                stabilityDb = effectiveAssessment.stabilityDb!!.toDouble(),
                                gainDb = currentGain.toDouble(),
                                faderDb = currentFader.toDouble(),
                                masterDb = currentMaster.toDouble(),
                                confirmedRepresentativeSource = representativeSourceConfirmed,
                                confirmedSafeOutput = safeOutputConfirmed,
                                confirmedPflOrDirectOut = captureMode == AudioGainStagingMode.ELECTRICAL_INTERFACE &&
                                    pflDirectOutConfirmed,
                                verdict = if (captureMode == AudioGainStagingMode.ELECTRICAL_INTERFACE) {
                                    GainStagingVerdict.ELECTRICAL_LEVEL_OK
                                } else GainStagingVerdict.MANUAL_REFERENCE_SAVED,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GainStagingTruthCard(
    running: AudioAnalyzerState.Running?,
    analyzerState: AudioAnalyzerState,
    commandPending: Boolean,
    commandFailure: String?,
    mode: AudioGainStagingMode,
    pflDirectOutConfirmed: Boolean,
    assessment: com.churchsoundai.app.audio.GainStagingAssessment,
    permissionDenied: Boolean,
    compact: Boolean,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val status = when {
        permissionDenied -> "Permissão do microfone negada"
        commandFailure != null -> commandFailure
        commandPending -> "Preparando entrada de áudio…"
        analyzerState is AudioAnalyzerState.Failed -> analyzerState.failure.userMessage
        analyzerState is AudioAnalyzerState.Starting -> "Iniciando entrada de áudio…"
        assessment.status == GainStagingStatus.CLIPPING -> "CLIPPING — reduza imediatamente e reinicie"
        assessment.status == GainStagingStatus.TOO_HIGH -> "Nível alto — reduza o pré-amplificador"
        assessment.status == GainStagingStatus.INVALID -> "Dados de captura inválidos"
        assessment.status == GainStagingStatus.STALE -> "Captura interrompida — tente novamente"
        mode == AudioGainStagingMode.ELECTRICAL_INTERFACE && !pflDirectOutConfirmed ->
            "Confirme a ligação PFL/direct-out antes de avaliar"
        mode == AudioGainStagingMode.ELECTRICAL_INTERFACE &&
            (running?.input?.unprocessedCapture != true || running.input.activePreprocessing.isNotEmpty()) ->
            "Captura aproximada — validação elétrica indisponível"
        else -> when (assessment.status) {
            GainStagingStatus.WAITING_FOR_SIGNAL -> "Aguardando sinal útil"
            GainStagingStatus.MEASURING -> "Medindo janela estável (${assessment.frameCount}/20+)"
            GainStagingStatus.UNSTABLE -> "Sinal instável — mantenha a fonte constante"
            GainStagingStatus.TOO_LOW -> "Nível elétrico baixo — aumente lentamente"
            GainStagingStatus.TARGET -> "Faixa elétrica adequada"
            GainStagingStatus.TOO_HIGH -> "Nível alto — reduza o pré-amplificador"
            GainStagingStatus.CLIPPING -> "CLIPPING — reduza imediatamente e reinicie"
            GainStagingStatus.STALE -> "Captura interrompida — tente novamente"
            GainStagingStatus.INVALID -> "Dados de captura inválidos"
            GainStagingStatus.REFERENCE_READY -> "Referência acústica estável pronta"
        }
    }
    val electricalNotAuthoritative = mode == AudioGainStagingMode.ELECTRICAL_INTERFACE &&
        (!pflDirectOutConfirmed || running?.input?.unprocessedCapture != true || running.input.activePreprocessing.isNotEmpty())
    val criticalAlert = permissionDenied || commandFailure != null || analyzerState is AudioAnalyzerState.Failed ||
        assessment.status in listOf(
            GainStagingStatus.CLIPPING,
            GainStagingStatus.TOO_HIGH,
            GainStagingStatus.INVALID,
            GainStagingStatus.STALE,
        )
    val statusColor = when {
        permissionDenied || commandFailure != null || analyzerState is AudioAnalyzerState.Failed -> Color(0xFFFF5148)
        assessment.status in listOf(GainStagingStatus.CLIPPING, GainStagingStatus.TOO_HIGH, GainStagingStatus.INVALID) -> Color(0xFFFF5148)
        electricalNotAuthoritative -> SubwooferSignal
        assessment.status in listOf(GainStagingStatus.TARGET, GainStagingStatus.REFERENCE_READY) -> Accent
        assessment.status in listOf(GainStagingStatus.TOO_LOW, GainStagingStatus.UNSTABLE) -> SubwooferSignal
        else -> SecondaryText
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardBackground.copy(alpha = .93f),
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = .55f)),
    ) {
        Column(Modifier.padding(if (compact) 14.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (mode == AudioGainStagingMode.ELECTRICAL_INTERFACE) {
                    if (pflDirectOutConfirmed) "MODO ELÉTRICO • PFL/DIRECT-OUT CONFIRMADO" else "INTERFACE SELECIONADA • LIGAÇÃO A CONFIRMAR"
                } else "REFERÊNCIA ACÚSTICA RELATIVA",
                color = Accent,
                fontSize = if (compact) 13.sp else 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                status,
                modifier = if (criticalAlert) {
                    Modifier
                        .testTag("gain-staging-critical-status")
                        .semantics { liveRegion = LiveRegionMode.Assertive }
                } else Modifier,
                color = statusColor,
                fontSize = if (compact) 18.sp else 21.sp,
                fontWeight = FontWeight.Bold,
            )
            running?.let { live ->
                val rms = assessment.averageRmsDbFs ?: live.frame?.rmsDbFs
                val peak = assessment.maximumPeakDbFs ?: live.frame?.peakDbFs
                Text(
                    "RMS ${rms.dbfs()}   •   Pico ${peak.dbfs()}   •   ${assessment.durationMillis / 1000f} s",
                    color = PrimaryText,
                    fontSize = if (compact) 14.sp else 16.sp,
                )
                Text(
                    "Entrada real: ${live.input.deviceName} (#${live.input.deviceId}) • ${live.config.minimumSpectrumFrequencyHz.roundToInt()}–${live.config.maximumSpectrumFrequencyHz.roundToInt()} Hz",
                    color = SecondaryText,
                    fontSize = if (compact) 12.sp else 13.sp,
                )
                Text(
                    "Fonte: ${live.input.audioSourceName}" + if (live.input.activePreprocessing.isEmpty()) {
                        " • sem pré-processamento detectado"
                    } else " • processamento: ${live.input.activePreprocessing.joinToString()}",
                    color = if (live.input.unprocessedCapture && live.input.activePreprocessing.isEmpty()) Accent else SubwooferSignal,
                    fontSize = if (compact) 12.sp else 13.sp,
                )
            }
            Text(
                if (mode == AudioGainStagingMode.ACOUSTIC_REFERENCE) {
                    "O dBFS do celular é apenas uma referência acústica relativa; ele não mede o ganho interno da mesa nem dB SPL."
                } else {
                    "A validação elétrica só é liberada com interface selecionada, rota fixa e captura não processada."
                },
                color = SecondaryText,
                fontSize = if (compact) 12.sp else 13.sp,
            )
            if (permissionDenied || commandFailure != null || analyzerState is AudioAnalyzerState.Failed || assessment.status in listOf(
                    GainStagingStatus.CLIPPING, GainStagingStatus.STALE, GainStagingStatus.INVALID,
                )
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onRetry) { Text("Reiniciar", color = Accent) }
                    if (permissionDenied) TextButton(onClick = onOpenSettings) { Text("Abrir Configurações", color = Accent) }
                }
            }
        }
    }
}

@Composable
private fun GainStagingConfirmationsCard(
    electrical: Boolean,
    representativeSourceConfirmed: Boolean,
    safeOutputConfirmed: Boolean,
    pflDirectOutConfirmed: Boolean,
    compact: Boolean,
    onRepresentativeSourceChange: (Boolean) -> Unit,
    onSafeOutputChange: (Boolean) -> Unit,
    onPflDirectOutChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardBackground.copy(alpha = .92f),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
    ) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("CONFIRMAÇÕES DE SEGURANÇA", color = PrimaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            SignalToggleRow(
                "A fonte está tocando em intensidade representativa",
                representativeSourceConfirmed,
                compact,
                enabled = true,
            ) { onRepresentativeSourceChange(!representativeSourceConfirmed) }
            SignalToggleRow(
                "A saída começou baixa e está sem feedback",
                safeOutputConfirmed,
                compact,
                enabled = true,
            ) { onSafeOutputChange(!safeOutputConfirmed) }
            if (electrical) {
                SignalToggleRow(
                    "A interface está ligada ao PFL/direct-out da mesa",
                    pflDirectOutConfirmed,
                    compact,
                    enabled = true,
                ) { onPflDirectOutChange(!pflDirectOutConfirmed) }
            }
        }
    }
}

@Composable
private fun OperatorConsoleCard(
    gain: Float?,
    fader: Float?,
    master: Float?,
    compact: Boolean,
    onGainChange: (Float) -> Unit,
    onFaderChange: (Float) -> Unit,
    onMasterChange: (Float) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardBackground.copy(alpha = .92f),
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text("POSIÇÕES INFORMADAS PELO OPERADOR", color = PrimaryText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Toque ou arraste. Estes valores não são lidos nem alterados na mesa.", color = SecondaryText, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().height(if (compact) 230.dp else 280.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                ManualGainMeter("Gain", gain, 0f, 60f, compact, Modifier.weight(1f), onGainChange)
                ManualGainMeter("Fader", fader, -60f, 12f, compact, Modifier.weight(1f), onFaderChange)
                ManualGainMeter("Master", master, -60f, 12f, compact, Modifier.weight(1f), onMasterChange)
            }
        }
    }
}

@Composable
private fun ManualGainMeter(
    label: String,
    value: Float?,
    minimum: Float,
    maximum: Float,
    compact: Boolean,
    modifier: Modifier,
    onValueChange: (Float) -> Unit,
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    fun valueForY(y: Float, height: Float): Float {
        if (height <= 0f) return minimum
        val raw = maximum - (y / height).coerceIn(0f, 1f) * (maximum - minimum)
        return (raw * 2f).roundToInt() / 2f
    }
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = PrimaryText, fontSize = if (compact) 15.sp else 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Canvas(
            Modifier
                .weight(1f)
                .fillMaxWidth(.9f)
                .pointerInput(label) {
                    detectTapGestures { offset -> currentOnValueChange(valueForY(offset.y, size.height.toFloat())) }
                }
                .pointerInput(label) {
                    detectDragGestures { change, _ ->
                        currentOnValueChange(valueForY(change.position.y, size.height.toFloat()))
                        change.consume()
                    }
                }
                .semantics {
                    contentDescription = "$label da mesa, valor informado pelo operador"
                    stateDescription = value?.let { "${it.signedDb()} dB" } ?: "não informado"
                    progressBarRangeInfo = ProgressBarRangeInfo(value ?: minimum, minimum..maximum, 144)
                    setProgress { target ->
                        currentOnValueChange(((target.coerceIn(minimum, maximum) * 2f).roundToInt()) / 2f)
                        true
                    }
                },
        ) {
            val top = 8f * density
            val bottom = size.height - 7f * density
            val trackWidth = (if (compact) 22f else 25f) * density
            val trackX = size.width * .62f
            val trackLeft = trackX - trackWidth / 2f
            fun yFor(db: Float): Float = top + ((maximum - db) / (maximum - minimum)) * (bottom - top)
            drawRoundRect(Color(0xFF141D21), Offset(trackLeft, top), Size(trackWidth, bottom - top), CornerRadius(5f * density))
            val displayValue = (value ?: minimum).coerceIn(minimum, maximum)
            if (value != null) {
                val fillTop = yFor(displayValue)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF96F13B), Color(0xFF3DB515)), fillTop, bottom),
                    Offset(trackLeft, fillTop), Size(trackWidth, bottom - fillTop), CornerRadius(5f * density),
                )
            }
            drawRoundRect(Color(0xFF39474C), Offset(trackLeft, top), Size(trackWidth, bottom - top), CornerRadius(5f * density), style = Stroke(1f * density))
            val scale = if (minimum == 0f) listOf(60, 48, 36, 24, 12, 0)
            else listOf(12, 6, 0, -6, -12, -18, -24, -30, -36, -60)
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true
                color = SecondaryText.copy(alpha = .78f).toArgb()
                textSize = (if (compact) 9.5f else 11.5f) * density
                textAlign = android.graphics.Paint.Align.RIGHT
            }
            scale.forEach { db ->
                val y = yFor(db.toFloat())
                drawLine(if (db == 0) Accent else CardBorder, Offset(trackLeft - 11f * density, y), Offset(trackLeft - 4f * density, y), 1f * density)
                drawContext.canvas.nativeCanvas.drawText(if (db > 0) "+$db" else "$db", trackLeft - 15f * density, y + 4f * density, paint)
                drawLine(CardBorder, Offset(trackLeft + trackWidth + 4f * density, y), Offset(trackLeft + trackWidth + 13f * density, y), 1f * density)
            }
            if (value != null) {
                val knobY = yFor(displayValue)
                drawLine(Color(0xFFE4FF8A), Offset(trackLeft, knobY), Offset(trackLeft + trackWidth, knobY), 3f * density, StrokeCap.Round)
            }
        }
        Text(
            value?.let { "${it.signedDb()} dB" } ?: "Não informado",
            color = if (value == null) SecondaryText else Accent,
            fontSize = if (compact) 13.sp else 15.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
    }
}

private fun Float?.dbfs(): String = this?.let { String.format(Locale.forLanguageTag("pt-BR"), "%.1f dBFS", it) } ?: "—"

private fun Float.signedDb(): String = String.format(Locale.forLanguageTag("pt-BR"), if (this > 0f) "+%.1f" else "%.1f", this)

@Composable
private fun VoiceIntelligibilityScreen(onBack: () -> Unit, onOpenFeedback: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    val captureStartState by runtime.captureStartState.collectAsStateWithLifecycle()
    val running = analyzerState as? AudioAnalyzerState.Running
    val frame = running?.frame
    var samples by remember { mutableStateOf<List<VoiceAnalysisSample>>(emptyList()) }
    var sampleSessionId by remember { mutableStateOf<Long?>(null) }
    var voiceOnlyConfirmed by remember { mutableStateOf(false) }
    var voiceConfirmationEpochNanos by remember { mutableStateOf<Long?>(null) }
    var voiceNoiseFloorDbFs by remember { mutableStateOf<Float?>(null) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var captureRequestPending by remember { mutableStateOf(false) }
    var nowNanos by remember { mutableStateOf(System.nanoTime()) }
    val permissionAction = rememberAudioPermissionAction(
        onDenied = {
            permissionDenied = true
            captureRequestPending = false
        },
    ) {
        permissionDenied = false
        runtime.startVoiceSupportCapture()
    }
    val requestAndStart: () -> Unit = request@{
        if (captureRequestPending || captureStartState is CaptureStartState.Pending) return@request
        captureRequestPending = true
        samples = emptyList()
        sampleSessionId = null
        voiceOnlyConfirmed = false
        voiceConfirmationEpochNanos = null
        voiceNoiseFloorDbFs = null
        runtime.clearCaptureStartState()
        permissionAction()
    }
    val ensureCaptureStarted: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!captureRequestPending && captureStartState !is CaptureStartState.Pending &&
            analyzerState !is AudioAnalyzerState.Running && analyzerState !is AudioAnalyzerState.Starting &&
            (!permissionDenied || granted)
        ) requestAndStart()
    }
    val currentEnsureCaptureStarted by rememberUpdatedState(ensureCaptureStarted)
    LaunchedEffect(Unit) {
        while (true) {
            nowNanos = System.nanoTime()
            delay(250)
        }
    }
    LaunchedEffect(running?.sessionId, frame?.capturedAtNanos) {
        if (running == null) return@LaunchedEffect
        if (sampleSessionId != running.sessionId) {
            sampleSessionId = running.sessionId
            samples = emptyList()
            voiceOnlyConfirmed = false
            voiceConfirmationEpochNanos = null
            voiceNoiseFloorDbFs = null
        }
        frame?.let { current ->
            val confirmationEpoch = voiceConfirmationEpochNanos
            if (voiceOnlyConfirmed && confirmationEpoch != null &&
                current.capturedAtNanos < confirmationEpoch
            ) return@let
            val sample = VoiceAnalysisSample(
                capturedAtNanos = current.capturedAtNanos,
                rmsDbFs = current.rmsDbFs,
                peakDbFs = current.peakDbFs,
                dominantFrequencyHz = current.dominantFrequencyHz,
                spectrum = current.spectrum,
                temporalFeatures = current.voiceTemporalFeatures,
            )
            val windowStart = current.capturedAtNanos - VoiceSupportEvaluator.WINDOW_NANOS
            samples = (samples.filter { it.capturedAtNanos >= windowStart } + sample)
                .distinctBy(VoiceAnalysisSample::capturedAtNanos)
                .sortedBy(VoiceAnalysisSample::capturedAtNanos)
        }
    }
    LaunchedEffect(analyzerState, captureStartState) {
        if (analyzerState is AudioAnalyzerState.Running || analyzerState is AudioAnalyzerState.Failed ||
            captureStartState is CaptureStartState.Error
        ) captureRequestPending = false
        if (analyzerState !is AudioAnalyzerState.Running || captureStartState is CaptureStartState.Error) {
            samples = emptyList()
            sampleSessionId = null
            voiceOnlyConfirmed = false
            voiceConfirmationEpochNanos = null
            voiceNoiseFloorDbFs = null
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> currentEnsureCaptureStarted()
                Lifecycle.Event.ON_PAUSE -> {
                    captureRequestPending = false
                    voiceOnlyConfirmed = false
                    voiceConfirmationEpochNanos = null
                    voiceNoiseFloorDbFs = null
                    runtime.stopCapture()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            currentEnsureCaptureStarted()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runtime.stopCapture()
        }
    }
    val backendFailure = (analyzerState as? AudioAnalyzerState.Failed)?.failure?.userMessage
        ?: (captureStartState as? CaptureStartState.Error)?.reason
    val activeSessionSamples = if (
        running != null && sampleSessionId == running.sessionId && backendFailure == null
    ) {
        val confirmationEpoch = voiceConfirmationEpochNanos
        if (voiceOnlyConfirmed && confirmationEpoch != null) {
            samples.filter { it.capturedAtNanos >= confirmationEpoch }
        } else samples
    } else emptyList()
    val captureIsAuthoritative = running?.input?.let {
        it.unprocessedCapture && it.activePreprocessing.isEmpty()
    } == true
    val ambientNoiseCandidate = if (voiceOnlyConfirmed) {
        voiceNoiseFloorDbFs
    } else {
        VoiceSupportEvaluator.estimateNoiseFloorDbFs(activeSessionSamples)
    }
    val assessment = VoiceSupportEvaluator.evaluate(
        samples = activeSessionSamples,
        nowNanos = nowNanos,
        confirmedVoiceOnly = voiceOnlyConfirmed,
        authoritativeCapture = captureIsAuthoritative,
        noiseFloorDbFs = voiceNoiseFloorDbFs,
    )
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF0B2019), AppBackground), Offset(520f, 720f), 1450f))
            .border(1.dp, Accent.copy(alpha = .5f), RoundedCornerShape(28.dp))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight && fontScale <= 1.3f
        Column(Modifier.fillMaxSize()) {
            LiveScreenHeader("INTELIGIBILIDADE DA VOZ", onBack, landscape)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(if (landscape) 10.dp else 14.dp),
            ) {
                item {
                    VoiceCaptureStatusCard(
                        analyzerState = analyzerState,
                        running = running,
                        assessment = assessment,
                        permissionDenied = permissionDenied,
                        commandPending = captureRequestPending || captureStartState is CaptureStartState.Pending,
                        failure = backendFailure,
                        compact = landscape,
                        onRetry = requestAndStart,
                        onOpenSettings = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        },
                    )
                }
                item {
                    VoiceSourceConfirmationCard(
                        confirmed = voiceOnlyConfirmed,
                        enabled = running != null && backendFailure == null && ambientNoiseCandidate != null,
                        noiseFloorDbFs = ambientNoiseCandidate,
                        compact = landscape,
                        onChange = { confirmed ->
                            val frozenNoiseFloor = if (confirmed) {
                                VoiceSupportEvaluator.estimateNoiseFloorDbFs(samples)
                            } else null
                            if (confirmed && frozenNoiseFloor == null) return@VoiceSourceConfirmationCard
                            samples = emptyList()
                            voiceOnlyConfirmed = confirmed
                            voiceConfirmationEpochNanos = confirmed.takeIf { it }?.let { System.nanoTime() }
                            voiceNoiseFloorDbFs = frozenNoiseFloor
                        },
                    )
                }
                item {
                    if (landscape) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IntelligibilityGauge(assessment, Modifier.weight(.40f).height(190.dp), true)
                            VoiceMetricRows(assessment.bands, true, !voiceOnlyConfirmed, Modifier.weight(.60f))
                        }
                    } else {
                        IntelligibilityGauge(assessment, Modifier.fillMaxWidth().height(225.dp), false)
                        VoiceMetricRows(assessment.bands, false, !voiceOnlyConfirmed, Modifier.fillMaxWidth())
                    }
                }
                item { VoiceSuggestionCard(assessment, landscape, onOpenFeedback) }
                item {
                    Text(
                        "Análise ao vivo • não salva áudio • ${VoiceSupportEvaluator.ALGORITHM_VERSION}. " +
                            "Este índice heurístico identifica atividade vocal provável e balanço espectral; não é STI/STIPA nem mede compreensão. " +
                            "O resultado só é liberado após você confirmar que música e tons estão pausados.",
                        color = SecondaryText,
                        fontSize = if (landscape) 11.sp else 12.sp,
                        lineHeight = if (landscape) 14.sp else 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun IntelligibilityGauge(assessment: VoiceSupportAssessment, modifier: Modifier, compact: Boolean) {
    val score = assessment.probableVoiceActivityPercent
    val stateLabel = when (assessment.status) {
        VoiceSupportStatus.WAITING_FOR_SIGNAL -> "Aguardando sinal útil"
        VoiceSupportStatus.MEASURING -> "Medindo voz provável"
        VoiceSupportStatus.NO_VOICE_DETECTED -> "Nenhuma voz provável"
        VoiceSupportStatus.SOURCE_CONFIRMATION_REQUIRED -> "Sinal ainda não confirmado"
        VoiceSupportStatus.APPROXIMATE_CAPTURE -> "Captura apenas indicativa"
        VoiceSupportStatus.LOW_CONFIDENCE -> "Confiança insuficiente"
        VoiceSupportStatus.READY -> "Atividade vocal provável"
        VoiceSupportStatus.CLIPPING -> "Clipping detectado"
        VoiceSupportStatus.STALE -> "Captura interrompida"
        VoiceSupportStatus.INVALID -> "Dados inválidos"
    }
    Box(
        modifier.semantics(mergeDescendants = true) {
            stateDescription = if (score == null) stateLabel else "$stateLabel, $score por cento"
            if (score != null) progressBarRangeInfo = ProgressBarRangeInfo(score / 100f, 0f..1f)
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(if (compact) 170.dp else 175.dp)) {
            val stroke = (if (compact) 5f else 6f) * density
            drawCircle(Color(0xFF173426), size.minDimension * .43f, center)
            drawCircle(Accent.copy(alpha = .15f), size.minDimension * .42f, center, style = Stroke(stroke * 2.5f))
            drawArc(Color(0xFF333D3A), -90f, 360f, false, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(Brush.sweepGradient(listOf(Color(0xFF59A52E), Color(0xFF9BFF4D), Color(0xFF59A52E))), -90f, (score ?: 0) * 3.6f, false, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(score?.toString() ?: "—", color = PrimaryText, fontSize = if (compact) 55.sp else 70.sp, fontWeight = FontWeight.Medium)
                if (score != null) Text("%", color = PrimaryText, fontSize = if (compact) 25.sp else 30.sp, modifier = Modifier.padding(bottom = if (compact) 9.dp else 12.dp))
            }
            Text(
                stateLabel,
                color = when (assessment.status) {
                    VoiceSupportStatus.CLIPPING, VoiceSupportStatus.INVALID -> Color(0xFFFF5148)
                    VoiceSupportStatus.READY -> Color(0xFF65BC2F)
                    else -> SubwooferSignal
                },
                fontSize = if (compact) 14.sp else 16.sp,
                textAlign = TextAlign.Center,
            )
            if (assessment.ready) {
                Text(
                    "Contraste ${assessment.dynamicContrastDb?.let { String.format(Locale.forLanguageTag("pt-BR"), "%.1f dB", it) } ?: "—"}",
                    color = SecondaryText,
                    fontSize = if (compact) 11.sp else 12.sp,
                )
            }
        }
    }
}

@Composable
private fun VoiceSourceConfirmationCard(
    confirmed: Boolean,
    enabled: Boolean,
    noiseFloorDbFs: Float?,
    compact: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = CardBackground.copy(alpha = .92f),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (confirmed) Accent.copy(alpha = .7f) else CardBorder,
        ),
    ) {
        Column(
            Modifier.padding(horizontal = 15.dp, vertical = if (compact) 8.dp else 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            SignalToggleRow(
                label = "Confirmo: há apenas fala humana; música e tons estão pausados",
                value = confirmed,
                compact = compact,
                enabled = enabled,
            ) { onChange(!confirmed) }
            Text(
                when {
                    confirmed && noiseFloorDbFs != null ->
                        "Ruído de referência ${noiseFloorDbFs.dbfs()} congelado para esta sessão. Fale naturalmente por pelo menos 2,5 segundos."
                    noiseFloorDbFs != null ->
                        "Ruído de referência ${noiseFloorDbFs.dbfs()} pronto. Agora confirme e comece a falar."
                    else ->
                        "Fique em silêncio por aproximadamente 1 segundo para medir o ruído do ambiente."
                },
                color = SecondaryText,
                fontSize = if (compact) 9.sp else 10.sp,
                lineHeight = if (compact) 12.sp else 14.sp,
            )
        }
    }
}

@Composable
private fun VoiceMetricRows(
    metrics: List<VoiceBandShare>,
    compact: Boolean,
    locked: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x92091216))
            .border(1.dp, CardBorder, RoundedCornerShape(18.dp))
            .padding(if (compact) 13.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        Text("Distribuição da potência vocal admitida", color = PrimaryText, fontSize = if (compact) 13.sp else 15.sp, fontWeight = FontWeight.Bold)
        if (locked) {
            Text(
                "BLOQUEADA — confirme acima que o sinal contém somente fala humana. Música, inclusive com vocal, pode ter um espectro semelhante.",
                color = SubwooferSignal,
                fontSize = if (compact) 10.sp else 12.sp,
                lineHeight = if (compact) 13.sp else 16.sp,
            )
        } else {
            metrics.forEach { metric -> VoiceMetricBar(metric, compact) }
        }
    }
}

@Composable
private fun VoiceMetricBar(metric: VoiceBandShare, compact: Boolean) {
    val percentage = (metric.fraction * 100f).roundToInt().coerceIn(0, 100)
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                stateDescription = "${metric.label}, ${metric.rangeLabel}, $percentage por cento"
                progressBarRangeInfo = ProgressBarRangeInfo(metric.fraction, 0f..1f)
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(if (compact) 112.dp else 128.dp)) {
            Text(metric.label, color = PrimaryText, fontSize = if (compact) 13.sp else 15.sp)
            Text(metric.rangeLabel, color = SecondaryText, fontSize = if (compact) 9.sp else 10.sp)
        }
        Box(
            Modifier.weight(1f).height(if (compact) 12.dp else 15.dp).clip(CircleShape)
                .background(Color(0xFF162127)).border(1.dp, Color(0xFF334048), CircleShape),
        ) {
            Box(
                Modifier.fillMaxWidth(metric.fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF72DC26), Color(0xFF5BBF24)))),
            )
        }
        Text("$percentage%", color = SecondaryText, fontSize = if (compact) 10.sp else 12.sp, textAlign = TextAlign.End, modifier = Modifier.width(42.dp))
    }
}

@Composable
private fun VoiceSuggestionCard(assessment: VoiceSupportAssessment, compact: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().heightIn(min = if (compact) 74.dp else 108.dp)
            .clip(RoundedCornerShape(16.dp)).background(Color(0xC4091518))
            .border(1.dp, Color(0xFF33452F), RoundedCornerShape(16.dp))
            .padding(horizontal = if (compact) 15.dp else 18.dp, vertical = if (compact) 10.dp else 14.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Accent, fontWeight = FontWeight.Bold)) { append("Sug.: ") }
                withStyle(SpanStyle(color = PrimaryText)) { append(assessment.suggestion) }
            },
            fontSize = if (compact) 15.sp else 17.sp,
            lineHeight = if (compact) 18.sp else 22.sp,
        )
        if (assessment.ready) {
            TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Abrir detector de microfonia", color = Accent, fontSize = if (compact) 11.sp else 12.sp)
            }
        }
    }
}

@Composable
private fun VoiceCaptureStatusCard(
    analyzerState: AudioAnalyzerState,
    running: AudioAnalyzerState.Running?,
    assessment: VoiceSupportAssessment,
    permissionDenied: Boolean,
    commandPending: Boolean,
    failure: String?,
    compact: Boolean,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val critical = permissionDenied || failure != null || analyzerState is AudioAnalyzerState.Failed ||
        assessment.status in listOf(VoiceSupportStatus.CLIPPING, VoiceSupportStatus.STALE, VoiceSupportStatus.INVALID)
    val status = when {
        permissionDenied -> "Permissão do microfone negada"
        failure != null -> failure
        analyzerState is AudioAnalyzerState.Failed -> analyzerState.failure.userMessage
        commandPending || analyzerState is AudioAnalyzerState.Starting -> "Preparando a entrada de áudio…"
        assessment.status == VoiceSupportStatus.CLIPPING -> "CLIPPING — reduza o nível e reinicie"
        assessment.status == VoiceSupportStatus.STALE -> "A captura parou de atualizar"
        assessment.status == VoiceSupportStatus.INVALID -> "A captura produziu dados inválidos"
        assessment.status == VoiceSupportStatus.MEASURING ->
            "Analisando janela (${assessment.frameCount}/30+ frames • ${assessment.admittedFrameCount} vocais)"
        assessment.status == VoiceSupportStatus.NO_VOICE_DETECTED ->
            "Sem voz provável (${assessment.admittedFrameCount}/${assessment.frameCount} frames vocais)"
        assessment.status == VoiceSupportStatus.SOURCE_CONFIRMATION_REQUIRED ->
            "Sinal compatível com fala ou música — distribuição bloqueada até confirmar apenas fala"
        assessment.status == VoiceSupportStatus.APPROXIMATE_CAPTURE -> "Captura processada — resultado e recomendação bloqueados"
        assessment.status == VoiceSupportStatus.LOW_CONFIDENCE -> "Confiança insuficiente — continue falando naturalmente"
        assessment.status == VoiceSupportStatus.READY -> "VOZ PROVÁVEL AO VIVO"
        else -> "Aguardando um sinal útil"
    }
    val statusColor = when {
        critical -> Color(0xFFFF5148)
        assessment.status == VoiceSupportStatus.READY -> Accent
        else -> SubwooferSignal
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xB7091518))
            .border(1.dp, statusColor.copy(alpha = .5f), RoundedCornerShape(16.dp))
            .padding(horizontal = 15.dp, vertical = if (compact) 8.dp else 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            status,
            color = statusColor,
            fontWeight = FontWeight.Bold,
            fontSize = if (compact) 12.sp else 14.sp,
            modifier = if (critical) Modifier.semantics { liveRegion = LiveRegionMode.Assertive } else Modifier,
        )
        running?.let {
            Text(
                "Entrada: ${it.input.deviceName} #${it.input.deviceId} • ${it.input.audioSourceName} • " +
                    if (it.input.unprocessedCapture && it.input.activePreprocessing.isEmpty()) "captura limpa" else "captura aproximada/processada",
                color = SecondaryText,
                fontSize = if (compact) 10.sp else 11.sp,
                maxLines = 2,
            )
            val latest = it.frame
            Text(
                "RMS ${latest?.rmsDbFs.dbfs()} • pico ${latest?.peakDbFs.dbfs()} • 48 kHz / ${latest?.fftSize ?: 4_096}",
                color = SecondaryText,
                fontSize = if (compact) 10.sp else 11.sp,
            )
            assessment.noiseFloorDbFs?.let { noise ->
                Text(
                    "Ruído ref. ${noise.dbfs()} • margem ${assessment.signalMarginDb?.let { String.format(Locale.forLanguageTag("pt-BR"), "%.1f dB", it) } ?: "—"} • " +
                        "${assessment.admittedFrameCount}/${assessment.frameCount} frames vocais",
                    color = SecondaryText,
                    fontSize = if (compact) 9.sp else 10.sp,
                )
            }
        }
        if (critical) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reiniciar", color = Accent) }
                if (permissionDenied) TextButton(onClick = onOpenSettings, modifier = Modifier.heightIn(min = 48.dp)) { Text("Abrir Configurações", color = Accent) }
            }
        }
    }
}

@Composable
private fun FeedbackDetectorScreen(onBack: () -> Unit, onOpenIncidents: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    val captureStartState by runtime.captureStartState.collectAsStateWithLifecycle()
    val detection by runtime.feedbackDetection.collectAsStateWithLifecycle()
    val runtimeMessage by runtime.message.collectAsStateWithLifecycle()
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val feedbackSaveError by runtime.feedbackPersistenceError.collectAsStateWithLifecycle()
    val unsavedIncidentCount by runtime.unsavedFeedbackIncidentCount.collectAsStateWithLifecycle()
    val runningState = analyzerState as? AudioAnalyzerState.Running
    val frame = runningState?.frame
    val active = analyzerState is AudioAnalyzerState.Running
    val processedCapture = runningState?.input?.let {
        !it.unprocessedCapture || it.activePreprocessing.isNotEmpty()
    } == true
    val preprocessingLabel = runningState?.input?.activePreprocessing
        ?.takeIf { it.isNotEmpty() }
        ?.joinToString(prefix = ": ")
        .orEmpty()
    var nowNanos by remember { mutableStateOf(System.nanoTime()) }
    LaunchedEffect(active) {
        while (active) {
            nowNanos = System.nanoTime()
            delay(200)
        }
    }
    val detectionFresh = detection.updatedAtNanos?.let { nowNanos - it <= 500_000_000L } == true
    val streamFresh = active && detectionFresh
    val visibleDetection = if (streamFresh) detection else FeedbackDetectionState()
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    val requestAndStart = rememberAudioPermissionAction(
        onDenied = { permissionDenied = true },
    ) {
        permissionDenied = false
        runtime.clearCaptureStartState()
        runtime.startFeedbackCapture()
    }
    val captureFailure = (captureStartState as? CaptureStartState.Error)?.reason
    LaunchedEffect(Unit) { requestAndStart() }
    val currentRequestAndStart by rememberUpdatedState(requestAndStart)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                runtime.analyzerState.value !is AudioAnalyzerState.Running &&
                runtime.captureStartState.value !is CaptureStartState.Pending
            ) currentRequestAndStart()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(Unit) { onDispose { runtime.stopCapture() } }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF111B1E), AppBackground), Offset(550f, 650f), 1450f))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 17.dp, vertical = 7.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            LiveScreenHeader("DETECTOR DE MICROFONIA", onBack, landscape)
            FeedbackActiveCard(streamFresh, active && !streamFresh, visibleDetection, landscape) {
                when {
                    streamFresh -> runtime.stopCapture()
                    active -> {
                        runtime.stopCapture()
                        requestAndStart()
                    }
                    else -> requestAndStart()
                }
            }
            if (permissionDenied || captureFailure != null || analyzerState is AudioAnalyzerState.Failed) {
                val reason = when {
                    permissionDenied -> "Permita o acesso ao microfone para iniciar a análise real."
                    captureFailure != null -> captureFailure
                    else -> (analyzerState as? AudioAnalyzerState.Failed)?.failure?.userMessage
                } ?: "Não foi possível iniciar a captura."
                Text(
                    reason,
                    color = Color(0xFFFF6A62),
                    fontSize = if (landscape) 11.sp else 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                )
            } else if (feedbackSaveError != null || runtimeState.storageError != null || runtimeMessage != null) {
                Text(
                    if (feedbackSaveError != null) "$unsavedIncidentCount episódio(s) não salvo(s): $feedbackSaveError" else runtimeState.storageError ?: runtimeMessage.orEmpty(),
                    color = Color(0xFFFFB143),
                    fontSize = if (landscape) 10.sp else 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                )
                if (unsavedIncidentCount > 0) {
                    Text(
                        "Pendências são mantidas somente enquanto o app permanecer aberto; fechar o app antes de tentar novamente as descarta.",
                        color = Color(0xFFFFB143),
                        fontSize = if (landscape) 9.sp else 11.sp,
                    )
                }
                if (feedbackSaveError != null) {
                    if (unsavedIncidentCount > 0) TextButton(onClick = runtime::retryUnsavedFeedbackIncidents) { Text("Tentar salvar novamente", color = Accent) }
                }
            } else if (processedCapture) {
                Text(
                    "Captura Android processada (${runningState?.input?.audioSourceName}$preprocessingLabel) — resultado aproximado; confirme na mesa antes de ajustar.",
                    color = Color(0xFFFFC44D),
                    fontSize = if (landscape) 10.sp else 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 7.dp),
                )
            }
            Spacer(Modifier.height(if (landscape) 8.dp else 18.dp))
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    FeedbackFrequencyCard(streamFresh, frame, visibleDetection, true, Modifier.weight(.65f).fillMaxHeight(), onOpenIncidents)
                    Column(Modifier.weight(.35f).fillMaxHeight()) {
                        FeedbackActionCard(streamFresh, visibleDetection, true, Modifier.weight(1f))
                        FeedbackBrandFooter(true)
                    }
                }
            } else {
                FeedbackFrequencyCard(streamFresh, frame, visibleDetection, false, Modifier.fillMaxWidth().weight(1f), onOpenIncidents)
                Spacer(Modifier.height(16.dp))
                FeedbackActionCard(streamFresh, visibleDetection, false, Modifier.fillMaxWidth().height(175.dp))
                FeedbackBrandFooter(false)
            }
        }
    }
}

@Composable
private fun FeedbackActiveCard(active: Boolean, stale: Boolean, detection: FeedbackDetectionState, compact: Boolean, onClick: () -> Unit) {
    val alert = active && detection.detected
    Row(
        Modifier.fillMaxWidth().height(if (compact) 53.dp else 68.dp).clip(RoundedCornerShape(16.dp))
            .background(Color(0xA50B1419)).border(1.dp, if (alert) Color(0xFFFF5148) else if (active) Accent.copy(alpha = .55f) else CardBorder, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiveToolGlyph(3, true)
        Spacer(Modifier.width(12.dp))
        Text("DETECTOR DE FEEDBACK", color = SecondaryText, fontSize = if (compact) 15.sp else 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).background(if (alert) Color(0xFF341515) else if (active) Color(0xFF0D2816) else Color(0xFF151B1E))
                .border(1.dp, if (alert) Color(0xFFFF5148) else if (active) Accent.copy(alpha = .35f) else CardBorder, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            drawStatusDot(active, alert)
            Spacer(Modifier.width(10.dp))
            Text(if (alert) "MICROFONIA PROVÁVEL" else if (active) "CAPTURANDO" else if (stale) "SEM DADOS — REINICIAR" else "PAUSADO", color = if (alert) Color(0xFFFF5148) else if (active) Accent else if (stale) Color(0xFFFFC44D) else SecondaryText, fontSize = if (compact) 12.sp else 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun drawStatusDot(active: Boolean, alert: Boolean = false) {
    Canvas(Modifier.size(13.dp)) { drawCircle(if (alert) Color(0xFFFF5148) else if (active) Color(0xFF85F43D) else SecondaryText, size.minDimension * .43f) }
}

@Composable
private fun FeedbackFrequencyCard(active: Boolean, frame: com.churchsoundai.app.audio.AudioAnalysisFrame?, detection: FeedbackDetectionState, compact: Boolean, modifier: Modifier, onOpenIncidents: () -> Unit) {
    val frequency = detection.frequencyHz.takeIf { active && detection.detected && !detection.clipping }
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xB90B1419)).border(1.dp, CardBorder, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClickLabel = "Ver incidentes", onClick = onOpenIncidents)
            .padding(horizontal = if (compact) 17.dp else 20.dp, vertical = if (compact) 10.dp else 16.dp),
    ) {
        Text("Frequência da microfonia provável", color = PrimaryText, fontSize = if (compact) 16.sp else 19.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(frequency?.let { if (it >= 1_000f) "%.2f".format(it / 1_000f) else "%.0f".format(it) } ?: "—", color = if (frequency != null) Color(0xFFFF4D48) else SecondaryText, fontSize = if (compact) 38.sp else 45.sp, fontWeight = FontWeight.Bold)
            Text(if (frequency == null || frequency < 1_000f) " Hz" else " kHz", color = PrimaryText, fontSize = if (compact) 20.sp else 24.sp, modifier = Modifier.padding(bottom = 5.dp))
        }
        Text(
            when {
                detection.clipping -> "Entrada saturada — leitura específica bloqueada"
                detection.detected -> "Índice de evidência ${detection.confidencePercent}/100 • proeminência ${detection.prominenceDb?.let { String.format(Locale.forLanguageTag("pt-BR"), "%.1f dB", it) } ?: "—"}"
                detection.phase == FeedbackDetectionPhase.POSSIBLE -> "Tom estreito em observação (${detection.evidenceFrameCount}/4 quadros)"
                active -> "Monitorando picos estreitos persistentes"
                else -> "Captura pausada"
            },
            color = if (detection.clipping || detection.detected) Color(0xFFFF5148) else SecondaryText,
            fontSize = if (compact) 10.sp else 12.sp,
        )
        FeedbackSpectrumChart(if (active) frame?.spectrum.orEmpty() else emptyList(), frequency, Modifier.fillMaxWidth().weight(1f), compact)
    }
}

@Composable
private fun FeedbackSpectrumChart(spectrum: List<LogSpectrumBand>, dominantFrequencyHz: Float?, modifier: Modifier, compact: Boolean) {
    Canvas(modifier) {
        val left = 34f * density
        val right = size.width - 8f * density
        val top = 22f * density
        val bottom = size.height - 24f * density
        repeat(5) { i ->
            val y = top + (bottom - top) * i / 4f
            drawLine(CardBorder.copy(alpha = .72f), Offset(left, y), Offset(right, y), 1f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * density, 4f * density)))
        }
        repeat(4) { i ->
            val x = left + (right - left) * i / 3f
            drawLine(CardBorder.copy(alpha = .48f), Offset(x, top), Offset(x, bottom), 1f * density, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * density, 4f * density)))
        }
        val minimumHz = 80f
        val maximumHz = 16_000f
        val visible = spectrum.filter { it.centerFrequencyHz in minimumHz..maximumHz }
        val gap = if (visible.isEmpty()) 1f else (right - left) / visible.size
        visible.forEachIndexed { i, band ->
            val fraction = ((band.levelDbFs + 90f) / 90f).coerceIn(0f, 1f)
            val x = left + gap * (i + .5f)
            drawLine(Color(0xFFE93333).copy(alpha = .9f), Offset(x, bottom), Offset(x, bottom - fraction * (bottom - top)), gap * .55f, StrokeCap.Square)
        }
        if (dominantFrequencyHz != null && dominantFrequencyHz in minimumHz..maximumHz) {
            val markerX = left + (right - left) * (ln((dominantFrequencyHz / minimumHz).toDouble()) / ln((maximumHz / minimumHz).toDouble())).toFloat()
            drawLine(Color(0xFFFF7656), Offset(markerX, top), Offset(markerX, bottom), 1.5f * density)
            val bubbleW = 73f * density
            val bubbleH = 26f * density
            drawRoundRect(Color(0xFF7B2020), Offset(markerX - bubbleW / 2f, 0f), Size(bubbleW, bubbleH), CornerRadius(6f * density))
            drawRoundRect(Color(0xFFFF514B), Offset(markerX - bubbleW / 2f, 0f), Size(bubbleW, bubbleH), CornerRadius(6f * density), style = Stroke(1f * density))
            val paint = android.graphics.Paint().apply {
                isAntiAlias = true; color = PrimaryText.toArgb(); textSize = (if (compact) 11f else 12f) * density; textAlign = android.graphics.Paint.Align.CENTER
            }
            drawContext.canvas.nativeCanvas.drawText(formatFrequency(dominantFrequencyHz.toDouble()), markerX, 18f * density, paint)
        }
        val axisPaint = android.graphics.Paint().apply {
            isAntiAlias = true; color = SecondaryText.toArgb(); textSize = (if (compact) 10f else 11f) * density; textAlign = android.graphics.Paint.Align.CENTER
        }
        val levelPaint = android.graphics.Paint(axisPaint).apply { textAlign = android.graphics.Paint.Align.RIGHT }
        listOf(-90 to "-90", -60 to "-60", -30 to "-30", 0 to "0").forEach { (db, label) ->
            val y = bottom - ((db + 90f) / 90f) * (bottom - top)
            drawContext.canvas.nativeCanvas.drawText(label, left - 5f * density, y + 4f * density, levelPaint)
        }
        drawContext.canvas.nativeCanvas.drawText("dBFS", left, 12f * density, axisPaint)
        listOf(80f to "80", 250f to "250", 1_000f to "1k", 4_000f to "4k", 16_000f to "16k").forEach { (hz, label) ->
            val x = left + (right - left) * (ln((hz / minimumHz).toDouble()) / ln((maximumHz / minimumHz).toDouble())).toFloat()
            drawContext.canvas.nativeCanvas.drawText(label, x, size.height - 4f * density, axisPaint)
        }
    }
}

@Composable
private fun FeedbackActionCard(active: Boolean, detection: FeedbackDetectionState, compact: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xB80D161B)).border(1.dp, CardBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = if (compact) 18.dp else 21.dp, vertical = if (compact) 12.dp else 17.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiveToolGlyph(3, true)
            Spacer(Modifier.width(13.dp))
            Text("Ação Sugerida", color = PrimaryText, fontSize = if (compact) 18.sp else 23.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(CardBorder))
        Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
        Text(
            when {
                !active -> "Captura pausada. Inicie o detector para analisar o microfone em tempo real."
                detection.clipping -> "O microfone do celular saturou. Afaste-o ou reduza o nível antes de confiar na frequência."
                detection.detected -> "Tom persistente em ${formatFrequency(requireNotNull(detection.frequencyHz).toDouble())}. Reduza primeiro o ganho do canal suspeito em 3 dB e verifique posição e distância do microfone. Não aplique EQ automaticamente."
                detection.phase == FeedbackDetectionPhase.POSSIBLE -> "Há um tom estreito, mas ainda sem persistência suficiente. Aguarde a confirmação antes de alterar ganho ou EQ."
                else -> "Nenhuma microfonia persistente detectada. O analisador continua ouvindo sem alterar a mesa."
            },
            color = PrimaryText,
            fontSize = if (compact) 16.sp else 20.sp,
            lineHeight = if (compact) 22.sp else 28.sp,
        )
    }
}

@Composable
private fun FeedbackBrandFooter(compact: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(if (compact) 42.dp else 70.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChannelBrandWaveGlyph(true)
        Spacer(Modifier.width(8.dp))
        Text("CHURCH SOUND ", color = SecondaryText, fontSize = if (compact) 14.sp else 16.sp, fontWeight = FontWeight.Bold)
        Text("AI", color = Accent, fontSize = if (compact) 14.sp else 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LivePrimaryButton(text: String, compact: Boolean, onClick: () -> Unit) =
    LivePrimaryButton(text, compact, enabled = true, onClick = onClick)

@Composable
private fun LivePrimaryButton(text: String, compact: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(if (compact) 57.dp else 76.dp).clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    if (enabled) listOf(Color(0xFF61B423), Color(0xFF78CB28), Color(0xFF58A51E))
                    else listOf(Color(0xFF27302B), Color(0xFF303832), Color(0xFF27302B)),
                ),
            )
            .border(1.dp, if (enabled) Color(0xFF9BF04B) else CardBorder, RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (enabled) PrimaryText else SecondaryText, fontSize = if (compact) 20.sp else 26.sp, fontWeight = FontWeight.Medium)
    }
}

private data class FeedbackIncidentRow(
    val id: String,
    val frequency: String,
    val occurrences: Long,
    val lastSeen: String,
    val color: Color,
)

@Composable
private fun FeedbackIncidentsScreen(onBack: () -> Unit, onViewReport: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val message by runtime.message.collectAsStateWithLifecycle()
    val unsavedIncidentCount by runtime.unsavedFeedbackIncidentCount.collectAsStateWithLifecycle()
    val storageError = runtimeState.storageError
    var confirmRecovery by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val localeTag = locale.toLanguageTag()
    val rows = remember(runtimeState.feedbackIncidents, localeTag) {
        val formatter = SimpleDateFormat("dd/MM/yy HH:mm", locale)
        runtimeState.feedbackIncidents.map { incident ->
            FeedbackIncidentRow(
                id = incident.id,
                frequency = formatFrequency(incident.frequencyHz),
                occurrences = incident.occurrences,
                lastSeen = formatter.format(Date(incident.lastOccurredAtEpochMillis)),
                color = when (incident.severity) {
                    FeedbackSeverity.CRITICAL -> Color(0xFFFF4141)
                    FeedbackSeverity.WARNING -> Color(0xFFFFB143)
                    FeedbackSeverity.NOTICE -> Accent
                },
            )
        }
    }
    if (confirmRecovery) {
        AlertDialog(
            onDismissRequest = { confirmRecovery = false },
            title = { Text("Apagar todos os dados locais?") },
            text = { Text("A recuperação exige apagar microfone, calibração, medições, gain staging, EQ, crossover, delay, perfis, incidentes e relatórios armazenados neste aparelho.${if (unsavedIncidentCount > 0) " Também descartará $unsavedIncidentCount episódio(s) pendente(s) que ainda não foram salvos." else ""} Esta ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(onClick = { confirmRecovery = false; runtime.recoverLocalStorage() }) { Text("Apagar tudo", color = Color(0xFFFF5148)) }
            },
            dismissButton = { TextButton(onClick = { confirmRecovery = false }) { Text("Cancelar") } },
        )
    }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF0D1B18), AppBackground), Offset(500f, 850f), 1500f))
            .border(1.dp, Accent.copy(alpha = .55f), RoundedCornerShape(28.dp))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            LiveScreenHeader("11. INCIDENTES", onBack, landscape, Accent)
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    FeedbackIncidentsTable(rows, storageError, true, Modifier.weight(1f).fillMaxHeight())
                    Column(Modifier.width(270.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                        Text(
                            "Histórico persistente de episódios confirmados pelo detector, separado por sessão e entrada de áudio.",
                            color = SecondaryText,
                            fontSize = 16.sp,
                            lineHeight = 23.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(22.dp))
                        (storageError ?: message)?.let {
                            Text(it, color = Color(0xFFFFB143), fontSize = 13.sp, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(12.dp))
                        }
                        LivePrimaryButton(if (storageError == null) "Ver Relatório" else "Apagar dados corrompidos", true) {
                            if (storageError == null) onViewReport() else confirmRecovery = true
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(22.dp))
                FeedbackIncidentsTable(rows, storageError, false, Modifier.fillMaxWidth().weight(1f))
                (storageError ?: message)?.let { Text(it, color = Color(0xFFFFB143), fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                Spacer(Modifier.height(12.dp))
                LivePrimaryButton(if (storageError == null) "Ver Relatório" else "Apagar dados corrompidos", false) {
                    if (storageError == null) onViewReport() else confirmRecovery = true
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun FeedbackIncidentsTable(incidents: List<FeedbackIncidentRow>, storageError: String?, compact: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xB5091419))
            .border(1.dp, CardBorder, RoundedCornerShape(18.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().height(if (compact) 58.dp else 78.dp).padding(horizontal = if (compact) 18.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IncidentCell("Frequência", SecondaryText, if (compact) 15.sp else 16.sp, 1.08f, TextAlign.Start)
            IncidentCell("Ocorrências", SecondaryText, if (compact) 15.sp else 16.sp, 1.02f, TextAlign.Center)
            IncidentCell("Última vez", SecondaryText, if (compact) 15.sp else 16.sp, 1f, TextAlign.End)
        }
        if (storageError != null) {
            Box(Modifier.fillMaxWidth().weight(1f).padding(20.dp), contentAlignment = Alignment.Center) {
                Text("Histórico indisponível: os dados locais precisam ser recuperados.", color = Color(0xFFFFB143), textAlign = TextAlign.Center)
            }
        } else if (incidents.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("Nenhum episódio confirmado", color = SecondaryText)
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(items = incidents, key = { it.id }) { incident ->
                    Box(Modifier.fillMaxWidth().height(1.dp).background(CardBorder.copy(alpha = .78f)))
                    Row(
                        Modifier.fillMaxWidth().height(if (compact) 66.dp else 78.dp)
                            .padding(horizontal = if (compact) 18.dp else 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IncidentCell(incident.frequency, incident.color, if (compact) 20.sp else 21.sp, 1.08f, TextAlign.Start, FontWeight.Bold)
                        IncidentCell(incident.occurrences.toString(), PrimaryText, if (compact) 20.sp else 21.sp, 1.02f, TextAlign.Center)
                        IncidentCell(incident.lastSeen, PrimaryText, if (compact) 15.sp else 16.sp, 1f, TextAlign.End)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackIncidentReportScreen(onBack: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val state by runtime.runtimeState.collectAsStateWithLifecycle()
    val message by runtime.message.collectAsStateWithLifecycle()
    val unsavedIncidentCount by runtime.unsavedFeedbackIncidentCount.collectAsStateWithLifecycle()
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val incidents = state.feedbackIncidents
    val storageError = state.storageError
    val totalEpisodes = incidents.sumOf(FeedbackIncident::occurrences)
    val sessionCount = incidents.mapNotNull(FeedbackIncident::captureSessionId).distinct().size
    val criticalEpisodes = incidents.sumOf(FeedbackIncident::criticalOccurrences)
    val unknownSeverityGroups = incidents.count { !it.severityDistributionKnown }
    val firstTime = incidents.minOfOrNull(FeedbackIncident::firstOccurredAtEpochMillis)
    val lastTime = incidents.maxOfOrNull(FeedbackIncident::lastOccurredAtEpochMillis)
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale.toLanguageTag()) { SimpleDateFormat("dd/MM/yyyy HH:mm:ss", locale) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Limpar histórico?") },
            text = { Text("Todos os episódios de microfonia armazenados neste dispositivo serão removidos.${if (unsavedIncidentCount > 0) " $unsavedIncidentCount episódio(s) pendente(s) e ainda não salvo(s) também serão descartados." else ""}") },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; runtime.clearFeedbackIncidents() }) { Text("Limpar", color = Color(0xFFFF5148)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancelar") } },
        )
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF102219), AppBackground), Offset(500f, 700f), 1500f))
            .border(1.dp, Accent.copy(alpha = .55f), RoundedCornerShape(28.dp))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            LiveScreenHeader("RELATÓRIO DE INCIDENTES", onBack, landscape, Accent)
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xB5091419))
                            .border(1.dp, CardBorder, RoundedCornerShape(18.dp)).padding(18.dp),
                    ) {
                        Text("Resumo auditável", color = PrimaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Text("$totalEpisodes episódios • ${incidents.size} grupos • $sessionCount sessões de captura", color = Accent, fontSize = 18.sp)
                        Text("Críticos: $criticalEpisodes", color = if (criticalEpisodes > 0L) Color(0xFFFF5148) else SecondaryText, fontSize = 16.sp)
                        if (unknownSeverityGroups > 0) {
                            Text("$unknownSeverityGroups grupo(s) legado(s) sem distribuição exata de severidade", color = Color(0xFFFFB143), fontSize = 14.sp)
                        }
                        if (storageError != null) {
                            Text("Histórico indisponível: $storageError", color = Color(0xFFFFB143), fontSize = 16.sp)
                        } else if (firstTime != null && lastTime != null) {
                            Text("Período: ${formatter.format(Date(firstTime))} — ${formatter.format(Date(lastTime))}", color = SecondaryText, fontSize = 14.sp)
                        } else {
                            Text("Nenhum episódio confirmado pelo detector.", color = SecondaryText, fontSize = 16.sp)
                        }
                    }
                }
                items(items = incidents, key = { it.id }) { incident ->
                    FeedbackIncidentReportCard(incident, formatter)
                }
                message?.let { value -> item { Text(value, color = Color(0xFFFFB143), fontSize = 14.sp) } }
                if (incidents.isNotEmpty()) {
                    item {
                        TextButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Limpar histórico", color = Color(0xFFFF7A70))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackIncidentReportCard(incident: FeedbackIncident, formatter: SimpleDateFormat) {
    val color = when (incident.severity) {
        FeedbackSeverity.CRITICAL -> Color(0xFFFF5148)
        FeedbackSeverity.WARNING -> Color(0xFFFFB143)
        FeedbackSeverity.NOTICE -> Accent
    }
    val source = listOfNotNull(incident.inputDeviceName, incident.audioSourceName).joinToString(" • ").ifBlank { "Origem legada não disponível" }
    val evidence = buildList {
        incident.maximumLevelDbFs?.let { add("pico %.1f dBFS".format(Locale.US, it)) }
        incident.maximumProminenceDb?.let { add("proeminência %.1f dB".format(Locale.US, it)) }
        incident.maximumConfidencePercent?.let { add("evidência $it%") }
    }.joinToString(" • ")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xB5091419))
            .border(1.dp, color.copy(alpha = .55f), RoundedCornerShape(18.dp)).padding(18.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(formatFrequency(incident.frequencyHz), color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${incident.occurrences} episódio${if (incident.occurrences == 1L) "" else "s"}", color = PrimaryText, fontSize = 16.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("Primeiro: ${formatter.format(Date(incident.firstOccurredAtEpochMillis))}", color = SecondaryText, fontSize = 14.sp)
        Text("Último: ${formatter.format(Date(incident.lastOccurredAtEpochMillis))}", color = SecondaryText, fontSize = 14.sp)
        Text(source, color = SecondaryText, fontSize = 14.sp)
        if (evidence.isNotEmpty()) Text(evidence, color = color, fontSize = 14.sp)
        Text(
            if (incident.unprocessedCapture == true && incident.activePreprocessing.isEmpty()) "Captura sem processamento detectado"
            else if (incident.unprocessedCapture == null) "Proveniência incompleta (registro legado)"
            else "Captura processada: ${incident.activePreprocessing.ifEmpty { listOf("fonte Android processada") }.joinToString()}",
            color = SecondaryText,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun RowScope.IncidentCell(
    text: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    weight: Float,
    textAlign: TextAlign,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign, modifier = Modifier.weight(weight), maxLines = 1)
}

private data class SplBand(val name: String, val range: String, val levelDbfs: Float?)

internal enum class InputMeterStatus { LOW, OK, NEAR_CLIP, CLIPPING }

internal fun inputMeterStatus(rmsDbFs: Float, peakDbFs: Float, clippedSampleCount: Int = 0): InputMeterStatus = when {
    !rmsDbFs.isFinite() || !peakDbFs.isFinite() -> InputMeterStatus.LOW
    clippedSampleCount > 0 -> InputMeterStatus.CLIPPING
    peakDbFs >= -6f -> InputMeterStatus.NEAR_CLIP
    rmsDbFs < -50f -> InputMeterStatus.LOW
    else -> InputMeterStatus.OK
}

@Composable
private fun SplLevelsScreen(onBack: () -> Unit, onOpenHistory: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    val captureStartState by runtime.captureStartState.collectAsStateWithLifecycle()
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var nowNanos by remember { mutableStateOf(System.nanoTime()) }
    val running = analyzerState as? AudioAnalyzerState.Running
    LaunchedEffect(running?.sessionId) {
        while (running != null) {
            nowNanos = System.nanoTime()
            delay(200)
        }
    }
    val rawFrame = running?.frame
    // Ten seconds tolerates lifecycle, accessibility and GC stalls on older vendor builds while
    // still failing closed if the
    // AudioRecord stream actually freezes. Normal 4096/48 kHz frames arrive about every 85 ms.
    val frameFresh = rawFrame != null && nowNanos - rawFrame.capturedAtNanos in 0L..10_000_000_000L
    val frame = rawFrame?.takeIf { frameFresh && it.rmsDbFs.isFinite() && it.peakDbFs.isFinite() }
    val bands = remember(frame) {
        val levels = frame?.inputBandRmsDbFs
        listOf(
            SplBand("Graves", "20 – 250 Hz", levels?.bassDbFs?.takeIf(Float::isFinite)),
            SplBand("Médios", "250 – 2.000 Hz", levels?.midDbFs?.takeIf(Float::isFinite)),
            SplBand("Agudos", "2.000 – 10.000 Hz", levels?.trebleDbFs?.takeIf(Float::isFinite)),
        )
    }
    val requestAndStart = rememberAudioPermissionAction(
        onDenied = { permissionDenied = true },
        onGranted = { permissionDenied = false; runtime.startInputLevelCapture() },
    )
    LaunchedEffect(Unit) { requestAndStart() }
    val currentRequest by rememberUpdatedState(requestAndStart)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> currentRequest()
                Lifecycle.Event.ON_PAUSE -> runtime.stopInputLevelCapture()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runtime.stopInputLevelCapture()
        }
    }
    val failure = when {
        permissionDenied -> "Permissão do microfone negada. Autorize para medir a entrada real."
        analyzerState is AudioAnalyzerState.Failed -> (analyzerState as AudioAnalyzerState.Failed).failure.userMessage
        captureStartState is CaptureStartState.Error -> (captureStartState as CaptureStartState.Error).reason
        captureStartState !is CaptureStartState.Pending && running != null && rawFrame != null && !frameFresh ->
            "O fluxo de áudio parou de atualizar. Reinicie a captura."
        else -> null
    }
    val retryCapture = { runtime.restartInputLevelCapture() }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF102018), AppBackground), Offset(520f, 760f), 1450f))
            .border(1.dp, Accent.copy(alpha = .34f), RoundedCornerShape(28.dp))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            LiveScreenHeader("NÍVEIS DE ENTRADA", onBack, landscape)
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    SplOverallCard(frame?.rmsDbFs, frame?.peakDbFs, frame?.clippedSampleCount ?: 0, failure, true, Modifier.weight(.46f).fillMaxHeight())
                    SplBandsCard(bands, true, Modifier.weight(.54f).fillMaxHeight())
                    Column(Modifier.width(235.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                        failure?.let { InputLevelFailureCard(it, true, retryCapture, context); Spacer(Modifier.height(12.dp)) }
                        LivePrimaryButton("Histórico real", true, onOpenHistory)
                    }
                }
            } else {
                Spacer(Modifier.height(12.dp))
                SplOverallCard(frame?.rmsDbFs, frame?.peakDbFs, frame?.clippedSampleCount ?: 0, failure, false, Modifier.fillMaxWidth().height(250.dp))
                Spacer(Modifier.height(18.dp))
                SplBandsCard(bands, false, Modifier.fillMaxWidth().weight(1f))
                failure?.let { Spacer(Modifier.height(12.dp)); InputLevelFailureCard(it, false, retryCapture, context) }
                Spacer(Modifier.height(18.dp))
                LivePrimaryButton("▥  Histórico real", false, onOpenHistory)
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SplOverallCard(rmsDbfs: Float?, peakDbfs: Float?, clippedSampleCount: Int, failure: String?, compact: Boolean, modifier: Modifier) {
    val status = if (rmsDbfs != null && peakDbfs != null) inputMeterStatus(rmsDbfs, peakDbfs, clippedSampleCount) else null
    val statusColor = when (status) {
        InputMeterStatus.CLIPPING -> Color(0xFFFF4038)
        InputMeterStatus.NEAR_CLIP -> Color(0xFFFFB23A)
        InputMeterStatus.OK -> Accent
        InputMeterStatus.LOW, null -> SecondaryText
    }
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xAF0B161B))
            .border(1.dp, Color(0xFF40532E), RoundedCornerShape(22.dp))
            .padding(if (compact) 18.dp else 24.dp),
    ) {
        Text("ENTRADA DIGITAL • dBFS", color = SecondaryText, fontSize = if (compact) 14.sp else 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(.25f))
        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(rmsDbfs?.let { "%.1f".format(it) } ?: "—", color = statusColor, fontSize = if (compact) 34.sp else 42.sp, fontWeight = FontWeight.Bold)
                Text("RMS dBFS", color = SecondaryText, fontSize = if (compact) 15.sp else 17.sp)
            }
            Box(Modifier.width(1.dp).fillMaxHeight(.78f).background(CardBorder))
            Column(Modifier.weight(.9f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(peakDbfs?.let { "%.1f".format(it) } ?: "—", color = statusColor, fontSize = if (compact) 24.sp else 27.sp, fontWeight = FontWeight.Bold)
                Text("PICO dBFS", color = SecondaryText, fontSize = if (compact) 13.sp else 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(9.dp))
                Box(
                    Modifier.clip(CircleShape).background(Color(0xFF0A3B1A)).padding(horizontal = 28.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(when (status) { InputMeterStatus.CLIPPING -> "CLIPPING"; InputMeterStatus.NEAR_CLIP -> "Pico alto"; InputMeterStatus.OK -> "Com margem"; InputMeterStatus.LOW -> "Sinal baixo"; null -> if (failure == null) "Aguardando" else "Sem leitura" }, color = statusColor, fontSize = if (compact) 14.sp else 16.sp, fontWeight = FontWeight.Bold) }
            }
        }
        peakDbfs?.let {
            val fraction = ((it + 60f) / 60f).coerceIn(0f, 1f)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(Color(0xFF263038))) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(statusColor))
            }
            Text("Margem até 0 dBFS: ${"%.1f".format(-it)} dB", color = SecondaryText, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SplBandsCard(bands: List<SplBand>, compact: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xAF0B161B))
            .border(1.dp, Color(0xFF40532E), RoundedCornerShape(22.dp))
            .padding(horizontal = if (compact) 15.dp else 20.dp),
    ) {
        bands.forEachIndexed { index, band ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(CardBorder))
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                SplLevelGlyph(compact)
                Spacer(Modifier.width(if (compact) 8.dp else 16.dp))
                Column(Modifier.weight(1f)) {
                    Text(band.name, color = PrimaryText, fontSize = if (compact) 14.sp else 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Spacer(Modifier.height(3.dp))
                    Text(band.range, color = SecondaryText, fontSize = if (compact) 10.sp else 16.sp, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(band.levelDbfs?.let { "%.1f dBFS".format(it) } ?: "—", color = Color(0xFF71C832), fontSize = if (compact) 15.sp else 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(if (band.levelDbfs == null) "Aguardando" else "RMS integrado", color = Color(0xFF54DC35), fontSize = if (compact) 9.sp else 14.sp, maxLines = 1)
                }
                if (!compact) {
                    Spacer(Modifier.width(11.dp))
                    SplMiniBars(false, band.levelDbfs)
                }
            }
        }
    }
}

@Composable
private fun SplLevelGlyph(compact: Boolean) {
    Canvas(
        Modifier.size(if (compact) 40.dp else 58.dp).clip(CircleShape).background(Color(0xFF0A151A))
            .border(1.dp, SecondaryText.copy(alpha = .72f), CircleShape),
    ) {
        repeat(5) { i ->
            val heights = listOf(.24f, .48f, .72f, .48f, .24f)
            val x = size.width * (.25f + i * .125f)
            val h = size.height * heights[i]
            drawLine(Accent, Offset(x, center.y - h / 2f), Offset(x, center.y + h / 2f), 2.2f * density, StrokeCap.Round)
        }
    }
}

@Composable
private fun SplMiniBars(compact: Boolean, levelDbfs: Float?) {
    Canvas(Modifier.size(if (compact) 30.dp else 36.dp)) {
        val fraction = levelDbfs?.let { ((it + 60f) / 60f).coerceIn(0f, 1f) } ?: 0f
        repeat(3) { i ->
            val barW = size.width * .18f
            val h = size.height * fraction * (.72f + i * .14f)
            drawRoundRect(if (levelDbfs == null) SecondaryText else Accent, Offset(size.width * (.08f + i * .3f), size.height - h), Size(barW, h), CornerRadius(barW / 2f))
        }
    }
}

@Composable
private fun InputLevelFailureCard(message: String, compact: Boolean, retry: () -> Unit, context: Context) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0x442A1412)).border(1.dp, Color(0xFFFF704F), RoundedCornerShape(14.dp)).padding(if (compact) 10.dp else 14.dp)) {
        Text(message, color = Color(0xFFFFB29D), fontSize = if (compact) 12.sp else 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = retry) { Text("Tentar novamente", color = Accent) }
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            }) { Text("Configurações", color = PrimaryText) }
        }
    }
}

@Composable
private fun InputLevelHistoryScreen(onBack: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val state by runtime.runtimeState.collectAsStateWithLifecycle()
    val live by runtime.inputLevelHistory.collectAsStateWithLifecycle()
    val persistence by runtime.inputLevelPersistenceState.collectAsStateWithLifecycle()
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().background(AppBackground).statusBarsPadding().navigationBarsPadding().padding(18.dp)) {
        val compact = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            LiveScreenHeader("HISTÓRICO DE ENTRADA", onBack, compact)
            Text("Sessões reais em dBFS • nenhuma conversão SPL", color = SecondaryText, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            when (val persistenceState = persistence) {
                is InputLevelPersistenceState.Working -> Text("Atualizando histórico…", color = SecondaryText)
                is InputLevelPersistenceState.Succeeded -> Text("Histórico atualizado.", color = Accent)
                is InputLevelPersistenceState.Error -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Falha ao atualizar: ${persistenceState.reason}", color = Color(0xFFFFB143), modifier = Modifier.weight(1f))
                    TextButton(onClick = runtime::retryInputLevelPersistence) { Text("Tentar novamente", color = Accent) }
                }
                InputLevelPersistenceState.Idle -> Unit
            }
            if (live.samples.size >= 2) {
                InputLevelHistoryChart(live.samples, Modifier.fillMaxWidth().height(if (compact) 130.dp else 190.dp))
                Spacer(Modifier.height(12.dp))
            }
            if (state.storageError != null) {
                Text("Histórico indisponível: ${state.storageError}", color = Color(0xFFFFB143))
            } else if (state.inputLevelSessions.isEmpty()) {
                EmptyRuntimeCard("Nenhuma sessão salva", "Permaneça alguns segundos em Níveis de Entrada; a sessão real será salva ao sair.", false, Modifier.fillMaxWidth())
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.inputLevelSessions, key = { it.id }) { session -> InputLevelSessionCard(session, compact) }
                }
                TextButton(onClick = { confirmClear = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Limpar histórico", color = Color(0xFFFF756A)) }
            }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Limpar histórico real?") },
        text = { Text("As sessões de níveis de entrada serão removidas permanentemente.") },
        confirmButton = { TextButton(onClick = { runtime.clearInputLevelHistory(); confirmClear = false }) { Text("Limpar") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun InputLevelSessionCard(session: com.churchsoundai.app.runtime.InputLevelSession, compact: Boolean) {
    val formatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardBackground).border(1.dp, CardBorder, RoundedCornerShape(16.dp)).padding(if (compact) 12.dp else 16.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(formatter.format(Date(session.endedAtEpochMillis)), color = PrimaryText, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("${session.sampleCount} amostras", color = SecondaryText)
        }
        Text(session.inputDeviceName + " • " + session.audioSourceName, color = SecondaryText, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Text("RMS médio ${"%.1f".format(session.averageRmsDbfs)} dBFS   •   pico ${"%.1f".format(session.maximumPeakDbfs)} dBFS", color = Accent, fontSize = if (compact) 14.sp else 16.sp)
        Text("Graves ${"%.1f".format(session.averageBassDbfs)}  •  Médios ${"%.1f".format(session.averageMidDbfs)}  •  Agudos ${"%.1f".format(session.averageTrebleDbfs)} dBFS", color = SecondaryText, fontSize = 13.sp)
        Text(if (session.unprocessedCapture) "Captura sem processamento (UNPROCESSED)" else "Fonte Android processada: ${session.audioSourceName}", color = SecondaryText, fontSize = 12.sp)
    }
}

@Composable
private fun InputLevelHistoryChart(samples: List<com.churchsoundai.app.audio.InputLevelSample>, modifier: Modifier) {
    Canvas(modifier.clip(RoundedCornerShape(16.dp)).background(CardBackground).border(1.dp, CardBorder, RoundedCornerShape(16.dp)).padding(12.dp)) {
        if (samples.size < 2) return@Canvas
        fun y(db: Float) = size.height * (1f - ((db + 60f) / 60f).coerceIn(0f, 1f))
        val rmsPath = Path(); val peakPath = Path()
        val firstTime = samples.first().capturedAtNanos
        val duration = (samples.last().capturedAtNanos - firstTime).coerceAtLeast(1L)
        samples.forEachIndexed { index, sample ->
            val x = size.width * ((sample.capturedAtNanos - firstTime).toDouble() / duration).toFloat()
            if (index == 0) { rmsPath.moveTo(x, y(sample.rmsDbFs)); peakPath.moveTo(x, y(sample.peakDbFs)) }
            else { rmsPath.lineTo(x, y(sample.rmsDbFs)); peakPath.lineTo(x, y(sample.peakDbFs)) }
        }
        drawPath(rmsPath, Accent, style = Stroke(2.5f * density))
        drawPath(peakPath, Color(0xFFFFB23A), style = Stroke(1.8f * density))
    }
}

@Composable
private fun SplCoverageMapScreen(onBack: () -> Unit, onViewDetails: () -> Unit, onStartMeasurement: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val unsavedIncidentCount by runtime.unsavedFeedbackIncidentCount.collectAsStateWithLifecycle()
    val measurements = runtimeState.measurements
    val storageError = runtimeState.storageError
    var confirmRecovery by rememberSaveable { mutableStateOf(false) }
    val assessment = remember(measurements, runtimeState.storageError) {
        runtimeState.storageError?.let { CoverageAssessment(false, "Armazenamento indisponível: $it", null, emptyList()) }
            ?: CoverageMapCalculator.assess(measurements)
    }
    if (confirmRecovery) {
        AlertDialog(
            onDismissRequest = { confirmRecovery = false },
            title = { Text("Recuperar armazenamento") },
            text = {
                Text(
                    buildString {
                        append("Os dados locais estão corrompidos. Para voltar a medir, o app precisa apagar todos os dados de áudio salvos neste dispositivo.")
                        if (unsavedIncidentCount > 0) {
                            append(" Também serão descartados $unsavedIncidentCount incidente(s) ainda pendente(s) na memória.")
                        }
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmRecovery = false
                    runtime.recoverLocalStorage()
                }) { Text("Apagar e recuperar", color = Color(0xFFFF5148)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRecovery = false }) { Text("Cancelar") }
            },
        )
    }
    val measurementButtonLabel = when {
        storageError != null -> "Apagar dados corrompidos"
        measurements.isEmpty() -> "Medir 7 pontos"
        else -> "Descartar e refazer"
    }
    val startOrRecover = {
        if (storageError != null) confirmRecovery = true
        else runtime.startNewCoverageSession(onStartMeasurement)
    }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0xFF0A1B18), AppBackground), Offset(520f, 620f), 1450f))
            .border(1.dp, Accent.copy(alpha = .35f), RoundedCornerShape(28.dp))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            LiveScreenHeader("COBERTURA RELATIVA (dBFS)", onBack, landscape)
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    CoverageHeatMapCard(measurements, assessment, true, Modifier.weight(.62f).fillMaxHeight())
                    Column(Modifier.weight(.38f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CoverageExplanationCard(assessment, true)
                        CoverageSummaryCard(assessment, true, Modifier.weight(1f))
                        if (assessment.valid) {
                            LivePrimaryButton("Nível ao vivo", true, onViewDetails)
                        } else {
                            LivePrimaryButton(measurementButtonLabel, true, startOrRecover)
                        }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 10.dp),
                ) {
                    item { CoverageHeatMapCard(measurements, assessment, false, Modifier.fillMaxWidth().height(350.dp)) }
                    item { CoverageExplanationCard(assessment, false) }
                    item { CoverageSummaryCard(assessment, false, Modifier.fillMaxWidth().height(142.dp)) }
                    item {
                        if (assessment.valid) {
                            LivePrimaryButton("◉  Nível ao vivo", false, onViewDetails)
                        } else {
                            LivePrimaryButton(measurementButtonLabel, false, startOrRecover)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverageHeatMapCard(
    measurements: List<AcousticMeasurement>,
    assessment: CoverageAssessment,
    compact: Boolean,
    modifier: Modifier,
) {
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val cols = 19
            val rows = 16
            val topY = size.height * .07f
            val bottomY = size.height * .87f
            fun project(u: Float, v: Float): Offset {
                val left = size.width * (.17f - .13f * v)
                val right = size.width * (.83f + .13f * v)
                return Offset(left + (right - left) * u, topY + (bottomY - topY) * v)
            }
            repeat(rows) { row ->
                repeat(cols) { col ->
                    val u0 = col.toFloat() / cols
                    val u1 = (col + 1f) / cols
                    val v0 = row.toFloat() / rows
                    val v1 = (row + 1f) / rows
                    val u = (u0 + u1) / 2f
                    val v = (v0 + v1) / 2f
                    val estimate = CoverageMapCalculator.estimate(assessment, u.toDouble(), v.toDouble())
                    val path = Path().apply {
                        val a = project(u0, v0); val b = project(u1, v0); val c = project(u1, v1); val d = project(u0, v1)
                        moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
                    }
                    val cellColor = estimate?.let {
                        coverageHeatColor(it.deviationDb).copy(alpha = (.30 + .70 * it.confidence).toFloat())
                    } ?: Color(0xFF111C20)
                    drawPath(path, cellColor)
                    drawPath(path, Color.White.copy(alpha = .18f), style = Stroke(.45f * density))
                }
            }
            val outline = Path().apply {
                val a = project(0f, 0f); val b = project(1f, 0f); val c = project(1f, 1f); val d = project(0f, 1f)
                moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
            }
            drawPath(outline, Color(0xFF5E6A68), style = Stroke(2.2f * density))
            val stageLeft = project(.18f, .02f); val stageRight = project(.82f, .02f)
            drawLine(PrimaryText.copy(alpha = .7f), stageLeft, stageRight, 2f * density)
            val measuredByPosition = measurements.associateBy { it.position }
            MeasurementPosition.entries.forEach { position ->
                val p = project(position.normalizedX.toFloat(), position.normalizedY.toFloat())
                val measured = measuredByPosition[position]
                val validPoint = assessment.points.firstOrNull { it.position == position }
                val markerColor = when {
                    measured == null -> CardBorder
                    validPoint == null -> Color(0xFF6C7378)
                    else -> coverageHeatColor(validPoint.deviationDb)
                }
                drawCircle(markerColor, 13f * density, p)
                drawCircle(PrimaryText, 13f * density, p, style = Stroke(1.4f * density))
                val paint = android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 10f * density
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                drawContext.canvas.nativeCanvas.drawText(position.index.toString(), p.x, p.y + 3.5f * density, paint)
            }
        }
        Text(
            if (assessment.valid) "Estimativa IDW dentro dos 7 pontos medidos"
            else "${measurements.map { it.position }.distinct().size}/7 pontos • ${assessment.reason}",
            Modifier.fillMaxWidth().padding(8.dp),
            color = if (assessment.valid) SecondaryText else Color(0xFFFFC857),
            fontSize = if (compact) 11.sp else 12.sp,
            textAlign = TextAlign.Center,
        )
        CoverageLegend(compact)
    }
}

private fun coverageHeatColor(deviationDb: Double): Color {
    val blue = Color(0xFF2144C4)
    val green = Color(0xFF16A64A)
    val yellow = Color(0xFFF0DA24)
    val red = Color(0xFFE01D12)
    return when {
        deviationDb <= -6.0 -> blue
        deviationDb < -3.0 -> blendColor(blue, green, ((deviationDb + 6.0) / 3.0).toFloat())
        deviationDb <= 3.0 -> green
        deviationDb < 6.0 -> blendColor(green, yellow, ((deviationDb - 3.0) / 3.0).toFloat())
        else -> red
    }
}

private fun blendColor(start: Color, end: Color, amount: Float): Color {
    val t = amount.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = 1f,
    )
}

@Composable
private fun CoverageLegend(compact: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 28.dp else 45.dp)) {
        Canvas(Modifier.fillMaxWidth().height(if (compact) 8.dp else 10.dp)) {
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color(0xFF2445D0), Color(0xFF0AA652), Color(0xFFF0E222), Color(0xFFDB1711))),
                cornerRadius = CornerRadius(size.height / 2f),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("≤ −6 dB", color = PrimaryText, fontSize = if (compact) 12.sp else 15.sp)
            Text("±3 dB", color = Accent, fontSize = if (compact) 12.sp else 15.sp)
            Text("≥ +6 dB", color = PrimaryText, fontSize = if (compact) 12.sp else 15.sp)
        }
    }
}

@Composable
private fun CoverageExplanationCard(assessment: CoverageAssessment, compact: Boolean) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xB5091419))
            .border(1.dp, CardBorder, RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = if (compact) 10.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SplLevelGlyph(true)
        Spacer(Modifier.width(14.dp))
        Text(
            buildAnnotatedString {
                if (assessment.processedCapture) {
                    withStyle(SpanStyle(color = Color(0xFFFFB143), fontWeight = FontWeight.Bold)) {
                        append("APROXIMADO — captura Android processada; não é medição calibrada.\n")
                    }
                } else {
                    append(if (assessment.valid) "${assessment.reason}\n" else "Mapa contínuo bloqueado: conjunto incompleto ou incompatível.\n")
                }
                withStyle(SpanStyle(color = SecondaryText)) { append("dBFS relativo; posições padronizadas, sem escala de planta. Não é SPL.") }
            },
            color = PrimaryText,
            fontSize = if (compact) 13.sp else 16.sp,
            lineHeight = if (compact) 19.sp else 23.sp,
            modifier = Modifier.weight(1f),
        )
        Text("›", color = Accent, fontSize = 38.sp)
    }
}

@Composable
private fun CoverageSummaryCard(assessment: CoverageAssessment, compact: Boolean, modifier: Modifier) {
    val okayPercent = if (assessment.valid) (assessment.withinThreeDbCount * 100.0 / assessment.points.size).roundToInt() else null
    val criticalPercent = if (assessment.valid) (assessment.beyondSixDbCount * 100.0 / assessment.points.size).roundToInt() else null
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xB5091419))
            .border(1.dp, CardBorder, RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ⓘ", color = Accent, fontSize = if (compact) 24.sp else 28.sp)
            Spacer(Modifier.width(10.dp))
            Text("Resumo da Cobertura", color = PrimaryText, fontSize = if (compact) 16.sp else 19.sp, fontWeight = FontWeight.Bold)
        }
        if (compact) Spacer(Modifier.height(5.dp)) else Spacer(Modifier.weight(.35f))
        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
            CoverageSummaryMetric("Mediana", assessment.referenceDbfs?.let { "%.1f dBFS".format(it) } ?: "—", Color(0xFF6BBE2B), Modifier.weight(1f), compact)
            Box(Modifier.width(1.dp).fillMaxHeight(.75f).background(CardBorder))
            CoverageSummaryMetric("Pontos ±3 dB", okayPercent?.let { "$it%" } ?: "—", Color(0xFF68C02B), Modifier.weight(1f), compact)
            Box(Modifier.width(1.dp).fillMaxHeight(.75f).background(CardBorder))
            CoverageSummaryMetric("Pontos >6 dB", criticalPercent?.let { "$it%" } ?: "—", Color(0xFFFF5045), Modifier.weight(1f), compact)
        }
    }
}

@Composable
private fun CoverageSummaryMetric(label: String, value: String, color: Color, modifier: Modifier, compact: Boolean) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        val displayLabel = if (compact) when (label) {
            "Cobertura Média" -> "Média"
            "Áreas Críticas" -> "Críticas"
            else -> label
        } else label
        Text(displayLabel, color = PrimaryText, fontSize = if (compact) 11.sp else 13.sp, textAlign = TextAlign.Center, maxLines = if (compact) 1 else 2)
        Spacer(Modifier.height(5.dp))
        Text(value, color = color, fontSize = if (compact) 23.sp else 27.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SignalGeneratorScreen(onBack: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val generatorState by runtime.generatorState.collectAsStateWithLifecycle()
    val fontScale = LocalDensity.current.fontScale
    var selectedSignal by rememberSaveable { mutableStateOf(SignalType.PINK_NOISE) }
    var volume by rememberSaveable { mutableStateOf(-18f) }
    var sineFrequencyHz by rememberSaveable { mutableStateOf(1_000f) }
    var sweepDurationSeconds by rememberSaveable { mutableStateOf(10f) }
    var sweepRepeats by rememberSaveable { mutableStateOf(true) }
    var impulseIntervalMillis by rememberSaveable { mutableIntStateOf(1_000) }
    var polarityIntervalMillis by rememberSaveable { mutableIntStateOf(1_000) }
    var polarityInverted by rememberSaveable { mutableStateOf(false) }
    var commandPending by remember { mutableStateOf(false) }
    val starting = generatorState is SignalGeneratorState.Starting
    val running = generatorState is SignalGeneratorState.Running
    val active = running || starting
    val activeConfig = when (val state = generatorState) {
        is SignalGeneratorState.Starting -> state.config
        is SignalGeneratorState.Running -> state.config
        else -> null
    }
    LaunchedEffect(activeConfig) {
        activeConfig?.let { config ->
            volume = config.levelDbFs
            when (val signal = config.signal) {
                TestSignal.PinkNoise -> selectedSignal = SignalType.PINK_NOISE
                TestSignal.WhiteNoise -> selectedSignal = SignalType.WHITE_NOISE
                is TestSignal.Sine -> {
                    selectedSignal = SignalType.SINE
                    sineFrequencyHz = signal.frequencyHz
                }
                is TestSignal.Sweep -> {
                    selectedSignal = SignalType.SWEEP
                    sweepDurationSeconds = signal.durationSeconds
                    sweepRepeats = signal.repeat
                }
                is TestSignal.Impulse -> {
                    selectedSignal = SignalType.IMPULSE
                    impulseIntervalMillis = signal.intervalMillis
                }
                is TestSignal.Polarity -> {
                    selectedSignal = SignalType.POLARITY
                    polarityIntervalMillis = signal.intervalMillis
                    polarityInverted = signal.inverted
                }
            }
        }
    }
    LaunchedEffect(generatorState) {
        if (commandPending) commandPending = false
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) runtime.stopSignal()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runtime.stopSignal()
        }
    }
    val selectSignal: (SignalType) -> Unit = { signal ->
        if (!commandPending) {
            if (active) {
                commandPending = true
                runtime.stopSignal()
            }
            selectedSignal = signal
        }
    }
    val toggleSignal: () -> Unit = {
        if (!commandPending) {
            commandPending = true
            if (active) {
                runtime.stopSignal()
            } else {
                runtime.startSignal(
                    selectedSignal.toTestSignal(
                        sineFrequencyHz = sineFrequencyHz,
                        sweepDurationSeconds = sweepDurationSeconds,
                        sweepRepeats = sweepRepeats,
                        impulseIntervalMillis = impulseIntervalMillis,
                        polarityIntervalMillis = polarityIntervalMillis,
                        polarityInverted = polarityInverted,
                    ),
                    volume,
                )
            }
        }
    }
    val stopForConfigurationChange = {
        if (active && !commandPending) {
            commandPending = true
            runtime.stopSignal()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF102219), AppBackground),
                    center = Offset(540f, 480f),
                    radius = 1300f,
                ),
            ),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            SignalGeneratorHeader(
                onBack = onBack,
                compact = landscape,
                active = active,
            )
            if (landscape && fontScale <= 1.3f) {
                SignalGeneratorLandscapeContent(
                    selectedSignal = selectedSignal,
                    volume = volume,
                    running = running,
                    starting = starting,
                    generatorState = generatorState,
                    sineFrequencyHz = sineFrequencyHz,
                    sweepDurationSeconds = sweepDurationSeconds,
                    sweepRepeats = sweepRepeats,
                    impulseIntervalMillis = impulseIntervalMillis,
                    polarityIntervalMillis = polarityIntervalMillis,
                    polarityInverted = polarityInverted,
                    controlsEnabled = !active && !commandPending,
                    startEnabled = !commandPending,
                    onSelectSignal = selectSignal,
                    onVolumeChange = {
                        volume = it
                        if (running) runtime.updateSignalLevel(it)
                    },
                    onVolumeChangeFinished = {},
                    onSineFrequencyChange = { sineFrequencyHz = it },
                    onSweepDurationChange = { sweepDurationSeconds = it },
                    onSweepRepeatChange = { sweepRepeats = it },
                    onImpulseIntervalChange = { impulseIntervalMillis = it },
                    onPolarityIntervalChange = { polarityIntervalMillis = it },
                    onPolarityInvertedChange = { polarityInverted = it },
                    onConfigurationChangeFinished = stopForConfigurationChange,
                    onToggleRunning = toggleSignal,
                )
            } else {
                SignalGeneratorPortraitContent(
                    selectedSignal = selectedSignal,
                    volume = volume,
                    running = running,
                    starting = starting,
                    generatorState = generatorState,
                    sineFrequencyHz = sineFrequencyHz,
                    sweepDurationSeconds = sweepDurationSeconds,
                    sweepRepeats = sweepRepeats,
                    impulseIntervalMillis = impulseIntervalMillis,
                    polarityIntervalMillis = polarityIntervalMillis,
                    polarityInverted = polarityInverted,
                    controlsEnabled = !active && !commandPending,
                    startEnabled = !commandPending,
                    onSelectSignal = selectSignal,
                    onVolumeChange = {
                        volume = it
                        if (running) runtime.updateSignalLevel(it)
                    },
                    onVolumeChangeFinished = {},
                    onSineFrequencyChange = { sineFrequencyHz = it },
                    onSweepDurationChange = { sweepDurationSeconds = it },
                    onSweepRepeatChange = { sweepRepeats = it },
                    onImpulseIntervalChange = { impulseIntervalMillis = it },
                    onPolarityIntervalChange = { polarityIntervalMillis = it },
                    onPolarityInvertedChange = { polarityInverted = it },
                    onConfigurationChangeFinished = stopForConfigurationChange,
                    onToggleRunning = toggleSignal,
                )
            }
        }
    }
}

private fun SignalType.toTestSignal(
    sineFrequencyHz: Float,
    sweepDurationSeconds: Float,
    sweepRepeats: Boolean,
    impulseIntervalMillis: Int,
    polarityIntervalMillis: Int,
    polarityInverted: Boolean,
): TestSignal = when (this) {
    SignalType.PINK_NOISE -> TestSignal.PinkNoise
    SignalType.SWEEP -> TestSignal.Sweep(durationSeconds = sweepDurationSeconds, repeat = sweepRepeats)
    SignalType.SINE -> TestSignal.Sine(sineFrequencyHz)
    SignalType.WHITE_NOISE -> TestSignal.WhiteNoise
    SignalType.IMPULSE -> TestSignal.Impulse(impulseIntervalMillis)
    SignalType.POLARITY -> TestSignal.Polarity(inverted = polarityInverted, intervalMillis = polarityIntervalMillis)
}

@Composable
private fun SignalGeneratorHeader(
    onBack: () -> Unit,
    compact: Boolean,
    active: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = if (compact) 10.dp else 14.dp)
            .height(if (compact) 48.dp else 64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(label = "Voltar", onClick = onBack) { DetailBackGlyph() }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SignalWaveGlyph(active = active, compact = compact)
            Spacer(Modifier.width(10.dp))
            Text(
                text = "Church Sound ",
                color = PrimaryText,
                fontSize = if (compact) 18.sp else 21.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "AI",
                color = Accent,
                fontSize = if (compact) 18.sp else 21.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.width(46.dp))
    }
}

@Composable
private fun SignalGeneratorPortraitContent(
    selectedSignal: SignalType,
    volume: Float,
    running: Boolean,
    starting: Boolean,
    generatorState: SignalGeneratorState,
    sineFrequencyHz: Float,
    sweepDurationSeconds: Float,
    sweepRepeats: Boolean,
    impulseIntervalMillis: Int,
    polarityIntervalMillis: Int,
    polarityInverted: Boolean,
    controlsEnabled: Boolean,
    startEnabled: Boolean,
    onSelectSignal: (SignalType) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVolumeChangeFinished: () -> Unit,
    onSineFrequencyChange: (Float) -> Unit,
    onSweepDurationChange: (Float) -> Unit,
    onSweepRepeatChange: (Boolean) -> Unit,
    onImpulseIntervalChange: (Int) -> Unit,
    onPolarityIntervalChange: (Int) -> Unit,
    onPolarityInvertedChange: (Boolean) -> Unit,
    onConfigurationChangeFinished: () -> Unit,
    onToggleRunning: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .selectableGroup()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { SignalGeneratorTitle(compact = false) }
        item { SignalGeneratorStatus(generatorState = generatorState, compact = false) }
        items(SignalType.entries, key = { it.name }) { signal ->
            SignalChoiceCard(
                signal = signal,
                selected = signal == selectedSignal,
                running = running && signal == selectedSignal,
                enabled = controlsEnabled,
                compact = false,
                onClick = { onSelectSignal(signal) },
            )
        }
        item {
            SignalParameterControl(
                selectedSignal = selectedSignal,
                sineFrequencyHz = sineFrequencyHz,
                sweepDurationSeconds = sweepDurationSeconds,
                sweepRepeats = sweepRepeats,
                impulseIntervalMillis = impulseIntervalMillis,
                polarityIntervalMillis = polarityIntervalMillis,
                polarityInverted = polarityInverted,
                enabled = controlsEnabled,
                onSineFrequencyChange = onSineFrequencyChange,
                onSweepDurationChange = onSweepDurationChange,
                onSweepRepeatChange = onSweepRepeatChange,
                onImpulseIntervalChange = onImpulseIntervalChange,
                onPolarityIntervalChange = onPolarityIntervalChange,
                onPolarityInvertedChange = onPolarityInvertedChange,
                onConfigurationChangeFinished = onConfigurationChangeFinished,
                compact = false,
            )
        }
        item {
            SignalVolumeControl(
                volume = volume,
                onVolumeChange = onVolumeChange,
                onVolumeChangeFinished = onVolumeChangeFinished,
                compact = false,
                enabled = !starting,
            )
        }
        item {
            StartSignalButton(
                running = running,
                starting = starting,
                selectedSignal = selectedSignal,
                enabled = startEnabled,
                onClick = onToggleRunning,
                compact = false,
            )
        }
    }
}

@Composable
private fun SignalGeneratorLandscapeContent(
    selectedSignal: SignalType,
    volume: Float,
    running: Boolean,
    starting: Boolean,
    generatorState: SignalGeneratorState,
    sineFrequencyHz: Float,
    sweepDurationSeconds: Float,
    sweepRepeats: Boolean,
    impulseIntervalMillis: Int,
    polarityIntervalMillis: Int,
    polarityInverted: Boolean,
    controlsEnabled: Boolean,
    startEnabled: Boolean,
    onSelectSignal: (SignalType) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVolumeChangeFinished: () -> Unit,
    onSineFrequencyChange: (Float) -> Unit,
    onSweepDurationChange: (Float) -> Unit,
    onSweepRepeatChange: (Boolean) -> Unit,
    onImpulseIntervalChange: (Int) -> Unit,
    onPolarityIntervalChange: (Int) -> Unit,
    onPolarityInvertedChange: (Boolean) -> Unit,
    onConfigurationChangeFinished: () -> Unit,
    onToggleRunning: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 18.dp, top = 3.dp, bottom = 10.dp),
    ) {
        SignalGeneratorTitle(compact = true)
        SignalGeneratorStatus(generatorState = generatorState, compact = true)
        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier.fillMaxSize().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                SignalType.entries.take(3).forEach { signal ->
                    SignalChoiceCard(
                        signal = signal,
                        selected = signal == selectedSignal,
                        running = running && signal == selectedSignal,
                        enabled = controlsEnabled,
                        compact = true,
                        onClick = { onSelectSignal(signal) },
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                SignalType.entries.drop(3).forEach { signal ->
                    SignalChoiceCard(
                        signal = signal,
                        selected = signal == selectedSignal,
                        running = running && signal == selectedSignal,
                        enabled = controlsEnabled,
                        compact = true,
                        onClick = { onSelectSignal(signal) },
                    )
                }
            }
            Column(
                modifier = Modifier.weight(.92f),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                SignalParameterControl(
                    selectedSignal = selectedSignal,
                    sineFrequencyHz = sineFrequencyHz,
                    sweepDurationSeconds = sweepDurationSeconds,
                    sweepRepeats = sweepRepeats,
                    impulseIntervalMillis = impulseIntervalMillis,
                    polarityIntervalMillis = polarityIntervalMillis,
                    polarityInverted = polarityInverted,
                    enabled = controlsEnabled,
                    onSineFrequencyChange = onSineFrequencyChange,
                    onSweepDurationChange = onSweepDurationChange,
                    onSweepRepeatChange = onSweepRepeatChange,
                    onImpulseIntervalChange = onImpulseIntervalChange,
                    onPolarityIntervalChange = onPolarityIntervalChange,
                    onPolarityInvertedChange = onPolarityInvertedChange,
                    onConfigurationChangeFinished = onConfigurationChangeFinished,
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
                SignalVolumeControl(
                    volume = volume,
                    onVolumeChange = onVolumeChange,
                    onVolumeChangeFinished = onVolumeChangeFinished,
                    compact = true,
                    enabled = !starting,
                    modifier = Modifier.weight(.85f),
                )
                StartSignalButton(
                    running = running,
                    starting = starting,
                    selectedSignal = selectedSignal,
                    enabled = startEnabled,
                    onClick = onToggleRunning,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun SignalGeneratorTitle(compact: Boolean) {
    Text(
        text = "GERADOR DE SINAL",
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 3.dp, bottom = if (compact) 0.dp else 6.dp),
        color = PrimaryText,
        fontSize = if (compact) 19.sp else 23.sp,
        fontWeight = FontWeight.Bold,
    )
}

private fun TestSignal.uiLabel(): String = when (this) {
    TestSignal.PinkNoise -> SignalType.PINK_NOISE.label
    TestSignal.WhiteNoise -> SignalType.WHITE_NOISE.label
    is TestSignal.Sine -> "Tom Senoidal • ${frequencyHz.roundToInt()} Hz"
    is TestSignal.Sweep -> "Sweep • ${durationSeconds.roundToInt()} s"
    is TestSignal.Impulse -> "Impulso • ${intervalMillis} ms"
    is TestSignal.Polarity -> "Polaridade ${if (inverted) "invertida" else "normal"}"
}

@Composable
private fun SignalGeneratorStatus(generatorState: SignalGeneratorState, compact: Boolean) {
    val (title, detail, color) = when (generatorState) {
        SignalGeneratorState.Idle -> Triple(
            "PRONTO",
            "Comece em nível baixo e aumente somente se necessário.",
            SecondaryText,
        )
        is SignalGeneratorState.Starting -> Triple(
            "INICIANDO",
            "Preparando ${generatorState.config.signal.uiLabel()} em 48 kHz…",
            Color(0xFFFFC547),
        )
        is SignalGeneratorState.Running -> {
            val seconds = generatorState.framesWritten / 48_000L
            val mediaMuted = generatorState.systemVolumePercent == 0
            val runningDetail = if (compact) {
                "%s • alvo %d dBFS • %02d:%02d • saída %s • mídia %d%%".format(
                    generatorState.config.signal.uiLabel(),
                    generatorState.config.levelDbFs.roundToInt(),
                    seconds / 60,
                    seconds % 60,
                    generatorState.outputDeviceName,
                    generatorState.systemVolumePercent,
                )
            } else {
                "%s • alvo %d dBFS • %02d:%02d\nSaída: %s • mídia %d%%".format(
                    generatorState.config.signal.uiLabel(),
                    generatorState.config.levelDbFs.roundToInt(),
                    seconds / 60,
                    seconds % 60,
                    generatorState.outputDeviceName,
                    generatorState.systemVolumePercent,
                )
            }
            Triple(
                if (mediaMuted) "SINAL DIGITAL • MÍDIA SILENCIADA" else "GERANDO SINAL",
                runningDetail,
                if (mediaMuted) Color(0xFFFFC547) else Accent,
            )
        }
        is SignalGeneratorState.Failed -> Triple(
            "FALHA NA SAÍDA",
            generatorState.failure.userMessage,
            Color(0xFFFF4C48),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 3.dp else 0.dp, vertical = if (compact) 3.dp else 0.dp)
            .clip(RoundedCornerShape(if (compact) 10.dp else 13.dp))
            .background(Color(0xCC0B1519))
            .border(1.dp, color.copy(alpha = .62f), RoundedCornerShape(if (compact) 10.dp else 13.dp))
            .padding(horizontal = if (compact) 10.dp else 13.dp, vertical = if (compact) 6.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(if (compact) 8.dp else 10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = color, fontSize = if (compact) 10.sp else 12.sp, fontWeight = FontWeight.Bold)
            Text(
                detail,
                color = if (generatorState is SignalGeneratorState.Failed) color else SecondaryText,
                fontSize = if (compact) 9.sp else 11.sp,
                maxLines = if (compact) 1 else 2,
            )
        }
    }
}

@Composable
private fun SignalParameterControl(
    selectedSignal: SignalType,
    sineFrequencyHz: Float,
    sweepDurationSeconds: Float,
    sweepRepeats: Boolean,
    impulseIntervalMillis: Int,
    polarityIntervalMillis: Int,
    polarityInverted: Boolean,
    enabled: Boolean,
    onSineFrequencyChange: (Float) -> Unit,
    onSweepDurationChange: (Float) -> Unit,
    onSweepRepeatChange: (Boolean) -> Unit,
    onImpulseIntervalChange: (Int) -> Unit,
    onPolarityIntervalChange: (Int) -> Unit,
    onPolarityInvertedChange: (Boolean) -> Unit,
    onConfigurationChangeFinished: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 12.dp else 15.dp))
            .background(Color(0xE70E171C))
            .border(1.dp, CardBorder, RoundedCornerShape(if (compact) 12.dp else 15.dp))
            .padding(horizontal = if (compact) 11.dp else 15.dp, vertical = if (compact) 7.dp else 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        when (selectedSignal) {
            SignalType.PINK_NOISE -> SignalParameterDescription(
                "Ruído rosa",
                "Energia equilibrada por oitava para ajuste do sistema.",
                compact,
            )
            SignalType.WHITE_NOISE -> SignalParameterDescription(
                "Ruído branco",
                "Energia uniforme por Hz para testes técnicos.",
                compact,
            )
            SignalType.SINE -> {
                val position = (ln((sineFrequencyHz / 20f).toDouble()) / ln(1000.0)).toFloat().coerceIn(0f, 1f)
                SignalParameterHeader("Frequência", "${sineFrequencyHz.roundToInt()} Hz", compact)
                Slider(
                    modifier = Modifier.semantics { contentDescription = "Frequência do tom senoidal" },
                    enabled = enabled,
                    value = position,
                    onValueChange = { normalized ->
                        onSineFrequencyChange((20.0 * 1000.0.pow(normalized.toDouble())).toFloat())
                    },
                    onValueChangeFinished = onConfigurationChangeFinished,
                    valueRange = 0f..1f,
                    colors = signalSliderColors(),
                )
            }
            SignalType.SWEEP -> {
                SignalParameterHeader("Duração do sweep", "${sweepDurationSeconds.roundToInt()} s", compact)
                Slider(
                    modifier = Modifier.semantics { contentDescription = "Duração do sweep" },
                    enabled = enabled,
                    value = sweepDurationSeconds,
                    onValueChange = onSweepDurationChange,
                    onValueChangeFinished = onConfigurationChangeFinished,
                    valueRange = 1f..30f,
                    steps = 28,
                    colors = signalSliderColors(),
                )
                SignalToggleRow("Repetir continuamente", sweepRepeats, compact, enabled) {
                    onSweepRepeatChange(!sweepRepeats)
                    onConfigurationChangeFinished()
                }
            }
            SignalType.IMPULSE -> {
                SignalParameterHeader("Intervalo", "$impulseIntervalMillis ms", compact)
                Slider(
                    modifier = Modifier.semantics { contentDescription = "Intervalo do impulso" },
                    enabled = enabled,
                    value = impulseIntervalMillis.toFloat(),
                    onValueChange = { onImpulseIntervalChange((it / 50f).roundToInt() * 50) },
                    onValueChangeFinished = onConfigurationChangeFinished,
                    valueRange = 100f..2_000f,
                    steps = 37,
                    colors = signalSliderColors(),
                )
            }
            SignalType.POLARITY -> {
                SignalParameterHeader("Intervalo", "$polarityIntervalMillis ms", compact)
                Slider(
                    modifier = Modifier.semantics { contentDescription = "Intervalo do teste de polaridade" },
                    enabled = enabled,
                    value = polarityIntervalMillis.toFloat(),
                    onValueChange = { onPolarityIntervalChange((it / 50f).roundToInt() * 50) },
                    onValueChangeFinished = onConfigurationChangeFinished,
                    valueRange = 100f..2_000f,
                    steps = 37,
                    colors = signalSliderColors(),
                )
                SignalToggleRow("Inverter polaridade", polarityInverted, compact, enabled) {
                    onPolarityInvertedChange(!polarityInverted)
                    onConfigurationChangeFinished()
                }
            }
        }
    }
}

@Composable
private fun SignalParameterDescription(title: String, detail: String, compact: Boolean) {
    Text(title, color = PrimaryText, fontSize = if (compact) 12.sp else 14.sp, fontWeight = FontWeight.SemiBold)
    Text(detail, color = SecondaryText, fontSize = if (compact) 9.sp else 11.sp, maxLines = 2)
}

@Composable
private fun SignalParameterHeader(label: String, value: String, compact: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = SecondaryText, fontSize = if (compact) 10.sp else 12.sp)
        Spacer(Modifier.weight(1f))
        Text(value, color = Accent, fontSize = if (compact) 11.sp else 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SignalToggleRow(
    label: String,
    value: Boolean,
    compact: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp)).toggleable(
            value = value,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = { onClick() },
        )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = PrimaryText, fontSize = if (compact) 12.sp else 14.sp, modifier = Modifier.weight(1f))
        Text(if (value) "SIM" else "NÃO", color = if (value) Accent else SecondaryText, fontWeight = FontWeight.Bold, fontSize = if (compact) 12.sp else 14.sp)
    }
}

@Composable
private fun signalSliderColors() = SliderDefaults.colors(
    thumbColor = Color(0xFF76C92D),
    activeTrackColor = Accent,
    inactiveTrackColor = Color(0xFF283139),
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

@Composable
private fun SignalChoiceCard(
    signal: SignalType,
    selected: Boolean,
    running: Boolean,
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 68.dp else 62.dp)
            .clip(RoundedCornerShape(if (compact) 14.dp else 15.dp))
            .background(
                if (selected) {
                    Brush.horizontalGradient(
                        listOf(Color(0xFF14281A), Color(0xFF0F1B17), Color(0xFF20341A)),
                    )
                } else {
                    Brush.horizontalGradient(listOf(Color(0xFF10191F), Color(0xFF0B1318)))
                },
            )
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) Accent else CardBorder,
                RoundedCornerShape(if (compact) 14.dp else 15.dp),
            )
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) 14.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SignalRadioIndicator(selected = selected, running = running, compact = compact)
        Spacer(Modifier.width(if (compact) 13.dp else 16.dp))
        Text(
            text = signal.label,
            modifier = Modifier.weight(1f),
            color = PrimaryText,
            fontSize = if (compact) 15.sp else 17.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
        )
        if (running) {
            Text("ATIVO", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SignalRadioIndicator(selected: Boolean, running: Boolean, compact: Boolean) {
    Canvas(Modifier.size(if (compact) 35.dp else 38.dp)) {
        val color = if (selected) Accent else SecondaryText
        drawCircle(color, size.minDimension * .39f, center, style = Stroke(size.minDimension * .065f))
        if (selected) {
            drawCircle(
                color = color.copy(alpha = if (running) 1f else .82f),
                radius = size.minDimension * if (running) .22f else .18f,
                center = center,
            )
        }
    }
}

@Composable
private fun SignalVolumeControl(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onVolumeChangeFinished: () -> Unit,
    compact: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (compact) Modifier else Modifier.height(106.dp))
            .clip(RoundedCornerShape(if (compact) 14.dp else 16.dp))
            .background(Color(0xE70E171C))
            .border(1.dp, CardBorder, RoundedCornerShape(if (compact) 14.dp else 16.dp))
            .padding(horizontal = if (compact) 14.dp else 16.dp, vertical = if (compact) 10.dp else 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Nível digital", color = PrimaryText, fontSize = if (compact) 16.sp else 18.sp)
            Spacer(Modifier.weight(1f))
            Text(
                text = "${volume.roundToInt()} dBFS",
                color = PrimaryText,
                fontSize = if (compact) 16.sp else 18.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Slider(
            modifier = Modifier.semantics { contentDescription = "Nível digital do sinal em dBFS" },
            enabled = enabled,
            value = volume,
            onValueChange = onVolumeChange,
            onValueChangeFinished = onVolumeChangeFinished,
            valueRange = -60f..-12f,
            colors = signalSliderColors(),
        )
    }
}

@Composable
private fun StartSignalButton(
    running: Boolean,
    starting: Boolean,
    selectedSignal: SignalType,
    enabled: Boolean,
    onClick: () -> Unit,
    compact: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 62.dp else 66.dp)
            .clip(RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .background(
                Brush.horizontalGradient(
                    if (running || starting) {
                        listOf(Color(0xFF345C1C), Color(0xFF518A25), Color(0xFF345C1C))
                    } else {
                        listOf(Color(0xFF4DAF18), Color(0xFF78C82C), Color(0xFF56AD20))
                    },
                ),
            )
            .border(1.dp, Color(0xFF9AE748), RoundedCornerShape(if (compact) 14.dp else 17.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = when {
                !enabled -> "Processando…"
                starting -> "Cancelar início"
                running -> "Parar"
                else -> "Iniciar"
            },
            color = Color.White,
            fontSize = if (compact) 18.sp else 21.sp,
            fontWeight = FontWeight.Bold,
        )
        if ((running || starting) && !compact) {
            Text(
                text = selectedSignal.label,
                color = Color.White.copy(alpha = .82f),
                fontSize = 10.sp,
            )
        }
    }
}

@Composable
private fun SignalWaveGlyph(active: Boolean, compact: Boolean) {
    Canvas(Modifier.size(width = if (compact) 31.dp else 37.dp, height = if (compact) 27.dp else 33.dp)) {
        val levels = listOf(.42f, .72f, 1f, .78f, .48f)
        levels.forEachIndexed { index, level ->
            val x = size.width * (.10f + index * .20f)
            val height = size.height * level * if (active) 1f else .82f
            drawLine(
                color = Accent.copy(alpha = if (active) 1f else .88f),
                start = Offset(x, center.y - height / 2f),
                end = Offset(x, center.y + height / 2f),
                strokeWidth = size.width * .08f,
                cap = StrokeCap.Round,
            )
        }
    }
}

private data class ProfileUi(val name: String, val glyph: Int)

private fun profileGlyph(kind: SoundProfileKind): Int = when (kind) {
    SoundProfileKind.WORSHIP -> 1
    SoundProfileKind.SPEECH -> 2
    SoundProfileKind.ACOUSTIC -> 3
    SoundProfileKind.SPECIAL_EVENT -> 4
    SoundProfileKind.CUSTOM -> 0
}

@Composable
private fun SystemScreenHeader(title: String, onBack: () -> Unit, compact: Boolean, accentBack: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().height(if (compact) 52.dp else 76.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(if (compact) 44.dp else 54.dp).clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClickLabel = "Voltar", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(if (compact) 30.dp else 36.dp)) {
                val c = if (accentBack) Accent else PrimaryText
                drawLine(c, Offset(size.width * .86f, center.y), Offset(size.width * .18f, center.y), 2.4f * density, StrokeCap.Round)
                drawLine(c, Offset(size.width * .18f, center.y), Offset(size.width * .42f, size.height * .25f), 2.4f * density, StrokeCap.Round)
                drawLine(c, Offset(size.width * .18f, center.y), Offset(size.width * .42f, size.height * .75f), 2.4f * density, StrokeCap.Round)
            }
        }
        Text(
            title,
            color = PrimaryText,
            fontSize = if (compact) 20.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Spacer(Modifier.width(if (compact) 44.dp else 54.dp))
    }
}

@Composable
private fun EmptyRuntimeCard(title: String, message: String, compact: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xB40B151A))
            .border(1.dp, CardBorder, RoundedCornerShape(18.dp))
            .padding(if (compact) 16.dp else 20.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, color = PrimaryText, fontSize = if (compact) 16.sp else 19.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(message, color = SecondaryText, fontSize = if (compact) 13.sp else 14.sp, lineHeight = if (compact) 18.sp else 20.sp)
    }
}

@Composable
private fun ProfilesScreen(
    selectedProfile: Int,
    onSelectProfile: (Int) -> Unit,
    onBack: () -> Unit,
    onOpenSystem: () -> Unit,
    onManageProfiles: () -> Unit,
) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val profiles = runtimeState.profiles
    val activeId = runtimeState.activeProfileId
    val saveCurrentProfile = {
        runtime.createProfile("Perfil ${profiles.size + 1}", SoundProfileKind.CUSTOM)
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF0D2118), AppBackground), Offset(520f, 560f), 1450f))
            .border(1.dp, Accent.copy(alpha = .48f), RoundedCornerShape(28.dp))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            SystemScreenHeader("PERFIS", onBack, landscape)
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        contentPadding = PaddingValues(bottom = 8.dp),
                    ) {
                        if (profiles.isEmpty()) {
                            item {
                                EmptyRuntimeCard(
                                    title = "Nenhum perfil salvo",
                                    message = "Salve a configuração atual para reutilizar EQ, crossover, delay e nível do sub.",
                                    compact = true,
                                )
                            }
                        }
                        items(profiles, key = { it.id }) { profile ->
                            val index = profiles.indexOf(profile)
                            ProfileCard(
                                ProfileUi(profile.name, profileGlyph(profile.kind)),
                                selected = profile.id == activeId,
                                compact = true,
                                modifier = Modifier.fillMaxWidth().height(68.dp),
                            ) {
                                if (profile.id == activeId) onOpenSystem() else {
                                    runtime.activateProfile(profile.id)
                                    onSelectProfile(index)
                                }
                            }
                        }
                    }
                    Column(Modifier.width(310.dp).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                        Text("Perfil ativo", color = SecondaryText, fontSize = 15.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        Spacer(Modifier.height(7.dp))
                        Text(profiles.firstOrNull { it.id == activeId }?.name ?: "Nenhum", color = Accent, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        Spacer(Modifier.height(22.dp))
                        LivePrimaryButton("Salvar configuração como perfil", true, saveCurrentProfile)
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(13.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 10.dp),
                ) {
                    if (profiles.isEmpty()) {
                        item {
                            EmptyRuntimeCard(
                                title = "Nenhum perfil salvo",
                                message = "Os perfis criados aqui armazenam a configuração real atual do app.",
                                compact = false,
                            )
                        }
                    }
                    items(profiles, key = { it.id }) { profile ->
                        val index = profiles.indexOf(profile)
                        ProfileCard(
                            ProfileUi(profile.name, profileGlyph(profile.kind)),
                            selected = profile.id == activeId,
                            compact = false,
                            modifier = Modifier.fillMaxWidth().height(99.dp),
                        ) {
                            if (profile.id == activeId) onOpenSystem() else {
                                runtime.activateProfile(profile.id)
                                onSelectProfile(index)
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(16.dp))
                        LivePrimaryButton("Salvar configuração como perfil", false, saveCurrentProfile)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(profile: ProfileUi, selected: Boolean, compact: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(18.dp))
            .background(if (selected) Color(0xFF123A18) else Color(0xB80A151A))
            .border(1.dp, if (selected) Accent.copy(alpha = .85f) else CardBorder, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 15.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileGlyph(profile.glyph, selected, compact)
        Spacer(Modifier.width(if (compact) 15.dp else 20.dp))
        Text(profile.name, color = if (selected) Accent else PrimaryText, fontSize = if (compact) 18.sp else 21.sp, modifier = Modifier.weight(1f))
        Text("›", color = if (selected) Accent else SecondaryText, fontSize = if (compact) 35.sp else 42.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProfileGlyph(kind: Int, selected: Boolean, compact: Boolean) {
    val color = if (selected) Accent else Color(0xFF8B9698)
    Canvas(
        Modifier.size(if (compact) 44.dp else 52.dp).clip(CircleShape).background(Color(0xFF102019))
            .border(1.dp, color, CircleShape),
    ) {
        when (kind) {
            0 -> {
                drawCircle(color, size.minDimension * .14f, Offset(center.x, size.height * .36f))
                drawArc(color, 195f, 150f, false, Offset(size.width * .23f, size.height * .48f), Size(size.width * .54f, size.height * .34f), style = Stroke(3f * density, cap = StrokeCap.Round))
            }
            1 -> {
                drawRect(color, Offset(size.width * .36f, size.height * .24f), Size(size.width * .18f, size.height * .45f))
                drawCircle(color, size.minDimension * .09f, Offset(size.width * .35f, size.height * .72f))
                drawCircle(color, size.minDimension * .09f, Offset(size.width * .58f, size.height * .66f))
            }
            2 -> {
                drawLine(color, Offset(size.width * .25f, center.y), Offset(size.width * .75f, center.y), 3f * density, StrokeCap.Round)
                drawLine(color, Offset(center.x, size.height * .25f), Offset(center.x, size.height * .75f), 3f * density, StrokeCap.Round)
            }
            3 -> drawArc(color, 205f, 130f, false, Offset(size.width * .22f, size.height * .3f), Size(size.width * .56f, size.height * .42f), style = Stroke(2.6f * density, cap = StrokeCap.Round))
            else -> {
                val p = Path().apply {
                    repeat(10) { i ->
                        val angle = -Math.PI / 2 + i * Math.PI / 5
                        val radius = if (i % 2 == 0) size.minDimension * .3f else size.minDimension * .13f
                        val x = center.x + kotlin.math.cos(angle).toFloat() * radius
                        val y = center.y + kotlin.math.sin(angle).toFloat() * radius
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(p, color, style = Stroke(1.6f * density))
            }
        }
    }
}

@Composable
private fun SoundConfigurationScreen(onBack: () -> Unit, onOpenHistory: () -> Unit, onOpenHelp: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    val frame = (analyzerState as? AudioAnalyzerState.Running)?.frame
    val requestAndStart = rememberAudioPermissionAction { runtime.startCapture(feedback = true) }
    LaunchedEffect(Unit) { requestAndStart() }
    DisposableEffect(Unit) { onDispose { runtime.stopCapture() } }
    val inputValue = frame?.rmsDbFs?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "—"
    val inputStatus = when {
        frame == null -> "Aguardando microfone"
        frame.peakDbFs > -3f -> "Risco de saturação"
        frame.rmsDbFs < -50f -> "Sinal baixo"
        else -> "Capturando"
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF0B1E18), AppBackground), Offset(520f, 650f), 1500f))
            .border(1.dp, Accent.copy(alpha = .38f), RoundedCornerShape(28.dp))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            SystemScreenHeader("CONFIGURAÇÕES", onBack, landscape)
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    Column(Modifier.weight(.46f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.weight(.42f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SoundLevelCard("ENTRADA", inputValue, "dBFS", inputStatus, true, Modifier.weight(1f).fillMaxHeight())
                            SoundLevelCard("SAÍDA", "—", "", "Sem telemetria da mesa", true, Modifier.weight(1f).fillMaxHeight())
                        }
                        ChannelMetersCard(frame?.rmsDbFs, true, Modifier.weight(.58f).fillMaxWidth())
                    }
                    Column(Modifier.weight(.54f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FeedbackSafetyCard(runtimeState.feedbackIncidents.size, true, Modifier.weight(1f).fillMaxWidth(), onOpenHelp)
                        LivePrimaryButton("Ver Histórico", true, onOpenHistory)
                    }
                }
            } else {
                Row(Modifier.fillMaxWidth().height(190.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SoundLevelCard("ENTRADA", inputValue, "dBFS", inputStatus, false, Modifier.weight(1f).fillMaxHeight())
                    SoundLevelCard("SAÍDA", "—", "", "Sem telemetria da mesa", false, Modifier.weight(1f).fillMaxHeight())
                }
                Spacer(Modifier.height(15.dp))
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChannelMetersCard(frame?.rmsDbFs, false, Modifier.weight(1f).fillMaxHeight())
                    FeedbackSafetyCard(runtimeState.feedbackIncidents.size, false, Modifier.weight(1f).fillMaxHeight(), onOpenHelp)
                }
                Spacer(Modifier.height(18.dp))
                LivePrimaryButton("▥  Ver Histórico", false, onOpenHistory)
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SoundLevelCard(label: String, value: String, unit: String, status: String, compact: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(Color(0xB60B161A))
            .border(1.dp, Accent.copy(alpha = .42f), RoundedCornerShape(22.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, color = SecondaryText, fontSize = if (compact) 14.sp else 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(if (compact) 3.dp else 10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = PrimaryText, fontSize = if (compact) 38.sp else 50.sp, fontWeight = FontWeight.Medium)
            if (unit.isNotBlank()) Text(" $unit", color = Accent, fontSize = if (compact) 16.sp else 19.sp, modifier = Modifier.padding(bottom = 5.dp))
        }
        Text(status, color = Accent, fontSize = if (compact) 16.sp else 20.sp)
    }
}

@Composable
private fun ChannelMetersCard(levelDbfs: Float?, compact: Boolean, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xB60B161A)).border(1.dp, CardBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = if (compact) 20.dp else 13.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ConfigurationMeter("MIC", levelDbfs, compact, Modifier.weight(1f))
        ConfigurationMeter("MESA", null, compact, Modifier.weight(1f))
    }
}

@Composable
private fun ConfigurationMeter(label: String, levelDbfs: Float?, compact: Boolean, modifier: Modifier) {
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = PrimaryText, fontSize = if (compact) 14.sp else 15.sp)
        Canvas(Modifier.weight(1f).width(if (compact) 58.dp else 72.dp)) {
            val left = center.x - 13f * density
            val top = 8f * density
            val bottom = size.height - 8f * density
            drawRoundRect(Color(0xFF121B1F), Offset(left, top), Size(26f * density, bottom - top), CornerRadius(4f * density))
            if (levelDbfs != null) {
                val normalized = ((levelDbfs + 60f) / 60f).coerceIn(0f, 1f)
                val fillTop = bottom - (bottom - top) * normalized
                drawRect(Brush.verticalGradient(listOf(Color(0xFF9AF327), Color(0xFF53B817))), Offset(left, fillTop), Size(26f * density, bottom - fillTop))
            }
            drawRoundRect(CardBorder, Offset(left, top), Size(26f * density, bottom - top), CornerRadius(4f * density), style = Stroke(1f * density))
            drawLine(Accent.copy(alpha = .45f), Offset(left - 7f * density, center.y), Offset(left + 33f * density, center.y), 1f * density)
        }
        Text(levelDbfs?.let { "${String.format(Locale.getDefault(), "%.1f", it)} dBFS" } ?: "Sem dados", color = if (levelDbfs == null) SecondaryText else PrimaryText, fontSize = if (compact) 11.sp else 12.sp)
    }
}

@Composable
private fun FeedbackSafetyCard(incidentCount: Int, compact: Boolean, modifier: Modifier, onOpenHelp: () -> Unit) {
    val safe = incidentCount == 0
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xB60B161A)).border(1.dp, CardBorder, RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClickLabel = "Abrir ajuda", onClick = onOpenHelp)
            .padding(if (compact) 20.dp else 17.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Feedback", color = SecondaryText, fontSize = if (compact) 18.sp else 20.sp, modifier = Modifier.weight(1f))
            Text("ⓘ", color = SecondaryText, fontSize = if (compact) 24.sp else 27.sp)
        }
        Spacer(Modifier.weight(.25f))
        Text(if (safe) "Sem incidentes" else "Atenção", color = if (safe) Accent else Color(0xFFFFB23A), fontSize = if (compact) 25.sp else 28.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(.2f))
        Box(Modifier.fillMaxWidth().height(1.dp).background(CardBorder))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("Incidentes salvos", color = SecondaryText, fontSize = if (compact) 15.sp else 17.sp, modifier = Modifier.weight(1f))
            Text(incidentCount.toString(), color = if (safe) Accent else Color(0xFFFFB23A), fontSize = if (compact) 19.sp else 21.sp)
        }
    }
}

private data class HelpItem(val title: String, val subtitle: String, val detail: String, val icon: Int)

private val helpItems = listOf(
    HelpItem("Como usar o aplicativo", "Siga a calibração passo a passo na tela inicial", "No app", 0),
    HelpItem("Notificações", "Receber alertas e novidades", "", 3),
    HelpItem("Idioma", "Idioma atual do aplicativo", "Português", 4),
    HelpItem("Sobre o app", "Informações técnicas e dados salvos", "Versão ${BuildConfig.VERSION_NAME}", 5),
)

@Composable
private fun HelpSupportScreen(onBack: () -> Unit, onOpenAbout: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val notifications = runtimeState.notificationsEnabled
    val toggleNotifications = { runtime.setNotificationsEnabled(!notifications) }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF102019), AppBackground), Offset(520f, 620f), 1450f))
            .border(1.dp, Color(0xFFB0A66A).copy(alpha = .55f), RoundedCornerShape(28.dp))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            SystemScreenHeader("AJUDA E SUPORTE", onBack, landscape, accentBack = false)
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(helpItems.indices.filter { it % 2 == 0 }) { index ->
                            HelpItemCard(helpItems[index], true, notifications, toggleNotifications) { if (helpItems[index].title == "Sobre o app") onOpenAbout() }
                        }
                    }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(helpItems.indices.filter { it % 2 == 1 }) { index ->
                            HelpItemCard(helpItems[index], true, notifications, toggleNotifications) { if (helpItems[index].title == "Sobre o app") onOpenAbout() }
                        }
                        item { SupportContactCard(true) }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 10.dp),
                ) {
                    items(helpItems.indices.toList()) { index ->
                        HelpItemCard(helpItems[index], false, notifications, toggleNotifications) { if (helpItems[index].title == "Sobre o app") onOpenAbout() }
                    }
                    item { Spacer(Modifier.height(4.dp)); SupportContactCard(false) }
                }
            }
        }
    }
}

@Composable
private fun HelpItemCard(
    item: HelpItem,
    compact: Boolean,
    notifications: Boolean,
    onToggleNotifications: () -> Unit,
    onClick: () -> Unit,
) {
    val isNotifications = item.title == "Notificações"
    val actionable = isNotifications || item.title == "Sobre o app"
    val interaction = if (actionable) {
        Modifier.clickable(role = Role.Button) { if (isNotifications) onToggleNotifications() else onClick() }
    } else Modifier
    Row(
        Modifier.fillMaxWidth().height(if (compact) 82.dp else 86.dp).clip(RoundedCornerShape(18.dp))
            .background(Color(0xB40B151A)).border(1.dp, CardBorder, RoundedCornerShape(18.dp))
            .then(interaction)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SystemFeatureGlyph(item.icon, true)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = PrimaryText, fontSize = if (compact) 17.sp else 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(item.subtitle, color = SecondaryText, fontSize = if (compact) 13.sp else 12.sp, maxLines = 1)
        }
        if (isNotifications) {
            TogglePill(notifications, compact)
        } else {
            Text(item.detail, color = if (item.title == "Idioma") Accent else SecondaryText, fontSize = if (compact) 13.sp else 12.sp, maxLines = 1)
            Spacer(Modifier.width(8.dp))
            if (actionable) Text("›", color = SecondaryText, fontSize = 34.sp)
        }
    }
}

@Composable
private fun SystemFeatureGlyph(kind: Int, compact: Boolean) {
    Canvas(
        Modifier.size(if (compact) 46.dp else 52.dp).clip(CircleShape).background(Color(0xFF10271C))
            .border(1.dp, Accent.copy(alpha = .18f), CircleShape),
    ) {
        when (kind) {
            0 -> {
                drawRoundRect(Accent, Offset(size.width * .2f, size.height * .28f), Size(size.width * .6f, size.height * .4f), CornerRadius(5f * density))
                repeat(3) { i -> drawCircle(Color(0xFF163218), size.minDimension * .035f, Offset(size.width * (.36f + i * .14f), center.y)) }
            }
            1 -> {
                val p = Path().apply { moveTo(size.width * .18f, size.height * .4f); lineTo(center.x, size.height * .22f); lineTo(size.width * .82f, size.height * .4f); lineTo(center.x, size.height * .58f); close() }
                drawPath(p, Accent); drawRect(Accent, Offset(size.width * .34f, size.height * .54f), Size(size.width * .32f, size.height * .12f))
            }
            2, 3 -> {
                drawArc(Accent, 205f, 130f, false, Offset(size.width * .28f, size.height * .22f), Size(size.width * .44f, size.height * .5f), style = Stroke(2.2f * density, cap = StrokeCap.Round))
                drawCircle(Accent, size.minDimension * .06f, Offset(center.x, size.height * .77f))
            }
            4 -> {
                drawCircle(Accent, size.minDimension * .27f, center, style = Stroke(2f * density))
                drawLine(Accent, Offset(center.x, size.height * .23f), Offset(center.x, size.height * .77f), 1.6f * density)
                drawLine(Accent, Offset(size.width * .23f, center.y), Offset(size.width * .77f, center.y), 1.6f * density)
            }
            else -> {
                drawCircle(Accent, size.minDimension * .26f, center)
                val paint = android.graphics.Paint().apply { isAntiAlias = true; color = Color(0xFF163218).toArgb(); textSize = 22f * density; textAlign = android.graphics.Paint.Align.CENTER; isFakeBoldText = true }
                drawContext.canvas.nativeCanvas.drawText("i", center.x, center.y + 8f * density, paint)
            }
        }
    }
}

@Composable
private fun TogglePill(active: Boolean, compact: Boolean) {
    Box(
        Modifier.width(if (compact) 60.dp else 66.dp).height(if (compact) 34.dp else 38.dp).clip(CircleShape)
            .background(if (active) Accent else Color(0xFF29343A)).padding(3.dp),
        contentAlignment = if (active) Alignment.CenterEnd else Alignment.CenterStart,
    ) { Box(Modifier.fillMaxHeight().width(if (compact) 28.dp else 32.dp).clip(CircleShape).background(Color.White)) }
}

@Composable
private fun SupportContactCard(compact: Boolean) {
    Row(
        Modifier.fillMaxWidth().height(if (compact) 76.dp else 94.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xB40B151A))
            .border(1.dp, Accent.copy(alpha = .55f), RoundedCornerShape(18.dp)).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SystemFeatureGlyph(2, compact)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text("Suporte", color = PrimaryText, fontSize = if (compact) 17.sp else 19.sp, fontWeight = FontWeight.Medium)
            Text("Canal de contato ainda não configurado", color = SecondaryText, fontSize = if (compact) 13.sp else 14.sp)
        }
    }
}

@Composable
private fun AboutAppScreen(onBack: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    val generatorState by runtime.generatorState.collectAsStateWithLifecycle()
    val activeProfile = runtimeState.profiles.firstOrNull { it.id == runtimeState.activeProfileId }
    val audioStatus = when {
        analyzerState is AudioAnalyzerState.Running -> "MEDINDO"
        analyzerState is AudioAnalyzerState.Starting -> "INICIANDO"
        generatorState is SignalGeneratorState.Running -> "GERANDO SINAL"
        else -> "PRONTO"
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF0C2119), AppBackground), Offset(530f, 700f), 1500f))
            .border(1.dp, Accent.copy(alpha = .5f), RoundedCornerShape(28.dp))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            SystemScreenHeader("Church Sound AI", onBack, landscape)
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(.46f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        AboutTagline(true)
                        AboutMicrophoneArtwork(true, Modifier.size(245.dp))
                    }
                    Column(Modifier.weight(.54f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        AboutStatusCard(audioStatus, true, Modifier.weight(.9f))
                        AboutSoundModeCard(activeProfile?.name, true, Modifier.weight(1f))
                        AboutQualityCard(runtimeState.measurements.size, runtimeState.feedbackIncidents.size, true, Modifier.weight(.9f))
                        Text("Versão ${BuildConfig.VERSION_NAME}  •  © 2026 Church Sound AI", color = SecondaryText, fontSize = 13.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    }
                }
            } else {
                AboutTagline(false)
                AboutMicrophoneArtwork(false, Modifier.fillMaxWidth().height(285.dp))
                AboutStatusCard(audioStatus, false, Modifier.fillMaxWidth().height(108.dp))
                Spacer(Modifier.height(10.dp))
                AboutSoundModeCard(activeProfile?.name, false, Modifier.fillMaxWidth().height(125.dp))
                Spacer(Modifier.height(10.dp))
                AboutQualityCard(runtimeState.measurements.size, runtimeState.feedbackIncidents.size, false, Modifier.fillMaxWidth().height(118.dp))
                Spacer(Modifier.weight(1f))
                Text("Versão ${BuildConfig.VERSION_NAME}\n© 2026 Church Sound AI", color = SecondaryText, fontSize = 13.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun AboutTagline(compact: Boolean) {
    Text(
        buildAnnotatedString {
            append("Ferramentas para medir, configurar e\n")
            withStyle(SpanStyle(color = Accent)) { append("cuidar do som da sua igreja.") }
        },
        color = PrimaryText,
        fontSize = if (compact) 18.sp else 19.sp,
        lineHeight = if (compact) 25.sp else 27.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun AboutMicrophoneArtwork(compact: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val radius = size.minDimension * .35f
        drawCircle(Accent.copy(alpha = .08f), radius, center)
        drawCircle(Accent.copy(alpha = .48f), radius, center, style = Stroke(1f * density))
        val micTop = center.y - radius * .45f
        val micBottom = center.y + radius * .18f
        drawRoundRect(
            color = Accent,
            topLeft = Offset(center.x - radius * .17f, micTop),
            size = Size(radius * .34f, micBottom - micTop),
            cornerRadius = CornerRadius(radius * .17f),
            style = Stroke((if (compact) 4f else 5f) * density),
        )
        drawArc(Accent, 0f, 180f, false, Offset(center.x - radius * .3f, center.y - radius * .02f), Size(radius * .6f, radius * .62f), style = Stroke((if (compact) 4f else 5f) * density, cap = StrokeCap.Round))
        drawLine(Accent, Offset(center.x, center.y + radius * .58f), Offset(center.x, center.y + radius * .85f), 4f * density)
        drawLine(Accent, Offset(center.x - radius * .2f, center.y + radius * .85f), Offset(center.x + radius * .2f, center.y + radius * .85f), 4f * density, StrokeCap.Round)
        repeat(8) { i ->
            val side = if (i < 4) -1 else 1
            val n = i % 4
            val x = center.x + side * (radius * (.68f + n * .14f))
            val h = radius * listOf(.2f, .38f, .58f, .3f)[n]
            drawLine(Accent.copy(alpha = .92f), Offset(x, center.y - h / 2f), Offset(x, center.y + h / 2f), 2.2f * density, StrokeCap.Round)
        }
    }
}

@Composable
private fun AboutStatusCard(status: String, compact: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xB50B151A)).border(1.dp, CardBorder, RoundedCornerShape(20.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Status", color = SecondaryText, fontSize = if (compact) 15.sp else 16.sp)
        Text(status, color = Accent, fontSize = if (compact) 22.sp else 24.sp, fontWeight = FontWeight.Bold)
        Text("Estado real do mecanismo de áudio", color = SecondaryText, fontSize = if (compact) 13.sp else 14.sp)
    }
}

@Composable
private fun AboutSoundModeCard(activeProfileName: String?, compact: Boolean, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xB50B151A)).border(1.dp, CardBorder, RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        Text("Modo de Som", color = SecondaryText, fontSize = if (compact) 14.sp else 16.sp)
        Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
            ProfileGlyph(1, true, true)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(activeProfileName ?: "Sem perfil ativo", color = Accent, fontSize = if (compact) 17.sp else 19.sp)
                Text(if (activeProfileName == null) "Salve ou ative um perfil" else "Configuração persistida no app", color = SecondaryText, fontSize = if (compact) 12.sp else 14.sp)
            }
        }
    }
}

@Composable
private fun AboutQualityCard(measurementCount: Int, incidentCount: Int, compact: Boolean, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xB50B151A)).border(1.dp, CardBorder, RoundedCornerShape(20.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AboutMetric("Medições", "${measurementCount.coerceAtMost(7)}/7", 0, compact, Modifier.weight(1f))
        Box(Modifier.width(1.dp).fillMaxHeight(.58f).background(CardBorder))
        AboutMetric("Incidentes", incidentCount.toString(), 1, compact, Modifier.weight(1f))
    }
}

@Composable
private fun AboutMetric(label: String, value: String, kind: Int, compact: Boolean, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (kind == 0) ChannelBrandWaveGlyph(true) else Text("♢", color = Accent, fontSize = if (compact) 26.sp else 30.sp)
        Text(label, color = SecondaryText, fontSize = if (compact) 13.sp else 15.sp)
        Text(value, color = Accent, fontSize = if (compact) 17.sp else 19.sp)
    }
}

@Composable
private fun FinalReportScreen(onBack: () -> Unit) {
    val runtime = LocalSoundRuntime.current
    val runtimeState by runtime.runtimeState.collectAsStateWithLifecycle()
    val message by runtime.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val report = runtimeState.finalReports.maxByOrNull { it.generatedAtEpochMillis }
    val formattedDate = report?.generatedAtEpochMillis?.let {
        SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", locale).format(Date(it))
    }
    val checklist = if (report == null) emptyList() else listOf(
        "Configuração do sistema salva" to true,
        "Resposta média de ${report.measurementIds.size} pontos" to report.averageSpectrum.isNotEmpty(),
        "Níveis de entrada medidos" to report.measurementIds.isNotEmpty(),
        "${report.feedbackIncidentCount} incidente(s) registrado(s)" to true,
        "EQ de 15 bandas incluído" to report.configuration.eq15.enabled,
    )
    val primaryAction = {
        if (report == null) {
            runtime.generateFinalReport("Minha Igreja")
        } else {
            val body = buildString {
                appendLine("Church Sound AI — ${report.churchName}")
                appendLine("Gerado em: $formattedDate")
                appendLine("Pontos medidos: ${report.measurementIds.size}/7")
                appendLine("Entrada mínima: ${String.format(Locale.getDefault(), "%.1f", report.minimumInputLevelDbfs)} dBFS")
                appendLine("Entrada máxima: ${String.format(Locale.getDefault(), "%.1f", report.maximumInputLevelDbfs)} dBFS")
                appendLine("Incidentes de feedback: ${report.feedbackIncidentCount}")
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Relatório Church Sound AI")
                putExtra(Intent.EXTRA_TEXT, body)
            }
            context.startActivity(Intent.createChooser(intent, "Compartilhar relatório"))
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF102018), AppBackground), Offset(520f, 720f), 1500f))
            .border(1.dp, Color(0xFFB0A66A).copy(alpha = .6f), RoundedCornerShape(28.dp))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        val landscape = maxWidth > maxHeight
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(8.dp)) { drawCircle(if (report == null) SecondaryText else Accent) }
                Spacer(Modifier.width(7.dp))
                Text(if (report == null) "Aguardando medições" else "Concluído", color = PrimaryText, fontSize = if (landscape) 13.sp else 15.sp)
            }
            SystemScreenHeader("RELATÓRIO FINAL", onBack, landscape)
            if (landscape) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    Column(Modifier.weight(.48f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FinalReportHero(Modifier.weight(1f).fillMaxWidth())
                        Text(report?.churchName ?: "Relatório ainda não gerado", color = PrimaryText, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text(formattedDate?.let { "Data: $it" } ?: "Conclua os 7 pontos de medição para gerar.", color = if (formattedDate == null) SecondaryText else PrimaryText, fontSize = 15.sp)
                    }
                    Column(Modifier.weight(.52f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (checklist.isEmpty()) EmptyRuntimeCard("Sem relatório", message ?: "São necessários 7 pontos válidos.", true, Modifier.weight(1f)) else FinalReportChecklist(checklist, true, Modifier.weight(1f))
                        LivePrimaryButton(if (report == null) "Gerar relatório" else "Compartilhar / Exportar", true, primaryAction)
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 10.dp),
                ) {
                    item { FinalReportHero(Modifier.fillMaxWidth().height(210.dp)) }
                    item {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xB70B151A)).border(1.dp, CardBorder, RoundedCornerShape(18.dp)).padding(17.dp)) {
                            Text(report?.churchName ?: "Relatório ainda não gerado", color = PrimaryText, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text(formattedDate?.let { "Data: $it" } ?: (message ?: "Conclua os 7 pontos de medição para gerar."), color = if (formattedDate == null) SecondaryText else PrimaryText, fontSize = 16.sp)
                            Spacer(Modifier.height(13.dp))
                            if (checklist.isNotEmpty()) FinalReportChecklist(checklist, false, Modifier.fillMaxWidth())
                        }
                    }
                    item { LivePrimaryButton(if (report == null) "Gerar relatório" else "▣  Compartilhar / Exportar", false, primaryAction) }
                }
            }
        }
    }
}

@Composable
private fun FinalReportHero(modifier: Modifier) {
    Image(
        bitmap = ImageBitmap.imageResource(R.drawable.final_report_stage),
        contentDescription = "Palco da igreja preparado para o culto",
        modifier = modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, CardBorder, RoundedCornerShape(18.dp)),
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun FinalReportChecklist(items: List<Pair<String, Boolean>>, compact: Boolean, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(if (compact) Color(0xB70B151A) else Color.Transparent).then(if (compact) Modifier.border(1.dp, CardBorder, RoundedCornerShape(18.dp)).padding(13.dp) else Modifier)) {
        items.forEachIndexed { index, item ->
            if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(CardBorder.copy(alpha = .75f)))
            Row(Modifier.fillMaxWidth().height(if (compact) 48.dp else 53.dp), verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(if (compact) 25.dp else 29.dp)) {
                    val color = if (item.second) Accent else SecondaryText
                    drawCircle(color.copy(alpha = .12f)); drawCircle(color, style = Stroke(1.6f * density))
                    val p = Path().apply { moveTo(size.width * .26f, size.height * .52f); lineTo(size.width * .43f, size.height * .68f); lineTo(size.width * .75f, size.height * .32f) }
                    drawPath(p, color, style = Stroke(2f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                Spacer(Modifier.width(12.dp))
                Text(item.first, color = PrimaryText, fontSize = if (compact) 14.sp else 16.sp)
            }
        }
    }
}

@Composable
private fun RoutingMapScreen(
    equipmentViewModel: EquipmentViewModel,
    onBack: () -> Unit,
    onOpenEquipment: (String) -> Unit,
) {
    val equipmentState by equipmentViewModel.uiState.collectAsStateWithLifecycle()
    val equipment = equipmentState.equipment
    var editing by remember { mutableStateOf(false) }
    var showLiveSignal by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight) {
            RoutingMapLandscapeScreen(
                equipment = equipment,
                onBack = onBack,
                onOpenEquipment = onOpenEquipment,
                editing = editing,
                showLiveSignal = showLiveSignal,
                onToggleEdit = { editing = !editing },
                onToggleLive = { showLiveSignal = !showLiveSignal },
            )
        } else {
            RoutingMapPortraitScreen(
                equipment = equipment,
                onBack = onBack,
                onOpenEquipment = onOpenEquipment,
                editing = editing,
                showLiveSignal = showLiveSignal,
                onToggleEdit = { editing = !editing },
                onToggleLive = { showLiveSignal = !showLiveSignal },
            )
        }
    }
}

@Composable
private fun RoutingMapPortraitScreen(
    equipment: List<Equipment>,
    onBack: () -> Unit,
    onOpenEquipment: (String) -> Unit,
    editing: Boolean,
    showLiveSignal: Boolean,
    onToggleEdit: () -> Unit,
    onToggleLive: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF10202A), AppBackground),
                    center = Offset(520f, 520f),
                    radius = 1350f,
                ),
            ),
    ) {
        Column(Modifier.fillMaxSize()) {
            RoutingHeader(onBack = onBack)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { RoutingLegendCard() }
                item { RoutingInformationCard(equipment) }
                item { RoutingStatusCard(equipment) }
                item {
                    Text(
                        text = "FLUXO DO SISTEMA",
                        color = Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(top = 5.dp, start = 4.dp),
                    )
                }
                item {
                    RoutingFlow(
                        equipment = equipment,
                        editing = editing,
                        onOpenEquipment = onOpenEquipment,
                    )
                }
                if (editing) {
                    item { RoutingEditHint() }
                }
                if (showLiveSignal) {
                    item { LiveSignalPanel() }
                }
                item {
                    RoutingActions(
                        editing = editing,
                        showLiveSignal = showLiveSignal,
                        onToggleEdit = onToggleEdit,
                        onToggleLive = onToggleLive,
                    )
                }
            }
        }
    }
}

@Composable
private fun RoutingMapLandscapeScreen(
    equipment: List<Equipment>,
    onBack: () -> Unit,
    onOpenEquipment: (String) -> Unit,
    editing: Boolean,
    showLiveSignal: Boolean,
    onToggleEdit: () -> Unit,
    onToggleLive: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF10202A), AppBackground),
                    center = Offset(1150f, 480f),
                    radius = 1500f,
                ),
            ),
    ) {
        Column(Modifier.fillMaxSize()) {
            RoutingLandscapeHeader(onBack)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .navigationBarsPadding()
                    .padding(start = 10.dp, end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                RoutingLandscapeSidebar(equipment, Modifier.width(154.dp).fillMaxHeight())
                LandscapeRoutingDiagram(
                    equipment = equipment,
                    editing = editing,
                    showLiveSignal = showLiveSignal,
                    onOpenEquipment = onOpenEquipment,
                    onToggleEdit = onToggleEdit,
                    onToggleLive = onToggleLive,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun RoutingLandscapeHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(label = "Voltar", onClick = onBack) { DetailBackGlyph() }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "04 - Mapa de Roteamento",
                color = PrimaryText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "ROTEAMENTO DO SISTEMA",
                color = SecondaryText,
                fontSize = 9.sp,
                letterSpacing = .4.sp,
            )
        }
        Spacer(Modifier.width(46.dp))
    }
}

@Composable
private fun RoutingLandscapeSidebar(equipment: List<Equipment>, modifier: Modifier = Modifier) {
    val missingEssentials = listOf(EquipmentType.MIXER, EquipmentType.PA).filter { required ->
        equipment.none { it.type == required }
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LandscapeSidebarCard(
            title = "LEGENDA",
            modifier = Modifier.fillMaxWidth().height(112.dp),
        ) {
            LandscapeLegendItem(MainSignal, "Principal (L/R)")
            LandscapeLegendItem(MonitorSignal, "Aux/Monitor")
            LandscapeLegendItem(SubwooferSignal, "Subwoofer")
            LandscapeLegendItem(ControlSignal, "Controle / Dados", dashed = true)
        }
        LandscapeSidebarCard(
            title = "INFORMAÇÕES",
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            Text(
                text = "O mapa usa os equipamentos cadastrados e seus IDs persistentes. O retorno utiliza a saída AUX.",
                color = SecondaryText,
                fontSize = 9.sp,
                lineHeight = 12.sp,
            )
        }
        LandscapeSidebarCard(
            title = "STATUS DO SISTEMA",
            modifier = Modifier.fillMaxWidth().height(90.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusCheckGlyph()
                Spacer(Modifier.width(6.dp))
                Column {
                    Text(
                        if (missingEssentials.isEmpty()) "Roteamento básico OK" else "Roteamento incompleto",
                        color = if (missingEssentials.isEmpty()) Accent else Color(0xFFFFC72C),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        if (missingEssentials.isEmpty()) "Essenciais cadastrados" else "Faltam equipamentos",
                        color = SecondaryText,
                        fontSize = 8.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun LandscapeSidebarCard(
    title: String,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xC90D171C))
            .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Text(title, color = Accent, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        content()
    }
}

@Composable
private fun LandscapeLegendItem(color: Color, label: String, dashed: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().height(19.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(width = 27.dp, height = 8.dp)) {
            if (dashed) {
                repeat(3) { index ->
                    val start = size.width * index / 3f
                    drawLine(color, Offset(start, center.y), Offset(start + size.width * .19f, center.y), 2f, StrokeCap.Round)
                }
            } else {
                drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), 2f, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(label, color = PrimaryText.copy(alpha = .84f), fontSize = 8.sp, maxLines = 1)
    }
}

@Composable
private fun LandscapeRoutingDiagram(
    equipment: List<Equipment>,
    editing: Boolean,
    showLiveSignal: Boolean,
    onOpenEquipment: (String) -> Unit,
    onToggleEdit: () -> Unit,
    onToggleLive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val runtimeState by LocalSoundRuntime.current.runtimeState.collectAsStateWithLifecycle()
    val mixer = equipment.routingSlot(EquipmentType.MIXER)
    val equalizer = equipment.routingSlot(EquipmentType.EQUALIZER)
    val paLeft = equipment.routingSlot(EquipmentType.PA, 0)
    val paRight = equipment.routingSlot(EquipmentType.PA, 1)
    val subwoofer = equipment.routingSlot(EquipmentType.SUBWOOFER)
    val monitor = equipment.routingSlot(EquipmentType.MONITOR)
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x52050B0F))
            .border(1.dp, Color(0xFF1E3039), RoundedCornerShape(14.dp))
            .padding(5.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val topY = size.height * .13f
            val branchY = size.height * .31f
            val middleTop = size.height * .34f
            val middleBottom = size.height * .57f
            val bottomTop = size.height * .66f

            drawLine(MainSignal, Offset(size.width * .28f, topY), Offset(size.width * .52f, topY), 2.3f, StrokeCap.Round)

            drawLine(MainSignal, Offset(size.width * .62f, size.height * .24f), Offset(size.width * .62f, branchY), 2.3f)
            drawLine(MainSignal, Offset(size.width * .10f, branchY), Offset(size.width * .62f, branchY), 2.3f)
            listOf(.10f, .34f, .58f).forEach { fraction ->
                drawLine(MainSignal, Offset(size.width * fraction, branchY), Offset(size.width * fraction, middleTop), 2.3f)
            }
            drawLine(MonitorSignal, Offset(size.width * .62f, branchY), Offset(size.width * .86f, branchY), 2.3f)
            drawLine(MonitorSignal, Offset(size.width * .86f, branchY), Offset(size.width * .86f, middleTop), 2.3f)

            drawLine(SubwooferSignal, Offset(size.width * .10f, middleBottom), Offset(size.width * .10f, size.height * .61f), 2.3f)
            drawLine(SubwooferSignal, Offset(size.width * .10f, size.height * .61f), Offset(size.width * .58f, size.height * .61f), 2.3f)
            drawLine(SubwooferSignal, Offset(size.width * .58f, size.height * .61f), Offset(size.width * .58f, middleBottom), 2.3f)

            val dashY = size.height * .64f
            val purpleStart = size.width * .25f
            val purpleEnd = size.width * .75f
            var dashX = purpleStart
            while (dashX < purpleEnd) {
                drawLine(ControlSignal, Offset(dashX, dashY), Offset(minOf(dashX + 10f, purpleEnd), dashY), 2f, StrokeCap.Round)
                dashX += 18f
            }
            listOf(.24f, .50f, .74f).forEach { fraction ->
                drawLine(ControlSignal, Offset(size.width * fraction, dashY), Offset(size.width * fraction, bottomTop), 2f)
            }
        }

        LandscapeEquipmentNode(
            type = EquipmentType.MIXER,
            title = mixer?.title ?: "Mesa de Som",
            subtitle = mixer?.description ?: "Não cadastrado",
            enabled = mixer != null,
            editing = editing,
            modifier = Modifier.offset(x = maxWidth * .18f - 61.dp, y = 0.dp),
            onClick = { mixer?.id?.let(onOpenEquipment) },
        )
        LandscapeEquipmentNode(
            type = EquipmentType.EQUALIZER,
            title = equalizer?.title ?: "Equalizador Gráfico",
            subtitle = equalizer?.description ?: "Não cadastrado",
            enabled = equalizer != null,
            editing = editing,
            modifier = Modifier.offset(x = maxWidth * .62f - 61.dp, y = 0.dp),
            onClick = { equalizer?.id?.let(onOpenEquipment) },
        )

        val middleY = maxHeight * .32f
        LandscapeEquipmentNode(
            type = EquipmentType.PA,
            title = paLeft?.title?.let { "$it (L)" } ?: "PA Principal (L)",
            subtitle = paLeft?.description ?: "Não cadastrado",
            enabled = paLeft != null,
            editing = editing,
            modifier = Modifier.offset(x = maxWidth * .10f - 52.dp, y = middleY),
            compact = true,
            onClick = { paLeft?.id?.let(onOpenEquipment) },
        )
        LandscapeEquipmentNode(
            type = EquipmentType.PA,
            title = paRight?.title?.let { "$it (R)" } ?: "PA Principal (R)",
            subtitle = paRight?.description ?: "Não cadastrado",
            enabled = paRight != null,
            editing = editing,
            modifier = Modifier.offset(x = maxWidth * .34f - 52.dp, y = middleY),
            compact = true,
            onClick = { paRight?.id?.let(onOpenEquipment) },
        )
        LandscapeEquipmentNode(
            type = EquipmentType.SUBWOOFER,
            title = "Subwoofer",
            subtitle = subwoofer?.description ?: "Não cadastrado",
            enabled = subwoofer != null,
            editing = editing,
            modifier = Modifier.offset(x = maxWidth * .58f - 52.dp, y = middleY),
            compact = true,
            onClick = { subwoofer?.id?.let(onOpenEquipment) },
        )
        LandscapeEquipmentNode(
            type = EquipmentType.MONITOR,
            title = "Monitor (Retorno)",
            subtitle = monitor?.description ?: "Não cadastrado",
            enabled = monitor != null,
            editing = editing,
            modifier = Modifier.offset(x = maxWidth * .86f - 52.dp, y = middleY),
            compact = true,
            onClick = { monitor?.id?.let(onOpenEquipment) },
        )

        val bottomY = maxHeight * .64f
        LandscapeAuxiliaryNode(
            type = AuxiliaryType.INTERFACE,
            title = "Interface de Áudio",
            subtitle = if (runtimeState.microphone?.kind == MicrophoneKind.AUDIO_INTERFACE) runtimeState.microphone?.displayName ?: "Selecionada" else "Não cadastrada",
            editing = editing,
            modifier = Modifier.offset(x = maxWidth * .24f - 49.dp, y = bottomY),
        )
        LandscapeAuxiliaryNode(
            type = AuxiliaryType.NOTEBOOK,
            title = "Notebook / Tablet",
            subtitle = "Não cadastrado",
            editing = editing,
            modifier = Modifier.offset(x = maxWidth * .50f - 49.dp, y = bottomY),
        )
        LandscapeAuxiliaryNode(
            type = AuxiliaryType.MICROPHONE,
            title = "Microfone de Medição",
            subtitle = runtimeState.microphone?.displayName ?: "Não selecionado",
            editing = editing,
            modifier = Modifier.offset(x = maxWidth * .74f - 49.dp, y = bottomY),
        )

        LandscapeActionButton(
            text = if (editing) "✓ Ocultar destaque" else "+ Destacar equipamentos",
            accent = true,
            modifier = Modifier.offset(x = maxWidth * .08f, y = maxHeight - 34.dp),
            onClick = onToggleEdit,
        )
        LandscapeActionButton(
            text = if (showLiveSignal) "Ocultar sinal" else "▥ Ver sinal em tempo real",
            accent = showLiveSignal,
            modifier = Modifier.offset(x = maxWidth - 157.dp, y = maxHeight - 34.dp),
            onClick = onToggleLive,
        )
    }
}

@Composable
private fun LandscapeEquipmentNode(
    type: EquipmentType,
    title: String,
    subtitle: String,
    enabled: Boolean,
    editing: Boolean,
    modifier: Modifier,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .width(if (compact) 104.dp else 122.dp)
            .height(if (compact) 78.dp else 76.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xEC0E171C))
            .border(1.dp, if (editing) Accent else CardBorder, RoundedCornerShape(10.dp))
            .semantics { contentDescription = "$title. $subtitle" }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EquipmentPhoto(type, Modifier.fillMaxWidth().height(if (compact) 45.dp else 44.dp))
        Text(title, color = PrimaryText, fontSize = if (compact) 8.sp else 9.sp, textAlign = TextAlign.Center, maxLines = 1)
        Text(subtitle, color = SecondaryText, fontSize = 7.sp, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun LandscapeAuxiliaryNode(
    type: AuxiliaryType,
    title: String,
    subtitle: String,
    editing: Boolean,
    modifier: Modifier,
) {
    Column(
        modifier = modifier
            .width(98.dp)
            .height(66.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xEC0E171C))
            .border(1.dp, if (editing) Accent else CardBorder, RoundedCornerShape(9.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AuxiliaryPhoto(type, Modifier.fillMaxWidth().height(38.dp))
        Text(title, color = PrimaryText, fontSize = 7.sp, textAlign = TextAlign.Center, maxLines = 1)
        Text(subtitle, color = SecondaryText, fontSize = 6.sp, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun LandscapeActionButton(
    text: String,
    accent: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .width(145.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (accent) Accent.copy(alpha = .14f) else Color(0xE60C1419))
            .border(1.dp, if (accent) Accent.copy(alpha = .72f) else CardBorder, RoundedCornerShape(9.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (accent) Accent else PrimaryText, fontSize = 9.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun RoutingHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .height(62.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(label = "Voltar", onClick = onBack) { DetailBackGlyph() }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "04 - Mapa de Roteamento",
                color = PrimaryText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "ROTEAMENTO DO SISTEMA",
                color = SecondaryText,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp,
            )
        }
        Spacer(Modifier.width(46.dp))
    }
}

@Composable
private fun RoutingLegendCard() {
    RoutingSectionCard(title = "LEGENDA") {
        LegendItem(MainSignal, "Sinal Principal (L/R)")
        LegendItem(MonitorSignal, "Sinal Aux/Monitor")
        LegendItem(SubwooferSignal, "Sinal Subwoofer")
        LegendItem(ControlSignal, "Controle / Dados", dashed = true)
    }
}

@Composable
private fun LegendItem(color: Color, label: String, dashed: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(width = 38.dp, height = 10.dp)) {
            if (dashed) {
                repeat(4) { index ->
                    val start = size.width * (index * .25f)
                    drawLine(color, Offset(start, center.y), Offset(start + size.width * .14f, center.y), 3f, StrokeCap.Round)
                }
            } else {
                drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), 3f, StrokeCap.Round)
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(label, color = PrimaryText.copy(alpha = .86f), fontSize = 14.sp)
    }
}

@Composable
private fun RoutingInformationCard(equipment: List<Equipment>) {
    val mixer = equipment.routingSlot(EquipmentType.MIXER)
    val equalizer = equipment.routingSlot(EquipmentType.EQUALIZER)
    RoutingSectionCard(title = "INFORMAÇÕES") {
        Text(
            text = "O sinal de ${mixer?.detailTitle ?: "uma mesa ainda não cadastrada"} " +
                "é processado por ${equalizer?.detailTitle ?: "um equalizador ainda não cadastrado"} e enviado ao PA, subwoofer e retorno.",
            color = SecondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
    }
}

@Composable
private fun RoutingStatusCard(equipment: List<Equipment>) {
    val required = setOf(EquipmentType.MIXER, EquipmentType.PA)
    val missing = required.filter { type -> equipment.none { it.type == type } }
    RoutingSectionCard(title = "STATUS DO SISTEMA") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusCheckGlyph()
            Spacer(Modifier.width(10.dp))
            Text(
                if (missing.isEmpty()) "Roteamento básico OK" else "Roteamento incompleto",
                color = if (missing.isEmpty()) Accent else Color(0xFFFFC72C),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (missing.isEmpty()) "Os equipamentos essenciais estão cadastrados."
            else "Faltam: ${missing.joinToString { it.displayName }}.",
            color = SecondaryText,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun RoutingSectionCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF101B21), Color(0xFF0B1419)),
                ),
            )
            .border(1.dp, CardBorder, RoundedCornerShape(17.dp))
            .padding(16.dp),
    ) {
        Text(
            text = title,
            color = Accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = .3.sp,
        )
        Spacer(Modifier.height(7.dp))
        content()
    }
}

@Composable
private fun RoutingFlow(
    equipment: List<Equipment>,
    editing: Boolean,
    onOpenEquipment: (String) -> Unit,
) {
    val runtimeState by LocalSoundRuntime.current.runtimeState.collectAsStateWithLifecycle()
    val mixer = equipment.routingSlot(EquipmentType.MIXER)
    val equalizer = equipment.routingSlot(EquipmentType.EQUALIZER)
    val paLeft = equipment.routingSlot(EquipmentType.PA, 0)
    val paRight = equipment.routingSlot(EquipmentType.PA, 1)
    val monitor = equipment.routingSlot(EquipmentType.MONITOR)
    val subwoofer = equipment.routingSlot(EquipmentType.SUBWOOFER)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x66071014))
            .border(1.dp, Color(0xFF1F303A), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RoutingEquipmentNode(
            type = EquipmentType.MIXER,
            title = mixer?.title ?: "Mesa de Som",
            subtitle = mixer?.description ?: "Não cadastrado",
            enabled = mixer != null,
            editing = editing,
            onClick = { mixer?.id?.let(onOpenEquipment) },
        )
        SignalConnector(MainSignal, "Sinal principal")
        RoutingEquipmentNode(
            type = EquipmentType.EQUALIZER,
            title = equalizer?.title ?: "Equalizador Gráfico",
            subtitle = equalizer?.description ?: "Não cadastrado",
            enabled = equalizer != null,
            editing = editing,
            onClick = { equalizer?.id?.let(onOpenEquipment) },
        )
        ThreeWayConnector()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RoutingEquipmentNode(
                type = EquipmentType.PA,
                title = "PA (L)",
                subtitle = paLeft?.description ?: "Não cadastrado",
                enabled = paLeft != null,
                compact = true,
                editing = editing,
                modifier = Modifier.weight(1f),
                onClick = { paLeft?.id?.let(onOpenEquipment) },
            )
            RoutingEquipmentNode(
                type = EquipmentType.PA,
                title = "PA (R)",
                subtitle = paRight?.description ?: "Não cadastrado",
                enabled = paRight != null,
                compact = true,
                editing = editing,
                modifier = Modifier.weight(1f),
                onClick = { paRight?.id?.let(onOpenEquipment) },
            )
            RoutingEquipmentNode(
                type = EquipmentType.MONITOR,
                title = "Retorno",
                subtitle = monitor?.description ?: "Não cadastrado",
                enabled = monitor != null,
                compact = true,
                editing = editing,
                modifier = Modifier.weight(1f),
                onClick = { monitor?.id?.let(onOpenEquipment) },
            )
        }
        SignalConnector(SubwooferSignal, "Saída para subwoofer")
        RoutingEquipmentNode(
            type = EquipmentType.SUBWOOFER,
            title = "Subwoofer",
            subtitle = subwoofer?.description ?: "Não cadastrado",
            enabled = subwoofer != null,
            editing = editing,
            onClick = { subwoofer?.id?.let(onOpenEquipment) },
        )
        SignalConnector(ControlSignal, "Controle / dados", dashed = true)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AuxiliaryNode(
                type = AuxiliaryType.INTERFACE,
                title = "Interface",
                subtitle = if (runtimeState.microphone?.kind == MicrophoneKind.AUDIO_INTERFACE) runtimeState.microphone?.displayName ?: "Selecionada" else "Não cadastrada",
                editing = editing,
                modifier = Modifier.weight(1f),
            )
            AuxiliaryNode(
                type = AuxiliaryType.NOTEBOOK,
                title = "Notebook",
                subtitle = "Não cadastrado",
                editing = editing,
                modifier = Modifier.weight(1f),
            )
            AuxiliaryNode(
                type = AuxiliaryType.MICROPHONE,
                title = "Microfone",
                subtitle = runtimeState.microphone?.displayName ?: "Não selecionado",
                editing = editing,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RoutingEquipmentNode(
    type: EquipmentType,
    title: String,
    subtitle: String,
    enabled: Boolean,
    editing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(
        modifier = modifier
            .then(if (compact) Modifier.height(150.dp) else Modifier.width(230.dp).height(150.dp))
            .clip(RoundedCornerShape(15.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF111C22), Color(0xFF0A1217))))
            .border(
                1.dp,
                if (editing) Accent else Color(0xFF2B3941),
                RoundedCornerShape(15.dp),
            )
            .semantics { contentDescription = "$title. $subtitle" }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EquipmentPhoto(
            type = type,
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 82.dp else 88.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            color = PrimaryText,
            fontSize = if (compact) 12.sp else 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            text = subtitle,
            color = SecondaryText,
            fontSize = if (compact) 10.sp else 13.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private enum class AuxiliaryType { INTERFACE, NOTEBOOK, MICROPHONE }

@Composable
private fun AuxiliaryNode(
    type: AuxiliaryType,
    title: String,
    subtitle: String,
    editing: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(142.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E171C))
            .border(1.dp, if (editing) Accent else CardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AuxiliaryPhoto(type, Modifier.fillMaxWidth().height(82.dp))
        Text(
            text = title,
            color = PrimaryText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            text = subtitle,
            color = SecondaryText,
            fontSize = 9.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun SignalConnector(color: Color, label: String, dashed: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val x = center.x
            if (dashed) {
                repeat(4) { index ->
                    val start = index * size.height * .19f
                    drawLine(color, Offset(x, start), Offset(x, start + size.height * .11f), 2.5f, StrokeCap.Round)
                }
            } else {
                drawLine(color, Offset(x, 0f), Offset(x, size.height - 9f), 2.5f, StrokeCap.Round)
            }
            val arrow = Path().apply {
                moveTo(x - 6f, size.height - 12f)
                lineTo(x, size.height - 3f)
                lineTo(x + 6f, size.height - 12f)
                close()
            }
            drawPath(arrow, color)
        }
        Text(
            text = label,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xE6080E12))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            color = color,
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun ThreeWayConnector() {
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        val left = size.width / 6f
        val middle = size.width / 2f
        val right = size.width * 5f / 6f
        val junctionY = size.height * .34f
        drawLine(MainSignal, Offset(middle, 0f), Offset(middle, junctionY), 2.5f, StrokeCap.Round)
        drawLine(MainSignal, Offset(left, junctionY), Offset(middle, junctionY), 2.5f, StrokeCap.Round)
        drawLine(MonitorSignal, Offset(middle, junctionY), Offset(right, junctionY), 2.5f, StrokeCap.Round)
        listOf(left to MainSignal, middle to MainSignal, right to MonitorSignal).forEach { (x, color) ->
            drawLine(color, Offset(x, junctionY), Offset(x, size.height - 8f), 2.5f, StrokeCap.Round)
            val arrow = Path().apply {
                moveTo(x - 5f, size.height - 11f)
                lineTo(x, size.height - 2f)
                lineTo(x + 5f, size.height - 11f)
                close()
            }
            drawPath(arrow, color)
        }
    }
}

@Composable
private fun RoutingEditHint() {
    Text(
        text = "Equipamentos destacados • toque em um item cadastrado para revisar seus dados",
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0x332F8CE6))
            .border(1.dp, MonitorSignal.copy(alpha = .65f), RoundedCornerShape(13.dp))
            .padding(12.dp),
        color = Color(0xFFBBDFFF),
        fontSize = 13.sp,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun LiveSignalPanel() {
    val runtime = LocalSoundRuntime.current
    val analyzerState by runtime.analyzerState.collectAsStateWithLifecycle()
    val frame = (analyzerState as? AudioAnalyzerState.Running)?.frame
    val requestAndStart = rememberAudioPermissionAction { runtime.startCapture() }
    LaunchedEffect(Unit) { requestAndStart() }
    DisposableEffect(Unit) { onDispose { runtime.stopCapture() } }
    val bars = frame?.spectrum.orEmpty().let { spectrum ->
        if (spectrum.isEmpty()) emptyList() else (0 until 10).map { index ->
            val from = index * spectrum.size / 10
            val to = ((index + 1) * spectrum.size / 10).coerceAtMost(spectrum.size)
            val level = spectrum.subList(from, to.coerceAtLeast(from + 1)).map { it.levelDbFs }.average().toFloat()
            ((level + 80f) / 80f).coerceIn(.02f, 1f)
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xFF0C171B))
            .border(1.dp, Color(0xFF29434D), RoundedCornerShape(15.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("SINAL EM TEMPO REAL", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(frame?.let { "${String.format(Locale.getDefault(), "%.1f", it.rmsDbFs)} dBFS" } ?: "Aguardando microfone", color = SecondaryText, fontSize = 12.sp)
        }
        Canvas(Modifier.size(width = 104.dp, height = 42.dp)) {
            bars.forEachIndexed { index, value ->
                val barWidth = size.width / (bars.size * 1.65f)
                val x = index * size.width / bars.size
                val barHeight = size.height * value
                drawRoundRect(
                    color = Accent.copy(alpha = .7f + value * .3f),
                    topLeft = Offset(x, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(3f),
                )
            }
        }
    }
}

@Composable
private fun RoutingActions(
    editing: Boolean,
    showLiveSignal: Boolean,
    onToggleEdit: () -> Unit,
    onToggleLive: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(if (editing) Accent.copy(alpha = .22f) else Color(0xFF0E171C))
                .border(1.dp, Accent.copy(alpha = .75f), RoundedCornerShape(15.dp))
                .clickable(role = Role.Button, onClick = onToggleEdit),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (editing) "✓  OCULTAR DESTAQUE" else "+  DESTACAR EQUIPAMENTOS",
                color = Accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0D151A))
                .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                .clickable(role = Role.Button, onClick = onToggleLive),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (showLiveSignal) "▥  OCULTAR SINAL" else "▥  VER SINAL EM TEMPO REAL",
                color = PrimaryText.copy(alpha = .88f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun CalibrationButton(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF4AA916), Color(0xFF77C924), Color(0xFF4DAE16)),
                ),
            )
            .border(1.dp, Color(0xFF99EE42), RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "INICIAR CALIBRAÇÃO",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Otimize o som da sua igreja",
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
    }
}

private data class NavigationItem(val label: String, val icon: NavigationIcon)
private enum class NavigationIcon { HOME, MEASURE, TUNE, LIVE, SYSTEM }

private val navigationItems = listOf(
    NavigationItem("Início", NavigationIcon.HOME),
    NavigationItem("Medir", NavigationIcon.MEASURE),
    NavigationItem("Ajustar", NavigationIcon.TUNE),
    NavigationItem("Ao Vivo", NavigationIcon.LIVE),
    NavigationItem("Sistema", NavigationIcon.SYSTEM),
)

@Composable
private fun BottomNavigation(selected: Int, onSelected: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xF2050A0E))
            .border(1.dp, Color(0xFF1D2931))
            .navigationBarsPadding()
            .height(72.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        navigationItems.forEachIndexed { index, item ->
            val active = index == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Tab) { onSelected(index) }
                    .clearAndSetSemantics {
                        role = Role.Tab
                        contentDescription = if (active) "${item.label}, selecionado" else item.label
                        onClick(action = { onSelected(index); true })
                    }
                    .padding(top = 8.dp, bottom = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                NavigationGlyph(item.icon, if (active) Accent else SecondaryText)
                Text(
                    text = item.label,
                    color = if (active) Accent else SecondaryText,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun EquipmentPhoto(type: EquipmentType, modifier: Modifier = Modifier) {
    val sprite = ImageBitmap.imageResource(R.drawable.equipment_sprite)
    val source = equipmentSpriteBounds[type.ordinal]

    Canvas(modifier) {
        val sourceWidth = source.right - source.left
        val sourceHeight = source.bottom - source.top
        val scale = min(
            size.width / sourceWidth.toFloat(),
            size.height / sourceHeight.toFloat(),
        )
        val destinationWidth = (sourceWidth * scale).roundToInt()
        val destinationHeight = (sourceHeight * scale).roundToInt()

        drawImage(
            image = sprite,
            srcOffset = IntOffset(source.left, source.top),
            srcSize = IntSize(sourceWidth, sourceHeight),
            dstOffset = IntOffset(
                ((size.width - destinationWidth) / 2f).roundToInt(),
                ((size.height - destinationHeight) / 2f).roundToInt(),
            ),
            dstSize = IntSize(destinationWidth, destinationHeight),
            filterQuality = FilterQuality.High,
        )
    }
}

@Composable
private fun AuxiliaryPhoto(type: AuxiliaryType, modifier: Modifier = Modifier) {
    val sprite = ImageBitmap.imageResource(R.drawable.routing_auxiliary_sprite)
    val source = auxiliarySpriteBounds[type.ordinal]

    Canvas(modifier) {
        val sourceWidth = source.right - source.left
        val sourceHeight = source.bottom - source.top
        val scale = min(
            size.width / sourceWidth.toFloat(),
            size.height / sourceHeight.toFloat(),
        )
        val destinationWidth = (sourceWidth * scale).roundToInt()
        val destinationHeight = (sourceHeight * scale).roundToInt()

        drawImage(
            image = sprite,
            srcOffset = IntOffset(source.left, source.top),
            srcSize = IntSize(sourceWidth, sourceHeight),
            dstOffset = IntOffset(
                ((size.width - destinationWidth) / 2f).roundToInt(),
                ((size.height - destinationHeight) / 2f).roundToInt(),
            ),
            dstSize = IntSize(destinationWidth, destinationHeight),
            filterQuality = FilterQuality.High,
        )
    }
}

private data class SpriteBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

private val equipmentSpriteBounds = listOf(
    SpriteBounds(233, 48, 641, 324),
    SpriteBounds(215, 396, 658, 604),
    SpriteBounds(313, 651, 566, 1034),
    SpriteBounds(242, 1075, 627, 1347),
    SpriteBounds(233, 1404, 632, 1703),
)

private val auxiliarySpriteBounds = listOf(
    SpriteBounds(100, 90, 920, 450),
    SpriteBounds(115, 470, 910, 990),
    SpriteBounds(330, 980, 690, 1510),
)

private fun DrawScope.drawMixer() {
    val white = Color(0xFFE8E9E7)
    val green = Accent
    val w = size.width
    val h = size.height
    drawRoundRect(white, Offset(w * .08f, h * .12f), Size(w * .84f, h * .76f), CornerRadius(5f), style = Stroke(2f))
    repeat(5) { index ->
        val x = w * (.19f + index * .155f)
        drawLine(white.copy(.75f), Offset(x, h * .23f), Offset(x, h * .75f), 2f, StrokeCap.Round)
        val knobY = h * (.34f + (index % 3) * .14f)
        drawCircle(if (index % 2 == 0) green else white, 3.5f, Offset(x, knobY))
    }
    drawLine(green, Offset(w * .16f, h * .8f), Offset(w * .84f, h * .8f), 2f)
}

private fun DrawScope.drawEqualizer() {
    val white = Color(0xFFE8E9E7)
    val h = size.height
    repeat(5) { index ->
        val x = size.width * (.15f + index * .175f)
        drawLine(white.copy(.8f), Offset(x, h * .12f), Offset(x, h * .88f), 2f, StrokeCap.Round)
        repeat(5) { mark ->
            val y = h * (.18f + mark * .15f)
            drawLine(white.copy(.45f), Offset(x - 3f, y), Offset(x + 3f, y), 1f)
        }
        val y = h * listOf(.62f, .34f, .52f, .27f, .7f)[index]
        drawRoundRect(Accent, Offset(x - 5f, y - 3f), Size(10f, 6f), CornerRadius(3f))
    }
}

private fun DrawScope.drawPaSpeaker() {
    val white = Color(0xFFE8E9E7)
    drawRoundRect(white, Offset(size.width * .2f, size.height * .05f), Size(size.width * .6f, size.height * .9f), CornerRadius(6f), style = Stroke(2f))
    listOf(.13f to .27f, .22f to .66f).forEach { (radius, y) ->
        val r = size.width * radius
        val center = Offset(size.width / 2, size.height * y)
        drawCircle(white.copy(.8f), r, center, style = Stroke(2f))
        drawCircle(Accent.copy(.75f), r * .28f, center, style = Stroke(2f))
    }
}

private fun DrawScope.drawMonitor() {
    val white = Color(0xFFE8E9E7)
    val path = Path().apply {
        moveTo(size.width * .1f, size.height * .78f)
        lineTo(size.width * .23f, size.height * .25f)
        lineTo(size.width * .73f, size.height * .18f)
        lineTo(size.width * .9f, size.height * .72f)
        lineTo(size.width * .72f, size.height * .86f)
        lineTo(size.width * .22f, size.height * .88f)
        close()
    }
    drawPath(path, white, style = Stroke(2f, join = StrokeJoin.Round))
    drawCircle(white, size.width * .22f, Offset(size.width * .54f, size.height * .48f), style = Stroke(2f))
    drawCircle(Accent, size.width * .05f, Offset(size.width * .54f, size.height * .48f), style = Stroke(2f))
}

private fun DrawScope.drawSubwoofer() {
    val white = Color(0xFFE8E9E7)
    drawRoundRect(white, Offset(size.width * .08f, size.height * .22f), Size(size.width * .84f, size.height * .58f), CornerRadius(6f), style = Stroke(2f))
    drawLine(white, Offset(size.width * .25f, size.height * .24f), Offset(size.width * .25f, size.height * .78f), 2f)
    drawLine(white, Offset(size.width * .75f, size.height * .24f), Offset(size.width * .75f, size.height * .78f), 2f)
    drawCircle(Accent.copy(.75f), size.width * .055f, Offset(size.width * .38f, size.height * .5f), style = Stroke(2f))
    drawCircle(white.copy(.7f), size.width * .04f, Offset(size.width * .62f, size.height * .5f), style = Stroke(2f))
}

@Composable
private fun MoreGlyph() {
    Canvas(Modifier.size(28.dp)) {
        repeat(3) { index ->
            drawCircle(
                color = PrimaryText,
                radius = 2.2f,
                center = Offset(center.x, size.height * (.28f + index * .22f)),
            )
        }
    }
}

@Composable
private fun StatusCheckGlyph() {
    Canvas(Modifier.size(24.dp)) {
        drawCircle(Accent, size.minDimension * .42f, center, style = Stroke(2.2f))
        val check = Path().apply {
            moveTo(size.width * .28f, size.height * .51f)
            lineTo(size.width * .44f, size.height * .66f)
            lineTo(size.width * .73f, size.height * .34f)
        }
        drawPath(check, Accent, style = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun SelectionIndicator(selected: Boolean, compact: Boolean) {
    Canvas(Modifier.size(if (compact) 31.dp else 38.dp)) {
        if (selected) {
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFF8CE02F), Color(0xFF4BAE18))),
                radius = size.minDimension / 2f,
                center = center,
            )
            val check = Path().apply {
                moveTo(size.width * .27f, size.height * .51f)
                lineTo(size.width * .44f, size.height * .67f)
                lineTo(size.width * .74f, size.height * .34f)
            }
            drawPath(
                check,
                Color.White,
                style = Stroke(size.minDimension * .09f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        } else {
            drawCircle(SecondaryText.copy(alpha = .82f), size.minDimension * .42f, center, style = Stroke(2f))
            drawCircle(SecondaryText.copy(alpha = .2f), size.minDimension * .13f, center)
        }
    }
}

@Composable
private fun MicrophoneSourceGlyph(
    source: MicrophoneSource,
    color: Color,
    compact: Boolean,
) {
    Canvas(Modifier.size(if (compact) 32.dp else 42.dp)) {
        when (source) {
            MicrophoneSource.INTERNAL -> {
                val capsule = Rect(
                    left = size.width * .36f,
                    top = size.height * .10f,
                    right = size.width * .64f,
                    bottom = size.height * .59f,
                )
                drawRoundRect(
                    color = color,
                    topLeft = capsule.topLeft,
                    size = capsule.size,
                    cornerRadius = CornerRadius(size.width * .15f),
                )
                drawArc(
                    color = color,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(size.width * .23f, size.height * .28f),
                    size = Size(size.width * .54f, size.height * .48f),
                    style = Stroke(size.width * .08f, cap = StrokeCap.Round),
                )
                drawLine(color, Offset(center.x, size.height * .75f), Offset(center.x, size.height * .89f), size.width * .07f, StrokeCap.Round)
                drawLine(color, Offset(size.width * .36f, size.height * .9f), Offset(size.width * .64f, size.height * .9f), size.width * .07f, StrokeCap.Round)
            }
            MicrophoneSource.USB_C -> {
                val arch = Path().apply {
                    moveTo(size.width * .16f, size.height * .72f)
                    lineTo(size.width * .16f, size.height * .25f)
                    quadraticTo(size.width * .16f, size.height * .10f, size.width * .34f, size.height * .10f)
                    lineTo(size.width * .66f, size.height * .10f)
                    quadraticTo(size.width * .84f, size.height * .10f, size.width * .84f, size.height * .25f)
                    lineTo(size.width * .84f, size.height * .72f)
                }
                drawPath(arch, color, style = Stroke(size.width * .055f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawRoundRect(
                    color,
                    Offset(size.width * .35f, size.height * .19f),
                    Size(size.width * .3f, size.height * .4f),
                    CornerRadius(size.width * .08f),
                    style = Stroke(size.width * .055f),
                )
                repeat(3) { index ->
                    drawCircle(color, size.width * .025f, Offset(size.width * (.43f + index * .07f), size.height * .31f))
                }
                drawLine(color, Offset(center.x, size.height * .59f), Offset(center.x, size.height * .78f), size.width * .055f)
                drawRect(color, Offset(size.width * .42f, size.height * .76f), Size(size.width * .16f, size.height * .16f), style = Stroke(size.width * .05f))
            }
            MicrophoneSource.AUDIO_INTERFACE -> {
                drawRoundRect(
                    color,
                    Offset(size.width * .16f, size.height * .06f),
                    Size(size.width * .68f, size.height * .88f),
                    CornerRadius(size.width * .12f),
                    style = Stroke(size.width * .055f),
                )
                drawCircle(color, size.width * .12f, Offset(center.x, size.height * .30f), style = Stroke(size.width * .05f))
                drawCircle(color, size.width * .23f, Offset(center.x, size.height * .65f), style = Stroke(size.width * .055f))
                drawCircle(color.copy(alpha = .35f), size.width * .1f, Offset(center.x, size.height * .65f))
            }
        }
    }
}

@Composable
private fun DetailBackGlyph() {
    Canvas(Modifier.size(28.dp)) {
        val path = Path().apply {
            moveTo(size.width * .68f, size.height * .15f)
            lineTo(size.width * .3f, size.height * .5f)
            lineTo(size.width * .68f, size.height * .85f)
        }
        drawPath(
            path = path,
            color = Accent,
            style = Stroke(3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun ChevronGlyph() {
    Canvas(Modifier.size(22.dp)) {
        val path = Path().apply {
            moveTo(size.width * .35f, size.height * .2f)
            lineTo(size.width * .68f, size.height * .5f)
            lineTo(size.width * .35f, size.height * .8f)
        }
        drawPath(path, SecondaryText, style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun RemoveGlyph() {
    Canvas(Modifier.size(22.dp)) {
        drawCircle(Color(0xFFE76161), size.minDimension / 2, center)
        drawLine(Color.White, Offset(size.width * .28f, center.y), Offset(size.width * .72f, center.y), 2.5f, StrokeCap.Round)
    }
}

@Composable
private fun MenuGlyph() {
    Canvas(Modifier.size(30.dp)) {
        repeat(3) { index ->
            val y = size.height * (.25f + index * .25f)
            drawLine(PrimaryText, Offset(2f, y), Offset(size.width - 2f, y), 3f, StrokeCap.Round)
        }
    }
}

@Composable
private fun SettingsGlyph() {
    Canvas(Modifier.size(32.dp)) {
        val r = size.minDimension * .39f
        repeat(8) { index ->
            val angle = Math.toRadians(index * 45.0)
            val start = Offset(center.x + kotlin.math.cos(angle).toFloat() * r * .78f, center.y + kotlin.math.sin(angle).toFloat() * r * .78f)
            val end = Offset(center.x + kotlin.math.cos(angle).toFloat() * r * 1.14f, center.y + kotlin.math.sin(angle).toFloat() * r * 1.14f)
            drawLine(PrimaryText, start, end, 3f, StrokeCap.Square)
        }
        drawCircle(PrimaryText, r, center, style = Stroke(2.5f))
        drawCircle(PrimaryText, r * .38f, center, style = Stroke(2.5f))
    }
}

@Composable
private fun NavigationGlyph(icon: NavigationIcon, color: Color) {
    Canvas(Modifier.size(27.dp)) {
        when (icon) {
            NavigationIcon.HOME -> {
                val path = Path().apply {
                    moveTo(size.width * .12f, size.height * .48f)
                    lineTo(size.width * .5f, size.height * .13f)
                    lineTo(size.width * .88f, size.height * .48f)
                    lineTo(size.width * .76f, size.height * .48f)
                    lineTo(size.width * .76f, size.height * .86f)
                    lineTo(size.width * .56f, size.height * .86f)
                    lineTo(size.width * .56f, size.height * .62f)
                    lineTo(size.width * .38f, size.height * .62f)
                    lineTo(size.width * .38f, size.height * .86f)
                    lineTo(size.width * .23f, size.height * .86f)
                    lineTo(size.width * .23f, size.height * .48f)
                    close()
                }
                drawPath(path, color)
            }
            NavigationIcon.MEASURE -> {
                val path = Path().apply {
                    moveTo(0f, center.y)
                    lineTo(size.width * .25f, center.y)
                    lineTo(size.width * .34f, size.height * .2f)
                    lineTo(size.width * .48f, size.height * .82f)
                    lineTo(size.width * .62f, size.height * .34f)
                    lineTo(size.width * .72f, center.y)
                    lineTo(size.width, center.y)
                }
                drawPath(path, color, style = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            NavigationIcon.TUNE -> {
                repeat(3) { index ->
                    val x = size.width * (.2f + index * .3f)
                    drawLine(color, Offset(x, 1f), Offset(x, size.height - 1f), 2f, StrokeCap.Round)
                    val y = size.height * listOf(.35f, .65f, .42f)[index]
                    drawRoundRect(color, Offset(x - 4f, y - 5f), Size(8f, 10f), CornerRadius(3f))
                }
            }
            NavigationIcon.LIVE -> {
                drawCircle(color, 3.5f, center)
                listOf(.26f, .45f).forEach { amount ->
                    val rect = Rect(center - Offset(size.width * amount, size.height * amount), center + Offset(size.width * amount, size.height * amount))
                    drawArc(color, 125f, 110f, false, rect.topLeft, rect.size, style = Stroke(2f, cap = StrokeCap.Round))
                    drawArc(color, -55f, 110f, false, rect.topLeft, rect.size, style = Stroke(2f, cap = StrokeCap.Round))
                }
            }
            NavigationIcon.SYSTEM -> {
                repeat(3) { index ->
                    val y = size.height * (.22f + index * .28f)
                    drawLine(color, Offset(1f, y), Offset(size.width - 1f, y), 2f, StrokeCap.Round)
                    val x = size.width * listOf(.3f, .7f, .43f)[index]
                    drawCircle(AppBackground, 4f, Offset(x, y))
                    drawCircle(color, 4f, Offset(x, y), style = Stroke(2f))
                }
            }
        }
    }
}

package com.platitalk.app.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.platitalk.app.domain.model.Transaction
import com.platitalk.app.domain.model.TransactionType
import com.platitalk.app.domain.nlp.ParsedTransactionDraft
import com.platitalk.app.domain.nlp.SpanishNlpParser
import com.platitalk.app.ui.theme.Formatters
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.tabularNumbers
import java.time.LocalDate
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceBottomSheet(
    history: List<Transaction>,
    existingCategories: List<String>,
    autoStartListening: Boolean = true,
    onDismiss: () -> Unit,
    onConfirmDrafts: (List<ParsedTransactionDraft>) -> Unit
) {
    val context = LocalContext.current
    val colors = PlatitalkTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var transcript by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var statusMessage by remember { mutableStateOf("Toca el micrófono para dictar en español") }
    var drafts by remember { mutableStateOf<List<ParsedTransactionDraft>>(emptyList()) }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    fun reparse(text: String) {
        drafts = SpanishNlpParser.parse(
            input = text,
            history = history,
            existingCategories = existingCategories
        )
    }

    fun startListeningInternal() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            statusMessage = "Dictado por voz no disponible en este dispositivo. Puedes escribir abajo."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CO")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        isListening = true
        statusMessage = "Escuchando sin conexión…"
        runCatching { recognizer.startListening(intent) }.onFailure {
            isListening = false
            statusMessage = "No se pudo iniciar el micrófono. Escribe tu registro abajo."
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListeningInternal()
        } else {
            statusMessage = "Permiso de micrófono denegado. Puedes escribir tu frase."
        }
    }

    fun triggerVoiceCapture() {
        if (isListening) {
            runCatching { speechRecognizer?.stopListening() }
            isListening = false
            statusMessage = "Procesando…"
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startListeningInternal()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(speechRecognizer) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                statusMessage = "Escuchando…"
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListening = false
                rmsLevel = 0f
            }

            override fun onError(error: Int) {
                isListening = false
                rmsLevel = 0f
                statusMessage = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "No se entendió la frase. Intenta de nuevo o edita el texto."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tiempo agotado. Toca el micrófono para reintentar."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Descarga el paquete de español offline en los ajustes de voz de Android o escribe abajo."
                    else -> "Toca el micrófono para dictar o edita la frase manualmente."
                }
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                rmsLevel = 0f
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!spoken.isNullOrBlank()) {
                    transcript = spoken
                    reparse(spoken)
                    statusMessage = if (drafts.isNotEmpty()) {
                        "${drafts.size} movimiento(s) detectado(s)"
                    } else {
                        "No se detectó un monto. Ajusta el texto."
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    transcript = partial
                    reparse(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
        speechRecognizer?.setRecognitionListener(listener)
        onDispose {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
        }
    }

    LaunchedEffect(autoStartListening) {
        if (autoStartListening) {
            triggerVoiceCapture()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassBgStrong,
        contentColor = colors.inkPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(colors.inkSecondary.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Registro por voz",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (isListening) colors.primaryBg else colors.glassBg)
                        .border(1.dp, colors.glassBorder, CircleShape)
                        .clickable { triggerVoiceCapture() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = PlatitalkIcons.Mic,
                        contentDescription = if (isListening) "Detener" else "Escuchar",
                        tint = if (isListening) colors.primaryInk else colors.inkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Minimalist monochrome equalizer
            MonochromeEqualizer(
                isListening = isListening,
                rmsLevel = rmsLevel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            )

            // Editable transcript pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.glassBg)
                    .border(1.dp, colors.hairline, RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                if (transcript.isEmpty()) {
                    Text(
                        text = "Ej: «hoy me gasté 2000 en transporte y un almuerzo de 15 mil»",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSecondary
                    )
                }
                BasicTextField(
                    value = transcript,
                    onValueChange = {
                        transcript = it
                        reparse(it)
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.inkPrimary),
                    cursorBrush = SolidColor(colors.inkPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Live editable preview of parsed transactions
            if (drafts.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.glassBg)
                        .border(1.dp, colors.hairline, RoundedCornerShape(20.dp))
                ) {
                    drafts.forEachIndexed { index, draft ->
                        DraftPreviewRow(
                            draft = draft,
                            onToggleType = {
                                val nextType = if (draft.type == TransactionType.GASTO) {
                                    TransactionType.INGRESO
                                } else {
                                    TransactionType.GASTO
                                }
                                drafts = drafts.toMutableList().also {
                                    it[index] = draft.copy(type = nextType)
                                }
                            },
                            onToggleRecurring = { enabled ->
                                val day = draft.recurrenceDayOfMonth
                                    ?: runCatching { LocalDate.parse(draft.date).dayOfMonth }.getOrDefault(LocalDate.now().dayOfMonth)
                                drafts = drafts.toMutableList().also {
                                    it[index] = draft.copy(isRecurring = enabled, recurrenceDayOfMonth = if (enabled) day else null)
                                }
                            },
                            onRemove = {
                                drafts = drafts.toMutableList().also { it.removeAt(index) }
                            }
                        )
                        if (index < drafts.lastIndex) {
                            GlassHairlineHorizontal(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                    }
                }
            }

            // Confirm button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(colors.glassBg)
                        .border(1.dp, colors.hairline, CircleShape)
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancelar",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (drafts.isNotEmpty()) colors.primaryBg
                            else colors.primaryBg.copy(alpha = 0.3f)
                        )
                        .clickable(enabled = drafts.isNotEmpty()) {
                            onConfirmDrafts(drafts)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (drafts.size > 1) "Guardar ${drafts.size} registros" else "Guardar registro",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primaryInk
                    )
                }
            }
        }
    }
}

@Composable
private fun DraftPreviewRow(
    draft: ParsedTransactionDraft,
    onToggleType: () -> Unit,
    onToggleRecurring: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    val colors = PlatitalkTheme.colors
    val showRecurringSuggestion = draft.isRecurring || draft.category.equals("Suscripciones", ignoreCase = true)
    val recurrenceDay = draft.recurrenceDayOfMonth
        ?: runCatching { LocalDate.parse(draft.date).dayOfMonth }.getOrDefault(LocalDate.now().dayOfMonth)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.description,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.inkPrimary
                )
                Text(
                    text = "${draft.category} · ${draft.date} ${draft.time}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (draft.type == TransactionType.INGRESO) {
                        Formatters.formatSignedIncome(draft.amount)
                    } else {
                        Formatters.formatSignedExpense(draft.amount)
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold).tabularNumbers(),
                    color = if (draft.type == TransactionType.INGRESO) colors.income else colors.inkPrimary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onToggleType() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Icon(
                    imageVector = PlatitalkIcons.Close,
                    contentDescription = "Quitar",
                    tint = colors.inkSecondary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onRemove() }
                )
            }
        }

        if (showRecurringSuggestion && draft.type == TransactionType.GASTO) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = PlatitalkIcons.Repeat,
                        contentDescription = null,
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Repetir automáticamente el día $recurrenceDay",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary
                    )
                }
                Switch(
                    checked = draft.isRecurring,
                    onCheckedChange = onToggleRecurring,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.primaryInk,
                        checkedTrackColor = colors.primaryBg,
                        uncheckedThumbColor = colors.inkSecondary,
                        uncheckedTrackColor = colors.hairline
                    )
                )
            }
        }
    }
}

@Composable
private fun MonochromeEqualizer(
    isListening: Boolean,
    rmsLevel: Float,
    modifier: Modifier = Modifier
) {
    val colors = PlatitalkTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "eq_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eq_phase"
    )

    Canvas(modifier = modifier) {
        val barCount = 21
        val barWidth = 3.dp.toPx()
        val totalWidth = size.width
        val step = totalWidth / barCount
        val centerY = size.height / 2f
        val maxBarHeight = size.height * 0.85f
        val minBarHeight = 4.dp.toPx()

        for (i in 0 until barCount) {
            val centerFactor = 1f - kotlin.math.abs((i - barCount / 2f) / (barCount / 2f))
            val amplitude = if (isListening) {
                val wave = (sin(phase + i * 0.55f) + 1f) / 2f
                val energy = (0.28f + rmsLevel * 0.72f) * (0.35f + 0.65f * wave) * centerFactor
                minBarHeight + (maxBarHeight - minBarHeight) * energy
            } else {
                minBarHeight + 3.dp.toPx() * centerFactor
            }

            val x = i * step + (step - barWidth) / 2f
            drawRoundRect(
                color = if (isListening) colors.inkPrimary else colors.inkSecondary.copy(alpha = 0.35f),
                topLeft = Offset(x, centerY - amplitude / 2f),
                size = Size(barWidth, amplitude),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

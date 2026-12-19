package com.platitalk.app.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.platitalk.app.ui.theme.LocalPlatitalkHaptics
import com.platitalk.app.ui.theme.PlatitalkIcons
import com.platitalk.app.ui.theme.PlatitalkTheme
import com.platitalk.app.ui.theme.liquidGlass
import com.platitalk.app.ui.theme.liquidPressScale
import com.platitalk.app.ui.theme.tabularNumbers
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale
import kotlin.math.sin

private const val MAX_INLINE_RETRIES = 2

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
    val haptics = LocalPlatitalkHaptics.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var transcript by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var isSpeechReady by remember { mutableStateOf(false) }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var statusMessage by remember { mutableStateOf("Toca el micrófono para dictar en español") }
    var drafts by remember { mutableStateOf<List<ParsedTransactionDraft>>(emptyList()) }
    var retryAttempt by remember { mutableIntStateOf(0) }
    var showSystemFallbackButton by remember { mutableStateOf(false) }

    // Held in a ref so we always create SpeechRecognizer AFTER RECORD_AUDIO permission is granted
    // and recreate it cleanly if the underlying service errors or disconnects.
    val recognizerRef = remember { arrayOfNulls<SpeechRecognizer>(1) }
    val sessionTokenRef = remember { intArrayOf(0) }
    val isDisposedRef = remember { booleanArrayOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    fun destroyRecognizer() {
        sessionTokenRef[0]++
        mainHandler.removeCallbacksAndMessages(null)
        runCatching {
            recognizerRef[0]?.cancel()
            recognizerRef[0]?.destroy()
        }
        recognizerRef[0] = null
    }

    fun reparse(text: String) {
        drafts = SpanishNlpParser.parse(
            input = text,
            history = history,
            existingCategories = existingCategories
        )
    }

    fun buildSpeechIntent(
        languageTag: String,
        preferOffline: Boolean
    ): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3_000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_000L)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_800L)
        if (preferOffline) {
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
    }

    val systemVoiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        isSpeechReady = false
        rmsLevel = 0f
        if (result.resultCode == Activity.RESULT_OK) {
            val candidates = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                .orEmpty()
            val (bestText, parsedDrafts) = SpanishNlpParser.pickBestVoiceTranscript(
                candidates = candidates,
                history = history,
                existingCategories = existingCategories
            )
            if (bestText.isNotBlank()) {
                transcript = bestText
                drafts = parsedDrafts
                statusMessage = if (parsedDrafts.isNotEmpty()) {
                    "${parsedDrafts.size} movimiento(s) detectado(s)"
                } else {
                    "No se detectó un monto. Ajusta el texto."
                }
            } else {
                statusMessage = "No se recibió texto del micrófono. Intenta de nuevo."
            }
        } else {
            statusMessage = "Dictado cancelado. Toca el micrófono para reintentar."
        }
    }

    fun launchSystemSpeechDialog(preferOffline: Boolean = true) {
        destroyRecognizer()
        val intent = buildSpeechIntent(
            languageTag = preferredSpanishTag(),
            preferOffline = preferOffline
        ).apply {
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Dicta tu gasto o ingreso…")
        }
        runCatching {
            systemVoiceLauncher.launch(intent)
        }.onFailure {
            isListening = false
            isSpeechReady = false
            statusMessage = "Este dispositivo no tiene servicio de dictado por voz instalado. Escribe abajo."
        }
    }

    fun createAndStartInlineRecognizer(
        attempt: Int,
        languageTag: String,
        preferOffline: Boolean,
        preferOnDeviceEngine: Boolean = false
    ) {
        if (isDisposedRef[0]) return
        destroyRecognizer()

        val recognizer = createBestSpeechRecognizer(context, preferOnDeviceEngine = preferOnDeviceEngine)
        if (recognizer == null) {
            showSystemFallbackButton = true
            launchSystemSpeechDialog(preferOffline = preferOffline)
            return
        }

        val mySession = ++sessionTokenRef[0]
        recognizerRef[0] = recognizer
        retryAttempt = attempt

        recognizer.setRecognitionListener(object : RecognitionListener {
            private fun isStale(): Boolean = isDisposedRef[0] || sessionTokenRef[0] != mySession

            override fun onReadyForSpeech(params: Bundle?) {
                if (isStale()) return
                isListening = true
                isSpeechReady = true
                haptics.voiceStart()
                statusMessage = "Escuchando… habla ahora"
            }

            override fun onBeginningOfSpeech() {
                if (isStale()) return
                isListening = true
                isSpeechReady = true
                haptics.voicePulse()
                statusMessage = "Capturando voz…"
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (isStale()) return
                rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (isStale()) return
                isListening = false
                isSpeechReady = false
                rmsLevel = 0f
                statusMessage = "Procesando…"
            }

            override fun onError(error: Int) {
                if (isStale()) return
                isListening = false
                isSpeechReady = false
                rmsLevel = 0f

                val isServerDisconnected = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED
                val isTooManyRequests = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    error == SpeechRecognizer.ERROR_TOO_MANY_REQUESTS

                // Recoverable offline/locale/client/service-disconnect errors -> safely rebind on Main Handler
                val isRecoverable = error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_NETWORK ||
                    error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_SERVER ||
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                    isServerDisconnected ||
                    isTooManyRequests

                if (isRecoverable && attempt < MAX_INLINE_RETRIES) {
                    val retryDelayMs = if (isServerDisconnected || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                        340L
                    } else {
                        180L
                    }
                    when (attempt) {
                        0 -> {
                            statusMessage = if (isServerDisconnected) {
                                "Reconectando servicio de voz…"
                            } else {
                                "Reintentando reconocimiento en español…"
                            }
                            mainHandler.postDelayed({
                                if (isStale()) return@postDelayed
                                createAndStartInlineRecognizer(
                                    attempt = 1,
                                    languageTag = if (isServerDisconnected) preferredSpanishTag() else "es-ES",
                                    preferOffline = true,
                                    preferOnDeviceEngine = true
                                )
                            }, retryDelayMs)
                            return
                        }
                        1 -> {
                            statusMessage = "Ajustando motor de voz…"
                            mainHandler.postDelayed({
                                if (isStale()) return@postDelayed
                                createAndStartInlineRecognizer(
                                    attempt = 2,
                                    languageTag = preferredSpanishTag(),
                                    preferOffline = false,
                                    preferOnDeviceEngine = false
                                )
                            }, retryDelayMs)
                            return
                        }
                    }
                }

                // If inline recognizer still cannot capture audio on this OEM ROM, surface system fallback
                if (error == SpeechRecognizer.ERROR_AUDIO ||
                    error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    isServerDisconnected ||
                    isTooManyRequests
                ) {
                    showSystemFallbackButton = true
                }

                haptics.warning()
                statusMessage = when {
                    error == SpeechRecognizer.ERROR_NO_MATCH ->
                        "No se entendió la frase. Habla más cerca del micrófono o edita abajo."
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "No se escuchó voz. Toca el micrófono e intenta de nuevo."
                    error == SpeechRecognizer.ERROR_AUDIO ->
                        "No se pudo abrir el audio directo. Toca «Usar micrófono del sistema»."
                    error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        "El servicio de voz estaba ocupado. Toca el micrófono nuevamente."
                    error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Permiso de micrófono requerido. Verifícalo en los ajustes de la app."
                    error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Sin paquete offline de español. Descárgalo en Ajustes de Voz o usa «Usar micrófono del sistema»."
                    error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        "Idioma español offline no descargado. Usa «Usar micrófono del sistema» o escribe abajo."
                    isServerDisconnected ->
                        "El servicio de voz del sistema se desconectó. Toca el micrófono para reintentar o usa «Usar micrófono del sistema»."
                    isTooManyRequests ->
                        "Demasiadas solicitudes de voz seguidas. Espera un instante y toca el micrófono."
                    else ->
                        "No se pudo capturar audio (código $error). Prueba «Usar micrófono del sistema»."
                }
            }

            override fun onResults(results: Bundle?) {
                if (isStale()) return
                isListening = false
                isSpeechReady = false
                rmsLevel = 0f
                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                val (bestText, parsedDrafts) = SpanishNlpParser.pickBestVoiceTranscript(
                    candidates = candidates,
                    history = history,
                    existingCategories = existingCategories
                )
                if (bestText.isNotBlank()) {
                    transcript = bestText
                    drafts = parsedDrafts
                    if (parsedDrafts.isNotEmpty()) {
                        haptics.tick()
                        statusMessage = "${parsedDrafts.size} movimiento(s) detectado(s)"
                    } else {
                        haptics.warning()
                        statusMessage = "No se detectó un monto. Ajusta el texto."
                    }
                } else {
                    haptics.warning()
                    statusMessage = "No se entendió la frase. Intenta de nuevo."
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (isStale()) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull { !it.isNullOrBlank() }
                if (!partial.isNullOrBlank()) {
                    if (partial != transcript) {
                        haptics.voicePulse()
                    }
                    transcript = partial
                    reparse(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        isListening = true
        isSpeechReady = false
        statusMessage = "Preparando micrófono…"

        val intent = buildSpeechIntent(languageTag = languageTag, preferOffline = preferOffline)
        runCatching {
            recognizer.startListening(intent)
        }.onFailure {
            isListening = false
            isSpeechReady = false
            showSystemFallbackButton = true
            launchSystemSpeechDialog(preferOffline = preferOffline)
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            createAndStartInlineRecognizer(
                attempt = 0,
                languageTag = preferredSpanishTag(),
                preferOffline = true
            )
        } else {
            statusMessage = "Permiso de micrófono denegado. Puedes escribir tu frase abajo."
        }
    }

    fun triggerVoiceCapture() {
        if (isListening) {
            runCatching { recognizerRef[0]?.stopListening() }
            isListening = false
            isSpeechReady = false
            statusMessage = "Procesando…"
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            createAndStartInlineRecognizer(
                attempt = 0,
                languageTag = preferredSpanishTag(),
                preferOffline = true
            )
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            isDisposedRef[0] = true
            destroyRecognizer()
        }
    }

    LaunchedEffect(autoStartListening) {
        if (autoStartListening) {
            // Brief settle delay so ModalBottomSheet finishes attaching before binding audio focus
            delay(180)
            triggerVoiceCapture()
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            destroyRecognizer()
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = colors.glassSheetBg,
        contentColor = colors.inkPrimary,
        scrimColor = colors.glassSheetScrim,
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
                Column(modifier = Modifier.weight(1f)) {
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
                Spacer(modifier = Modifier.width(12.dp))
                val micInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .liquidPressScale(micInteraction, pressedScale = 0.91f)
                        .then(
                            if (isListening) {
                                Modifier
                                    .clip(CircleShape)
                                    .background(colors.primaryBg)
                                    .border(1.dp, colors.glassBorder, CircleShape)
                            } else {
                                Modifier.liquidGlass(
                                    shape = CircleShape,
                                    strong = false,
                                    elevation = 4.dp,
                                    interactionSource = micInteraction
                                )
                            }
                        )
                        .clickable(
                            interactionSource = micInteraction,
                            indication = null
                        ) { triggerVoiceCapture() },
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
                isListening = isListening || isSpeechReady,
                rmsLevel = rmsLevel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            )

            // Fallback chip for devices whose OEM ROM blocks background SpeechRecognizer binding
            if (showSystemFallbackButton || !isListening) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "Usar micrófono del sistema",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(0.75.dp, colors.hairline, CircleShape)
                            .clickable { launchSystemSpeechDialog(preferOffline = false) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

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
                                haptics.tick()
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
                                haptics.toggle()
                                val day = draft.recurrenceDayOfMonth
                                    ?: runCatching { LocalDate.parse(draft.date).dayOfMonth }
                                        .getOrDefault(LocalDate.now().dayOfMonth)
                                drafts = drafts.toMutableList().also {
                                    it[index] = draft.copy(
                                        isRecurring = enabled,
                                        recurrenceDayOfMonth = if (enabled) day else null
                                    )
                                }
                            },
                            onRemove = {
                                haptics.warning()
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
                        .clickable {
                            destroyRecognizer()
                            onDismiss()
                        },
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
                            haptics.success()
                            destroyRecognizer()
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

private fun preferredSpanishTag(): String {
    val defaultLocale = Locale.getDefault()
    return if (defaultLocale.language.equals("es", ignoreCase = true)) {
        defaultLocale.toLanguageTag()
    } else {
        "es-CO"
    }
}

private fun createBestSpeechRecognizer(
    context: Context,
    preferOnDeviceEngine: Boolean = false
): SpeechRecognizer? {
    val appCtx = context.applicationContext
    if (preferOnDeviceEngine &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        SpeechRecognizer.isOnDeviceRecognitionAvailable(appCtx)
    ) {
        val onDevice = runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(appCtx) }.getOrNull()
        if (onDevice != null) return onDevice
    }
    if (SpeechRecognizer.isRecognitionAvailable(appCtx)) {
        return runCatching { SpeechRecognizer.createSpeechRecognizer(appCtx) }.getOrNull()
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        SpeechRecognizer.isOnDeviceRecognitionAvailable(appCtx)
    ) {
        return runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(appCtx) }.getOrNull()
    }
    return null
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

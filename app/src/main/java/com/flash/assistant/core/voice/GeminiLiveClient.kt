package com.flash.assistant.core.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as AndroidTtsVoice
import android.util.Log
import androidx.core.content.ContextCompat
import com.flash.assistant.core.ai.GeminiBrain
import com.flash.assistant.core.data.AppLanguage
import com.flash.assistant.core.data.UserSettings
import com.flash.assistant.core.firebase.FirebaseInitManager
import com.flash.assistant.core.memory.MemoryFact
import com.flash.assistant.core.phone.PhoneAction
import com.flash.assistant.core.phone.PhoneController
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice as GeminiVoice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sin
import kotlin.math.sqrt

enum class LiveClientState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

sealed class LiveEvent {
    data class UserTranscript(val text: String, val isFinal: Boolean) : LiveEvent()
    data class AssistantText(val text: String, val isComplete: Boolean) : LiveEvent()
    data class LiveExchange(val userText: String, val assistantText: String) : LiveEvent()
    data class ErrorOccurred(val message: String, val isPermissionError: Boolean = false) : LiveEvent()
    object Interrupted : LiveEvent()
}

/**
 * Full-duplex Voice Engine for Flash AI:
 * 1. Primary Real-Time Voice: Bidirectional **Gemini Live API** (`gemini-3.1-flash-live-preview`)
 *    via `Firebase.ai.liveModel(...).connect()` + `startAudioConversation(...)` with male `Charon`
 *    voice, live transcriptions, barge-in interruptions, Bengali/English support, and device tools.
 *    Never silently switches to standard voice when Live API fails; surfaces real errors + Retry.
 * 2. Classic Voice Mode: Used ONLY when explicitly chosen in Settings (`enableGeminiLiveVoice = false`)
 *    plus `speakText()` for Read-Aloud on text chat messages.
 */
@OptIn(PublicPreviewAPI::class)
class GeminiLiveClient(
    private val context: Context,
    private val scope: CoroutineScope,
    private val geminiBrain: GeminiBrain,
    private val phoneController: PhoneController
) : TextToSpeech.OnInitListener {

    companion object {
        private const val TAG = "FlashVoiceEngine"
        private const val SAMPLE_RATE_IN = 16000
        private const val LIVE_CONNECT_TIMEOUT_MS = 20_000L

        fun mapLiveErrorMessage(throwable: Throwable?): String {
            val raw = throwable?.localizedMessage.orEmpty()
            val lower = raw.lowercase()
            return when {
                lower.contains("firebaseapp") || lower.contains("not initialized") ->
                    "Firebase is not initialized yet. Tap Retry to initialize and connect."
                lower.contains("403") || lower.contains("app check") || lower.contains("attestation") ->
                    "Voice authentication failed (App Check / HTTP 403). Check configuration and tap Retry."
                lower.contains("unable to resolve host") || lower.contains("timeout") ||
                    lower.contains("network") || lower.contains("socket") || lower.contains("connect") ->
                    "Network error connecting to Live Voice. Verify your internet connection and tap Retry."
                lower.contains("permission") || lower.contains("record_audio") || lower.contains("audiorecord") ->
                    "Microphone audio session could not start. Check permissions and close other apps using the mic."
                lower.contains("404") || lower.contains("not found") || lower.contains("model") ->
                    "Live Voice service is temporarily unavailable ($raw). Tap Retry."
                raw.isNotBlank() ->
                    "Live Voice error: $raw"
                else ->
                    "Unable to connect to Live Voice. Tap Retry."
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(LiveClientState.DISCONNECTED)
    val state: StateFlow<LiveClientState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<LiveEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<LiveEvent> = _events.asSharedFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _liveCaption = MutableStateFlow("")
    val liveCaption: StateFlow<String> = _liveCaption.asStateFlow()

    private val _activeVoice = MutableStateFlow(VoiceConfig.DEFAULT_VOICE_NAME)
    val activeVoice: StateFlow<String> = _activeVoice.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _isGeminiLiveActive = MutableStateFlow(false)
    val isGeminiLiveActive: StateFlow<Boolean> = _isGeminiLiveActive.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isTtsReady = false

    private var currentSpeechLocale: String = "en-US"
    private var currentAppLanguage: AppLanguage = AppLanguage.AUTO
    private var currentSpeechRate: Float = 1.0f
    private var currentPitch: Float = 0.90f
    private var continuousMode: Boolean = true
    private var useGeminiLiveApi: Boolean = true
    private var latestSettings: UserSettings = UserSettings()
    private var latestMemories: List<MemoryFact> = emptyList()

    private var sessionActive = AtomicBoolean(false)
    private var isListeningActive = AtomicBoolean(false)
    private var isSpeakingActive = AtomicBoolean(false)

    private var liveSession: LiveSession? = null
    private var liveConnectJob: Job? = null
    private var livePulseJob: Job? = null
    private val liveUserBuffer = StringBuilder()
    private val liveAssistantBuffer = StringBuilder()

    private var watchdogJob: Job? = null
    private var speakingPulseJob: Job? = null
    private var fallbackRecordJob: Job? = null
    private var audioRecord: AudioRecord? = null

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.let { engine ->
                selectMasculineVoice(engine, Locale.US)
                engine.setPitch(currentPitch)
                engine.setSpeechRate(currentSpeechRate)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeakingActive.set(true)
                        _state.value = LiveClientState.SPEAKING
                    }

                    override fun onDone(utteranceId: String?) {
                        isSpeakingActive.set(false)
                        speakingPulseJob?.cancel()
                        _amplitude.value = 0f
                        if (sessionActive.get() && continuousMode && !_isGeminiLiveActive.value && !useGeminiLiveApi) {
                            mainHandler.postDelayed({
                                if (sessionActive.get() && !isSpeakingActive.get() && !_isGeminiLiveActive.value) {
                                    startListeningInternal()
                                }
                            }, 350)
                        } else if (!_isGeminiLiveActive.value) {
                            _state.value = LiveClientState.DISCONNECTED
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeakingActive.set(false)
                        speakingPulseJob?.cancel()
                        _amplitude.value = 0f
                        if (!_isGeminiLiveActive.value) {
                            _state.value = LiveClientState.DISCONNECTED
                        }
                    }
                })
                isTtsReady = true
            }
        } else {
            Log.e(TAG, "TextToSpeech initialization failed with status: $status")
        }
    }

    fun isSpeechRecognitionAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    fun isTtsAvailable(): Boolean = isTtsReady

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isNetworkAvailable(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun clearError() {
        _lastError.value = null
        if (_state.value == LiveClientState.ERROR) {
            _state.value = LiveClientState.DISCONNECTED
        }
    }

    fun retryConnect() {
        clearError()
        connect(_activeVoice.value)
    }

    fun updatePreferences(
        settings: UserSettings,
        memories: List<MemoryFact> = latestMemories
    ) {
        latestSettings = settings
        latestMemories = memories
        val validated = VoiceConfig.validateVoice(settings.voiceName)
        if (validated.isSuccess) {
            _activeVoice.value = validated.getOrThrow()
        }
        currentSpeechRate = settings.speechRate.coerceIn(0.6f, 1.6f)
        currentPitch = when (_activeVoice.value) {
            "Fenrir" -> (settings.pitch * 0.90f).coerceIn(0.6f, 1.2f)
            "Puck" -> (settings.pitch * 1.05f).coerceIn(0.6f, 1.25f)
            else -> settings.pitch.coerceIn(0.6f, 1.25f)
        }
        currentAppLanguage = settings.appLanguage
        currentSpeechLocale = settings.speechLocale
        continuousMode = settings.continuousListening
        useGeminiLiveApi = settings.enableGeminiLiveVoice

        tts?.let {
            it.setSpeechRate(currentSpeechRate)
            it.setPitch(currentPitch)
        }
    }

    fun connect(voiceName: String = _activeVoice.value) {
        val validation = VoiceConfig.validateVoice(voiceName)
        if (validation.isFailure) {
            val msg = validation.exceptionOrNull()?.message ?: "Configured voice '$voiceName' is unavailable."
            failSession(msg)
            return
        }

        if (!hasMicPermission()) {
            failSession(
                message = "Microphone permission is required for voice conversations.",
                isPermissionError = true
            )
            return
        }

        if (useGeminiLiveApi) {
            // Prevent Gemini Live from starting before FirebaseApp + App Check initialization finishes
            val initCheck = FirebaseInitManager.verifyReadyForAi(context)
            if (initCheck.isFailure) {
                val msg = initCheck.exceptionOrNull()?.message
                    ?: "Firebase initialization has not completed yet. Tap Retry."
                failSession(msg)
                return
            }

            if (!isNetworkAvailable()) {
                failSession("No internet connection. Connect to Wi-Fi or mobile data and tap Retry.")
                return
            }
        }

        val validVoice = validation.getOrThrow()
        _activeVoice.value = validVoice
        _lastError.value = null
        sessionActive.set(true)

        if (isSpeakingActive.get()) {
            handleInterruption()
        }

        if (useGeminiLiveApi) {
            connectGeminiLiveSession(validVoice)
        } else {
            startListeningInternal()
        }
    }

    private fun failSession(message: String, isPermissionError: Boolean = false) {
        sessionActive.set(false)
        isListeningActive.set(false)
        _isGeminiLiveActive.value = false
        livePulseJob?.cancel()
        _amplitude.value = 0f
        _liveCaption.value = ""
        _lastError.value = message
        _state.value = LiveClientState.ERROR
        scope.launch {
            _events.emit(LiveEvent.ErrorOccurred(message, isPermissionError = isPermissionError))
        }
    }

    private fun connectGeminiLiveSession(voiceName: String) {
        liveConnectJob?.cancel()
        liveConnectJob = scope.launch(Dispatchers.IO) {
            var goAwayReceived = false
            try {
                _state.value = LiveClientState.CONNECTING
                _liveCaption.value = if (currentAppLanguage == AppLanguage.BENGALI) {
                    "লাইভ ভয়েস সংযোগ করা হচ্ছে..."
                } else {
                    "Connecting live voice..."
                }

                closeLiveSessionSync()

                // Re-verify FirebaseApp & App Check before invoking Firebase.ai
                FirebaseInitManager.verifyReadyForAi(context).getOrThrow()

                val languageDirective = when (currentAppLanguage) {
                    AppLanguage.BENGALI ->
                        "Primary Language: Always converse naturally in fluent spoken Bengali (বাংলা), with accurate pronunciation."
                    AppLanguage.ENGLISH ->
                        "Primary Language: Converse clearly in natural spoken English."
                    AppLanguage.AUTO ->
                        "Bilingual Voice Rule: Support natural two-way voice conversations in both Bengali (বাংলা) and English (as well as Banglish). If the user speaks Bengali, always respond fluently in Bengali."
                }

                val sysPrompt = geminiBrain.buildSystemPrompt(
                    settings = latestSettings,
                    memories = latestMemories,
                    includePhoneToolTags = false
                ) + "\nLive Voice Rules: Keep spoken answers natural, warm, concise, and conversational. $languageDirective"

                val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                    modelName = GeminiBrain.LIVE_API_MODEL,
                    generationConfig = liveGenerationConfig {
                        responseModality = ResponseModality.AUDIO
                        speechConfig = SpeechConfig(voice = GeminiVoice(voiceName))
                        inputAudioTranscription = AudioTranscriptionConfig()
                        outputAudioTranscription = AudioTranscriptionConfig()
                    },
                    tools = listOf(buildLivePhoneTools()),
                    systemInstruction = content { text(sysPrompt) }
                )

                val session = withTimeout(LIVE_CONNECT_TIMEOUT_MS) {
                    liveModel.connect()
                }

                if (!sessionActive.get() || !isActive) {
                    session.close()
                    return@launch
                }

                liveSession = session
                _isGeminiLiveActive.value = true
                isListeningActive.set(true)
                _state.value = LiveClientState.LISTENING
                _liveCaption.value = if (currentAppLanguage == AppLanguage.BENGALI) {
                    "শুনছি..."
                } else {
                    "Listening..."
                }
                startLiveOrbPulse()

                val audioConfig = liveAudioConversationConfig {
                    enableInterruptions = true
                    functionCallHandler = { call -> handleLiveFunctionCall(call) }
                    transcriptHandler = { inputTranscript, outputTranscript ->
                        val userPiece = inputTranscript?.text.orEmpty()
                        val modelPiece = outputTranscript?.text.orEmpty()

                        if (userPiece.isNotBlank()) {
                            if (liveAssistantBuffer.isNotEmpty() && liveUserBuffer.isNotEmpty()) {
                                emitAndResetLiveTurn()
                            }
                            liveUserBuffer.append(userPiece)
                            _state.value = LiveClientState.LISTENING
                            _liveCaption.value = liveUserBuffer.toString().trim()
                        }
                        if (modelPiece.isNotBlank()) {
                            liveAssistantBuffer.append(modelPiece)
                            _state.value = LiveClientState.SPEAKING
                            _liveCaption.value = liveAssistantBuffer.toString().trim()
                        }
                    }
                    goAwayHandler = {
                        goAwayReceived = true
                        Log.w(TAG, "Gemini Live session received GoAway notice")
                    }
                }

                session.startAudioConversation(audioConfig)

                // Clean exit when live audio conversation ends
                emitAndResetLiveTurn()
                _isGeminiLiveActive.value = false
                isListeningActive.set(false)
                livePulseJob?.cancel()
                closeLiveSessionSync()
                _amplitude.value = 0f

                if (goAwayReceived && sessionActive.get()) {
                    sessionActive.set(false)
                    val msg = "Live voice session ended by server. Tap Retry to reconnect."
                    _lastError.value = msg
                    _state.value = LiveClientState.ERROR
                    _events.emit(LiveEvent.ErrorOccurred(msg))
                } else {
                    sessionActive.set(false)
                    _liveCaption.value = ""
                    _state.value = LiveClientState.DISCONNECTED
                }
            } catch (e: CancellationException) {
                _isGeminiLiveActive.value = false
                isListeningActive.set(false)
                livePulseJob?.cancel()
                closeLiveSessionSync()
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live API connection failed: ${e.message}", e)
                _isGeminiLiveActive.value = false
                isListeningActive.set(false)
                livePulseJob?.cancel()
                closeLiveSessionSync()
                sessionActive.set(false)
                _amplitude.value = 0f
                _liveCaption.value = ""

                // NEVER silently switch to standard voice when Live API fails.
                val friendlyReason = mapLiveErrorMessage(e)
                _lastError.value = friendlyReason
                _state.value = LiveClientState.ERROR
                _events.emit(LiveEvent.ErrorOccurred(friendlyReason))
            }
        }
    }

    private fun emitAndResetLiveTurn() {
        val u = liveUserBuffer.toString().trim()
        val a = liveAssistantBuffer.toString().trim()
        liveUserBuffer.clear()
        liveAssistantBuffer.clear()
        if (u.isNotBlank() && a.isNotBlank()) {
            scope.launch {
                _events.emit(LiveEvent.LiveExchange(u, a))
            }
        }
    }

    private fun startLiveOrbPulse() {
        livePulseJob?.cancel()
        livePulseJob = scope.launch {
            var phase = 0.0
            while (isActive && _isGeminiLiveActive.value && sessionActive.get()) {
                val base = when (_state.value) {
                    LiveClientState.SPEAKING -> 0.55f + 0.35f * sin(phase).toFloat()
                    LiveClientState.LISTENING -> 0.22f + 0.14f * sin(phase * 0.7).toFloat()
                    else -> 0f
                }
                _amplitude.value = base.coerceIn(0f, 1f)
                phase += 0.38
                delay(60)
            }
            _amplitude.value = 0f
        }
    }

    private fun buildLivePhoneTools(): Tool {
        val flashlightDecl = FunctionDeclaration(
            name = "toggle_flashlight",
            description = "Turn the device flashlight/torch on or off.",
            parameters = mapOf(
                "enable" to Schema.boolean("True to turn flashlight on, false to turn it off")
            )
        )
        val openAppDecl = FunctionDeclaration(
            name = "open_app",
            description = "Launch an installed Android app by name.",
            parameters = mapOf(
                "appName" to Schema.string("Name of the Android app to open, e.g. YouTube, Camera, Settings")
            )
        )
        val batteryDecl = FunctionDeclaration(
            name = "check_battery",
            description = "Check current Android phone battery percentage and charging status.",
            parameters = emptyMap()
        )
        val navDecl = FunctionDeclaration(
            name = "navigate_device",
            description = "Perform Android navigation: back, home, recents, or read_screen.",
            parameters = mapOf(
                "action" to Schema.string("One of: back, home, recents, read_screen")
            )
        )
        val volDecl = FunctionDeclaration(
            name = "adjust_volume",
            description = "Adjust Android media volume up, down, or to a percentage.",
            parameters = mapOf(
                "direction" to Schema.string("up, down, or percent"),
                "percent" to Schema.integer("Optional 0-100 volume level", nullable = true)
            ),
            optionalParameters = listOf("percent")
        )
        return Tool.functionDeclarations(
            listOf(flashlightDecl, openAppDecl, batteryDecl, navDecl, volDecl)
        )
    }

    private fun handleLiveFunctionCall(call: FunctionCallPart): FunctionResponsePart {
        val action: PhoneAction? = when (call.name) {
            "toggle_flashlight" -> {
                val enable = call.args["enable"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: true
                PhoneAction.ToggleFlashlight(enable)
            }
            "open_app" -> {
                val app = call.args["appName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                if (app.isNotBlank()) PhoneAction.OpenApp(app) else null
            }
            "check_battery" -> PhoneAction.CheckBattery
            "navigate_device" -> when (call.args["action"]?.jsonPrimitive?.contentOrNull?.lowercase()) {
                "back" -> PhoneAction.NavigateBack
                "home" -> PhoneAction.NavigateHome
                "recents" -> PhoneAction.NavigateRecents
                "read_screen" -> PhoneAction.ReadScreen
                else -> null
            }
            "adjust_volume" -> {
                val dir = call.args["direction"]?.jsonPrimitive?.contentOrNull?.lowercase()
                val pct = call.args["percent"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                when {
                    pct != null -> PhoneAction.AdjustVolume(levelPercent = pct)
                    dir == "down" -> PhoneAction.AdjustVolume(delta = -1)
                    else -> PhoneAction.AdjustVolume(delta = 1)
                }
            }
            else -> null
        }

        if (action == null) {
            return FunctionResponsePart(
                call.name,
                JsonObject(mapOf("success" to JsonPrimitive(false), "message" to JsonPrimitive("Unsupported tool call.")))
            )
        }

        val result = phoneController.executeAction(action, latestSettings) {}
        return FunctionResponsePart(
            call.name,
            JsonObject(
                mapOf(
                    "success" to JsonPrimitive(result.success),
                    "message" to JsonPrimitive(result.message)
                )
            )
        )
    }

    fun disconnect() {
        sessionActive.set(false)
        liveConnectJob?.cancel()
        livePulseJob?.cancel()
        if (_isGeminiLiveActive.value) {
            emitAndResetLiveTurn()
        }
        _isGeminiLiveActive.value = false
        scope.launch(Dispatchers.IO) {
            closeLiveSessionSync()
        }
        stopListeningInternal()
        stopAudioOutput()
        _liveCaption.value = ""
        _state.value = LiveClientState.DISCONNECTED
        _amplitude.value = 0f
    }

    private suspend fun closeLiveSessionSync() {
        try {
            liveSession?.stopAudioConversation()
            liveSession?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error closing LiveSession: ${e.message}")
        } finally {
            liveSession = null
        }
    }

    fun startAudioInput() {
        if (sessionActive.get() && !isListeningActive.get() && !isSpeakingActive.get() && !_isGeminiLiveActive.value && !useGeminiLiveApi) {
            startListeningInternal()
        }
    }

    private fun startListeningInternal() {
        if (!hasMicPermission()) {
            failSession("Microphone permission denied.", isPermissionError = true)
            return
        }

        mainHandler.post {
            if (!sessionActive.get()) return@post
            stopListeningInternalSync()

            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                startNativeSpeechRecognizer()
            } else {
                startAudioRecordFallback()
            }
        }
    }

    private fun startNativeSpeechRecognizer() {
        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            speechRecognizer = recognizer

            val effectiveLocale = when (currentAppLanguage) {
                AppLanguage.BENGALI -> if (currentSpeechLocale.startsWith("bn")) currentSpeechLocale else "bn-BD"
                AppLanguage.ENGLISH -> if (currentSpeechLocale.startsWith("en")) currentSpeechLocale else "en-US"
                AppLanguage.AUTO -> currentSpeechLocale.ifBlank { "en-IN" }
            }

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListeningActive.set(true)
                    _state.value = LiveClientState.LISTENING
                    _liveCaption.value = ""
                    armWatchdog(28_000L)
                }

                override fun onBeginningOfSpeech() {
                    armWatchdog(25_000L)
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    _amplitude.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListeningActive.set(false)
                    _amplitude.value = 0f
                    armWatchdog(8_000L)
                }

                override fun onError(error: Int) {
                    isListeningActive.set(false)
                    watchdogJob?.cancel()
                    _amplitude.value = 0f

                    when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            if (sessionActive.get() && continuousMode) {
                                mainHandler.postDelayed({
                                    if (sessionActive.get() && !isSpeakingActive.get() && _state.value != LiveClientState.THINKING) {
                                        startListeningInternal()
                                    }
                                }, 400)
                            } else {
                                sessionActive.set(false)
                                _state.value = LiveClientState.DISCONNECTED
                            }
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                            destroyRecognizerSync()
                            if (sessionActive.get()) {
                                mainHandler.postDelayed({ startListeningInternal() }, 500)
                            }
                        }
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            failSession("Microphone permission is required.", isPermissionError = true)
                        }
                        else -> {
                            failSession(mapSpeechError(error))
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListeningActive.set(false)
                    watchdogJob?.cancel()
                    _amplitude.value = 0f

                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val transcript = matches?.firstOrNull()?.trim().orEmpty()
                    if (transcript.isNotEmpty()) {
                        _liveCaption.value = transcript
                        _state.value = LiveClientState.THINKING
                        scope.launch {
                            _events.emit(LiveEvent.UserTranscript(transcript, isFinal = true))
                        }
                    } else if (sessionActive.get() && continuousMode) {
                        mainHandler.postDelayed({ startListeningInternal() }, 300)
                    } else {
                        sessionActive.set(false)
                        _state.value = LiveClientState.DISCONNECTED
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        _liveCaption.value = partial
                        scope.launch {
                            _events.emit(LiveEvent.UserTranscript(partial, isFinal = false))
                        }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, effectiveLocale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, effectiveLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
            }

            _state.value = LiveClientState.CONNECTING
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "SpeechRecognizer start failed", e)
            failSession(e.localizedMessage ?: "Speech recognition failed to start.")
        }
    }

    private fun startAudioRecordFallback() {
        fallbackRecordJob?.cancel()
        fallbackRecordJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE_IN,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE_IN,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            } catch (_: SecurityException) {
                withContext(Dispatchers.Main) {
                    failSession("Microphone permission denied.", isPermissionError = true)
                }
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                withContext(Dispatchers.Main) {
                    failSession("Audio microphone hardware could not be initialized.")
                }
                return@launch
            }

            audioRecord = recorder
            isListeningActive.set(true)
            _state.value = LiveClientState.LISTENING
            _liveCaption.value = "Listening..."

            val pcmOut = ByteArrayOutputStream()
            val buffer = ShortArray(1024)
            var heardSpeech = false
            var lastVoiceMs = System.currentTimeMillis()
            val startedMs = lastVoiceMs

            try {
                recorder.startRecording()
                while (isActive && sessionActive.get() && isListeningActive.get()) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sum = 0.0
                        val byteBuf = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until read) {
                            val s = buffer[i]
                            byteBuf.putShort(s)
                            sum += s.toDouble() * s.toDouble()
                        }
                        pcmOut.write(byteBuf.array())
                        val rms = sqrt(sum / read)
                        val norm = (rms / 8000.0).toFloat().coerceIn(0f, 1f)
                        _amplitude.value = norm

                        val now = System.currentTimeMillis()
                        if (norm > 0.08f) {
                            heardSpeech = true
                            lastVoiceMs = now
                        }
                        if (heardSpeech && (now - lastVoiceMs) > 1600L) break
                        if (!heardSpeech && (now - startedMs) > 7000L) break
                        if ((now - startedMs) > 20_000L) break
                    } else {
                        delay(40)
                    }
                }
            } finally {
                isListeningActive.set(false)
                _amplitude.value = 0f
                try {
                    recorder.stop()
                    recorder.release()
                } catch (_: Exception) {}
                audioRecord = null
            }

            val pcmBytes = pcmOut.toByteArray()
            if (!sessionActive.get() || !heardSpeech || pcmBytes.size < 3200) {
                if (sessionActive.get()) {
                    sessionActive.set(false)
                    _state.value = LiveClientState.DISCONNECTED
                    _liveCaption.value = ""
                }
                return@launch
            }

            _state.value = LiveClientState.THINKING
            _liveCaption.value = "Transcribing audio..."
            try {
                val wavBytes = encodeWav(pcmBytes, SAMPLE_RATE_IN, 1, 16)
                val transcript = geminiBrain.transcribeAudioBytes(wavBytes, currentAppLanguage)
                if (transcript.isNotBlank()) {
                    _liveCaption.value = transcript
                    _events.emit(LiveEvent.UserTranscript(transcript, isFinal = true))
                } else {
                    sessionActive.set(false)
                    _state.value = LiveClientState.DISCONNECTED
                    _liveCaption.value = ""
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    failSession(e.localizedMessage ?: "Audio transcription failed.")
                }
            }
        }
    }

    private fun armWatchdog(timeoutMs: Long) {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            delay(timeoutMs)
            if (isListeningActive.get() || _state.value == LiveClientState.LISTENING || _state.value == LiveClientState.CONNECTING) {
                Log.w(TAG, "Microphone watchdog fired after ${timeoutMs}ms — resetting stuck session")
                stopListeningInternal()
                if (sessionActive.get()) {
                    sessionActive.set(false)
                    _state.value = LiveClientState.DISCONNECTED
                }
            }
        }
    }

    private fun stopListeningInternal() {
        isListeningActive.set(false)
        watchdogJob?.cancel()
        fallbackRecordJob?.cancel()
        mainHandler.post { stopListeningInternalSync() }
    }

    private fun stopListeningInternalSync() {
        destroyRecognizerSync()
        try {
            audioRecord?.stop()
            audioRecord?.release()
            audioRecord = null
        } catch (_: Exception) {}
    }

    private fun destroyRecognizerSync() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {}
        speechRecognizer = null
    }

    fun setThinkingState() {
        _state.value = LiveClientState.THINKING
    }

    fun setErrorState(message: String) {
        _lastError.value = message
        _state.value = LiveClientState.ERROR
    }

    fun setIdleState() {
        if (!isSpeakingActive.get() && !isListeningActive.get() && !_isGeminiLiveActive.value) {
            _state.value = LiveClientState.DISCONNECTED
        }
    }

    fun handleInterruption() {
        speakingPulseJob?.cancel()
        tts?.stop()
        isSpeakingActive.set(false)
        _amplitude.value = 0f
        scope.launch { _events.emit(LiveEvent.Interrupted) }
    }

    fun speakText(text: String, utteranceId: String = System.currentTimeMillis().toString()) {
        if (!isTtsReady || text.isBlank()) return

        val spokenText = cleanMarkdownForSpeech(text)
        if (spokenText.isBlank()) return

        handleInterruption()
        isSpeakingActive.set(true)
        _state.value = LiveClientState.SPEAKING

        val hasBengali = spokenText.any { it in '\u0980'..'\u09FF' }
        val targetLocale = if (hasBengali) {
            val bd = Locale("bn", "BD")
            if (tts?.isLanguageAvailable(bd) ?: -1 >= TextToSpeech.LANG_AVAILABLE) bd else Locale("bn", "IN")
        } else {
            when (currentSpeechLocale) {
                "en-IN" -> Locale("en", "IN")
                "en-GB" -> Locale.UK
                else -> Locale.US
            }
        }

        tts?.let { engine ->
            selectMasculineVoice(engine, targetLocale)
            engine.setSpeechRate(currentSpeechRate)
            engine.setPitch(currentPitch)
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            }
            engine.speak(spokenText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        }

        speakingPulseJob?.cancel()
        speakingPulseJob = scope.launch {
            val words = spokenText.split(Regex("\\s+"))
            for (word in words) {
                if (!isSpeakingActive.get()) break
                _amplitude.value = (0.35f + (word.length % 5) * 0.13f).coerceIn(0.25f, 0.95f)
                delay(140)
            }
            _amplitude.value = 0f
        }
    }

    private fun selectMasculineVoice(engine: TextToSpeech, locale: Locale) {
        try {
            engine.language = locale
            val voices = engine.voices ?: return
            val matchingLocale = voices.filter {
                it.locale.language.equals(locale.language, ignoreCase = true) && !it.isNetworkConnectionRequired
            }.ifEmpty {
                voices.filter { it.locale.language.equals(locale.language, ignoreCase = true) }
            }

            val maleHints = listOf("male", "-iom", "-tpd", "-sfb", "-bnc", "-iob", "-tpf", "m0")
            val femaleHints = listOf("female", "-tpc", "-sfg", "-iol", "-iog", "-x-sfg", "-x-tpc", "f0")

            val preferredMale: AndroidTtsVoice? = matchingLocale.firstOrNull { v ->
                val name = v.name.lowercase()
                maleHints.any { name.contains(it) } && femaleHints.none { name.contains(it) }
            } ?: matchingLocale.firstOrNull { v ->
                val name = v.name.lowercase()
                femaleHints.none { name.contains(it) }
            }

            if (preferredMale != null) {
                engine.voice = preferredMale
            }
        } catch (e: Exception) {
            Log.w(TAG, "Voice selection note: ${e.message}")
        }
    }

    fun stopAudioOutput() {
        speakingPulseJob?.cancel()
        isSpeakingActive.set(false)
        tts?.stop()
        _amplitude.value = 0f
    }

    fun release() {
        disconnect()
        mainHandler.post { destroyRecognizerSync() }
        try {
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {}
    }

    private fun cleanMarkdownForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " Here is the code snippet on screen. ")
            .replace(Regex("`([^`]+)`"), "$1")
            .replace(Regex("[*_#>~|]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun mapSpeechError(code: Int): String {
        return when (code) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone availability."
            SpeechRecognizer.ERROR_CLIENT -> "Speech recognizer client error."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
            SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timed out during speech recognition."
            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap the orb and try again."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Resetting..."
            SpeechRecognizer.ERROR_SERVER -> "Speech recognition server error."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
            else -> "Speech recognition error (code $code)."
        }
    }

    private fun encodeWav(pcmData: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val totalDataLen = pcmData.size + 36
        val out = ByteArrayOutputStream(pcmData.size + 44)
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(intToLittleEndian(totalDataLen))
        out.write("WAVE".toByteArray(Charsets.US_ASCII))
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        out.write(intToLittleEndian(16))
        out.write(shortToLittleEndian(1))
        out.write(shortToLittleEndian(channels.toShort()))
        out.write(intToLittleEndian(sampleRate))
        out.write(intToLittleEndian(byteRate))
        out.write(shortToLittleEndian((channels * bitsPerSample / 8).toShort()))
        out.write(shortToLittleEndian(bitsPerSample.toShort()))
        out.write("data".toByteArray(Charsets.US_ASCII))
        out.write(intToLittleEndian(pcmData.size))
        out.write(pcmData)
        return out.toByteArray()
    }

    private fun intToLittleEndian(value: Int): ByteArray {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()
    }

    private fun shortToLittleEndian(value: Short): ByteArray {
        return ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value).array()
    }
}

package com.example.ai

import android.util.Log
import com.example.audio.AudioStreamer
import com.example.audio.SoundEffectsPlayer
import com.example.data.MunaSettings
import com.example.tools.MunaToolExecutor
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ContextWindowCompressionConfig
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineData
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.LiveServerGoAway
import com.google.firebase.ai.type.LiveServerSetupComplete
import com.google.firebase.ai.type.LiveServerToolCall
import com.google.firebase.ai.type.LiveServerToolCallCancellation
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.LiveSessionResumptionUpdate
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.RealtimeInputConfig
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SessionResumptionConfig
import com.google.firebase.ai.type.SlidingWindow
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.realtimeInputConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "MunaLiveSession"

enum class MunaAppState(val displayLabel: String) {
    DISCONNECTED("Disconnected"),
    IDLE("Idle"),
    CONNECTING("Connecting"),
    LISTENING("Listening"),
    THINKING("Thinking"),
    SPEAKING("Speaking")
}

enum class MunaAvatarMood {
    NEUTRAL,
    HAPPY
}

@OptIn(PublicPreviewAPI::class)
class MunaLiveSessionManager(
    private val audioStreamer: AudioStreamer,
    private val soundEffects: SoundEffectsPlayer,
    private val toolExecutor: MunaToolExecutor,
    private val getSettings: () -> MunaSettings,
    private val isNetworkAvailable: () -> Boolean,
    private val onToolActivity: (String?) -> Unit,
    private val onError: (String?) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionMutex = Mutex()

    private val _appState = MutableStateFlow(MunaAppState.DISCONNECTED)
    val appState: StateFlow<MunaAppState> = _appState.asStateFlow()

    private val _avatarMood = MutableStateFlow(MunaAvatarMood.NEUTRAL)
    val avatarMood: StateFlow<MunaAvatarMood> = _avatarMood.asStateFlow()

    private val _isSessionConnected = MutableStateFlow(false)
    val isSessionConnected: StateFlow<Boolean> = _isSessionConnected.asStateFlow()

    private var liveSession: LiveSession? = null
    private var receiveJob: Job? = null
    private var reconnectJob: Job? = null
    private var moodResetJob: Job? = null
    private var activeSessionHandle: String? = null
    private var isPoweredOn = false
    private var hasGreetedThisActivation = false

    private val activeToolJobs = ConcurrentHashMap<String, Job>()

    suspend fun startSession(greetOnStart: Boolean = true) {
        sessionMutex.withLock {
            if (isPoweredOn && liveSession != null && !(liveSession?.isClosed() ?: true)) {
                return
            }
            isPoweredOn = true
            if (greetOnStart) {
                hasGreetedThisActivation = false
            }
            connectInternal(isReconnect = false)
        }
    }

    suspend fun stopSession() {
        sessionMutex.withLock {
            isPoweredOn = false
            hasGreetedThisActivation = false
            activeSessionHandle = null
            reconnectJob?.cancel()
            reconnectJob = null
            disconnectInternal()
            soundEffects.playDisconnectCue(getSettings().soundEffectsEnabled)
            _appState.value = MunaAppState.DISCONNECTED
            _avatarMood.value = MunaAvatarMood.NEUTRAL
            onToolActivity(null)
        }
    }

    fun shutdownAsync() {
        scope.launch {
            stopSession()
        }
    }

    suspend fun reconnectWithUpdatedSettings() {
        sessionMutex.withLock {
            if (!isPoweredOn) return
            activeSessionHandle = null
            connectInternal(isReconnect = true)
        }
    }

    fun toggleMicrophoneListening() {
        if (!isPoweredOn) return
        val currentlyMuted = audioStreamer.isMicMuted.value
        val newMuted = !currentlyMuted

        if (!newMuted && _appState.value == MunaAppState.SPEAKING) {
            audioStreamer.clearPlaybackBuffer()
        }

        audioStreamer.setMicMuted(newMuted)
        if (newMuted) {
            _appState.value = MunaAppState.IDLE
        } else {
            soundEffects.playListeningCue(getSettings().soundEffectsEnabled)
            _appState.value = if (audioStreamer.isPlayingAudio.value) {
                MunaAppState.SPEAKING
            } else {
                MunaAppState.LISTENING
            }
        }
    }

    fun interruptPlayback() {
        audioStreamer.clearPlaybackBuffer()
        if (isPoweredOn && !audioStreamer.isMicMuted.value) {
            _appState.value = MunaAppState.LISTENING
        }
    }

    fun onAppBackgrounded() {
        if (isPoweredOn && _appState.value == MunaAppState.LISTENING) {
            audioStreamer.setMicMuted(true)
            _appState.value = MunaAppState.IDLE
        }
    }

    private suspend fun connectInternal(isReconnect: Boolean) {
        disconnectInternal()
        onError(null)
        onToolActivity(null)

        if (!isNetworkAvailable()) {
            _appState.value = MunaAppState.DISCONNECTED
            onError("No internet connection. Please connect to Wi-Fi or mobile data to talk with Muna.")
            scheduleReconnectIfNeeded()
            return
        }

        _appState.value = MunaAppState.CONNECTING
        val settings = getSettings()

        try {
            val liveModel = Firebase.ai(backend = GenerativeBackend.googleAI()).liveModel(
                modelName = MunaPersona.LIVE_MODEL_NAME,
                generationConfig = liveGenerationConfig {
                    responseModality = ResponseModality.AUDIO
                    speechConfig = SpeechConfig(voice = Voice(settings.voiceName))
                    contextWindowCompression = ContextWindowCompressionConfig(
                        triggerTokens = 32_000,
                        slidingWindow = SlidingWindow(targetTokens = 16_000)
                    )
                    realtimeInputConfig = realtimeInputConfig {
                        activityHandling = RealtimeInputConfig.ActivityHandling.INTERRUPT
                    }
                },
                tools = toolExecutor.tools,
                systemInstruction = MunaPersona.buildSystemInstruction(settings.languagePreference)
            )

            val resumption = activeSessionHandle?.let { SessionResumptionConfig(handle = it) }
                ?: SessionResumptionConfig()

            val session = liveModel.connect(sessionResumption = resumption)
            liveSession = session
            _isSessionConnected.value = true

            audioStreamer.setMicMuted(false)
            audioStreamer.startAudioPipeline(
                onAudioChunk = { pcmBytes ->
                    val current = liveSession
                    if (current != null && !current.isClosed()) {
                        try {
                            current.sendAudioRealtime(
                                InlineData(
                                    data = pcmBytes,
                                    mimeType = "audio/pcm;rate=16000"
                                )
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed sending audio chunk", e)
                        }
                    }
                },
                onCaptureError = { err ->
                    onError("Microphone error: ${err.localizedMessage ?: "Audio capture stopped"}")
                    scope.launch {
                        stopSession()
                    }
                }
            )

            startReceiveLoop(session)
            soundEffects.playConnectChime(settings.soundEffectsEnabled)
            _appState.value = MunaAppState.LISTENING

            if (!isReconnect && !hasGreetedThisActivation) {
                hasGreetedThisActivation = true
                triggerHappyMood(4200L)
                scope.launch {
                    delay(250L)
                    if (!session.isClosed()) {
                        try {
                            session.send(
                                content("user") {
                                    text("The user just activated you. Greet them warmly as Muna in 1 or 2 natural, lively sentences and ask how you can help.")
                                },
                                turnComplete = true
                            )
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to send initial greeting trigger", e)
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to connect to Gemini Live API", e)
            _isSessionConnected.value = false
            _appState.value = MunaAppState.DISCONNECTED
            audioStreamer.stopAudioPipeline()
            val msg = formatConnectionError(e)
            onError(msg)
            if (isPoweredOn && settings.autoReconnectEnabled) {
                scheduleReconnectIfNeeded()
            }
        }
    }

    private fun startReceiveLoop(session: LiveSession) {
        receiveJob?.cancel()
        receiveJob = scope.launch {
            try {
                session.receive().collect { message ->
                    when (message) {
                        is LiveServerSetupComplete -> {
                            Log.d(TAG, "Live session setup complete")
                        }

                        is LiveServerContent -> {
                            if (message.interrupted) {
                                Log.d(TAG, "Barge-in interruption detected — clearing playback buffer")
                                audioStreamer.clearPlaybackBuffer()
                                onToolActivity(null)
                                _appState.value = if (audioStreamer.isMicMuted.value) {
                                    MunaAppState.IDLE
                                } else {
                                    MunaAppState.LISTENING
                                }
                                return@collect
                            }

                            val parts = message.content?.parts.orEmpty()
                            var receivedAudio = false
                            for (part in parts) {
                                if (part is InlineDataPart && part.mimeType.startsWith("audio/pcm")) {
                                    receivedAudio = true
                                    _appState.value = MunaAppState.SPEAKING
                                    audioStreamer.enqueuePlayback(part.inlineData)
                                }
                            }

                            if (message.turnComplete && !receivedAudio) {
                                launch {
                                    delay(350L)
                                    if (!audioStreamer.isPlayingAudio.value && isPoweredOn) {
                                        _appState.value = if (audioStreamer.isMicMuted.value) {
                                            MunaAppState.IDLE
                                        } else {
                                            MunaAppState.LISTENING
                                        }
                                    }
                                }
                            } else if (message.turnComplete) {
                                launch {
                                    while (audioStreamer.isPlayingAudio.value && isActive) {
                                        delay(100L)
                                    }
                                    if (isPoweredOn && _appState.value == MunaAppState.SPEAKING) {
                                        _appState.value = if (audioStreamer.isMicMuted.value) {
                                            MunaAppState.IDLE
                                        } else {
                                            MunaAppState.LISTENING
                                        }
                                    }
                                }
                            }
                        }

                        is LiveServerToolCall -> {
                            handleToolCalls(session, message.functionCalls)
                        }

                        is LiveServerToolCallCancellation -> {
                            message.functionIds.forEach { id ->
                                activeToolJobs.remove(id)?.cancel()
                            }
                            onToolActivity(null)
                        }

                        is LiveSessionResumptionUpdate -> {
                            if (message.resumable == true && !message.newHandle.isNullOrBlank()) {
                                activeSessionHandle = message.newHandle
                            }
                        }

                        is LiveServerGoAway -> {
                            Log.w(TAG, "Server going away soon (${message.timeLeft}); scheduling seamless resume")
                            if (isPoweredOn && getSettings().autoReconnectEnabled) {
                                scheduleReconnectIfNeeded(delayMs = 500L)
                            }
                        }
                    }
                }

                if (isPoweredOn) {
                    _isSessionConnected.value = false
                    _appState.value = MunaAppState.DISCONNECTED
                    if (getSettings().autoReconnectEnabled) {
                        scheduleReconnectIfNeeded()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Receive stream error", e)
                _isSessionConnected.value = false
                audioStreamer.clearPlaybackBuffer()
                if (isPoweredOn) {
                    _appState.value = MunaAppState.DISCONNECTED
                    onError(formatConnectionError(e))
                    if (getSettings().autoReconnectEnabled) {
                        scheduleReconnectIfNeeded()
                    }
                }
            }
        }
    }

    private fun handleToolCalls(session: LiveSession, calls: List<FunctionCallPart>) {
        if (calls.isEmpty()) return
        _appState.value = MunaAppState.THINKING
        soundEffects.playToolCue(getSettings().soundEffectsEnabled)

        scope.launch {
            val responses: List<FunctionResponsePart> = calls.map { call ->
                val callKey = call.id ?: "${call.name}_${System.nanoTime()}"
                val deferred = async {
                    toolExecutor.execute(call)
                }
                activeToolJobs[callKey] = deferred
                try {
                    deferred.await()
                } finally {
                    activeToolJobs.remove(callKey)
                }
            }.also {
                onToolActivity(null)
            }

            if (!session.isClosed()) {
                try {
                    session.sendFunctionResponse(responses)
                    triggerHappyMood(2600L)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed sending function response", e)
                }
            }
        }
    }

    private fun triggerHappyMood(durationMs: Long) {
        moodResetJob?.cancel()
        _avatarMood.value = MunaAvatarMood.HAPPY
        moodResetJob = scope.launch {
            delay(durationMs)
            _avatarMood.value = MunaAvatarMood.NEUTRAL
        }
    }

    private fun scheduleReconnectIfNeeded(delayMs: Long = 2200L) {
        if (!isPoweredOn || !getSettings().autoReconnectEnabled) return
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            delay(delayMs)
            if (isPoweredOn && getSettings().autoReconnectEnabled) {
                sessionMutex.withLock {
                    if (isPoweredOn) {
                        connectInternal(isReconnect = true)
                    }
                }
            }
        }
    }

    private suspend fun disconnectInternal() {
        receiveJob?.cancel()
        receiveJob = null
        activeToolJobs.values.forEach { it.cancel() }
        activeToolJobs.clear()

        val oldSession = liveSession
        liveSession = null
        _isSessionConnected.value = false

        audioStreamer.stopAudioPipeline()

        if (oldSession != null) {
            try {
                oldSession.stopReceiving()
                oldSession.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun formatConnectionError(e: Exception): String {
        val raw = e.localizedMessage.orEmpty()
        return when {
            raw.contains("403", ignoreCase = true) || raw.contains("App Check", ignoreCase = true) ->
                "App Check attestation failed (HTTP 403). Please verify Firebase setup and network."
            raw.contains("429", ignoreCase = true) || raw.contains("quota", ignoreCase = true) ->
                "Rate limit reached. Please wait a moment and tap the microphone to retry."
            !isNetworkAvailable() ->
                "Internet connection lost. Waiting to reconnect…"
            else ->
                raw.ifBlank { "Unable to connect to Muna Live voice service." }
        }
    }
}

package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.MunaAppState
import com.example.ai.MunaAvatarMood
import com.example.ai.MunaLiveSessionManager
import com.example.audio.AudioStreamer
import com.example.audio.AudioUtils
import com.example.audio.SoundEffectsPlayer
import com.example.data.LanguagePreference
import com.example.data.MunaSettings
import com.example.data.SettingsRepository
import com.example.system.ConnectivityObserver
import com.example.system.NetworkStatus
import com.example.tools.MunaToolExecutor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MunaUiState(
    val appState: MunaAppState = MunaAppState.DISCONNECTED,
    val avatarMood: MunaAvatarMood = MunaAvatarMood.NEUTRAL,
    val isPoweredOn: Boolean = false,
    val isMicMuted: Boolean = false,
    val isApiConnected: Boolean = false,
    val micPermissionGranted: Boolean = false,
    val inputLevel: Float = 0f,
    val outputLevel: Float = 0f,
    val waveformBands: FloatArray = FloatArray(AudioUtils.BAND_COUNT),
    val settings: MunaSettings = MunaSettings(),
    val networkStatus: NetworkStatus = NetworkStatus(isConnected = true, transportLabel = "Checking…"),
    val toolActivityLabel: String? = null,
    val errorMessage: String? = null
)

class MunaViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsRepository = SettingsRepository(appContext)
    private val connectivityObserver = ConnectivityObserver(appContext)
    private val audioStreamer = AudioStreamer(appContext)
    private val soundEffects = SoundEffectsPlayer()

    private val _settings = MutableStateFlow(MunaSettings())
    private val _micPermissionGranted = MutableStateFlow(checkMicPermission())
    private val _toolActivity = MutableStateFlow<String?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _isPoweredOn = MutableStateFlow(false)

    private val toolExecutor = MunaToolExecutor(
        context = appContext,
        isMediaControlAllowed = { _settings.value.mediaControlAllowed },
        onToolActivity = { label -> _toolActivity.value = label }
    )

    private val liveSessionManager = MunaLiveSessionManager(
        audioStreamer = audioStreamer,
        soundEffects = soundEffects,
        toolExecutor = toolExecutor,
        getSettings = { _settings.value },
        isNetworkAvailable = { connectivityObserver.status.value.isConnected },
        onToolActivity = { label -> _toolActivity.value = label },
        onError = { msg -> _errorMessage.value = msg }
    )

    val uiState: StateFlow<MunaUiState> = combine(
        liveSessionManager.appState,
        liveSessionManager.avatarMood,
        _isPoweredOn,
        audioStreamer.isMicMuted,
        liveSessionManager.isSessionConnected,
        _micPermissionGranted,
        audioStreamer.inputLevel,
        audioStreamer.outputLevel,
        audioStreamer.waveformBands,
        _settings,
        connectivityObserver.status,
        _toolActivity,
        _errorMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        MunaUiState(
            appState = values[0] as MunaAppState,
            avatarMood = values[1] as MunaAvatarMood,
            isPoweredOn = values[2] as Boolean,
            isMicMuted = values[3] as Boolean,
            isApiConnected = values[4] as Boolean,
            micPermissionGranted = values[5] as Boolean,
            inputLevel = values[6] as Float,
            outputLevel = values[7] as Float,
            waveformBands = values[8] as FloatArray,
            settings = values[9] as MunaSettings,
            networkStatus = values[10] as NetworkStatus,
            toolActivityLabel = values[11] as String?,
            errorMessage = values[12] as String?
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MunaUiState(micPermissionGranted = checkMicPermission())
    )

    init {
        connectivityObserver.start()

        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { newSettings ->
                val prev = _settings.value
                _settings.value = newSettings
                val sessionSensitiveChanged =
                    prev.voiceName != newSettings.voiceName ||
                        prev.languagePreference != newSettings.languagePreference
                if (sessionSensitiveChanged && _isPoweredOn.value) {
                    liveSessionManager.reconnectWithUpdatedSettings()
                }
            }
        }

        viewModelScope.launch {
            var wasOffline = false
            connectivityObserver.status.collect { net ->
                if (!net.isConnected) {
                    wasOffline = true
                } else if (wasOffline) {
                    wasOffline = false
                    if (_isPoweredOn.value && _settings.value.autoReconnectEnabled &&
                        liveSessionManager.appState.value == MunaAppState.DISCONNECTED
                    ) {
                        liveSessionManager.startSession(greetOnStart = false)
                    }
                }
            }
        }
    }

    fun refreshMicPermission() {
        _micPermissionGranted.value = checkMicPermission()
        if (_micPermissionGranted.value && _errorMessage.value?.contains("microphone", ignoreCase = true) == true) {
            _errorMessage.value = null
        }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _micPermissionGranted.value = granted
        if (granted) {
            _errorMessage.value = null
            powerOnAndListen()
        } else {
            _isPoweredOn.value = false
            _errorMessage.value = "Microphone permission is required for real-time voice conversations with Muna."
        }
    }

    fun onPowerToggle(requestPermission: () -> Unit) {
        if (_isPoweredOn.value) {
            powerOff()
        } else {
            if (!checkMicPermission()) {
                requestPermission()
            } else {
                powerOnAndListen()
            }
        }
    }

    fun onMicButtonTapped(requestPermission: () -> Unit) {
        if (!checkMicPermission()) {
            requestPermission()
            return
        }
        if (!_isPoweredOn.value) {
            powerOnAndListen()
            return
        }
        val state = liveSessionManager.appState.value
        if (state == MunaAppState.DISCONNECTED) {
            viewModelScope.launch {
                liveSessionManager.startSession(greetOnStart = false)
            }
        } else if (state == MunaAppState.SPEAKING) {
            liveSessionManager.interruptPlayback()
        } else {
            liveSessionManager.toggleMicrophoneListening()
        }
    }

    fun dismissError() {
        _errorMessage.value = null
    }

    fun onAppBackgrounded() {
        liveSessionManager.onAppBackgrounded()
    }

    fun updateVoice(voiceId: String) {
        viewModelScope.launch { settingsRepository.setVoiceName(voiceId) }
    }

    fun updateLanguage(pref: LanguagePreference) {
        viewModelScope.launch { settingsRepository.setLanguagePreference(pref) }
    }

    fun updateSoundEffects(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSoundEffectsEnabled(enabled) }
    }

    fun updateAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoReconnectEnabled(enabled) }
    }

    fun updateAnimations(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAnimationsEnabled(enabled) }
    }

    fun updateMediaControlAllowed(allowed: Boolean) {
        viewModelScope.launch { settingsRepository.setMediaControlAllowed(allowed) }
    }

    fun updateCustomAvatarUri(uri: String?) {
        viewModelScope.launch { settingsRepository.setCustomAvatarUri(uri) }
    }

    private fun powerOnAndListen() {
        _isPoweredOn.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            liveSessionManager.startSession(greetOnStart = true)
        }
    }

    private fun powerOff() {
        _isPoweredOn.value = false
        viewModelScope.launch {
            liveSessionManager.stopSession()
        }
    }

    private fun checkMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onCleared() {
        super.onCleared()
        connectivityObserver.stop()
        liveSessionManager.shutdownAsync()
    }
}

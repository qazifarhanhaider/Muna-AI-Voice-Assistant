package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "AudioStreamer"

class AudioStreamer(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionMutex = Mutex()

    private val _inputLevel = MutableStateFlow(0f)
    val inputLevel: StateFlow<Float> = _inputLevel.asStateFlow()

    private val _outputLevel = MutableStateFlow(0f)
    val outputLevel: StateFlow<Float> = _outputLevel.asStateFlow()

    private val _waveformBands = MutableStateFlow(FloatArray(AudioUtils.BAND_COUNT))
    val waveformBands: StateFlow<FloatArray> = _waveformBands.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _isPlayingAudio = MutableStateFlow(false)
    val isPlayingAudio: StateFlow<Boolean> = _isPlayingAudio.asStateFlow()

    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioTrack: AudioTrack? = null
    private var focusRequest: AudioFocusRequest? = null

    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var playbackChannel = Channel<ByteArray>(Channel.UNLIMITED)

    private val isCapturing = AtomicBoolean(false)
    private val lastPlaybackChunkMs = AtomicLong(0L)

    @SuppressLint("MissingPermission")
    suspend fun startAudioPipeline(
        onAudioChunk: suspend (ByteArray) -> Unit,
        onCaptureError: (Throwable) -> Unit
    ) {
        sessionMutex.withLock {
            stopAudioPipelineInternal()
            requestFocus()
            startPlaybackLocked()
            startCaptureLocked(onAudioChunk, onCaptureError)
        }
    }

    fun setMicMuted(muted: Boolean) {
        _isMicMuted.value = muted
        if (muted) {
            _inputLevel.value = 0f
            if (!_isPlayingAudio.value) {
                _waveformBands.value = FloatArray(AudioUtils.BAND_COUNT)
            }
        }
    }

    fun enqueuePlayback(pcm24kBytes: ByteArray) {
        if (pcm24kBytes.isEmpty()) return
        lastPlaybackChunkMs.set(System.currentTimeMillis())
        _isPlayingAudio.value = true
        playbackChannel.trySend(pcm24kBytes)
    }

    fun clearPlaybackBuffer() {
        while (true) {
            val result = playbackChannel.tryReceive()
            if (result.isFailure) break
        }
        try {
            audioTrack?.let { track ->
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.pause()
                    track.flush()
                    track.play()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error flushing AudioTrack during barge-in", e)
        }
        _outputLevel.value = 0f
        _isPlayingAudio.value = false
        if (_isMicMuted.value) {
            _waveformBands.value = FloatArray(AudioUtils.BAND_COUNT)
        }
    }

    suspend fun stopAudioPipeline() {
        sessionMutex.withLock {
            stopAudioPipelineInternal()
        }
    }

    private suspend fun stopAudioPipelineInternal() {
        isCapturing.set(false)
        captureJob?.cancelAndJoin()
        captureJob = null

        playbackChannel.close()
        playbackJob?.cancelAndJoin()
        playbackJob = null
        playbackChannel = Channel(Channel.UNLIMITED)

        releaseAudioRecord()
        releaseAudioTrack()
        abandonFocus()

        _inputLevel.value = 0f
        _outputLevel.value = 0f
        _isPlayingAudio.value = false
        _waveformBands.value = FloatArray(AudioUtils.BAND_COUNT)
    }

    @SuppressLint("MissingPermission")
    private fun startCaptureLocked(
        onAudioChunk: suspend (ByteArray) -> Unit,
        onCaptureError: (Throwable) -> Unit
    ) {
        val sampleRate = AudioUtils.INPUT_SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)
        val bufferSize = (minBuf * 2).coerceAtLeast(6400)

        val record = createAudioRecord(sampleRate, bufferSize)
        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            record?.release()
            onCaptureError(IllegalStateException("Unable to initialize Android microphone AudioRecord."))
            return
        }

        audioRecord = record
        attachAudioEffects(record.audioSessionId)

        try {
            record.startRecording()
        } catch (e: Exception) {
            releaseAudioRecord()
            onCaptureError(e)
            return
        }

        isCapturing.set(true)
        val chunkSizeBytes = 1600
        captureJob = scope.launch {
            val readBuffer = ByteArray(chunkSizeBytes)
            try {
                while (isActive && isCapturing.get()) {
                    val bytesRead = record.read(readBuffer, 0, readBuffer.size)
                    if (bytesRead > 0) {
                        if (!_isMicMuted.value) {
                            val rms = AudioUtils.computePcm16Rms(readBuffer, bytesRead)
                            _inputLevel.value = rms
                            if (!_isPlayingAudio.value) {
                                _waveformBands.value = AudioUtils.computeSpectrumBands(readBuffer, bytesRead)
                            }
                            onAudioChunk(readBuffer.copyOf(bytesRead))
                        } else {
                            _inputLevel.value = 0f
                        }
                    } else if (bytesRead < 0) {
                        Log.w(TAG, "AudioRecord read returned error code: $bytesRead")
                        delay(20L)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Microphone capture loop error", e)
                onCaptureError(e)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(sampleRate: Int, bufferSize: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            try {
                val candidate = AudioRecord(
                    source,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    return candidate
                }
                candidate.release()
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord failed for source=$source", e)
            }
        }
        return null
    }

    private fun attachAudioEffects(audioSessionId: Int) {
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(audioSessionId)?.apply {
                    enabled = true
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "AcousticEchoCanceler unavailable", e)
        }
        try {
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(audioSessionId)?.apply {
                    enabled = true
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "NoiseSuppressor unavailable", e)
        }
    }

    private fun startPlaybackLocked() {
        val sampleRate = AudioUtils.OUTPUT_SAMPLE_RATE
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf * 3)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            Log.e(TAG, "Failed to initialize 24kHz AudioTrack")
            return
        }

        track.play()
        audioTrack = track

        playbackJob = scope.launch {
            val idleMonitor = launch {
                while (isActive) {
                    delay(120L)
                    if (_isPlayingAudio.value) {
                        val elapsed = System.currentTimeMillis() - lastPlaybackChunkMs.get()
                        if (elapsed > 320L && playbackChannel.isEmpty) {
                            _outputLevel.value = 0f
                            _isPlayingAudio.value = false
                            if (_isMicMuted.value) {
                                _waveformBands.value = FloatArray(AudioUtils.BAND_COUNT)
                            }
                        }
                    }
                }
            }

            try {
                for (chunk in playbackChannel) {
                    if (!isActive) break
                    lastPlaybackChunkMs.set(System.currentTimeMillis())
                    _isPlayingAudio.value = true
                    _outputLevel.value = AudioUtils.computePcm16Rms(chunk)
                    _waveformBands.value = AudioUtils.computeSpectrumBands(chunk)

                    var offset = 0
                    while (offset < chunk.size && isActive) {
                        val written = track.write(chunk, offset, chunk.size - offset)
                        if (written > 0) {
                            offset += written
                        } else {
                            break
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AudioTrack playback error", e)
            } finally {
                idleMonitor.cancel()
            }
        }
    }

    private fun releaseAudioRecord() {
        try {
            echoCanceler?.release()
        } catch (_: Exception) {
        } finally {
            echoCanceler = null
        }
        try {
            noiseSuppressor?.release()
        } catch (_: Exception) {
        } finally {
            noiseSuppressor = null
        }
        try {
            audioRecord?.let { rec ->
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
                rec.release()
            }
        } catch (_: Exception) {
        } finally {
            audioRecord = null
        }
    }

    private fun releaseAudioTrack() {
        try {
            audioTrack?.let { track ->
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.pause()
                    track.flush()
                    track.stop()
                }
                track.release()
            }
        } catch (_: Exception) {
        } finally {
            audioTrack = null
        }
    }

    private fun requestFocus() {
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setOnAudioFocusChangeListener { focusChange ->
                        if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
                            focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                        ) {
                            clearPlaybackBuffer()
                        }
                    }
                    .build()
                focusRequest = req
                audioManager.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to request audio focus", e)
        }
    }

    private fun abandonFocus() {
        try {
            audioManager.mode = AudioManager.MODE_NORMAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        } catch (_: Exception) {
        }
    }
}

package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import kotlin.math.sqrt

enum class VoiceConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED_AGORA,
    CONNECTED_LOCAL_AUDIO,
    ERROR
}

data class AudioEngineState(
    val connectionState: VoiceConnectionState = VoiceConnectionState.DISCONNECTED,
    val isAgoraConfigured: Boolean = false,
    val isSpeakerphoneOn: Boolean = true,
    val isMuted: Boolean = true,
    val localMicLevel: Float = 0f,
    val isSpeaking: Boolean = false,
    val remoteUsersCount: Int = 0,
    val activeRemoteSpeakers: Set<Int> = emptySet(),
    val statusDetail: String = ""
)

class VoiceAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient by lazy { OkHttpClient() }

    private var rtcEngine: RtcEngine? = null
    private var localMonitorJob: Job? = null
    private var currentChannelId: String? = null
    private var currentIsBroadcaster: Boolean = false
    private val remoteUids = mutableSetOf<Int>()

    private val configuredAppId: String?
        get() = BuildConfig.AGORA_APP_ID
            .trim()
            .takeIf { it.length == 32 && it.all { c -> c.isLetterOrDigit() } && !it.startsWith("YOUR_") }

    private val _state = MutableStateFlow(
        AudioEngineState(isAgoraConfigured = configuredAppId != null)
    )
    val state: StateFlow<AudioEngineState> = _state.asStateFlow()

    private val rtcEventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
            Log.i(TAG, "Agora joined channel=$channel uid=$uid elapsed=${elapsed}ms")
            _state.value = _state.value.copy(
                connectionState = VoiceConnectionState.CONNECTED_AGORA,
                isAgoraConfigured = true,
                statusDetail = "Agora RTC Live"
            )
        }

        override fun onUserJoined(uid: Int, elapsed: Int) {
            remoteUids.add(uid)
            _state.value = _state.value.copy(remoteUsersCount = remoteUids.size)
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            remoteUids.remove(uid)
            _state.value = _state.value.copy(
                remoteUsersCount = remoteUids.size,
                activeRemoteSpeakers = _state.value.activeRemoteSpeakers - uid
            )
        }

        override fun onConnectionStateChanged(state: Int, reason: Int) {
            val status = when (state) {
                Constants.CONNECTION_STATE_CONNECTING -> "Agora Connecting..."
                Constants.CONNECTION_STATE_CONNECTED -> "Agora RTC Live"
                Constants.CONNECTION_STATE_RECONNECTING -> "Agora Reconnecting..."
                Constants.CONNECTION_STATE_FAILED -> "Agora Connection Failed ($reason)"
                else -> _state.value.statusDetail
            }
            val connState = when (state) {
                Constants.CONNECTION_STATE_CONNECTED -> VoiceConnectionState.CONNECTED_AGORA
                Constants.CONNECTION_STATE_CONNECTING,
                Constants.CONNECTION_STATE_RECONNECTING -> VoiceConnectionState.CONNECTING
                Constants.CONNECTION_STATE_FAILED -> VoiceConnectionState.ERROR
                else -> _state.value.connectionState
            }
            _state.value = _state.value.copy(
                connectionState = connState,
                statusDetail = status
            )
        }

        override fun onTokenPrivilegeWillExpire(token: String?) {
            val channel = currentChannelId ?: return
            scope.launch {
                val refreshed = fetchAgoraTokenIfConfigured(channel)
                if (!refreshed.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        rtcEngine?.renewToken(refreshed)
                    }
                }
            }
        }

        override fun onAudioVolumeIndication(speakers: Array<out AudioVolumeInfo>?, totalVolume: Int) {
            if (speakers == null) return
            val remoteSpeaking = mutableSetOf<Int>()
            var localLevel = _state.value.localMicLevel
            for (info in speakers) {
                if (info.uid == 0) {
                    localLevel = (info.volume / 255f).coerceIn(0f, 1f)
                } else if (info.volume > 15) {
                    remoteSpeaking.add(info.uid)
                }
            }
            _state.value = _state.value.copy(
                localMicLevel = localLevel,
                isSpeaking = !_state.value.isMuted && localLevel > 0.08f,
                activeRemoteSpeakers = remoteSpeaking
            )
        }

        override fun onError(err: Int) {
            Log.w(TAG, "Agora RTC error code=$err")
            _state.value = _state.value.copy(
                statusDetail = "Agora Notice ($err)"
            )
        }
    }

    suspend fun joinRoom(
        roomId: String,
        isBroadcaster: Boolean,
        hasMicPermission: Boolean
    ) {
        if (currentChannelId == roomId && _state.value.connectionState != VoiceConnectionState.DISCONNECTED) {
            updateRole(isBroadcaster, hasMicPermission)
            return
        }
        leaveRoom()
        currentChannelId = roomId
        currentIsBroadcaster = isBroadcaster
        val appId = configuredAppId
        _state.value = _state.value.copy(
            connectionState = VoiceConnectionState.CONNECTING,
            isAgoraConfigured = appId != null,
            isMuted = !isBroadcaster || !hasMicPermission,
            statusDetail = if (appId != null) "Connecting Agora RTC..." else "Connecting audio..."
        )

        if (appId != null) {
            applySpeakerphone(_state.value.isSpeakerphoneOn)
            try {
                val token = fetchAgoraTokenIfConfigured(roomId)
                    ?: throw IllegalStateException("Agora token unavailable. Check token server URL and Firebase sign-in.")
                withContext(Dispatchers.Main) {
                    val config = RtcEngineConfig().apply {
                        mContext = appContext
                        mAppId = appId
                        mAreaCode = RtcEngineConfig.AreaCode.AREA_CODE_GLOB
                        mEventHandler = rtcEventHandler
                    }
                    val engine = RtcEngine.create(config)
                    rtcEngine = engine
                    engine.enableAudio()
                    engine.setChannelProfile(Constants.CHANNEL_PROFILE_LIVE_BROADCASTING)
                    engine.setAudioProfile(Constants.AUDIO_PROFILE_MUSIC_HIGH_QUALITY)
                    engine.setAudioScenario(Constants.AUDIO_SCENARIO_CHATROOM)
                    engine.setClientRole(
                        if (isBroadcaster) Constants.CLIENT_ROLE_BROADCASTER
                        else Constants.CLIENT_ROLE_AUDIENCE
                    )
                    engine.enableAudioVolumeIndication(250, 3, true)
                    engine.setEnableSpeakerphone(_state.value.isSpeakerphoneOn)
                    val options = ChannelMediaOptions().apply {
                        autoSubscribeAudio = true
                        publishMicrophoneTrack = isBroadcaster && hasMicPermission
                        clientRoleType = if (isBroadcaster) {
                            Constants.CLIENT_ROLE_BROADCASTER
                        } else {
                            Constants.CLIENT_ROLE_AUDIENCE
                        }
                    }
                    val joinCode = engine.joinChannel(token, roomId, 0, options)
                    if (joinCode != 0) {
                        Log.e(TAG, "Agora joinChannel failed with code=$joinCode")
                        _state.value = _state.value.copy(
                            connectionState = VoiceConnectionState.ERROR,
                            statusDetail = "Agora join failed ($joinCode)"
                        )
                        RtcEngine.destroy()
                        rtcEngine = null
                    } else {
                        engine.muteLocalAudioStream(!isBroadcaster || !hasMicPermission)
                    }
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Agora join failed", e)
                _state.value = _state.value.copy(
                    connectionState = VoiceConnectionState.ERROR,
                    statusDetail = e.message ?: "Unable to connect to Agora"
                )
            }
        } else {
            startLocalMicMonitor(isBroadcaster && hasMicPermission)
        }
    }

    private suspend fun fetchAgoraTokenIfConfigured(channelId: String): String? {
        val baseUrl = BuildConfig.AGORA_TOKEN_SERVER_URL.trim().trimEnd('/')
        if (baseUrl.isBlank() || baseUrl.startsWith("YOUR_") || !baseUrl.startsWith("http")) {
            return null
        }
        return withContext(Dispatchers.IO) {
            try {
                val idToken = try {
                    Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                } catch (_: Exception) {
                    null
                }
                val builder = Request.Builder()
                    .url("$baseUrl/api/agora/token?channel=$channelId")
                    .get()
                if (!idToken.isNullOrBlank()) {
                    builder.header("Authorization", "Bearer $idToken")
                }
                httpClient.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        Log.w(TAG, "Token server responded HTTP ${resp.code}")
                        return@withContext null
                    }
                    val body = resp.body?.string().orEmpty()
                    JSONObject(body).optString("token").takeIf { it.isNotBlank() }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Token server request failed", e)
                null
            }
        }
    }

    fun updateRole(isBroadcaster: Boolean, hasMicPermission: Boolean) {
        val roleChangedToBroadcaster = !currentIsBroadcaster && isBroadcaster
        currentIsBroadcaster = isBroadcaster
        val engine = rtcEngine
        if (engine != null) {
            engine.setClientRole(
                if (isBroadcaster) Constants.CLIENT_ROLE_BROADCASTER
                else Constants.CLIENT_ROLE_AUDIENCE
            )
            // The room can be joined before Android permission is granted or before
            // the user is promoted. Update the publish flag when either state changes.
            val mediaOptions = ChannelMediaOptions().apply {
                autoSubscribeAudio = true
                publishMicrophoneTrack = isBroadcaster && hasMicPermission
                clientRoleType = if (isBroadcaster) {
                    Constants.CLIENT_ROLE_BROADCASTER
                } else {
                    Constants.CLIENT_ROLE_AUDIENCE
                }
            }
            val updateCode = engine.updateChannelMediaOptions(mediaOptions)
            if (updateCode != 0) {
                Log.w(TAG, "Unable to update Agora microphone publishing options: $updateCode")
            }
            val shouldMute = !isBroadcaster || _state.value.isMuted || !hasMicPermission
            engine.muteLocalAudioStream(shouldMute)
            if (roleChangedToBroadcaster) {
                val channel = currentChannelId
                if (channel != null) {
                    scope.launch {
                        val refreshed = fetchAgoraTokenIfConfigured(channel)
                        if (!refreshed.isNullOrBlank()) {
                            withContext(Dispatchers.Main) {
                                rtcEngine?.renewToken(refreshed)
                            }
                        }
                    }
                }
            }
        } else {
            if (isBroadcaster && !_state.value.isMuted && hasMicPermission) {
                startLocalMicMonitor(true)
            } else {
                stopLocalMicMonitor()
                _state.value = _state.value.copy(
                    isMuted = !isBroadcaster || _state.value.isMuted,
                    localMicLevel = 0f,
                    isSpeaking = false
                )
            }
        }
    }

    fun setMuted(muted: Boolean, isBroadcaster: Boolean, hasMicPermission: Boolean) {
        val effectiveMute = muted || !isBroadcaster || !hasMicPermission
        _state.value = _state.value.copy(isMuted = effectiveMute)
        rtcEngine?.muteLocalAudioStream(effectiveMute)
        if (rtcEngine == null) {
            if (effectiveMute) {
                stopLocalMicMonitor()
                _state.value = _state.value.copy(localMicLevel = 0f, isSpeaking = false)
            } else {
                startLocalMicMonitor(true)
            }
        }
    }

    fun toggleSpeakerphone(): Boolean {
        val next = !_state.value.isSpeakerphoneOn
        _state.value = _state.value.copy(isSpeakerphoneOn = next)
        applySpeakerphone(next)
        rtcEngine?.setEnableSpeakerphone(next)
        return next
    }

    private fun applySpeakerphone(enabled: Boolean) {
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = enabled
        } catch (e: Exception) {
            Log.w(TAG, "Unable to toggle audio routing", e)
        }
    }

    private fun canCaptureHardwareAudio(): Boolean {
        val hasPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) return false

        val hasMicFeature = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
        if (!hasMicFeature) return false

        val isVirtualEmulator = Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
            Build.HARDWARE.contains("goldfish", ignoreCase = true) ||
            Build.HARDWARE.contains("cutf", ignoreCase = true) ||
            Build.PRODUCT.contains("sdk_gphone", ignoreCase = true) ||
            Build.FINGERPRINT.contains("generic", ignoreCase = true)
        if (isVirtualEmulator) return false

        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        return inputs.any {
            it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocalMicMonitor(captureHardwareMic: Boolean) {
        stopLocalMicMonitor()
        _state.value = _state.value.copy(
            connectionState = VoiceConnectionState.CONNECTED_LOCAL_AUDIO,
            isAgoraConfigured = configuredAppId != null,
            isMuted = !captureHardwareMic,
            statusDetail = if (configuredAppId == null) {
                "Voice Ready • Set AGORA_APP_ID in Secrets"
            } else {
                "Hardware Mic Active"
            }
        )
        if (!captureHardwareMic || !canCaptureHardwareAudio()) return

        localMonitorJob = scope.launch {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return@launch
            val bufSize = minBuf * 2

            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSize
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    Log.w(TAG, "AudioRecord failed to initialize")
                    return@launch
                }
                recorder.startRecording()
                val buffer = ShortArray(bufSize / 2)
                while (isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = buffer[i].toDouble() / Short.MAX_VALUE
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / read).toFloat()
                        val normalized = (rms * 5.5f).coerceIn(0f, 1f)
                        _state.value = _state.value.copy(
                            localMicLevel = normalized,
                            isSpeaking = normalized > 0.08f
                        )
                    }
                    delay(90L)
                }
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord monitoring stopped: ${e.message}")
            } finally {
                try {
                    recorder?.stop()
                } catch (_: Exception) {
                }
                try {
                    recorder?.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun stopLocalMicMonitor() {
        localMonitorJob?.cancel()
        localMonitorJob = null
    }

    fun leaveRoom() {
        currentChannelId = null
        currentIsBroadcaster = false
        remoteUids.clear()
        stopLocalMicMonitor()
        val engineToDestroy = rtcEngine
        rtcEngine = null
        if (engineToDestroy != null) {
            scope.launch {
                try {
                    engineToDestroy.leaveChannel()
                    RtcEngine.destroy()
                } catch (e: Throwable) {
                    Log.w(TAG, "Error destroying Agora RTC", e)
                }
            }
        }
        try {
            audioManager.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
        _state.value = AudioEngineState(isAgoraConfigured = configuredAppId != null)
    }

    private companion object {
        const val TAG = "VoiceAudioEngine"
    }
}

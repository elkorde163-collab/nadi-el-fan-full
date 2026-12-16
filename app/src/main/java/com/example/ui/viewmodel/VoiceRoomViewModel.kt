package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioEngineState
import com.example.audio.VoiceAudioEngine
import com.example.data.VoiceRoomRepository
import com.example.model.GiftItem
import com.example.model.RoomMessage
import com.example.model.RoomParticipant
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class GiftBurstEvent(
    val id: Long = System.currentTimeMillis(),
    val senderName: String,
    val recipientName: String,
    val gift: GiftItem
)

class VoiceRoomViewModel(
    private val currentUserId: String,
    private val roomId: String,
    private val voiceRoomRepository: VoiceRoomRepository,
    private val audioEngine: VoiceAudioEngine
) : ViewModel() {

    val roomState: StateFlow<UiState<VoiceRoom?>> = voiceRoomRepository.observeRoom(roomId)
        .map<VoiceRoom?, UiState<VoiceRoom?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing room", fsErr ?: error)
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load room"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val participants: StateFlow<List<RoomParticipant>> = roomState
        .flatMapLatest { state ->
            val room = (state as? UiState.Success)?.data
            if (room == null || room.ownerId.isBlank()) {
                flowOf(emptyList())
            } else {
                voiceRoomRepository.observeParticipants(roomId, room.ownerId)
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<RoomMessage>> = roomState
        .flatMapLatest { state ->
            val room = (state as? UiState.Success)?.data
            if (room == null || room.ownerId.isBlank()) {
                flowOf(emptyList())
            } else {
                voiceRoomRepository.observeRoomMessages(roomId, room.ownerId)
                    .catch { error ->
                        val fsErr = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsErr == null && error is CancellationException) throw error
                        emit(emptyList())
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val audioState: StateFlow<AudioEngineState> = audioEngine.state

    private val _activeGiftBurst = MutableStateFlow<GiftBurstEvent?>(null)
    val activeGiftBurst: StateFlow<GiftBurstEvent?> = _activeGiftBurst.asStateFlow()

    private val _roomNotice = MutableStateFlow<String?>(null)
    val roomNotice: StateFlow<String?> = _roomNotice.asStateFlow()

    private val _joined = MutableStateFlow(false)
    val joined: StateFlow<Boolean> = _joined.asStateFlow()

    private val _hasMicPermission = MutableStateFlow(false)
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    private var lastSyncedSpeaking = false

    init {
        viewModelScope.launch {
            audioEngine.state.collect { engine ->
                if (_joined.value && engine.isSpeaking != lastSyncedSpeaking) {
                    lastSyncedSpeaking = engine.isSpeaking
                    voiceRoomRepository.updateMyAudioState(roomId, engine.isMuted, engine.isSpeaking)
                }
            }
        }
    }

    fun onMicPermissionChanged(granted: Boolean) {
        _hasMicPermission.value = granted
        val me = participants.value.firstOrNull { it.userId == currentUserId }
        val isSpeaker = me != null && me.role != "LISTENER"
        audioEngine.updateRole(isSpeaker, granted)
    }

    fun joinRoomIfNeeded(room: VoiceRoom, profile: UserProfile, passcode: String = "") {
        viewModelScope.launch {
            val res = voiceRoomRepository.joinRoom(room, profile, passcode)
            if (res.isSuccess) {
                _joined.value = true
                val isOwner = room.ownerId == currentUserId
                audioEngine.joinRoom(
                    roomId = room.id,
                    isBroadcaster = isOwner,
                    hasMicPermission = _hasMicPermission.value
                )
            } else {
                _roomNotice.value = res.exceptionOrNull()?.localizedMessage ?: "Could not join room"
            }
        }
    }

    fun syncParticipantRoleToAudio(me: RoomParticipant?) {
        if (me == null || !_joined.value) return
        val isSpeaker = me.role != "LISTENER" && me.seatIndex >= 0
        audioEngine.updateRole(isSpeaker, _hasMicPermission.value)
        if (me.muted && !audioState.value.isMuted) {
            audioEngine.setMuted(true, isSpeaker, _hasMicPermission.value)
        }
    }

    fun toggleMute(me: RoomParticipant?) {
        val isSpeaker = me != null && me.role != "LISTENER"
        if (!isSpeaker) {
            _roomNotice.value = "Raise your hand to request a speaker seat first"
            return
        }
        if (!_hasMicPermission.value) {
            _roomNotice.value = "Microphone permission is required to speak"
            return
        }
        val nextMuted = !me.muted
        audioEngine.setMuted(nextMuted, true, true)
        viewModelScope.launch {
            voiceRoomRepository.updateMyAudioState(roomId, nextMuted, false)
        }
    }

    fun toggleSpeakerphone() {
        audioEngine.toggleSpeakerphone()
    }

    fun toggleRaiseHand(me: RoomParticipant?) {
        val next = !(me?.handRaised ?: false)
        viewModelScope.launch {
            val res = voiceRoomRepository.toggleHandRaise(roomId, next)
            if (res.isFailure) _roomNotice.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun stepDownToListener() {
        audioEngine.setMuted(true, false, _hasMicPermission.value)
        viewModelScope.launch {
            voiceRoomRepository.stepDownToListener(roomId)
        }
    }

    fun promoteToSpeaker(room: VoiceRoom, targetUid: String, seatIndex: Int) {
        viewModelScope.launch {
            val res = voiceRoomRepository.promoteToSpeaker(room, targetUid, seatIndex)
            if (res.isFailure) _roomNotice.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun removeSpeaker(room: VoiceRoom, targetUid: String) {
        viewModelScope.launch {
            val res = voiceRoomRepository.removeSpeaker(room, targetUid)
            if (res.isFailure) _roomNotice.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun muteParticipant(targetUid: String, muted: Boolean) {
        viewModelScope.launch {
            val res = voiceRoomRepository.muteParticipant(roomId, targetUid, muted)
            if (res.isFailure) _roomNotice.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun toggleAdmin(room: VoiceRoom, targetUid: String, makeAdmin: Boolean) {
        viewModelScope.launch {
            val res = voiceRoomRepository.toggleRoomAdmin(room, targetUid, makeAdmin)
            _roomNotice.value = if (res.isSuccess) {
                if (makeAdmin) "Assigned as room admin" else "Admin removed"
            } else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun banParticipant(room: VoiceRoom, targetUid: String) {
        viewModelScope.launch {
            val res = voiceRoomRepository.banParticipant(room, targetUid)
            if (res.isFailure) _roomNotice.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updateRoomInfo(room: VoiceRoom, title: String, announcement: String, visibility: String) {
        viewModelScope.launch {
            val res = voiceRoomRepository.updateRoomInfo(room, title, announcement, visibility)
            _roomNotice.value = if (res.isSuccess) "Room settings updated" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun sendRoomChat(room: VoiceRoom, sender: UserProfile, text: String) {
        viewModelScope.launch {
            voiceRoomRepository.sendRoomMessage(room, sender, text, "CHAT")
        }
    }

    fun inviteFriend(room: VoiceRoom, sender: UserProfile, targetUid: String) {
        viewModelScope.launch {
            val res = voiceRoomRepository.inviteUserToRoom(room, sender, targetUid)
            _roomNotice.value = if (res.isSuccess) "Invitation sent!" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun triggerGiftBurst(senderName: String, recipientName: String, gift: GiftItem) {
        viewModelScope.launch {
            _activeGiftBurst.value = GiftBurstEvent(
                senderName = senderName,
                recipientName = recipientName,
                gift = gift
            )
            delay(3200L)
            _activeGiftBurst.value = null
        }
    }

    fun leaveRoom(room: VoiceRoom?, onDone: () -> Unit) {
        audioEngine.leaveRoom()
        viewModelScope.launch {
            if (room != null) {
                voiceRoomRepository.leaveRoom(room)
            }
            _joined.value = false
            onDone()
        }
    }

    fun clearNotice() {
        _roomNotice.value = null
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.leaveRoom()
    }

    private companion object {
        const val TAG = "VoiceRoomVM"
    }
}

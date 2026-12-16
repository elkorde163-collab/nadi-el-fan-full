package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MessagingRepository
import com.example.model.ChatGroup
import com.example.model.Conversation
import com.example.model.DirectMessage
import com.example.model.GroupMessage
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DirectChatViewModel(
    private val currentUserId: String,
    private val conversationId: String,
    private val messagingRepository: MessagingRepository
) : ViewModel() {

    val conversation: StateFlow<Conversation?> = messagingRepository.observeConversations(currentUserId)
        .map { list -> list.firstOrNull { it.id == conversationId } }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w("DirectChatVM", "Error observing conversation", fsErr ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val messages: StateFlow<List<DirectMessage>> = messagingRepository
        .observeDirectMessages(conversationId, currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w("DirectChatVM", "Error observing messages", fsErr ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun sendMessage(
        sender: UserProfile,
        participantUids: List<String>,
        text: String,
        type: String = "TEXT",
        mediaUrl: String = "",
        audioDurationSec: Long = 0L
    ) {
        viewModelScope.launch {
            val res = messagingRepository.sendDirectMessage(
                conversationId, sender, participantUids, text, type, mediaUrl, audioDurationSec
            )
            if (res.isFailure) _statusMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun markRead(messageId: String) {
        viewModelScope.launch {
            messagingRepository.markDirectMessageRead(conversationId, messageId)
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            messagingRepository.deleteDirectMessage(conversationId, messageId)
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }
}

class GroupChatViewModel(
    private val currentUserId: String,
    private val groupId: String,
    private val messagingRepository: MessagingRepository
) : ViewModel() {

    val group: StateFlow<ChatGroup?> = messagingRepository.observeGroups(currentUserId)
        .map { list -> list.firstOrNull { it.id == groupId } }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val messages: StateFlow<List<GroupMessage>> = messagingRepository
        .observeGroupMessages(groupId, currentUserId)
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun sendMessage(
        group: ChatGroup,
        sender: UserProfile,
        text: String,
        type: String = "TEXT",
        mediaUrl: String = "",
        audioDurationSec: Long = 0L
    ) {
        viewModelScope.launch {
            val res = messagingRepository.sendGroupMessage(
                group, sender, text, type, mediaUrl, audioDurationSec
            )
            if (res.isFailure) _statusMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun updateMembers(group: ChatGroup, nextMemberUids: List<String>) {
        viewModelScope.launch {
            val res = messagingRepository.updateGroupMembers(group, nextMemberUids)
            _statusMessage.value = if (res.isSuccess) "Group members updated" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }
}

package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppPreferences
import com.example.data.MessagingRepository
import com.example.data.SocialRepository
import com.example.data.VoiceRoomRepository
import com.example.data.WalletRepository
import com.example.model.AppNotification
import com.example.model.BlockedUser
import com.example.model.ChatGroup
import com.example.model.CoinTransaction
import com.example.model.Conversation
import com.example.model.Follower
import com.example.model.FriendRequest
import com.example.model.Friendship
import com.example.model.GiftItem
import com.example.model.UiState
import com.example.model.UserAccount
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.model.Wallet
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainAppViewModel(
    val currentUserId: String,
    private val socialRepository: SocialRepository,
    private val voiceRoomRepository: VoiceRoomRepository,
    private val messagingRepository: MessagingRepository,
    private val walletRepository: WalletRepository,
    private val appPreferences: AppPreferences
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error observing $label", root)
                emit(UiState.Error(root.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val myAccount: StateFlow<UiState<UserAccount?>> =
        socialRepository.observeMyAccount(currentUserId).toUiState("account")

    val myProfile: StateFlow<UiState<UserProfile?>> =
        socialRepository.observeProfile(currentUserId).toUiState("profile")

    val myWallet: StateFlow<UiState<Wallet?>> =
        walletRepository.observeWallet(currentUserId).toUiState("wallet")

    val transactions: StateFlow<UiState<List<CoinTransaction>>> =
        walletRepository.observeTransactions(currentUserId).toUiState("transactions")

    val publicRooms: StateFlow<UiState<List<VoiceRoom>>> =
        voiceRoomRepository.observePublicRooms().toUiState("voice rooms")

    val myOwnedRooms: StateFlow<UiState<List<VoiceRoom>>> =
        voiceRoomRepository.observeMyOwnedRooms(currentUserId).toUiState("owned rooms")

    val friendRequests: StateFlow<UiState<List<FriendRequest>>> =
        socialRepository.observeFriendRequests(currentUserId).toUiState("friend requests")

    val friendships: StateFlow<UiState<List<Friendship>>> =
        socialRepository.observeFriendships(currentUserId).toUiState("friendships")

    val following: StateFlow<UiState<List<Follower>>> =
        socialRepository.observeFollowing(currentUserId).toUiState("following")

    val blockedUsers: StateFlow<UiState<List<BlockedUser>>> =
        socialRepository.observeBlockedUsers(currentUserId).toUiState("blocked users")

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        socialRepository.observeNotifications(currentUserId).toUiState("notifications")

    val conversations: StateFlow<UiState<List<Conversation>>> =
        messagingRepository.observeConversations(currentUserId).toUiState("conversations")

    val groups: StateFlow<UiState<List<ChatGroup>>> =
        messagingRepository.observeGroups(currentUserId).toUiState("groups")

    private val _searchResults = MutableStateFlow<List<UserProfile>>(emptyList())
    val searchResults: StateFlow<List<UserProfile>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _hasSubmittedSearch = MutableStateFlow(false)
    val hasSubmittedSearch: StateFlow<Boolean> = _hasSubmittedSearch.asStateFlow()

    private val _authorizedProfiles = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    val authorizedProfiles: StateFlow<Map<String, UserProfile>> = _authorizedProfiles.asStateFlow()

    private val _authorizedRoomUserIds = MutableStateFlow<Set<String>>(emptySet())
    val authorizedRoomUserIds: StateFlow<Set<String>> = _authorizedRoomUserIds.asStateFlow()

    private val _profileLoadErrors = MutableStateFlow<Map<String, String>>(emptyMap())
    val profileLoadErrors: StateFlow<Map<String, String>> = _profileLoadErrors.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    init {
        val currentUser = Firebase.auth.currentUser
        if (currentUser != null && currentUser.uid == currentUserId) {
            viewModelScope.launch {
                val res = socialRepository.ensureUserInitialized(currentUser)
                if (res.isFailure) {
                    _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Profile setup failed"
                }
            }
        }
    }

    fun retryOwnProfileSetup() {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user == null || user.uid != currentUserId) return@launch
            val result = socialRepository.ensureUserInitialized(user)
            if (result.isFailure) {
                _bannerMessage.value = result.exceptionOrNull()?.localizedMessage
                    ?: "Profile setup failed"
            }
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun postBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun clearSearch() {
        _searchResults.value = emptyList()
        _hasSubmittedSearch.value = false
    }

    fun searchUsers(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _searchResults.value = emptyList()
            _hasSubmittedSearch.value = false
            return
        }
        viewModelScope.launch {
            _isSearching.value = true
            _hasSubmittedSearch.value = true
            val res = socialRepository.searchUsers(trimmed)
            _isSearching.value = false
            res.onSuccess { list ->
                _searchResults.value = list
                if (list.isNotEmpty()) {
                    _authorizedProfiles.value = _authorizedProfiles.value + list.associateBy { it.userId }
                }
            }.onFailure {
                _bannerMessage.value = it.localizedMessage ?: "Search failed"
            }
        }
    }

    fun registerAuthorizedRoomPeers(uids: List<String>) {
        if (uids.isEmpty()) return
        _authorizedRoomUserIds.value = _authorizedRoomUserIds.value + uids
    }

    fun isProfileAuthorized(targetUid: String): Boolean {
        if (targetUid == currentUserId) return true
        if (_searchResults.value.any { it.userId == targetUid }) return true
        if (targetUid in _authorizedRoomUserIds.value) return true
        val frList = (friendships.value as? UiState.Success)?.data.orEmpty()
        if (frList.any { targetUid in it.userIds }) return true
        val convList = (conversations.value as? UiState.Success)?.data.orEmpty()
        if (convList.any { targetUid in it.participantUids }) return true
        return false
    }

    fun loadAuthorizedProfile(targetUid: String) {
        if (targetUid.isBlank() || !isProfileAuthorized(targetUid)) return
        if (_authorizedProfiles.value.containsKey(targetUid)) return
        viewModelScope.launch {
            _profileLoadErrors.value = _profileLoadErrors.value - targetUid
            socialRepository.fetchProfileById(targetUid)
                .onSuccess { fetched ->
                    if (fetched != null) {
                        _authorizedProfiles.value = _authorizedProfiles.value + (targetUid to fetched)
                        _profileLoadErrors.value = _profileLoadErrors.value - targetUid
                    } else {
                        _profileLoadErrors.value = _profileLoadErrors.value +
                            (targetUid to "لم يتم العثور على بيانات هذا الحساب.")
                    }
                }
                .onFailure { error ->
                    Log.w(TAG, "Unable to load authorized profile $targetUid", error)
                    _profileLoadErrors.value = _profileLoadErrors.value +
                        (targetUid to (error.localizedMessage ?: "تعذر تحميل الملف الشخصي. تحقق من الاتصال ثم أعد المحاولة."))
                }
        }
    }

    fun updateProfile(
        username: String,
        bio: String,
        age: Int?,
        avatarUrl: String?,
        visibility: String
    ) {
        viewModelScope.launch {
            val res = socialRepository.updateProfile(username, bio, age, avatarUrl, visibility)
            _bannerMessage.value = if (res.isSuccess) "Profile updated" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun sendFriendRequest(sender: UserProfile, target: UserProfile) {
        viewModelScope.launch {
            val res = socialRepository.sendFriendRequest(sender, target)
            _bannerMessage.value = if (res.isSuccess) "Friend request sent to ${target.username}" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun respondFriendRequest(request: FriendRequest, myProfile: UserProfile, accept: Boolean) {
        viewModelScope.launch {
            val res = socialRepository.respondToFriendRequest(request, myProfile, accept)
            _bannerMessage.value = if (res.isSuccess) {
                if (accept) "You are now friends with ${request.fromName}" else "Request declined"
            } else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun removeFriend(friendship: Friendship) {
        viewModelScope.launch {
            val res = socialRepository.removeFriend(friendship)
            if (res.isFailure) _bannerMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun toggleFollow(myProfile: UserProfile, target: UserProfile, currentlyFollowing: Boolean) {
        viewModelScope.launch {
            val res = socialRepository.toggleFollow(myProfile, target, currentlyFollowing)
            if (res.isFailure) _bannerMessage.value = res.exceptionOrNull()?.localizedMessage
        }
    }

    fun blockUser(targetUid: String, targetName: String) {
        viewModelScope.launch {
            val res = socialRepository.blockUser(targetUid, targetName)
            _bannerMessage.value = if (res.isSuccess) "$targetName blocked" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            val res = socialRepository.unblockUser(targetUid)
            _bannerMessage.value = if (res.isSuccess) "User unblocked" else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun reportTarget(targetId: String, targetType: String, reason: String, details: String) {
        viewModelScope.launch {
            val res = socialRepository.reportTarget(targetId, targetType, reason, details)
            _bannerMessage.value = if (res.isSuccess) "Report submitted. Thank you." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            socialRepository.markNotificationRead(id)
        }
    }

    fun sendGift(
        sender: UserProfile,
        recipientId: String,
        recipientName: String,
        gift: GiftItem,
        roomId: String = "",
        roomOwnerId: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = walletRepository.sendGift(sender, recipientId, recipientName, gift, roomId, roomOwnerId)
            if (res.isSuccess) {
                _bannerMessage.value = "Sent ${gift.emoji} ${gift.nameEn} to $recipientName!"
                onSuccess()
            } else {
                _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Gift failed"
            }
        }
    }

    fun createVoiceRoom(
        owner: UserProfile?,
        title: String,
        category: String,
        visibility: String,
        seatCount: Int,
        passcode: String,
        onError: (String) -> Unit = {},
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val resolvedOwner = owner ?: run {
                val user = Firebase.auth.currentUser
                if (user != null) {
                    socialRepository.ensureUserInitialized(user).getOrNull()
                        ?: UserProfile(
                            id = user.uid,
                            userId = user.uid,
                            publicId = "NF100000",
                            username = user.displayName?.trim()?.takeIf { it.length >= 2 } ?: "Nadi Member"
                        )
                } else null
            }
            if (resolvedOwner == null) {
                val msg = "Please sign in first"
                _bannerMessage.value = msg
                onError(msg)
                return@launch
            }
            val res = voiceRoomRepository.createRoom(resolvedOwner, title, category, visibility, seatCount, passcode)
            res.onSuccess { roomId -> onCreated(roomId) }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Unable to create room"
                    _bannerMessage.value = msg
                    onError(msg)
                }
        }
    }

    fun openConversation(
        myProfile: UserProfile,
        otherProfile: UserProfile,
        isFriend: Boolean,
        isBlocked: Boolean,
        onOpened: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = messagingRepository.ensureConversation(myProfile, otherProfile, isFriend, isBlocked)
            res.onSuccess { onOpened(it) }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Unable to start chat" }
        }
    }

    fun createGroup(
        owner: UserProfile,
        name: String,
        description: String,
        memberUids: List<String>,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = messagingRepository.createGroup(owner, name, description, memberUids)
            res.onSuccess { onCreated(it) }
                .onFailure { _bannerMessage.value = it.localizedMessage ?: "Unable to create group" }
        }
    }

    fun updateSettings(
        language: String,
        darkMode: Boolean,
        notifyFriends: Boolean,
        notifyMessages: Boolean,
        notifyRooms: Boolean,
        notifyGifts: Boolean
    ) {
        viewModelScope.launch {
            appPreferences.setLanguage(language)
            appPreferences.setDarkMode(darkMode)
            appPreferences.setNotifications(notifyFriends, notifyMessages, notifyRooms, notifyGifts)
            socialRepository.updateAccountPreferences(
                language, darkMode, notifyFriends, notifyMessages, notifyRooms, notifyGifts
            )
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            val res = socialRepository.deleteAccountData()
            if (res.isSuccess) onDeleted()
            else _bannerMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Account deletion failed"
        }
    }

    private companion object {
        const val TAG = "MainAppVM"
    }
}

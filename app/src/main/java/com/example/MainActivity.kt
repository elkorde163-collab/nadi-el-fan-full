package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.audio.VoiceAudioEngine
import com.example.core.AppPreferences
import com.example.core.ArabicStrings
import com.example.core.EnglishStrings
import com.example.core.LocalAppSettings
import com.example.core.LocalAppStrings
import com.example.data.MessagingRepository
import com.example.data.SocialRepository
import com.example.data.VoiceRoomRepository
import com.example.data.WalletRepository
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.MainTab
import com.example.ui.components.NadiBottomNavigationBar
import com.example.ui.components.NadiLuxuryBackground
import com.example.ui.components.NadiTopHeader
import com.example.ui.friends.DiscoverScreen
import com.example.ui.friends.FriendsScreen
import com.example.ui.friends.UserSearchScreen
import com.example.ui.home.HomeScreen
import com.example.ui.messages.DirectChatScreen
import com.example.ui.messages.GroupChatScreen
import com.example.ui.messages.MessagesScreen
import com.example.ui.profile.NotificationsScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.rooms.CreateVoiceRoomScreen
import com.example.ui.rooms.LiveVoiceRoomScreen
import com.example.ui.rooms.VoiceRoomsScreen
import com.example.ui.theme.NadiElFanTheme
import com.example.ui.viewmodel.DirectChatViewModel
import com.example.ui.viewmodel.GroupChatViewModel
import com.example.ui.viewmodel.MainAppViewModel
import com.example.ui.viewmodel.VoiceRoomViewModel
import com.example.ui.wallet.SettingsScreen
import com.example.ui.wallet.WalletScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private object NadiRoutes {
    const val HOME = "home"
    const val ROOMS = "rooms"
    const val MESSAGES = "messages"
    const val FRIENDS = "friends"
    const val PROFILE = "profile"
    const val DISCOVER = "discover"
    const val SEARCH = "search"
    const val NOTIFICATIONS = "notifications"
    const val WALLET = "wallet"
    const val SETTINGS = "settings"
    const val CREATE_ROOM = "create_room"
    const val VOICE_ROOM_PATTERN = "voice_room/{roomId}?pass={pass}"
    const val DIRECT_CHAT_PATTERN = "direct_chat/{convId}"
    const val GROUP_CHAT_PATTERN = "group_chat/{groupId}"
    const val USER_PROFILE_PATTERN = "user_profile/{userId}"

    fun voiceRoom(roomId: String, passcode: String = ""): String =
        "voice_room/${Uri.encode(roomId)}?pass=${Uri.encode(passcode)}"

    fun directChat(convId: String): String = "direct_chat/${Uri.encode(convId)}"
    fun groupChat(groupId: String): String = "group_chat/${Uri.encode(groupId)}"
    fun userProfile(userId: String): String = "user_profile/${Uri.encode(userId)}"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val appContext = applicationContext
            val appPreferences = remember(appContext) { AppPreferences(appContext) }
            val localSettings by appPreferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = LocalAppSettings()
            )
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val auth = Firebase.auth
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                }
                auth.addAuthStateListener(listener)
                currentUser = auth.currentUser
                onDispose { auth.removeAuthStateListener(listener) }
            }

            val isArabic = localSettings.language == "ar"
            val strings = if (isArabic) ArabicStrings else EnglishStrings
            val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
            val scope = rememberCoroutineScope()

            NadiElFanTheme(
                darkTheme = localSettings.darkMode,
                isArabic = isArabic
            ) {
                CompositionLocalProvider(
                    LocalAppStrings provides strings,
                    LocalLayoutDirection provides layoutDirection
                ) {
                    NadiLuxuryBackground {
                        val user = currentUser
                        if (user == null) {
                            AuthScreen(
                                currentLanguage = localSettings.language,
                                onToggleLanguage = {
                                    val next = if (localSettings.language == "ar") "en" else "ar"
                                    scope.launch { appPreferences.setLanguage(next) }
                                },
                                onAuthSuccess = {
                                    // Apply the signed-in user immediately; the listener also keeps it in sync.
                                    Firebase.auth.currentUser?.let { currentUser = it }
                                }
                            )
                        } else {
                            key(user.uid) {
                                AuthenticatedNadiApp(
                                    currentUserId = user.uid,
                                    localSettings = localSettings,
                                    appPreferences = appPreferences
                                )
                            }
                        }
                    }
                }
                AppUpdateChecker()
            }
        }
    }
}

@Composable
private fun AuthenticatedNadiApp(
    currentUserId: String,
    localSettings: LocalAppSettings,
    appPreferences: AppPreferences
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val firestoreDb = remember(appContext) {
        val dbId = appContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    val socialRepository = remember(firestoreDb) { SocialRepository(firestoreDb) }
    val voiceRoomRepository = remember(firestoreDb) { VoiceRoomRepository(firestoreDb) }
    val messagingRepository = remember(firestoreDb) { MessagingRepository(firestoreDb) }
    val walletRepository = remember(firestoreDb) { WalletRepository(firestoreDb) }
    val audioEngine = remember(appContext) { VoiceAudioEngine(appContext) }

    DisposableEffect(audioEngine) {
        onDispose { audioEngine.leaveRoom() }
    }

    val mainVm: MainAppViewModel = viewModel(
        key = "main_$currentUserId",
        factory = viewModelFactory {
            initializer {
                MainAppViewModel(
                    currentUserId = currentUserId,
                    socialRepository = socialRepository,
                    voiceRoomRepository = voiceRoomRepository,
                    messagingRepository = messagingRepository,
                    walletRepository = walletRepository,
                    appPreferences = appPreferences
                )
            }
        }
    )

    val myProfileState by mainVm.myProfile.collectAsStateWithLifecycle()
    val myWalletState by mainVm.myWallet.collectAsStateWithLifecycle()
    val transactionsState by mainVm.transactions.collectAsStateWithLifecycle()
    val publicRoomsState by mainVm.publicRooms.collectAsStateWithLifecycle()
    val myOwnedRoomsState by mainVm.myOwnedRooms.collectAsStateWithLifecycle()
    val friendRequestsState by mainVm.friendRequests.collectAsStateWithLifecycle()
    val friendshipsState by mainVm.friendships.collectAsStateWithLifecycle()
    val followingState by mainVm.following.collectAsStateWithLifecycle()
    val blockedUsersState by mainVm.blockedUsers.collectAsStateWithLifecycle()
    val notificationsState by mainVm.notifications.collectAsStateWithLifecycle()
    val conversationsState by mainVm.conversations.collectAsStateWithLifecycle()
    val groupsState by mainVm.groups.collectAsStateWithLifecycle()
    val searchResults by mainVm.searchResults.collectAsStateWithLifecycle()
    val isSearching by mainVm.isSearching.collectAsStateWithLifecycle()
    val hasSubmittedSearch by mainVm.hasSubmittedSearch.collectAsStateWithLifecycle()
    val authorizedProfiles by mainVm.authorizedProfiles.collectAsStateWithLifecycle()
    val authorizedRoomUserIds by mainVm.authorizedRoomUserIds.collectAsStateWithLifecycle()
    val profileLoadErrors by mainVm.profileLoadErrors.collectAsStateWithLifecycle()
    val bannerMessage by mainVm.bannerMessage.collectAsStateWithLifecycle()

    val myProfile = (myProfileState as? UiState.Success)?.data
    val myWallet = (myWalletState as? UiState.Success)?.data
    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val followingList = (followingState as? UiState.Success)?.data.orEmpty()
    val blockedUsers = (blockedUsersState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val friendRequests = (friendRequestsState as? UiState.Success)?.data.orEmpty()
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()

    val unreadNotificationsCount = remember(notifications) {
        notifications.count { !it.read }
    }
    val pendingRequestsCount = remember(friendRequests, currentUserId) {
        friendRequests.count { it.toUid == currentUserId && it.status == "PENDING" }
    }
    val unreadMessagesCount = remember(conversations) {
        conversations.count { it.lastSenderId.isNotBlank() && it.lastSenderId != currentUserId }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainVm.clearBanner()
        }
    }

    val topLevelRoutes = setOf(
        NadiRoutes.HOME,
        NadiRoutes.ROOMS,
        NadiRoutes.MESSAGES,
        NadiRoutes.FRIENDS,
        NadiRoutes.PROFILE
    )
    val showMainChrome = currentRoute in topLevelRoutes

    val headerTitle = when (currentRoute) {
        NadiRoutes.HOME -> strings.appTitle
        NadiRoutes.ROOMS -> strings.rooms
        NadiRoutes.MESSAGES -> strings.messages
        NadiRoutes.FRIENDS -> strings.friends
        NadiRoutes.PROFILE -> strings.profile
        else -> strings.appTitle
    }

    val openRoomHelper: (VoiceRoom, String) -> Unit = { room, passcode ->
        navController.navigate(NadiRoutes.voiceRoom(room.id, passcode))
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (showMainChrome) {
                NadiTopHeader(
                    title = headerTitle,
                    unreadNotifications = unreadNotificationsCount,
                    coinBalance = myWallet?.coins,
                    onSearchClick = { navController.navigate(NadiRoutes.SEARCH) },
                    onDiscoverClick = { navController.navigate(NadiRoutes.DISCOVER) },
                    onNotificationsClick = { navController.navigate(NadiRoutes.NOTIFICATIONS) },
                    onWalletClick = { navController.navigate(NadiRoutes.WALLET) },
                    modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
                )
            }
        },
        bottomBar = {
            if (showMainChrome) {
                NadiBottomNavigationBar(
                    currentRoute = currentRoute,
                    unreadMessagesCount = unreadMessagesCount,
                    pendingRequestsCount = pendingRequestsCount,
                    onSelectTab = { tab ->
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = NadiRoutes.HOME,
                enterTransition = { fadeIn(animationSpec = tween(220)) },
                exitTransition = { fadeOut(animationSpec = tween(180)) }
            ) {
                composable(NadiRoutes.HOME) {
                    HomeScreen(
                        myProfile = myProfile,
                        roomsState = publicRoomsState,
                        onOpenSearch = { navController.navigate(NadiRoutes.SEARCH) },
                        onOpenRoom = { room -> openRoomHelper(room, "") },
                        onOpenCreateRoom = { navController.navigate(NadiRoutes.CREATE_ROOM) },
                        onOpenAllRooms = {
                            navController.navigate(MainTab.ROOMS.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }

                composable(NadiRoutes.ROOMS) {
                    VoiceRoomsScreen(
                        myProfile = myProfile,
                        publicRoomsState = publicRoomsState,
                        myOwnedRoomsState = myOwnedRoomsState,
                        onJoinRoom = openRoomHelper,
                        onCreateRoomClick = { navController.navigate(NadiRoutes.CREATE_ROOM) }
                    )
                }

                composable(NadiRoutes.CREATE_ROOM) {
                    CreateVoiceRoomScreen(
                        onBack = { navController.popBackStack() },
                        onCreateRoom = { title, category, visibility, seatCount, passcode, onError ->
                            mainVm.createVoiceRoom(
                                owner = myProfile,
                                title = title,
                                category = category,
                                visibility = visibility,
                                seatCount = seatCount,
                                passcode = passcode,
                                onError = onError
                            ) { createdRoomId ->
                                navController.navigate(NadiRoutes.voiceRoom(createdRoomId, passcode)) {
                                    popUpTo(NadiRoutes.CREATE_ROOM) { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable(
                    route = NadiRoutes.VOICE_ROOM_PATTERN,
                    arguments = listOf(
                        navArgument("roomId") { type = NavType.StringType },
                        navArgument("pass") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val roomId = Uri.decode(entry.arguments?.getString("roomId").orEmpty())
                    val pass = Uri.decode(entry.arguments?.getString("pass").orEmpty())
                    val roomVm: VoiceRoomViewModel = viewModel(
                        key = "room_${currentUserId}_$roomId",
                        factory = viewModelFactory {
                            initializer {
                                VoiceRoomViewModel(
                                    currentUserId = currentUserId,
                                    roomId = roomId,
                                    voiceRoomRepository = voiceRoomRepository,
                                    audioEngine = audioEngine
                                )
                            }
                        }
                    )
                    LiveVoiceRoomScreen(
                        roomId = roomId,
                        passcode = pass,
                        myProfile = myProfile,
                        coinBalance = myWallet?.coins ?: 0L,
                        friendships = friendships,
                        viewModel = roomVm,
                        onParticipantsObserved = { peerUids ->
                            mainVm.registerAuthorizedRoomPeers(peerUids)
                        },
                        onOpenParticipantProfile = { uid ->
                            if (uid == currentUserId) {
                                navController.navigate(MainTab.PROFILE.route)
                            } else {
                                mainVm.registerAuthorizedRoomPeers(listOf(uid))
                                navController.navigate(NadiRoutes.userProfile(uid))
                            }
                        },
                        onSendGift = { recipientId, recipientName, gift, room ->
                            val sender = myProfile ?: return@LiveVoiceRoomScreen
                            mainVm.sendGift(
                                sender = sender,
                                recipientId = recipientId,
                                recipientName = recipientName,
                                gift = gift,
                                roomId = room.id,
                                roomOwnerId = room.ownerId
                            ) {
                                roomVm.triggerGiftBurst(sender.username, recipientName, gift)
                            }
                        },
                        onReportRoom = { room, reason ->
                            mainVm.reportTarget(room.id, "VOICE_ROOM", reason, room.title)
                        },
                        onExitRoom = { navController.popBackStack() }
                    )
                }

                composable(NadiRoutes.MESSAGES) {
                    MessagesScreen(
                        myProfile = myProfile,
                        conversationsState = conversationsState,
                        groupsState = groupsState,
                        requestsState = friendRequestsState,
                        friendships = friendships,
                        onOpenConversation = { convId ->
                            navController.navigate(NadiRoutes.directChat(convId))
                        },
                        onOpenGroup = { groupId ->
                            navController.navigate(NadiRoutes.groupChat(groupId))
                        },
                        onCreateGroup = { name, desc, memberUids ->
                            val owner = myProfile ?: return@MessagesScreen
                            mainVm.createGroup(owner, name, desc, memberUids) { groupId ->
                                navController.navigate(NadiRoutes.groupChat(groupId))
                            }
                        },
                        onRespondRequest = { req, accept ->
                            val me = myProfile ?: return@MessagesScreen
                            mainVm.respondFriendRequest(req, me, accept)
                        }
                    )
                }

                composable(
                    route = NadiRoutes.DIRECT_CHAT_PATTERN,
                    arguments = listOf(navArgument("convId") { type = NavType.StringType })
                ) { entry ->
                    val convId = Uri.decode(entry.arguments?.getString("convId").orEmpty())
                    val chatVm: DirectChatViewModel = viewModel(
                        key = "dchat_${currentUserId}_$convId",
                        factory = viewModelFactory {
                            initializer {
                                DirectChatViewModel(
                                    currentUserId = currentUserId,
                                    conversationId = convId,
                                    messagingRepository = messagingRepository
                                )
                            }
                        }
                    )
                    DirectChatScreen(
                        myProfile = myProfile,
                        viewModel = chatVm,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = NadiRoutes.GROUP_CHAT_PATTERN,
                    arguments = listOf(navArgument("groupId") { type = NavType.StringType })
                ) { entry ->
                    val groupId = Uri.decode(entry.arguments?.getString("groupId").orEmpty())
                    val groupVm: GroupChatViewModel = viewModel(
                        key = "gchat_${currentUserId}_$groupId",
                        factory = viewModelFactory {
                            initializer {
                                GroupChatViewModel(
                                    currentUserId = currentUserId,
                                    groupId = groupId,
                                    messagingRepository = messagingRepository
                                )
                            }
                        }
                    )
                    GroupChatScreen(
                        myProfile = myProfile,
                        friendships = friendships,
                        viewModel = groupVm,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(NadiRoutes.FRIENDS) {
                    FriendsScreen(
                        myProfile = myProfile,
                        friendshipsState = friendshipsState,
                        requestsState = friendRequestsState,
                        blockedUsers = blockedUsers,
                        searchResults = searchResults,
                        isSearching = isSearching,
                        hasSubmittedSearch = hasSubmittedSearch,
                        onSearchUsers = { mainVm.searchUsers(it) },
                        onClearSearch = { mainVm.clearSearch() },
                        onSendFriendRequest = { target ->
                            val me = myProfile ?: return@FriendsScreen
                            mainVm.sendFriendRequest(me, target)
                        },
                        onRespondRequest = { req, accept ->
                            val me = myProfile ?: return@FriendsScreen
                            mainVm.respondFriendRequest(req, me, accept)
                        },
                        onMessageFriend = { other ->
                            val me = myProfile ?: return@FriendsScreen
                            val isBlocked = blockedUsers.any { it.blockedId == other.userId }
                            mainVm.openConversation(me, other, isFriend = true, isBlocked = isBlocked) { convId ->
                                navController.navigate(NadiRoutes.directChat(convId))
                            }
                        },
                        onRemoveFriend = { friendship -> mainVm.removeFriend(friendship) },
                        onOpenUserProfile = { uid -> navController.navigate(NadiRoutes.userProfile(uid)) }
                    )
                }

                composable(NadiRoutes.SEARCH) {
                    UserSearchScreen(
                        myProfile = myProfile,
                        friendships = friendships,
                        requests = friendRequests,
                        blockedUsers = blockedUsers,
                        searchResults = searchResults,
                        isSearching = isSearching,
                        hasSubmittedSearch = hasSubmittedSearch,
                        onSearchUsers = { mainVm.searchUsers(it) },
                        onClearSearch = { mainVm.clearSearch() },
                        onSendFriendRequest = { target ->
                            val me = myProfile ?: return@UserSearchScreen
                            mainVm.sendFriendRequest(me, target)
                        },
                        onOpenUserProfile = { uid ->
                            if (uid == currentUserId) {
                                navController.navigate(MainTab.PROFILE.route)
                            } else {
                                navController.navigate(NadiRoutes.userProfile(uid))
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(NadiRoutes.DISCOVER) {
                    DiscoverScreen(
                        publicRoomsState = publicRoomsState,
                        onBack = { navController.popBackStack() },
                        onOpenRoom = { room -> openRoomHelper(room, "") },
                        onOpenUserSearch = { navController.navigate(NadiRoutes.SEARCH) }
                    )
                }

                composable(NadiRoutes.NOTIFICATIONS) {
                    NotificationsScreen(
                        notificationsState = notificationsState,
                        onMarkRead = { mainVm.markNotificationRead(it) },
                        onOpenTarget = { notif ->
                            mainVm.markNotificationRead(notif.id)
                            when (notif.type) {
                                "ROOM_INVITE" -> if (notif.targetId.isNotBlank()) {
                                    navController.navigate(NadiRoutes.voiceRoom(notif.targetId, ""))
                                }
                                "FRIEND_REQUEST" -> navController.navigate(NadiRoutes.FRIENDS)
                                "MESSAGE" -> if (notif.targetId.isNotBlank()) {
                                    navController.navigate(NadiRoutes.directChat(notif.targetId))
                                } else {
                                    navController.navigate(NadiRoutes.MESSAGES)
                                }
                                "GIFT" -> navController.navigate(NadiRoutes.WALLET)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(NadiRoutes.PROFILE) {
                    ProfileScreen(
                        profile = myProfile,
                        isOwnProfile = true,
                        isAuthorized = true,
                        loadError = (myProfileState as? UiState.Error)?.message,
                        onRetryLoad = { mainVm.retryOwnProfileSetup() },
                        coinBalance = myWallet?.coins ?: 0L,
                        onOpenWallet = { navController.navigate(NadiRoutes.WALLET) },
                        onOpenSettings = { navController.navigate(NadiRoutes.SETTINGS) },
                        onUpdateProfile = { username, bio, age, avatarUrl, visibility ->
                            mainVm.updateProfile(username, bio, age, avatarUrl, visibility)
                        },
                        onCopiedIdNotice = { mainVm.postBanner("Public ID copied") }
                    )
                }

                composable(
                    route = NadiRoutes.USER_PROFILE_PATTERN,
                    arguments = listOf(navArgument("userId") { type = NavType.StringType })
                ) { entry ->
                    val targetUid = Uri.decode(entry.arguments?.getString("userId").orEmpty())
                    val isAuthorized = remember(
                        targetUid,
                        searchResults,
                        friendships,
                        conversations,
                        authorizedProfiles,
                        authorizedRoomUserIds
                    ) {
                        mainVm.isProfileAuthorized(targetUid)
                    }
                    LaunchedEffect(targetUid, isAuthorized) {
                        if (isAuthorized) {
                            mainVm.loadAuthorizedProfile(targetUid)
                        }
                    }

                    val targetProfile = remember(
                        authorizedProfiles,
                        searchResults,
                        friendships,
                        conversations,
                        targetUid
                    ) {
                        authorizedProfiles[targetUid]
                            ?: searchResults.firstOrNull { it.userId == targetUid }
                            ?: friendships.firstOrNull { targetUid in it.userIds }?.let { fr ->
                                val isUser1 = fr.userIds.firstOrNull() == targetUid
                                UserProfile(
                                    userId = targetUid,
                                    username = if (isUser1) fr.user1Name else fr.user2Name,
                                    publicId = if (isUser1) fr.user1PublicId else fr.user2PublicId,
                                    avatarUrl = if (isUser1) fr.user1AvatarUrl else fr.user2AvatarUrl
                                )
                            }
                            ?: conversations.firstOrNull { targetUid in it.participantUids }?.let { conv ->
                                val isUser1 = conv.user1Id == targetUid
                                UserProfile(
                                    userId = targetUid,
                                    username = if (isUser1) conv.user1Name else conv.user2Name,
                                    avatarUrl = if (isUser1) conv.user1AvatarUrl else conv.user2AvatarUrl
                                )
                            }
                    }
                    val isFollowing = followingList.any { it.targetId == targetUid }
                    val isFriend = friendships.any { targetUid in it.userIds }
                    val isBlocked = blockedUsers.any { it.blockedId == targetUid }

                    ProfileScreen(
                        profile = targetProfile,
                        isOwnProfile = false,
                        isAuthorized = isAuthorized,
                        loadError = profileLoadErrors[targetUid],
                        onRetryLoad = { mainVm.loadAuthorizedProfile(targetUid) },
                        isFollowing = isFollowing,
                        isFriend = isFriend,
                        isBlocked = isBlocked,
                        coinBalance = myWallet?.coins ?: 0L,
                        onBack = { navController.popBackStack() },
                        onToggleFollow = {
                            val me = myProfile ?: return@ProfileScreen
                            val target = targetProfile ?: return@ProfileScreen
                            mainVm.toggleFollow(me, target, isFollowing)
                        },
                        onAddFriend = {
                            val me = myProfile ?: return@ProfileScreen
                            val target = targetProfile ?: return@ProfileScreen
                            mainVm.sendFriendRequest(me, target)
                        },
                        onMessageUser = {
                            val me = myProfile ?: return@ProfileScreen
                            val target = targetProfile ?: return@ProfileScreen
                            mainVm.openConversation(me, target, isFriend = isFriend, isBlocked = isBlocked) { convId ->
                                navController.navigate(NadiRoutes.directChat(convId))
                            }
                        },
                        onSendGift = { gift ->
                            val me = myProfile ?: return@ProfileScreen
                            val target = targetProfile ?: return@ProfileScreen
                            mainVm.sendGift(me, target.userId, target.username, gift)
                        },
                        onToggleBlock = {
                            val target = targetProfile ?: return@ProfileScreen
                            if (isBlocked) mainVm.unblockUser(target.userId)
                            else mainVm.blockUser(target.userId, target.username)
                        },
                        onReportUser = { reason ->
                            mainVm.reportTarget(targetUid, "USER", reason, targetProfile?.username.orEmpty())
                        },
                        onCopiedIdNotice = { mainVm.postBanner("Public ID copied") }
                    )
                }

                composable(NadiRoutes.WALLET) {
                    WalletScreen(
                        myProfile = myProfile,
                        walletState = myWalletState,
                        transactionsState = transactionsState,
                        friendships = friendships,
                        conversations = conversations,
                        onSendGiftToUser = { recipient, gift ->
                            val me = myProfile ?: return@WalletScreen
                            mainVm.sendGift(me, recipient.userId, recipient.username, gift)
                        },
                        onOpenSearch = { navController.navigate(NadiRoutes.SEARCH) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(NadiRoutes.SETTINGS) {
                    SettingsScreen(
                        myProfile = myProfile,
                        localSettings = localSettings,
                        blockedUsers = blockedUsers,
                        onUpdateSettings = { lang, dark, nf, nm, nr, ng ->
                            mainVm.updateSettings(lang, dark, nf, nm, nr, ng)
                        },
                        onUpdateVisibility = { nextVis ->
                            val me = myProfile ?: return@SettingsScreen
                            mainVm.updateProfile(me.username, me.bio, me.age, me.avatarUrl, nextVis)
                        },
                        onUnblockUser = { mainVm.unblockUser(it) },
                        onSignOut = {
                            signOut(credentialManager = credentialManager, scope = scope)
                        },
                        onDeleteAccount = {
                            mainVm.deleteAccount {
                                signOut(credentialManager = credentialManager, scope = scope)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

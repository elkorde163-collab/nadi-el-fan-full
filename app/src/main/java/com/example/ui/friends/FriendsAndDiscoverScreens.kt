package com.example.ui.friends

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalAppStrings
import com.example.model.BlockedUser
import com.example.model.FriendRequest
import com.example.model.Friendship
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.ui.components.NadiAvatar
import com.example.ui.components.NadiConfirmDialog
import com.example.ui.components.NadiEmptyState
import com.example.ui.components.NadiGlassCard
import com.example.ui.components.NadiSectionHeader
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.PrimaryIvory
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SecondaryMist
import com.example.ui.theme.SoftOrchid

@Composable
fun UserSearchScreen(
    myProfile: UserProfile?,
    friendships: List<Friendship>,
    requests: List<FriendRequest>,
    blockedUsers: List<BlockedUser>,
    searchResults: List<UserProfile>,
    isSearching: Boolean,
    hasSubmittedSearch: Boolean,
    onSearchUsers: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSendFriendRequest: (UserProfile) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }
    val blockedIds = remember(blockedUsers) { blockedUsers.map { it.blockedId }.toSet() }
    val visibleResults = remember(searchResults, myProfile?.userId, blockedIds) {
        searchResults.filter { it.userId != myProfile?.userId && it.userId !in blockedIds }
    }

    val submitSearch = {
        keyboardController?.hide()
        onSearchUsers(query)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("search_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.close,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.search,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (strings.isArabic) "بحث دقيق وآمن بالمعرف العام" else "Intentional Exact-ID Lookup",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                NadiGlassCard(elevated = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = {
                                query = it
                                if (it.isBlank()) onClearSearch()
                            },
                            placeholder = {
                                Text(
                                    text = strings.searchUserPlaceholder,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = ChampagneGold)
                            },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = {
                                        query = ""
                                        onClearSearch()
                                    }) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = strings.cancel,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = PrimaryViolet,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("user_search_input")
                        )

                        Button(
                            onClick = submitSearch,
                            enabled = query.trim().length >= 2 && !isSearching,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryViolet,
                                contentColor = PrimaryIvory
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("user_search_submit_button")
                        ) {
                            Icon(Icons.Filled.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.searchSubmitLabel, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (isSearching) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ChampagneGold)
                    }
                }
            } else if (!hasSubmittedSearch) {
                item {
                    NadiGlassCard(borderColor = ChampagneGold.copy(alpha = 0.3f)) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AsyncImage(
                                model = R.drawable.img_privacy_crest,
                                contentDescription = strings.privacy,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(144.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = SoftOrchid, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (strings.isArabic) "خصوصية الحسابات محمية" else "Private Account Discovery",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = strings.searchPrivacyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else if (visibleResults.isEmpty()) {
                item {
                    NadiEmptyState(
                        icon = Icons.Filled.PersonSearch,
                        title = strings.search,
                        description = strings.searchNoResults
                    )
                }
            } else {
                items(visibleResults, key = { it.userId }) { user ->
                    val alreadyFriend = friendships.any { user.userId in it.userIds }
                    val alreadyRequested = requests.any {
                        it.status == "PENDING" && user.userId in it.participantUids
                    }
                    ExactUserResultCard(
                        user = user,
                        alreadyFriend = alreadyFriend,
                        alreadyRequested = alreadyRequested,
                        onOpenProfile = { onOpenUserProfile(user.userId) },
                        onSendFriendRequest = { onSendFriendRequest(user) }
                    )
                }
            }
        }
    }
}

@Composable
fun FriendsScreen(
    myProfile: UserProfile?,
    friendshipsState: UiState<List<Friendship>>,
    requestsState: UiState<List<FriendRequest>>,
    blockedUsers: List<BlockedUser>,
    searchResults: List<UserProfile>,
    isSearching: Boolean,
    hasSubmittedSearch: Boolean,
    onSearchUsers: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSendFriendRequest: (UserProfile) -> Unit,
    onRespondRequest: (FriendRequest, Boolean) -> Unit,
    onMessageFriend: (UserProfile) -> Unit,
    onRemoveFriend: (Friendship) -> Unit,
    onOpenUserProfile: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var friendToRemove by remember { mutableStateOf<Pair<Friendship, String>?>(null) }

    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val requests = (requestsState as? UiState.Success)?.data.orEmpty()
    val incomingPending = requests.filter { it.toUid == myProfile?.userId && it.status == "PENDING" }
    val outgoingPending = requests.filter { it.fromUid == myProfile?.userId && it.status == "PENDING" }
    val blockedIds = remember(blockedUsers) { blockedUsers.map { it.blockedId }.toSet() }
    val filteredSearchResults = remember(searchResults, myProfile?.userId, blockedIds) {
        searchResults.filter { it.userId != myProfile?.userId && it.userId !in blockedIds }
    }

    val submitSearch = {
        keyboardController?.hide()
        onSearchUsers(searchQuery)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "${strings.friends} (${friendships.size})",
                "${strings.requests} (${incomingPending.size})",
                if (strings.isArabic) "بحث بالمعرف" else "Find ID"
            ).forEachIndexed { idx, label ->
                val selected = selectedSubTab == idx
                FilterChip(
                    selected = selected,
                    onClick = { selectedSubTab = idx },
                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PrimaryViolet,
                        selectedLabelColor = PrimaryIvory,
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline,
                        selectedBorderColor = SoftOrchid
                    ),
                    modifier = Modifier.testTag("friends_tab_$idx")
                )
            }
        }

        when (selectedSubTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (friendships.isEmpty()) {
                        item {
                            NadiEmptyState(
                                icon = Icons.Filled.Group,
                                title = strings.friends,
                                description = strings.emptyFriends,
                                actionLabel = if (strings.isArabic) "ابحث عن صديق بالمعرف" else "Search by Public ID",
                                onActionClick = { selectedSubTab = 2 }
                            )
                        }
                    } else {
                        items(friendships, key = { it.id }) { fr ->
                            val otherUid = fr.userIds.firstOrNull { it != myProfile?.userId } ?: return@items
                            val isUser1 = fr.userIds.firstOrNull() == otherUid
                            val otherName = if (isUser1) fr.user1Name else fr.user2Name
                            val otherPublicId = if (isUser1) fr.user1PublicId else fr.user2PublicId
                            val otherAvatar = if (isUser1) fr.user1AvatarUrl else fr.user2AvatarUrl
                            val profileObj = UserProfile(
                                userId = otherUid,
                                username = otherName,
                                publicId = otherPublicId,
                                avatarUrl = otherAvatar
                            )

                            NadiGlassCard(
                                onClick = { onOpenUserProfile(otherUid) },
                                elevated = true
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NadiAvatar(otherName, otherAvatar, size = 50.dp, online = true, goldRing = true)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = otherName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = otherPublicId,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChampagneGold
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMessageFriend(profileObj) },
                                        modifier = Modifier.testTag("friend_message_$otherUid")
                                    ) {
                                        Icon(Icons.Filled.ChatBubble, contentDescription = strings.messageAction, tint = ChampagneGold)
                                    }
                                    IconButton(
                                        onClick = { friendToRemove = fr to otherName }
                                    ) {
                                        Icon(Icons.Filled.PersonRemove, contentDescription = "Remove Friend", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (incomingPending.isEmpty() && outgoingPending.isEmpty()) {
                        item {
                            NadiEmptyState(
                                icon = Icons.Filled.PersonAdd,
                                title = strings.requests,
                                description = if (strings.isArabic) "لا توجد طلبات صداقة معلقة حالياً." else "No pending friend requests right now."
                            )
                        }
                    } else {
                        items(incomingPending, key = { it.id }) { req ->
                            NadiGlassCard(elevated = true) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NadiAvatar(req.fromName, req.fromAvatarUrl, size = 48.dp, goldRing = true)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.fromName, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(req.fromPublicId, color = ChampagneGold, style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(
                                        onClick = { onRespondRequest(req, true) },
                                        modifier = Modifier.testTag("accept_request_${req.id}")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = "Accept", tint = OnlineEmerald)
                                    }
                                    IconButton(
                                        onClick = { onRespondRequest(req, false) },
                                        modifier = Modifier.testTag("reject_request_${req.id}")
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Reject", tint = LiveCrimson)
                                    }
                                }
                            }
                        }
                        items(outgoingPending, key = { it.id }) { req ->
                            NadiGlassCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (strings.isArabic) "${req.toName} • قيد الانتظار" else "${req.toName} • Awaiting response",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = PrimaryViolet.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, SoftOrchid.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = if (strings.isArabic) "معلّق" else "Pending",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SoftOrchid,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        NadiGlassCard(elevated = true) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = {
                                        searchQuery = it
                                        if (it.isBlank()) onClearSearch()
                                    },
                                    placeholder = { Text(strings.searchUserPlaceholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ChampagneGold) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = {
                                                searchQuery = ""
                                                onClearSearch()
                                            }) {
                                                Icon(Icons.Filled.Close, contentDescription = strings.cancel, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = PrimaryViolet,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("friends_search_input")
                                )
                                Button(
                                    onClick = submitSearch,
                                    enabled = searchQuery.trim().length >= 2 && !isSearching,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet, contentColor = PrimaryIvory),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("friends_search_submit")
                                ) {
                                    Text(strings.searchSubmitLabel, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (isSearching) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = ChampagneGold)
                            }
                        }
                    } else if (!hasSubmittedSearch) {
                        item {
                            NadiGlassCard(borderColor = ChampagneGold.copy(alpha = 0.25f)) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    AsyncImage(
                                        model = R.drawable.img_privacy_crest,
                                        contentDescription = strings.privacy,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(126.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = strings.searchPrivacyHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else if (filteredSearchResults.isEmpty()) {
                        item {
                            NadiEmptyState(
                                icon = Icons.Filled.PersonSearch,
                                title = strings.search,
                                description = strings.searchNoResults
                            )
                        }
                    } else {
                        items(filteredSearchResults, key = { it.userId }) { user ->
                            val alreadyFriend = friendships.any { user.userId in it.userIds }
                            val alreadyRequested = requests.any {
                                it.status == "PENDING" && user.userId in it.participantUids
                            }
                            ExactUserResultCard(
                                user = user,
                                alreadyFriend = alreadyFriend,
                                alreadyRequested = alreadyRequested,
                                onOpenProfile = { onOpenUserProfile(user.userId) },
                                onSendFriendRequest = { onSendFriendRequest(user) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (friendToRemove != null) {
        val (friendship, friendName) = friendToRemove!!
        NadiConfirmDialog(
            title = if (strings.isArabic) "إزالة صديق" else "Remove Friend",
            message = if (strings.isArabic) "هل تريد إزالة $friendName من قائمة أصدقائك؟" else "Remove $friendName from your accepted friends circle?",
            confirmText = strings.confirm,
            cancelText = strings.cancel,
            destructive = true,
            onConfirm = {
                friendToRemove = null
                onRemoveFriend(friendship)
            },
            onDismiss = { friendToRemove = null }
        )
    }
}

@Composable
private fun ExactUserResultCard(
    user: UserProfile,
    alreadyFriend: Boolean,
    alreadyRequested: Boolean,
    onOpenProfile: () -> Unit,
    onSendFriendRequest: () -> Unit
) {
    val strings = LocalAppStrings.current
    NadiGlassCard(
        onClick = onOpenProfile,
        elevated = true,
        borderColor = ChampagneGold.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NadiAvatar(user.username, user.avatarUrl, size = 50.dp, online = user.online, goldRing = true)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.username,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${user.publicId} • Lv.${user.level} • ${user.membershipTier}",
                    color = ChampagneGold,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            if (!alreadyFriend && !alreadyRequested) {
                Button(
                    onClick = onSendFriendRequest,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet, contentColor = PrimaryIvory),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("add_friend_${user.userId}")
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.addFriend)
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = PrimaryViolet.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, SoftOrchid.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = if (alreadyFriend) {
                            if (strings.isArabic) "✓ صديق" else "✓ Friend"
                        } else {
                            if (strings.isArabic) "معلّق" else "Pending"
                        },
                        color = SoftOrchid,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DiscoverScreen(
    publicRoomsState: UiState<List<VoiceRoom>>,
    onBack: () -> Unit,
    onOpenRoom: (VoiceRoom) -> Unit,
    onOpenUserSearch: () -> Unit
) {
    val strings = LocalAppStrings.current
    var roomFilter by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = listOf("All", "Music", "Culture", "Fun", "Talk", "Poetry")

    val rooms = (publicRoomsState as? UiState.Success)?.data.orEmpty()
    val matchingRooms = remember(rooms, roomFilter, selectedCategory) {
        rooms.filter { r ->
            (selectedCategory == "All" || r.category == selectedCategory) &&
                (roomFilter.isBlank() || r.title.contains(roomFilter, ignoreCase = true) || r.ownerName.contains(roomFilter, ignoreCase = true))
        }
    }
    val trendingStages = remember(rooms) {
        rooms.sortedByDescending { it.participantCount }.take(5)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("discover_back_button")) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.close,
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.discover,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (strings.isArabic) "استكشاف المجالس الصوتية المباشرة" else "Explore Live Acoustic Stages",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onOpenUserSearch,
                modifier = Modifier.testTag("discover_user_search_button")
            ) {
                Icon(Icons.Filled.PersonSearch, contentDescription = strings.search, tint = SoftOrchid)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                OutlinedTextField(
                    value = roomFilter,
                    onValueChange = { roomFilter = it },
                    placeholder = { Text(strings.searchRoomsPlaceholder, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ChampagneGold) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryViolet,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discover_search_input")
                )
            }

            // Intentional Account Search Callout (NO random account directory exposed)
            item {
                NadiGlassCard(
                    onClick = onOpenUserSearch,
                    borderColor = SoftOrchid.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.PersonSearch, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(26.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (strings.isArabic) "البحث عن عضو بالمعرف العام" else "Find an Account by Public ID",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (strings.isArabic) "الحسابات محمية ولا تظهر تلقائياً" else "Accounts remain private until searched intentionally",
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryMist
                            )
                        }
                        Text("›", style = MaterialTheme.typography.titleLarge, color = ChampagneGold)
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        val selected = selectedCategory == cat
                        val categoryLabel = if (strings.isArabic) {
                            when (cat) {
                                "All" -> "الكل"
                                "Music" -> "موسيقى"
                                "Culture" -> "ثقافة"
                                "Fun" -> "ترفيه"
                                "Talk" -> "حوارات"
                                "Poetry" -> "شعر"
                                else -> cat
                            }
                        } else cat
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = cat },
                            label = { Text(categoryLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryViolet,
                                selectedLabelColor = PrimaryIvory,
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outline,
                                selectedBorderColor = SoftOrchid
                            )
                        )
                    }
                }
            }

            if (trendingStages.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TrendingUp, contentDescription = null, tint = ChampagneGold)
                        Spacer(Modifier.width(8.dp))
                        NadiSectionHeader(title = strings.topStages)
                    }
                }
                items(trendingStages.withIndex().toList(), key = { "trend_${it.value.id}" }) { (idx, room) ->
                    NadiGlassCard(
                        onClick = { onOpenRoom(room) },
                        elevated = true,
                        borderColor = if (idx == 0) ChampagneGold.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "#${idx + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(34.dp)
                            )
                            NadiAvatar(room.ownerName, room.ownerAvatarUrl, size = 44.dp, goldRing = true)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${room.category} • ${room.ownerName}", color = SecondaryMist, style = MaterialTheme.typography.labelSmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Headphones, contentDescription = null, tint = SoftOrchid, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("${room.participantCount}", color = ChampagneGold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            item {
                NadiSectionHeader(title = strings.popularRooms)
            }

            if (matchingRooms.isEmpty()) {
                item {
                    NadiEmptyState(
                        icon = Icons.Filled.Explore,
                        title = strings.discover,
                        description = strings.emptyRooms
                    )
                }
            } else {
                items(matchingRooms, key = { "room_${it.id}" }) { room ->
                    NadiGlassCard(onClick = { onOpenRoom(room) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NadiAvatar(room.ownerName, room.ownerAvatarUrl, size = 48.dp, goldRing = true)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${room.category} • ${room.participantCount} ${strings.listeners}", color = ChampagneGold, style = MaterialTheme.typography.labelSmall)
                            }
                            Icon(Icons.Filled.Mic, contentDescription = null, tint = SoftOrchid, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

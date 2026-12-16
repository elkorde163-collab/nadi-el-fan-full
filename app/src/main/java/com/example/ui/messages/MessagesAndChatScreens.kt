package com.example.ui.messages

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.audio.VoiceRecorderManager
import com.example.core.LocalAppStrings
import com.example.model.ChatGroup
import com.example.model.Conversation
import com.example.model.FriendRequest
import com.example.model.Friendship
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.NadiAvatar
import com.example.ui.components.NadiEmptyState
import com.example.ui.components.NadiGlassCard
import com.example.ui.components.NadiSectionHeader
import com.example.ui.theme.AubergineSurface
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElevatedAubergine
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.PrimaryIvory
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SecondaryMist
import com.example.ui.theme.SoftOrchid
import com.example.ui.theme.VelvetBorder
import com.example.ui.viewmodel.DirectChatViewModel
import com.example.ui.viewmodel.GroupChatViewModel
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

private fun formatClockTime(ts: Timestamp?): String {
    if (ts == null) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(ts.toDate())
}

@Composable
fun MessagesScreen(
    myProfile: UserProfile?,
    conversationsState: UiState<List<Conversation>>,
    groupsState: UiState<List<ChatGroup>>,
    requestsState: UiState<List<FriendRequest>>,
    friendships: List<Friendship>,
    onOpenConversation: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onCreateGroup: (name: String, description: String, memberUids: List<String>) -> Unit,
    onRespondRequest: (FriendRequest, Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val requests = (requestsState as? UiState.Success)?.data.orEmpty()
        .filter { it.toUid == myProfile?.userId && it.status == "PENDING" }

    Column(modifier = Modifier.fillMaxSize()) {
        NadiSectionHeader(
            title = if (strings.isArabic) "مساحة التواصل" else "Your Conversations",
            subtitle = if (strings.isArabic) {
                "محادثاتك الخاصة ومجموعاتك وطلبات التواصل"
            } else {
                "Private chats, groups and connection requests"
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                listOf(strings.chats, strings.groups, "${strings.requests} (${requests.size})").forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    FilterChip(
                        selected = selected,
                        onClick = { selectedTab = idx },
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
                        modifier = Modifier.testTag("messages_tab_$idx")
                    )
                }
            }
            IconButton(
                onClick = { showCreateGroupDialog = true },
                modifier = Modifier.testTag("messages_new_group_button")
            ) {
                Icon(Icons.Filled.GroupAdd, contentDescription = strings.newGroup, tint = ChampagneGold)
            }
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (conversations.isEmpty()) {
                        item {
                            NadiEmptyState(
                                icon = Icons.Filled.ChatBubble,
                                title = strings.chats,
                                description = strings.emptyChats
                            )
                        }
                    } else {
                        items(conversations, key = { it.id }) { conv ->
                            val isMeUser1 = conv.user1Id == myProfile?.userId
                            val otherName = if (isMeUser1) conv.user2Name else conv.user1Name
                            val otherAvatar = if (isMeUser1) conv.user2AvatarUrl else conv.user1AvatarUrl
                            val hasUnread = conv.lastSenderId.isNotBlank() && conv.lastSenderId != myProfile?.userId
                            NadiGlassCard(
                                onClick = { onOpenConversation(conv.id) },
                                elevated = hasUnread,
                                borderColor = if (hasUnread) PrimaryViolet.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.testTag("conversation_row_${conv.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NadiAvatar(otherName, otherAvatar, size = 50.dp, online = true, goldRing = hasUnread)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = otherName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            val timeLabel = formatClockTime(conv.updatedAt)
                                            if (timeLabel.isNotBlank()) {
                                                Text(
                                                    text = timeLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (hasUnread) ChampagneGold else SecondaryMist
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(2.dp))
                                        val previewText = when (conv.lastMessageType) {
                                            "VOICE" -> if (strings.isArabic) "🎙 رسالة صوتية" else "🎙 Voice message"
                                            "IMAGE" -> if (strings.isArabic) "🖼 صورة مرفقة" else "🖼 Photo attachment"
                                            else -> conv.lastMessageText.ifBlank {
                                                if (strings.isArabic) "اضغط لبدء المحادثة" else "Tap to start chatting"
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = previewText,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (hasUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (hasUnread) {
                                                Spacer(Modifier.width(8.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(9.dp)
                                                        .clip(CircleShape)
                                                        .background(PrimaryViolet)
                                                )
                                            }
                                        }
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
                    if (groups.isEmpty()) {
                        item {
                            NadiEmptyState(
                                icon = Icons.Filled.Group,
                                title = strings.groups,
                                description = if (strings.isArabic) "لا توجد مجموعات محادثة بعد. أنشئ مجموعة لأصدقائك." else "No group salons yet. Create an intimate group for your friends.",
                                actionLabel = strings.newGroup,
                                onActionClick = { showCreateGroupDialog = true }
                            )
                        }
                    } else {
                        items(groups, key = { it.id }) { grp ->
                            NadiGlassCard(
                                onClick = { onOpenGroup(grp.id) },
                                elevated = true,
                                modifier = Modifier.testTag("group_row_${grp.id}")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NadiAvatar(grp.name, grp.avatarUrl, size = 50.dp, goldRing = true)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(grp.name, style = MaterialTheme.typography.titleMedium, color = ChampagneGold, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = if (grp.lastSenderName.isNotBlank()) "${grp.lastSenderName}: ${grp.lastMessageText}" else grp.description.ifBlank { "Group Conversation" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = PrimaryViolet.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, SoftOrchid.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "${grp.memberUids.size}",
                                            color = SoftOrchid,
                                            style = MaterialTheme.typography.labelSmall,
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
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (requests.isEmpty()) {
                        item {
                            NadiEmptyState(
                                icon = Icons.Filled.PersonAdd,
                                title = strings.requests,
                                description = if (strings.isArabic) "لا توجد طلبات صداقة واردة حالياً." else "No incoming friend requests right now."
                            )
                        }
                    } else {
                        items(requests, key = { it.id }) { req ->
                            NadiGlassCard(elevated = true) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NadiAvatar(req.fromName, req.fromAvatarUrl, size = 46.dp, goldRing = true)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.fromName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                                        Text(req.fromPublicId, color = ChampagneGold, style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { onRespondRequest(req, true) }) {
                                        Icon(Icons.Filled.Check, contentDescription = "Accept", tint = OnlineEmerald)
                                    }
                                    IconButton(onClick = { onRespondRequest(req, false) }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Decline", tint = LiveCrimson)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateGroupDialog && myProfile != null) {
        var groupName by remember { mutableStateOf("") }
        var groupDesc by remember { mutableStateOf("") }
        val selectedMembers = remember { mutableStateListOf<String>() }

        AlertDialog(
            onDismissRequest = { showCreateGroupDialog = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(strings.newGroup, color = ChampagneGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text(if (strings.isArabic) "اسم المجموعة" else "Group Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryViolet,
                            unfocusedBorderColor = VelvetBorder,
                            focusedTextColor = PrimaryIvory,
                            unfocusedTextColor = PrimaryIvory
                        )
                    )
                    OutlinedTextField(
                        value = groupDesc,
                        onValueChange = { groupDesc = it },
                        label = { Text(if (strings.isArabic) "الوصف" else "Description") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryViolet,
                            unfocusedBorderColor = VelvetBorder,
                            focusedTextColor = PrimaryIvory,
                            unfocusedTextColor = PrimaryIvory
                        )
                    )
                    if (friendships.isNotEmpty()) {
                        Text(
                            text = if (strings.isArabic) "إضافة أصدقاء" else "Add Accepted Friends",
                            color = SoftOrchid,
                            style = MaterialTheme.typography.labelMedium
                        )
                        friendships.take(8).forEach { fr ->
                            val otherUid = fr.userIds.firstOrNull { it != myProfile.userId } ?: return@forEach
                            val otherName = if (fr.userIds.firstOrNull() == otherUid) fr.user1Name else fr.user2Name
                            val checked = otherUid in selectedMembers
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (checked) selectedMembers.remove(otherUid) else selectedMembers.add(otherUid)
                                    }
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it) selectedMembers.add(otherUid) else selectedMembers.remove(otherUid)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = PrimaryViolet, checkmarkColor = PrimaryIvory)
                                )
                                Text(otherName, color = PrimaryIvory)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (groupName.trim().length >= 2) {
                            showCreateGroupDialog = false
                            onCreateGroup(groupName, groupDesc, selectedMembers.toList())
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                ) { Text(if (strings.isArabic) "إنشاء" else "Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateGroupDialog = false }) { Text(strings.cancel, color = SecondaryMist) }
            }
        )
    }
}

@Composable
fun DirectChatScreen(
    myProfile: UserProfile?,
    viewModel: DirectChatViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val conversation by viewModel.conversation.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val recorder = remember(context) { VoiceRecorderManager(context) }

    var input by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isRecording = recorder.startRecording()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val conv = conversation
        if (uri != null && conv != null && myProfile != null) {
            viewModel.sendMessage(
                sender = myProfile,
                participantUids = conv.participantUids,
                text = "Photo attachment",
                type = "IMAGE",
                mediaUrl = uri.toString()
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopPlayback()
            if (isRecording) recorder.stopRecording()
        }
    }

    LaunchedEffect(messages.size, myProfile?.userId) {
        val uid = myProfile?.userId ?: return@LaunchedEffect
        messages.filter { it.senderId != uid && uid !in it.readBy }.forEach { msg ->
            viewModel.markRead(msg.id)
        }
    }

    val otherName = conversation?.let {
        if (it.user1Id == myProfile?.userId) it.user2Name else it.user1Name
    } ?: "Chat"
    val otherAvatar = conversation?.let {
        if (it.user1Id == myProfile?.userId) it.user2AvatarUrl else it.user1AvatarUrl
    }.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Surface(
            color = MidnightViolet,
            border = BorderStroke(1.dp, VelvetBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("direct_chat_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = PrimaryIvory)
                }
                NadiAvatar(otherName, otherAvatar, size = 42.dp, online = true, goldRing = true)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(otherName, style = MaterialTheme.typography.titleMedium, color = PrimaryIvory, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = OnlineEmerald, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (strings.isArabic) "محادثة خاصة محمية" else "Private Protected Chat",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnlineEmerald
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    NadiEmptyState(
                        icon = Icons.Filled.ChatBubble,
                        title = otherName,
                        description = if (strings.isArabic) "ابدأ المحادثة بنص أو صورة أو رسالة صوتية." else "Send a message, photo, or voice note to start the conversation."
                    )
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderId == myProfile?.userId
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 20.dp,
                                topEnd = 20.dp,
                                bottomStart = if (isMine) 20.dp else 6.dp,
                                bottomEnd = if (isMine) 6.dp else 20.dp
                            ),
                            color = if (isMine) PrimaryViolet else AubergineSurface,
                            border = BorderStroke(
                                1.dp,
                                if (isMine) SoftOrchid.copy(alpha = 0.35f) else VelvetBorder
                            ),
                            modifier = Modifier.widthIn(max = 296.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                if (msg.type == "IMAGE" && msg.mediaUrl.isNotBlank() && !msg.deleted) {
                                    AsyncImage(
                                        model = msg.mediaUrl,
                                        contentDescription = "Shared photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(168.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { previewImageUrl = msg.mediaUrl }
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                if (msg.type == "VOICE" && !msg.deleted) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ObsidianBg.copy(alpha = 0.32f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                if (playingId == msg.id) {
                                                    recorder.stopPlayback()
                                                    playingId = null
                                                } else if (msg.mediaUrl.isNotBlank()) {
                                                    playingId = msg.id
                                                    recorder.playLocalOrRemote(msg.mediaUrl) { playingId = null }
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (playingId == msg.id) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                contentDescription = "Play voice message",
                                                tint = ChampagneGold
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (strings.isArabic) "رسالة صوتية • ${msg.audioDurationSec}ث" else "Voice Note • ${msg.audioDurationSec}s",
                                                color = PrimaryIvory,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = msg.text,
                                        color = if (msg.deleted) SecondaryMist else PrimaryIvory,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val timeStr = formatClockTime(msg.createdAt)
                                    if (timeStr.isNotBlank()) {
                                        Text(
                                            text = timeStr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PrimaryIvory.copy(alpha = 0.65f)
                                        )
                                    }
                                    if (isMine && !msg.deleted) {
                                        Spacer(Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(20.dp)
                                                .clickable { viewModel.deleteMessage(msg.id) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "Delete message",
                                                tint = PrimaryIvory.copy(alpha = 0.72f),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        val isRead = msg.readBy.size >= 2
                                        Icon(
                                            imageVector = Icons.Filled.DoneAll,
                                            contentDescription = if (isRead) "Read" else "Delivered",
                                            tint = if (isRead) ChampagneGold else PrimaryIvory.copy(alpha = 0.7f),
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MidnightViolet,
            border = BorderStroke(1.dp, VelvetBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("chat_photo_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = "Send photo", tint = ChampagneGold)
                }
                IconButton(
                    onClick = {
                        val conv = conversation ?: return@IconButton
                        val profile = myProfile ?: return@IconButton
                        if (isRecording) {
                            val (file, dur) = recorder.stopRecording()
                            isRecording = false
                            if (file != null) {
                                viewModel.sendMessage(
                                    sender = profile,
                                    participantUids = conv.participantUids,
                                    text = "Voice message",
                                    type = "VOICE",
                                    mediaUrl = file.absolutePath,
                                    audioDurationSec = dur
                                )
                            }
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                isRecording = recorder.startRecording()
                            } else {
                                micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier.testTag("chat_voice_button")
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = "Record voice",
                        tint = if (isRecording) LiveCrimson else SoftOrchid
                    )
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = {
                        Text(
                            text = if (isRecording) {
                                if (strings.isArabic) "جارٍ التسجيل الصوتي..." else "Recording voice..."
                            } else {
                                strings.typeMessage
                            },
                            color = SecondaryMist
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryViolet,
                        unfocusedBorderColor = VelvetBorder,
                        focusedTextColor = PrimaryIvory,
                        unfocusedTextColor = PrimaryIvory,
                        focusedContainerColor = AubergineSurface,
                        unfocusedContainerColor = AubergineSurface
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = PrimaryViolet,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            val conv = conversation
                            val profile = myProfile
                            if (input.isNotBlank() && conv != null && profile != null) {
                                viewModel.sendMessage(profile, conv.participantUids, input)
                                input = ""
                            }
                        }
                        .testTag("chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = PrimaryIvory)
                    }
                }
            }
        }
    }

    if (previewImageUrl != null) {
        ImagePreviewDialog(imageUrl = previewImageUrl!!, onDismiss = { previewImageUrl = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupChatScreen(
    myProfile: UserProfile?,
    friendships: List<Friendship>,
    viewModel: GroupChatViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val group by viewModel.group.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val recorder = remember(context) { VoiceRecorderManager(context) }

    var input by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var showGroupInfoSheet by remember { mutableStateOf(false) }
    var previewImageUrl by remember { mutableStateOf<String?>(null) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) isRecording = recorder.startRecording()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val grp = group
        if (uri != null && grp != null && myProfile != null) {
            viewModel.sendMessage(grp, myProfile, "Photo", "IMAGE", uri.toString())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopPlayback()
            if (isRecording) recorder.stopRecording()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Surface(color = MidnightViolet, border = BorderStroke(1.dp, VelvetBorder)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = PrimaryIvory)
                }
                NadiAvatar(group?.name ?: "Group", group?.avatarUrl.orEmpty(), size = 42.dp, goldRing = true)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(group?.name ?: "Group Chat", style = MaterialTheme.typography.titleMedium, color = ChampagneGold, fontWeight = FontWeight.Bold)
                    Text("${group?.memberUids?.size ?: 0} members", style = MaterialTheme.typography.labelSmall, color = SecondaryMist)
                }
                IconButton(
                    onClick = { showGroupInfoSheet = true },
                    modifier = Modifier.testTag("group_info_button")
                ) {
                    Icon(Icons.Filled.Info, contentDescription = "Group Info", tint = SoftOrchid)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isMine = msg.senderId == myProfile?.userId
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                ) {
                    if (!isMine) {
                        Text(
                            text = msg.senderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold,
                            modifier = Modifier.padding(start = 6.dp, bottom = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isMine) 18.dp else 6.dp,
                            bottomEnd = if (isMine) 6.dp else 18.dp
                        ),
                        color = if (isMine) PrimaryViolet else AubergineSurface,
                        border = BorderStroke(1.dp, if (isMine) SoftOrchid.copy(alpha = 0.35f) else VelvetBorder),
                        modifier = Modifier.widthIn(max = 296.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            if (msg.type == "IMAGE" && msg.mediaUrl.isNotBlank()) {
                                AsyncImage(
                                    model = msg.mediaUrl,
                                    contentDescription = "Group photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(156.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { previewImageUrl = msg.mediaUrl }
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            if (msg.type == "VOICE") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ObsidianBg.copy(alpha = 0.32f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (playingId == msg.id) {
                                                recorder.stopPlayback()
                                                playingId = null
                                            } else if (msg.mediaUrl.isNotBlank()) {
                                                playingId = msg.id
                                                recorder.playLocalOrRemote(msg.mediaUrl) { playingId = null }
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (playingId == msg.id) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                            contentDescription = "Play voice message",
                                            tint = ChampagneGold
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (strings.isArabic) "رسالة صوتية • ${msg.audioDurationSec}ث" else "Voice Note • ${msg.audioDurationSec}s",
                                            color = PrimaryIvory,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = msg.text,
                                    color = PrimaryIvory,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            val timeStr = formatClockTime(msg.createdAt)
                            if (timeStr.isNotBlank()) {
                                Text(
                                    text = timeStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryIvory.copy(alpha = 0.65f),
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(color = MidnightViolet, border = BorderStroke(1.dp, VelvetBorder)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) {
                    Icon(Icons.Filled.Image, contentDescription = "Photo", tint = ChampagneGold)
                }
                IconButton(onClick = {
                    val grp = group ?: return@IconButton
                    val profile = myProfile ?: return@IconButton
                    if (isRecording) {
                        val (file, dur) = recorder.stopRecording()
                        isRecording = false
                        if (file != null) {
                            viewModel.sendMessage(grp, profile, "Voice note", "VOICE", file.absolutePath, dur)
                        }
                    } else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) isRecording = recorder.startRecording()
                        else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = "Voice",
                        tint = if (isRecording) LiveCrimson else SoftOrchid
                    )
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(strings.typeMessage, color = SecondaryMist) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryViolet,
                        unfocusedBorderColor = VelvetBorder,
                        focusedTextColor = PrimaryIvory,
                        unfocusedTextColor = PrimaryIvory,
                        focusedContainerColor = AubergineSurface,
                        unfocusedContainerColor = AubergineSurface
                    ),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = CircleShape,
                    color = PrimaryViolet,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            val grp = group
                            val profile = myProfile
                            if (input.isNotBlank() && grp != null && profile != null) {
                                viewModel.sendMessage(grp, profile, input)
                                input = ""
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = PrimaryIvory)
                    }
                }
            }
        }
    }

    if (showGroupInfoSheet && group != null && myProfile != null) {
        val grp = group!!
        val isAdmin = grp.ownerId == myProfile.userId || myProfile.userId in grp.adminUids
        ModalBottomSheet(
            onDismissRequest = { showGroupInfoSheet = false },
            containerColor = MidnightViolet,
            contentColor = PrimaryIvory
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(grp.name, style = MaterialTheme.typography.titleLarge, color = ChampagneGold, fontWeight = FontWeight.Bold)
                if (grp.description.isNotBlank()) {
                    Text(grp.description, style = MaterialTheme.typography.bodySmall, color = SecondaryMist)
                }
                Text(
                    text = if (strings.isArabic) "عدد الأعضاء: ${grp.memberUids.size}" else "Members (${grp.memberUids.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = SoftOrchid
                )
                if (isAdmin) {
                    val addableFriends = friendships.filter { fr ->
                        val other = fr.userIds.firstOrNull { it != myProfile.userId }
                        other != null && other !in grp.memberUids
                    }
                    if (addableFriends.isNotEmpty()) {
                        Text(
                            text = if (strings.isArabic) "إضافة أصدقاء إلى المجموعة" else "Add Friends to Group",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChampagneGold
                        )
                        addableFriends.take(6).forEach { fr ->
                            val otherUid = fr.userIds.first { it != myProfile.userId }
                            val otherName = if (fr.userIds.firstOrNull() == otherUid) fr.user1Name else fr.user2Name
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ElevatedAubergine,
                                border = BorderStroke(1.dp, VelvetBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.updateMembers(grp, (grp.memberUids + otherUid).distinct())
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(otherName, color = PrimaryIvory)
                                    Icon(Icons.Filled.Add, contentDescription = "Add", tint = ChampagneGold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (previewImageUrl != null) {
        ImagePreviewDialog(imageUrl = previewImageUrl!!, onDismiss = { previewImageUrl = null })
    }
}

@Composable
private fun ImagePreviewDialog(imageUrl: String, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianBg,
            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f))
        ) {
            Box(modifier = Modifier.padding(8.dp)) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Full photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = PrimaryIvory)
                }
            }
        }
    }
}

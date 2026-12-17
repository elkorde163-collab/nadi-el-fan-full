package com.example.ui.rooms

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.FrontHand
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.VoiceConnectionState
import com.example.core.LocalAppStrings
import com.example.model.Friendship
import com.example.model.GiftItem
import com.example.model.RoomParticipant
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.ui.components.GiftBurstOverlay
import com.example.ui.components.GiftPickerModalSheet
import com.example.ui.components.NadiAvatar
import com.example.ui.components.NadiConfirmDialog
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
import com.example.ui.viewmodel.VoiceRoomViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveVoiceRoomScreen(
    roomId: String,
    passcode: String,
    myProfile: UserProfile?,
    coinBalance: Long,
    friendships: List<Friendship>,
    viewModel: VoiceRoomViewModel,
    onParticipantsObserved: (List<String>) -> Unit,
    onOpenParticipantProfile: (String) -> Unit,
    onSendGift: (recipientId: String, recipientName: String, gift: GiftItem, room: VoiceRoom) -> Unit,
    onReportRoom: (VoiceRoom, String) -> Unit,
    onExitRoom: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val roomState by viewModel.roomState.collectAsStateWithLifecycle()
    val participants by viewModel.participants.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val giftBurst by viewModel.activeGiftBurst.collectAsStateWithLifecycle()
    val notice by viewModel.roomNotice.collectAsStateWithLifecycle()

    var chatInput by remember { mutableStateOf("") }
    var pendingMicEnable by remember { mutableStateOf(false) }
    var showAdminSheet by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var showInviteSheet by remember { mutableStateOf(false) }
    var giftTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedParticipant by remember { mutableStateOf<RoomParticipant?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionChanged(granted)
        if (!granted) pendingMicEnable = false
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onMicPermissionChanged(granted)
        if (!granted) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val room = (roomState as? UiState.Success)?.data
    val me = participants.firstOrNull { it.userId == myProfile?.userId }

    LaunchedEffect(pendingMicEnable, me, viewModel.hasMicPermission.value) {
        if (pendingMicEnable && viewModel.hasMicPermission.value) {
            pendingMicEnable = false
            if (me != null && me.role != "LISTENER" && me.seatIndex >= 0) {
                viewModel.toggleMute(me)
            } else {
                viewModel.toggleRaiseHand(me)
            }
        }
    }

    LaunchedEffect(participants) {
        if (participants.isNotEmpty()) {
            onParticipantsObserved(participants.map { it.userId })
        }
    }

    LaunchedEffect(room?.id, myProfile?.userId) {
        if (room != null && myProfile != null) {
            viewModel.joinRoomIfNeeded(room, myProfile, passcode)
        }
    }

    LaunchedEffect(me?.role, me?.seatIndex, me?.muted) {
        viewModel.syncParticipantRoleToAudio(me)
    }

    BackHandler {
        if (room != null) showLeaveConfirm = true else onExitRoom()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ObsidianBg, MidnightViolet, Color(0xFF1A1036), ObsidianBg)
                )
            )
            .safeDrawingPadding()
    ) {
        when (val st = roomState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ChampagneGold)
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(st.message, color = LiveCrimson)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onExitRoom) { Text(strings.close) }
                }
            }
            is UiState.Success -> {
                val activeRoom = st.data
                if (activeRoom == null) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Room ended or unavailable", color = SecondaryMist)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onExitRoom) { Text(strings.close) }
                    }
                } else {
                    val isOwner = activeRoom.ownerId == myProfile?.userId
                    val isAdmin = isOwner || (myProfile?.userId in activeRoom.adminUids)
                    val hostParticipant = participants.firstOrNull { it.userId == activeRoom.ownerId }
                    val seatedSpeakers = participants.filter { it.userId != activeRoom.ownerId && it.seatIndex >= 0 }
                    val listenersList = participants.filter { it.role == "LISTENER" || it.seatIndex < 0 }
                    val raisedHands = participants.filter { it.handRaised }

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Luxury Stage Top Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MidnightViolet.copy(alpha = 0.92f))
                                .border(
                                    1.dp,
                                    ChampagneGold.copy(alpha = 0.26f),
                                    RoundedCornerShape(20.dp)
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { showLeaveConfirm = true },
                                modifier = Modifier.testTag("room_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = strings.leave,
                                    tint = PrimaryIvory
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeRoom.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrimaryIvory,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${participants.size.coerceAtLeast(1)} ${strings.listeners} • ${audioState.statusDetail}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftOrchid,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = if (audioState.connectionState == VoiceConnectionState.CONNECTED_AGORA) {
                                    OnlineEmerald.copy(alpha = 0.2f)
                                } else {
                                    PrimaryViolet.copy(alpha = 0.25f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (audioState.connectionState == VoiceConnectionState.CONNECTED_AGORA) {
                                        OnlineEmerald
                                    } else {
                                        PrimaryViolet
                                    }
                                ),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (audioState.connectionState == VoiceConnectionState.CONNECTED_AGORA) {
                                        "● Agora"
                                    } else {
                                        strings.liveNow
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (audioState.connectionState == VoiceConnectionState.CONNECTED_AGORA) {
                                        OnlineEmerald
                                    } else {
                                        PrimaryIvory
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            IconButton(onClick = { showDetailsSheet = true }) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = strings.roomDetails,
                                    tint = SoftOrchid
                                )
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { showAdminSheet = true },
                                    modifier = Modifier.testTag("room_admin_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = strings.roomManagement,
                                        tint = ChampagneGold
                                    )
                                }
                            } else {
                                IconButton(onClick = { showReportDialog = true }) {
                                    Icon(
                                        imageVector = Icons.Filled.Report,
                                        contentDescription = "Report Room",
                                        tint = SecondaryMist
                                    )
                                }
                            }
                        }

                        // Announcement banner
                        if (activeRoom.announcement.isNotBlank()) {
                            Surface(
                                color = AubergineSurface.copy(alpha = 0.9f),
                                border = BorderStroke(1.dp, VelvetBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Campaign,
                                        contentDescription = null,
                                        tint = ChampagneGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = activeRoom.announcement,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ChampagneGold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (notice != null) {
                            Surface(
                                color = PrimaryViolet.copy(alpha = 0.24f),
                                border = BorderStroke(1.dp, SoftOrchid.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.clearNotice() },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = notice ?: "",
                                    color = PrimaryIvory,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        // Host Spotlight Stage
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val hostSpeaking = hostParticipant?.speaking == true ||
                                (isOwner && audioState.isSpeaking)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        if (!isOwner && hostParticipant != null) {
                                            selectedParticipant = hostParticipant
                                        } else if (!isOwner) {
                                            onOpenParticipantProfile(activeRoom.ownerId)
                                        }
                                    }
                            ) {
                                NadiAvatar(
                                    name = activeRoom.ownerName,
                                    avatarUrl = activeRoom.ownerAvatarUrl,
                                    size = 78.dp,
                                    speaking = hostSpeaking,
                                    goldRing = true
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                color = ChampagneGold,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "👑 ${strings.host} • ${activeRoom.ownerName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianBg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                                )
                            }
                            if (isOwner && !audioState.isMuted) {
                                LinearProgressIndicator(
                                    progress = { audioState.localMicLevel.coerceIn(0.05f, 1f) },
                                    modifier = Modifier
                                        .padding(top = 5.dp)
                                        .width(96.dp)
                                        .height(3.dp)
                                        .clip(CircleShape),
                                    color = ChampagneGold,
                                    trackColor = AubergineSurface
                                )
                            }
                        }

                        // Speaker Seats Grid
                        val totalSeats = (activeRoom.seatCount.toInt() - 1).coerceIn(3, 8)
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.height(178.dp)
                        ) {
                            items(totalSeats) { index ->
                                val seatIdx = index + 1
                                val occupant = seatedSpeakers.firstOrNull { it.seatIndex.toInt() == seatIdx }
                                    ?: seatedSpeakers.getOrNull(index)
                                if (occupant != null) {
                                    val speaking = occupant.speaking ||
                                        (occupant.userId == myProfile?.userId && audioState.isSpeaking)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedParticipant = occupant }
                                            .padding(2.dp)
                                    ) {
                                        Box {
                                            NadiAvatar(
                                                name = occupant.username,
                                                avatarUrl = occupant.avatarUrl,
                                                size = 54.dp,
                                                speaking = speaking,
                                                goldRing = occupant.role == "ADMIN"
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = if (occupant.muted) LiveCrimson else OnlineEmerald,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .size(18.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (occupant.muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                                        contentDescription = null,
                                                        tint = PrimaryIvory,
                                                        modifier = Modifier.size(11.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = occupant.username,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PrimaryIvory,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                if (index == totalSeats - 1) {
                                                    showInviteSheet = true
                                                } else if (isAdmin && raisedHands.isNotEmpty()) {
                                                    viewModel.promoteToSpeaker(activeRoom, raisedHands.first().userId, seatIdx)
                                                } else if (!isAdmin && me?.role == "LISTENER") {
                                                    viewModel.toggleRaiseHand(me)
                                                }
                                            }
                                            .padding(2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(54.dp)
                                                .clip(CircleShape)
                                                .background(AubergineSurface.copy(alpha = 0.85f))
                                                .border(1.dp, VelvetBorder, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (index == totalSeats - 1) Icons.Filled.PersonAdd else Icons.Filled.Mic,
                                                contentDescription = strings.invite,
                                                tint = SoftOrchid,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = if (index == totalSeats - 1) strings.invite else "Seat $seatIdx",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SecondaryMist
                                        )
                                    }
                                }
                            }
                        }

                        // Raised Hands Queue
                        if (isAdmin && raisedHands.isNotEmpty()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(raisedHands, key = { it.userId }) { req ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = PrimaryViolet.copy(alpha = 0.25f),
                                        border = BorderStroke(1.dp, ChampagneGold),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                val nextSeat = (1..8).firstOrNull { s ->
                                                    seatedSpeakers.none { it.seatIndex.toInt() == s }
                                                } ?: 1
                                                viewModel.promoteToSpeaker(activeRoom, req.userId, nextSeat)
                                            }
                                    ) {
                                        Text(
                                            text = "✋ Approve ${req.username}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChampagneGold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Listeners Strip
                        if (listenersList.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${strings.listeners} (${listenersList.size}): ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryMist
                                )
                                Text(
                                    text = listenersList.take(5).joinToString(", ") { it.username },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftOrchid,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Acoustic Control Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(MidnightViolet.copy(alpha = 0.78f))
                                .border(
                                    1.dp,
                                    ChampagneGold.copy(alpha = 0.18f),
                                    RoundedCornerShape(22.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isSpeaker = me != null && me.role != "LISTENER" && me.seatIndex >= 0
                            RoomControlAction(
                                icon = if (audioState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                label = if (audioState.isMuted) strings.unmute else strings.mute,
                                active = !audioState.isMuted && isSpeaker,
                                tint = if (!audioState.isMuted && isSpeaker) OnlineEmerald else PrimaryIvory,
                                testTag = "room_mute_button",
                                onClick = {
                                    if (!isSpeaker) {
                                        viewModel.toggleRaiseHand(me)
                                    } else if (!viewModel.hasMicPermission.value) {
                                        pendingMicEnable = true
                                        micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.toggleMute(me)
                                    }
                                }
                            )
                            RoomControlAction(
                                icon = if (audioState.isSpeakerphoneOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.PhoneInTalk,
                                label = if (audioState.isSpeakerphoneOn) strings.speaker else strings.earpiece,
                                active = audioState.isSpeakerphoneOn,
                                tint = ChampagneGold,
                                testTag = "room_speaker_button",
                                onClick = { viewModel.toggleSpeakerphone() }
                            )
                            RoomControlAction(
                                icon = Icons.Filled.FrontHand,
                                label = if (me?.handRaised == true) strings.lowerHand else strings.raiseHand,
                                active = me?.handRaised == true,
                                tint = if (me?.handRaised == true) ChampagneGold else PrimaryIvory,
                                testTag = "room_raise_hand_button",
                                onClick = { viewModel.toggleRaiseHand(me) }
                            )
                            RoomControlAction(
                                icon = Icons.Filled.CardGiftcard,
                                label = strings.sendGift,
                                active = false,
                                tint = ChampagneGold,
                                testTag = "room_gift_button",
                                onClick = {
                                    val defaultTarget = if (activeRoom.ownerId != myProfile?.userId) {
                                        activeRoom.ownerId to activeRoom.ownerName
                                    } else {
                                        participants.firstOrNull { it.userId != myProfile?.userId }
                                            ?.let { it.userId to it.username }
                                    }
                                    if (defaultTarget != null) {
                                        giftTarget = defaultTarget
                                    }
                                }
                            )
                            RoomControlAction(
                                icon = Icons.AutoMirrored.Filled.ExitToApp,
                                label = strings.leave,
                                active = true,
                                containerColor = LiveCrimson,
                                tint = PrimaryIvory,
                                testTag = "room_leave_button",
                                onClick = { showLeaveConfirm = true }
                            )
                        }

                        // Live Room Chat Feed
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = when (msg.type) {
                                        "GIFT" -> ChampagneGold.copy(alpha = 0.16f)
                                        "ANNOUNCEMENT" -> PrimaryViolet.copy(alpha = 0.22f)
                                        else -> AubergineSurface.copy(alpha = 0.85f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (msg.type == "GIFT") ChampagneGold.copy(alpha = 0.45f) else VelvetBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${msg.senderName}: ",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ChampagneGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PrimaryIvory
                                        )
                                    }
                                }
                            }
                        }

                        // Chat Composer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = chatInput,
                                onValueChange = { chatInput = it },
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
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("room_chat_input")
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = PrimaryViolet,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (chatInput.isNotBlank() && myProfile != null) {
                                            viewModel.sendRoomChat(activeRoom, myProfile, chatInput)
                                            chatInput = ""
                                        }
                                    }
                                    .testTag("room_chat_send_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send",
                                        tint = PrimaryIvory
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp)) {
                        GiftBurstOverlay(giftBurst)
                    }

                    if (giftTarget != null && myProfile != null) {
                        val (recId, recName) = giftTarget!!
                        GiftPickerModalSheet(
                            recipientName = recName,
                            coinBalance = coinBalance,
                            onDismiss = { giftTarget = null },
                            onSendGift = { gift ->
                                giftTarget = null
                                onSendGift(recId, recName, gift, activeRoom)
                                viewModel.triggerGiftBurst(myProfile.username, recName, gift)
                            }
                        )
                    }

                    if (selectedParticipant != null) {
                        val target = selectedParticipant!!
                        val isTargetSelf = target.userId == myProfile?.userId
                        ModalBottomSheet(
                            onDismissRequest = { selectedParticipant = null },
                            containerColor = MidnightViolet,
                            contentColor = PrimaryIvory
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NadiAvatar(target.username, target.avatarUrl, size = 52.dp, goldRing = true)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(target.username, style = MaterialTheme.typography.titleMedium, color = ChampagneGold, fontWeight = FontWeight.Bold)
                                        Text("${target.publicId} • ${target.role}", style = MaterialTheme.typography.labelSmall, color = SecondaryMist)
                                    }
                                }
                                if (!isTargetSelf) {
                                    OutlinedButton(
                                        onClick = {
                                            selectedParticipant = null
                                            onOpenParticipantProfile(target.userId)
                                        },
                                        border = BorderStroke(1.dp, VelvetBorder),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.Person, contentDescription = null, tint = SoftOrchid)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (strings.isArabic) "عرض الملف الشخصي" else "View Profile", color = PrimaryIvory)
                                    }
                                    Button(
                                        onClick = {
                                            selectedParticipant = null
                                            giftTarget = target.userId to target.username
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.CardGiftcard, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(strings.sendGift)
                                    }
                                } else if (target.role != "HOST" && target.seatIndex >= 0) {
                                    TextButton(
                                        onClick = {
                                            selectedParticipant = null
                                            viewModel.stepDownToListener()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Step Down to Listener", color = SoftOrchid)
                                    }
                                }
                                if (isAdmin && !isTargetSelf && target.userId != activeRoom.ownerId) {
                                    TextButton(
                                        onClick = {
                                            selectedParticipant = null
                                            viewModel.muteParticipant(target.userId, !target.muted)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (target.muted) "Unmute Speaker" else "Mute Speaker", color = PrimaryIvory)
                                    }
                                    TextButton(
                                        onClick = {
                                            selectedParticipant = null
                                            viewModel.removeSpeaker(activeRoom, target.userId)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Remove from Speaker Seat", color = ChampagneGold)
                                    }
                                    if (isOwner) {
                                        val targetIsAdmin = target.userId in activeRoom.adminUids
                                        TextButton(
                                            onClick = {
                                                selectedParticipant = null
                                                viewModel.toggleAdmin(activeRoom, target.userId, !targetIsAdmin)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                if (targetIsAdmin) "Remove Room Admin" else "Assign Room Admin",
                                                color = SoftOrchid
                                            )
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            selectedParticipant = null
                                            viewModel.banParticipant(activeRoom, target.userId)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Ban from Room", color = LiveCrimson)
                                    }
                                }
                            }
                        }
                    }

                    if (showDetailsSheet) {
                        ModalBottomSheet(
                            onDismissRequest = { showDetailsSheet = false },
                            containerColor = MidnightViolet,
                            contentColor = PrimaryIvory
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(strings.roomDetails, style = MaterialTheme.typography.titleLarge, color = ChampagneGold, fontWeight = FontWeight.Bold)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = AubergineSurface,
                                    border = BorderStroke(1.dp, VelvetBorder)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${strings.roomTitleLabel}: ${activeRoom.title}", color = PrimaryIvory)
                                        Text("${strings.host}: ${activeRoom.ownerName}", color = ChampagneGold)
                                        Text("${strings.categoryLabel}: ${activeRoom.category}", color = SecondaryMist)
                                        Text("${strings.privacyLabel}: ${activeRoom.visibility}", color = SecondaryMist)
                                        Text("${strings.roomSeatsLabel}: ${activeRoom.seatCount}", color = SecondaryMist)
                                        if (activeRoom.announcement.isNotBlank()) {
                                            Text("${strings.announcement}: ${activeRoom.announcement}", color = SoftOrchid)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showAdminSheet) {
                        var editTitle by remember(activeRoom.title) { mutableStateOf(activeRoom.title) }
                        var editAnnouncement by remember(activeRoom.announcement) { mutableStateOf(activeRoom.announcement) }
                        var editVisibility by remember(activeRoom.visibility) { mutableStateOf(activeRoom.visibility) }

                        ModalBottomSheet(
                            onDismissRequest = { showAdminSheet = false },
                            containerColor = MidnightViolet,
                            contentColor = PrimaryIvory
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = ChampagneGold)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.roomManagement, style = MaterialTheme.typography.titleLarge, color = ChampagneGold, fontWeight = FontWeight.Bold)
                                }
                                OutlinedTextField(
                                    value = editTitle,
                                    onValueChange = { editTitle = it },
                                    label = { Text(strings.roomTitleLabel) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = isOwner
                                )
                                OutlinedTextField(
                                    value = editAnnouncement,
                                    onValueChange = { editAnnouncement = it },
                                    label = { Text(strings.announcement) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (isOwner) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        FilterChip(
                                            selected = editVisibility == "PUBLIC",
                                            onClick = { editVisibility = "PUBLIC" },
                                            label = { Text(strings.publicLabel) }
                                        )
                                        FilterChip(
                                            selected = editVisibility == "PRIVATE",
                                            onClick = { editVisibility = "PRIVATE" },
                                            label = { Text(strings.privateLabel) }
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        showAdminSheet = false
                                        viewModel.updateRoomInfo(activeRoom, editTitle, editAnnouncement, editVisibility)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(strings.save)
                                }
                            }
                        }
                    }

                    if (showInviteSheet && myProfile != null) {
                        ModalBottomSheet(
                            onDismissRequest = { showInviteSheet = false },
                            containerColor = MidnightViolet,
                            contentColor = PrimaryIvory
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            ) {
                                Text(strings.invite, style = MaterialTheme.typography.titleLarge, color = ChampagneGold, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(12.dp))
                                if (friendships.isEmpty()) {
                                    Text(strings.emptyFriends, color = SecondaryMist)
                                } else {
                                    friendships.forEach { fr ->
                                        val otherUid = fr.userIds.firstOrNull { it != myProfile.userId } ?: return@forEach
                                        val otherName = if (fr.userIds.firstOrNull() == otherUid) fr.user1Name else fr.user2Name
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(otherName, color = PrimaryIvory)
                                            Button(
                                                onClick = {
                                                    viewModel.inviteFriend(activeRoom, myProfile, otherUid)
                                                    showInviteSheet = false
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                                            ) {
                                                Text(strings.invite)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showReportDialog) {
                        var reason by remember { mutableStateOf("Inappropriate audio") }
                        AlertDialog(
                            onDismissRequest = { showReportDialog = false },
                            containerColor = AubergineSurface,
                            shape = RoundedCornerShape(24.dp),
                            title = { Text("Report Room", color = ChampagneGold) },
                            text = {
                                OutlinedTextField(
                                    value = reason,
                                    onValueChange = { reason = it },
                                    label = { Text("Reason") },
                                    shape = RoundedCornerShape(14.dp)
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showReportDialog = false
                                        onReportRoom(activeRoom, reason)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = LiveCrimson)
                                ) { Text(strings.confirm) }
                            },
                            dismissButton = {
                                TextButton(onClick = { showReportDialog = false }) { Text(strings.cancel) }
                            }
                        )
                    }

                    if (showLeaveConfirm) {
                        NadiConfirmDialog(
                            title = strings.exitRoomTitle,
                            message = strings.exitRoomMessage,
                            confirmText = strings.leave,
                            cancelText = strings.stay,
                            destructive = true,
                            onConfirm = {
                                showLeaveConfirm = false
                                viewModel.leaveRoom(activeRoom, onExitRoom)
                            },
                            onDismiss = { showLeaveConfirm = false }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomControlAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    tint: Color,
    containerColor: Color = AubergineSurface,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(4.dp)
            .testTag(testTag)
    ) {
        Surface(
            shape = CircleShape,
            color = if (active && containerColor == AubergineSurface) PrimaryViolet else containerColor,
            border = BorderStroke(1.dp, VelvetBorder),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SecondaryMist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

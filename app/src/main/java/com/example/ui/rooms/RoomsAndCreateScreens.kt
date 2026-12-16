package com.example.ui.rooms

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalAppStrings
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.example.ui.components.NadiAvatar
import com.example.ui.components.NadiEmptyState
import com.example.ui.components.NadiGlassCard
import com.example.ui.theme.AubergineSurface
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElevatedAubergine
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PrimaryIvory
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SecondaryMist
import com.example.ui.theme.SoftOrchid
import com.example.ui.theme.VelvetBorder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceRoomsScreen(
    myProfile: UserProfile?,
    publicRoomsState: UiState<List<VoiceRoom>>,
    myOwnedRoomsState: UiState<List<VoiceRoom>>,
    onJoinRoom: (VoiceRoom, String) -> Unit,
    onCreateRoomClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val categories = listOf("All", "Music", "Culture", "Fun", "Talk", "Poetry")
    var selectedCategory by remember { mutableStateOf("All") }
    var showMineOnly by remember { mutableStateOf(false) }
    var detailsRoom by remember { mutableStateOf<VoiceRoom?>(null) }
    var passcodePromptRoom by remember { mutableStateOf<VoiceRoom?>(null) }
    var passcodeInput by remember { mutableStateOf("") }

    val publicRooms = (publicRoomsState as? UiState.Success)?.data.orEmpty()
    val ownedRooms = (myOwnedRoomsState as? UiState.Success)?.data.orEmpty()
    val combined = remember(publicRooms, ownedRooms, showMineOnly, selectedCategory) {
        val base = if (showMineOnly) ownedRooms else (ownedRooms + publicRooms).distinctBy { it.id }
        if (selectedCategory == "All") base else base.filter { it.category == selectedCategory }
    }

    val openOrPrompt: (VoiceRoom) -> Unit = { room ->
        if (room.passwordProtected && room.ownerId != myProfile?.userId) {
            passcodeInput = ""
            passcodePromptRoom = room
        } else {
            onJoinRoom(room, "")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilterChip(
                        selected = !showMineOnly,
                        onClick = { showMineOnly = false },
                        label = { Text(if (strings.isArabic) "كل الغرف المباشرة" else "All Live Salons") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryViolet,
                            selectedLabelColor = PrimaryIvory,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = !showMineOnly,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = SoftOrchid
                        )
                    )
                    FilterChip(
                        selected = showMineOnly,
                        onClick = { showMineOnly = true },
                        label = { Text(if (strings.isArabic) "غرفي" else "My Salons") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryViolet,
                            selectedLabelColor = PrimaryIvory,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = showMineOnly,
                            borderColor = MaterialTheme.colorScheme.outline,
                            selectedBorderColor = SoftOrchid
                        )
                    )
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
                                selectedContainerColor = ElevatedAubergine,
                                selectedLabelColor = ChampagneGold,
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = MaterialTheme.colorScheme.outline,
                                selectedBorderColor = ChampagneGold
                            )
                        )
                    }
                }
            }

            if (combined.isEmpty()) {
                item {
                    NadiEmptyState(
                        icon = Icons.Filled.Mic,
                        title = strings.popularRooms,
                        description = strings.emptyRooms,
                        actionLabel = strings.createVoiceRoom,
                        onActionClick = onCreateRoomClick
                    )
                }
            } else {
                items(combined, key = { it.id }) { room ->
                    NadiGlassCard(
                        onClick = { openOrPrompt(room) },
                        elevated = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_room_row_${room.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NadiAvatar(
                                name = room.ownerName,
                                avatarUrl = room.ownerAvatarUrl,
                                size = 56.dp,
                                speaking = true,
                                goldRing = true
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = room.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (room.passwordProtected) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = "Password Protected",
                                            tint = ChampagneGold,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${strings.host}: ${room.ownerName} • ${room.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChampagneGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        color = LiveCrimson.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "● ${strings.liveNow}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LiveCrimson,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Headphones,
                                            contentDescription = null,
                                            tint = SecondaryMist,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${room.participantCount} / ${room.seatCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SecondaryMist
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { detailsRoom = room },
                                modifier = Modifier.testTag("room_details_button_${room.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = strings.roomDetails,
                                    tint = SoftOrchid,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onCreateRoomClick,
            containerColor = PrimaryViolet,
            contentColor = PrimaryIvory,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("create_room_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = strings.createVoiceRoom)
        }
    }

    if (detailsRoom != null) {
        val room = detailsRoom!!
        ModalBottomSheet(
            onDismissRequest = { detailsRoom = null },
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NadiAvatar(room.ownerName, room.ownerAvatarUrl, size = 56.dp, goldRing = true)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(room.title, style = MaterialTheme.typography.titleLarge, color = ChampagneGold, fontWeight = FontWeight.Bold)
                        Text("${strings.host}: ${room.ownerName} • ${room.category}", color = SoftOrchid, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AubergineSurface,
                    border = BorderStroke(1.dp, VelvetBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = room.announcement.ifBlank { "Live luxury voice salon." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = PrimaryIvory
                        )
                        Text(
                            text = "${strings.privacyLabel}: ${room.visibility} • ${strings.roomSeatsLabel}: ${room.seatCount} • ${strings.listeners}: ${room.participantCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryMist
                        )
                    }
                }
                Button(
                    onClick = {
                        detailsRoom = null
                        openOrPrompt(room)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(if (strings.isArabic) "انضمام إلى الغرفة" else "Enter Voice Stage", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (passcodePromptRoom != null) {
        AlertDialog(
            onDismissRequest = { passcodePromptRoom = null },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = passcodePromptRoom?.title ?: "",
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = passcodeInput,
                    onValueChange = { passcodeInput = it },
                    label = { Text(strings.passwordHint) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = passcodePromptRoom
                        passcodePromptRoom = null
                        if (target != null) onJoinRoom(target, passcodeInput)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                ) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = { passcodePromptRoom = null }) {
                    Text(strings.cancel, color = SecondaryMist)
                }
            }
        )
    }
}

@Composable
fun CreateVoiceRoomScreen(
    onBack: () -> Unit,
    onCreateRoom: (
        title: String,
        category: String,
        visibility: String,
        seatCount: Int,
        passcode: String,
        onError: (String) -> Unit
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val categories = listOf("Music", "Culture", "Fun", "Talk", "Poetry")

    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Music") }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var visibility by remember { mutableStateOf("PUBLIC") }
    var seatCount by remember { mutableIntStateOf(8) }
    var requirePassword by remember { mutableStateOf(false) }
    var passcode by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("create_room_close")
            ) {
                Icon(Icons.Filled.Close, contentDescription = strings.close, tint = MaterialTheme.colorScheme.onBackground)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = strings.createVoiceRoom,
                style = MaterialTheme.typography.headlineSmall,
                color = ChampagneGold,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .size(116.dp)
                .clip(CircleShape)
                .border(2.dp, ChampagneGold.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = R.drawable.img_onboarding_mic,
                contentDescription = strings.createVoiceRoom,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(Modifier.height(22.dp))

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = strings.roomTitleLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ChampagneGold
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; errorText = null },
                placeholder = { Text(strings.roomTitleHint, color = SecondaryMist) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryViolet,
                    unfocusedBorderColor = VelvetBorder,
                    focusedTextColor = PrimaryIvory,
                    unfocusedTextColor = PrimaryIvory,
                    focusedContainerColor = AubergineSurface,
                    unfocusedContainerColor = AubergineSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_room_title_input")
            )

            Text(
                text = strings.categoryLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ChampagneGold
            )
            Box {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AubergineSurface,
                    border = BorderStroke(1.dp, VelvetBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { categoryMenuExpanded = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "🎵  $category", color = PrimaryIvory)
                        Text("▼", color = ChampagneGold)
                    }
                }
                DropdownMenu(
                    expanded = categoryMenuExpanded,
                    onDismissRequest = { categoryMenuExpanded = false }
                ) {
                    categories.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                category = cat
                                categoryMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Text(
                text = strings.privacyLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ChampagneGold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { visibility = "PUBLIC" },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (visibility == "PUBLIC") PrimaryViolet else VelvetBorder
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (visibility == "PUBLIC") PrimaryViolet.copy(alpha = 0.28f) else AubergineSurface
                    )
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.publicLabel, color = PrimaryIvory)
                }
                OutlinedButton(
                    onClick = { visibility = "PRIVATE" },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (visibility == "PRIVATE") PrimaryViolet else VelvetBorder
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (visibility == "PRIVATE") PrimaryViolet.copy(alpha = 0.28f) else AubergineSurface
                    )
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.privateLabel, color = PrimaryIvory)
                }
            }

            Text(
                text = strings.roomSeatsLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ChampagneGold
            )
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = AubergineSurface,
                border = BorderStroke(1.dp, VelvetBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (seatCount > 4) seatCount -= 2 }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease seats", tint = PrimaryIvory)
                    }
                    Text(
                        text = "$seatCount",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { if (seatCount < 12) seatCount += 2 }) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase seats", tint = PrimaryIvory)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.requirePassword,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Switch(
                    checked = requirePassword,
                    onCheckedChange = { requirePassword = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ChampagneGold,
                        checkedTrackColor = PrimaryViolet
                    )
                )
            }

            if (requirePassword) {
                OutlinedTextField(
                    value = passcode,
                    onValueChange = { passcode = it },
                    placeholder = { Text(strings.passwordHint, color = SecondaryMist) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryViolet,
                        unfocusedBorderColor = VelvetBorder,
                        focusedTextColor = PrimaryIvory,
                        unfocusedTextColor = PrimaryIvory,
                        focusedContainerColor = AubergineSurface,
                        unfocusedContainerColor = AubergineSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (errorText != null) {
                Surface(
                    color = LiveCrimson.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = errorText ?: "",
                        color = PrimaryIvory,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.length < 2) {
                        errorText = if (strings.isArabic) {
                            "يرجى إدخال اسم للغرفة (حرفان على الأقل)"
                        } else {
                            "Please enter a room title (min 2 characters)"
                        }
                    } else if (requirePassword && passcode.isBlank()) {
                        errorText = if (strings.isArabic) {
                            "يرجى إدخال كلمة مرور الغرفة"
                        } else {
                            "Please enter a room passcode"
                        }
                    } else {
                        errorText = null
                        isSubmitting = true
                        onCreateRoom(trimmed, category, visibility, seatCount, if (requirePassword) passcode else "") { err ->
                            isSubmitting = false
                            errorText = err
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet, contentColor = PrimaryIvory),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("create_room_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = ChampagneGold,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = strings.createRoomBtn,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

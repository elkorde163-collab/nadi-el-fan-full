package com.example.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalAppStrings
import com.example.model.AchievementCatalog
import com.example.model.AppNotification
import com.example.model.GiftItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.GiftPickerModalSheet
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
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    isOwnProfile: Boolean,
    isAuthorized: Boolean = true,
    loadError: String? = null,
    onRetryLoad: () -> Unit = {},
    isFollowing: Boolean = false,
    isFriend: Boolean = false,
    isBlocked: Boolean = false,
    coinBalance: Long = 0L,
    onBack: (() -> Unit)? = null,
    onOpenWallet: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onUpdateProfile: (username: String, bio: String, age: Int?, avatarUrl: String?, visibility: String) -> Unit = { _, _, _, _, _ -> },
    onToggleFollow: () -> Unit = {},
    onAddFriend: () -> Unit = {},
    onMessageUser: () -> Unit = {},
    onSendGift: (GiftItem) -> Unit = {},
    onToggleBlock: () -> Unit = {},
    onReportUser: (String) -> Unit = {},
    onCopiedIdNotice: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    var selectedSubTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showGiftSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    if (!isOwnProfile && !isAuthorized) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            NadiGlassCard(elevated = true, borderColor = ChampagneGold.copy(alpha = 0.4f)) {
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
                            .height(140.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(Modifier.height(14.dp))
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (strings.isArabic) "ملف شخصي محمي" else "Private Profile Access",
                        style = MaterialTheme.typography.titleLarge,
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (strings.isArabic) {
                            "يمكن الوصول إلى هذا الملف فقط عبر نتيجة بحث دقيقة، أو صداقة مقبولة، أو محادثة أو غرفة صوتية مشتركة."
                        } else {
                            "Profiles can only be accessed via an intentional ID search result, accepted friendship, active conversation, or shared voice stage."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryMist,
                        textAlign = TextAlign.Center
                    )
                    if (onBack != null) {
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                        ) {
                            Text(strings.close)
                        }
                    }
                }
            }
        }
        return
    }

    if (profile == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (loadError.isNullOrBlank()) {
                CircularProgressIndicator(color = ChampagneGold)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (strings.isArabic) "جارٍ تحميل الملف الشخصي..." else "Loading profile...",
                    color = SecondaryMist
                )
            } else {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (strings.isArabic) "تعذر فتح الملف الشخصي" else "Unable to open profile",
                    style = MaterialTheme.typography.titleLarge,
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(loadError, color = SecondaryMist, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onRetryLoad,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                ) {
                    Text(if (strings.isArabic) "إعادة المحاولة" else "Try again")
                }
                if (onBack != null) {
                    TextButton(onClick = onBack) {
                        Text(strings.close, color = PrimaryIvory)
                    }
                }
            }
        }
        return
    }

    val xpStep = 500L
    val currentLevelXp = profile.xp % xpStep
    val xpProgress = (currentLevelXp.toFloat() / xpStep.toFloat()).coerceIn(0.06f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Luxury Header Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF281352), MidnightViolet, Color.Transparent)
                    )
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = PrimaryIvory)
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }

                if (isOwnProfile) {
                    Row {
                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("profile_edit_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = strings.editProfile, tint = ChampagneGold)
                        }
                        IconButton(
                            onClick = onOpenWallet,
                            modifier = Modifier.testTag("profile_wallet_button")
                        ) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = strings.wallet, tint = ChampagneGold)
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("profile_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = strings.settings, tint = ChampagneGold)
                        }
                    }
                } else {
                    Row {
                        IconButton(onClick = onToggleBlock) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = "Block",
                                tint = if (isBlocked) LiveCrimson else SecondaryMist
                            )
                        }
                        IconButton(onClick = { showReportDialog = true }) {
                            Icon(Icons.Filled.Report, contentDescription = "Report", tint = SecondaryMist)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 42.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NadiAvatar(
                    name = profile.username,
                    avatarUrl = profile.avatarUrl,
                    size = 98.dp,
                    online = profile.online,
                    goldRing = true
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = profile.username,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            clipboard.setText(AnnotatedString(profile.publicId))
                            onCopiedIdNotice()
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "ID: ${profile.publicId}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChampagneGold
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy Public ID",
                            tint = SoftOrchid,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ChampagneGold,
                    border = BorderStroke(1.dp, ChampagneGold)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = ObsidianBg, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "Level ${profile.level} • ${profile.membershipTier}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ObsidianBg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.75f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LinearProgressIndicator(
                        progress = { xpProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = ChampagneGold,
                        trackColor = ElevatedAubergine
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${profile.xp} XP • ${xpStep - currentLevelXp} XP to Level ${profile.level + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SecondaryMist
                    )
                }
            }
        }

        // Social Stats Card
        NadiGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            elevated = true
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatColumn(profile.followersCount.toString(), strings.followers)
                StatColumn(profile.followingCount.toString(), strings.following)
                StatColumn(profile.friendsCount.toString(), strings.friends)
            }
        }

        // Action buttons for authorized peer profile
        if (!isOwnProfile) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleFollow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isFollowing) ElevatedAubergine else PrimaryViolet,
                        contentColor = PrimaryIvory
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(if (isFollowing) strings.unfollow else strings.follow, fontWeight = FontWeight.SemiBold)
                }
                if (isFriend && !isBlocked) {
                    OutlinedButton(
                        onClick = onMessageUser,
                        border = BorderStroke(1.dp, ChampagneGold),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(strings.messageAction, color = ChampagneGold, fontWeight = FontWeight.SemiBold)
                    }
                } else if (!isBlocked) {
                    OutlinedButton(
                        onClick = onAddFriend,
                        border = BorderStroke(1.dp, ChampagneGold),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addFriend, color = ChampagneGold, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ElevatedAubergine,
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f)),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(onClick = { showGiftSheet = true }) {
                        Icon(Icons.Filled.CardGiftcard, contentDescription = strings.sendGift, tint = ChampagneGold)
                    }
                }
            }
        }

        // Sub-tabs: About / Achievements / Gifts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(strings.about, strings.achievements, strings.gifts).forEachIndexed { idx, label ->
                val selected = selectedSubTab == idx
                FilterChip(
                    selected = selected,
                    onClick = { selectedSubTab = idx },
                    label = { Text(label) },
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

        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            when (selectedSubTab) {
                0 -> NadiGlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Text(
                        text = profile.bio.ifBlank {
                            if (strings.isArabic) "لم تتم إضافة نبذة شخصية بعد." else "No biography added yet."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (profile.age != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ElevatedAubergine,
                                border = BorderStroke(1.dp, VelvetBorder)
                            ) {
                                Text(
                                    text = if (strings.isArabic) "العمر: ${profile.age}" else "Age: ${profile.age}",
                                    color = ChampagneGold,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ElevatedAubergine,
                            border = BorderStroke(1.dp, VelvetBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = SoftOrchid, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = profile.visibility,
                                    color = SoftOrchid,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
                1 -> NadiGlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AchievementCatalog.all.forEach { ach ->
                            val unlocked = ach.id in profile.achievements || profile.level >= 1
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (unlocked) PrimaryViolet.copy(alpha = 0.22f) else ElevatedAubergine)
                                        .border(1.dp, if (unlocked) ChampagneGold else VelvetBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(ach.badge, style = MaterialTheme.typography.titleLarge)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (strings.isArabic) ach.titleAr else ach.titleEn,
                                        color = if (unlocked) ChampagneGold else SecondaryMist,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (unlocked) {
                                            if (strings.isArabic) "مفتوح" else "Unlocked"
                                        } else {
                                            if (strings.isArabic) "مقفل" else "Locked"
                                        },
                                        color = SoftOrchid,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
                else -> NadiGlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Text("🎁 ${profile.giftsReceivedCount}", style = MaterialTheme.typography.headlineMedium, color = ChampagneGold, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (strings.isArabic) "إجمالي الهدايا المستلمة" else "${strings.gifts} Received",
                            color = SecondaryMist
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog && isOwnProfile) {
        var name by remember { mutableStateOf(profile.username) }
        var bio by remember { mutableStateOf(profile.bio) }
        var ageText by remember { mutableStateOf(profile.age?.toString() ?: "") }
        var selectedAvatar by remember { mutableStateOf(profile.avatarUrl) }
        var selectedVisibility by remember { mutableStateOf(profile.visibility) }
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) selectedAvatar = uri.toString()
        }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(strings.editProfile, color = ChampagneGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (strings.isArabic) "اختيار صورة الملف" else "Pick Profile Photo", color = ChampagneGold)
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (strings.isArabic) "الاسم" else "Username") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryViolet, unfocusedBorderColor = VelvetBorder, focusedTextColor = PrimaryIvory, unfocusedTextColor = PrimaryIvory)
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text(if (strings.isArabic) "النبذة" else "Biography") },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryViolet, unfocusedBorderColor = VelvetBorder, focusedTextColor = PrimaryIvory, unfocusedTextColor = PrimaryIvory)
                    )
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { ageText = it },
                        label = { Text(if (strings.isArabic) "العمر (اختياري)" else "Age (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = PrimaryViolet, unfocusedBorderColor = VelvetBorder, focusedTextColor = PrimaryIvory, unfocusedTextColor = PrimaryIvory)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PUBLIC", "PRIVATE").forEach { vis ->
                            FilterChip(
                                selected = selectedVisibility == vis,
                                onClick = { selectedVisibility = vis },
                                label = { Text(vis) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimaryViolet, selectedLabelColor = PrimaryIvory)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEditDialog = false
                        onUpdateProfile(
                            name,
                            bio,
                            ageText.toIntOrNull(),
                            selectedAvatar.takeIf { it.isNotBlank() },
                            selectedVisibility
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(strings.cancel, color = SecondaryMist) }
            }
        )
    }

    if (showGiftSheet && !isOwnProfile) {
        GiftPickerModalSheet(
            recipientName = profile.username,
            coinBalance = coinBalance,
            onDismiss = { showGiftSheet = false },
            onSendGift = { gift ->
                showGiftSheet = false
                onSendGift(gift)
            }
        )
    }

    if (showReportDialog) {
        var reason by remember { mutableStateOf("Abusive behavior") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Report ${profile.username}", color = ChampagneGold, fontWeight = FontWeight.Bold) },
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
                        onReportUser(reason)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LiveCrimson)
                ) { Text("Report") }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text(strings.cancel, color = SecondaryMist) } }
        )
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = ChampagneGold, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatNotifTime(ts: Timestamp?): String {
    if (ts == null) return ""
    return SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(ts.toDate())
}

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<AppNotification>>,
    onMarkRead: (String) -> Unit,
    onOpenTarget: (AppNotification) -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val items = (notificationsState as? UiState.Success)?.data.orEmpty()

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = MaterialTheme.colorScheme.onBackground)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.notifications,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (strings.isArabic) "آخر التحديثات والتنبيهات الخاصة بحسابك" else "Updates and activity related to your account",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (items.isEmpty()) {
                item {
                    NadiEmptyState(
                        icon = Icons.Filled.Notifications,
                        title = strings.notifications,
                        description = strings.emptyNotifications
                    )
                }
            } else {
                items(items, key = { it.id }) { notif ->
                    val notifIcon = when (notif.type) {
                        "GIFT" -> Icons.Filled.CardGiftcard
                        "FRIEND_REQUEST" -> Icons.Filled.PersonAdd
                        "MESSAGE" -> Icons.Filled.ChatBubble
                        "ROOM_INVITE" -> Icons.Filled.Mic
                        else -> Icons.Filled.Notifications
                    }
                    NadiGlassCard(
                        elevated = !notif.read,
                        borderColor = if (!notif.read) PrimaryViolet else MaterialTheme.colorScheme.outline,
                        onClick = {
                            onMarkRead(notif.id)
                            onOpenTarget(notif)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(PrimaryViolet.copy(alpha = 0.2f))
                                    .border(1.dp, if (!notif.read) ChampagneGold else VelvetBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(notifIcon, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(notif.title, color = ChampagneGold, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(notif.body, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall)
                                val timeStr = formatNotifTime(notif.createdAt)
                                if (timeStr.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(timeStr, color = SecondaryMist, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            if (!notif.read) {
                                Surface(shape = RoundedCornerShape(50), color = PrimaryViolet) {
                                    Text(
                                        text = if (strings.isArabic) "جديد" else "NEW",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrimaryIvory,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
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

package com.example.ui.wallet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppSettings
import com.example.core.LocalAppStrings
import com.example.model.BlockedUser
import com.example.model.CoinTransaction
import com.example.model.Conversation
import com.example.model.Friendship
import com.example.model.GiftCatalog
import com.example.model.GiftItem
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.Wallet
import com.example.ui.components.NadiAvatar
import com.example.ui.components.NadiConfirmDialog
import com.example.ui.components.NadiEmptyState
import com.example.ui.components.NadiGlassCard
import com.example.ui.theme.AubergineSurface
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElevatedAubergine
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.PrimaryIvory
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SecondaryMist
import com.example.ui.theme.SoftOrchid
import com.example.ui.theme.VelvetBorder
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun WalletScreen(
    myProfile: UserProfile?,
    walletState: UiState<Wallet?>,
    transactionsState: UiState<List<CoinTransaction>>,
    friendships: List<Friendship>,
    conversations: List<Conversation>,
    onSendGiftToUser: (recipient: UserProfile, gift: GiftItem) -> Unit,
    onOpenSearch: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val wallet = (walletState as? UiState.Success)?.data
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val balance = wallet?.coins ?: 0L

    // Privacy rule: derive gift recipients ONLY from accepted friends and authorized conversations
    val authorizedRecipients = remember(friendships, conversations, myProfile?.userId) {
        val myUid = myProfile?.userId.orEmpty()
        val map = linkedMapOf<String, UserProfile>()
        friendships.forEach { fr ->
            val otherUid = fr.userIds.firstOrNull { it != myUid } ?: return@forEach
            val isUser1 = fr.userIds.firstOrNull() == otherUid
            map[otherUid] = UserProfile(
                userId = otherUid,
                username = if (isUser1) fr.user1Name else fr.user2Name,
                publicId = if (isUser1) fr.user1PublicId else fr.user2PublicId,
                avatarUrl = if (isUser1) fr.user1AvatarUrl else fr.user2AvatarUrl
            )
        }
        conversations.forEach { conv ->
            val otherUid = conv.participantUids.firstOrNull { it != myUid } ?: return@forEach
            if (otherUid !in map) {
                val isUser1 = conv.user1Id == otherUid
                map[otherUid] = UserProfile(
                    userId = otherUid,
                    username = if (isUser1) conv.user1Name else conv.user2Name,
                    avatarUrl = if (isUser1) conv.user1AvatarUrl else conv.user2AvatarUrl
                )
            }
        }
        map.values.toList()
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showTopUpNotice by remember { mutableStateOf(false) }
    var pendingGift by remember { mutableStateOf<GiftItem?>(null) }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("wallet_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = MaterialTheme.colorScheme.onBackground)
            }
            Column {
                Text(
                    text = strings.myWallet,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (strings.isArabic) "رصيدك وسجل الهدايا والمعاملات" else "Your balance, gifts and transaction history",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NadiGlassCard(elevated = true, borderColor = ChampagneGold.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (strings.isArabic) "الرصيد المتاح" else "Available Balance",
                            style = MaterialTheme.typography.labelMedium,
                            color = SecondaryMist
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "%,d".format(balance),
                            style = MaterialTheme.typography.displaySmall,
                            color = ChampagneGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(strings.coins, color = SoftOrchid, style = MaterialTheme.typography.labelMedium)
                    }
                    Text("🪙", style = MaterialTheme.typography.displayMedium)
                }
                if (wallet != null) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElevatedAubergine,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (strings.isArabic) "المكتسب: ${wallet.totalEarned}" else "Earned: ${wallet.totalEarned}",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnlineEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElevatedAubergine,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (strings.isArabic) "المنفق: ${wallet.totalSpent}" else "Spent: ${wallet.totalSpent}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChampagneGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { showTopUpNotice = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChampagneGold,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("wallet_topup_button")
                ) {
                    Text(strings.topUpCoins, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(strings.gifts, strings.history).forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    FilterChip(
                        selected = selected,
                        onClick = { selectedTab = idx },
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
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (selectedTab == 0) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(GiftCatalog.items, key = { it.id }) { gift ->
                        NadiGlassCard(
                            onClick = { pendingGift = gift },
                            elevated = true,
                            borderColor = ChampagneGold.copy(alpha = 0.28f),
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(gift.emoji, style = MaterialTheme.typography.headlineMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (strings.isArabic) gift.nameAr else gift.nameEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "🪙 ${gift.cost}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    if (transactions.isEmpty()) {
                        item {
                            NadiEmptyState(
                                icon = Icons.Filled.AccountBalanceWallet,
                                title = strings.history,
                                description = if (strings.isArabic) "لا توجد معاملات هدايا مسجلة بعد." else "No gift transactions recorded yet."
                            )
                        }
                    } else {
                        items(transactions, key = { it.id }) { tx ->
                            val isSender = tx.senderId == myProfile?.userId
                            val timeStr = tx.createdAt?.let {
                                SimpleDateFormat("MMM d • HH:mm", Locale.getDefault()).format(it.toDate())
                            }.orEmpty()
                            NadiGlassCard(elevated = true) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isSender) "Sent ${tx.giftName} → ${tx.recipientName}" else "Received ${tx.giftName} ← ${tx.senderName}",
                                            color = MaterialTheme.colorScheme.onSurface,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (timeStr.isNotBlank()) "${tx.type} • $timeStr" else tx.type,
                                            color = SecondaryMist,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    Text(
                                        text = if (isSender) "-${tx.amount}" else "+${tx.amount}",
                                        color = if (isSender) LiveCrimson else ChampagneGold,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTopUpNotice) {
        AlertDialog(
            onDismissRequest = { showTopUpNotice = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(if (strings.isArabic) "محفظة الوضع التجريبي" else "Test Mode Wallet", color = ChampagneGold, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = if (strings.isArabic) {
                        "عمليات الشراء بالمال الحقيقي معطّلة حالياً أثناء التطوير. يتضمن حسابك 12,500 عملة تجريبية لإرسال الهدايا داخل الغرف وللأصدقاء."
                    } else {
                        "Real-money coin purchases are disabled during development until Google Play Billing is configured. Your account includes 12,500 test coins for sending royal gifts."
                    },
                    color = PrimaryIvory
                )
            },
            confirmButton = {
                Button(
                    onClick = { showTopUpNotice = false },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                ) { Text(strings.confirm) }
            }
        )
    }

    if (pendingGift != null) {
        val gift = pendingGift!!
        AlertDialog(
            onDismissRequest = { pendingGift = null },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text(
                    text = "${strings.sendGift}: ${gift.emoji} ${if (strings.isArabic) gift.nameAr else gift.nameEn}",
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (authorizedRecipients.isEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (strings.isArabic) {
                                "لا يوجد أصدقاء أو محادثات نشطة حالياً لإرسال الهدية. يمكنك البحث عن صديق بالمعرف العام أو إرسال الهدايا داخل الغرف الصوتية."
                            } else {
                                "No accepted friends or active chats yet. Search for a friend by Public ID or send gifts directly inside a live voice stage."
                            },
                            color = SecondaryMist
                        )
                        OutlinedButton(
                            onClick = {
                                pendingGift = null
                                onOpenSearch()
                            },
                            border = BorderStroke(1.dp, SoftOrchid)
                        ) {
                            Icon(Icons.Filled.PersonSearch, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.search, color = PrimaryIvory)
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (strings.isArabic) "اختر مستلم الهدية (من أصدقائك):" else "Choose recipient (accepted contacts):",
                            color = SoftOrchid,
                            style = MaterialTheme.typography.labelMedium
                        )
                        authorizedRecipients.take(6).forEach { user ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ElevatedAubergine,
                                border = BorderStroke(1.dp, VelvetBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pendingGift = null
                                        onSendGiftToUser(user, gift)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    NadiAvatar(user.username, user.avatarUrl, size = 34.dp, goldRing = true)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = if (user.publicId.isNotBlank()) "${user.username} (${user.publicId})" else user.username,
                                        color = PrimaryIvory
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pendingGift = null }) { Text(strings.close, color = SecondaryMist) }
            }
        )
    }
}

@Composable
fun SettingsScreen(
    myProfile: UserProfile?,
    localSettings: LocalAppSettings,
    blockedUsers: List<BlockedUser>,
    onUpdateSettings: (
        language: String,
        darkMode: Boolean,
        notifyFriends: Boolean,
        notifyMessages: Boolean,
        notifyRooms: Boolean,
        notifyGifts: Boolean
    ) -> Unit,
    onUpdateVisibility: (String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showSecurityDialog by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close, tint = MaterialTheme.colorScheme.onBackground)
            }
            Column {
                Text(
                    text = strings.settings,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (strings.isArabic) "تحكم في اللغة والمظهر والخصوصية والأمان" else "Manage language, appearance, privacy and security",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (myProfile != null) {
                NadiGlassCard(elevated = true, borderColor = ChampagneGold.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        NadiAvatar(myProfile.username, myProfile.avatarUrl, size = 56.dp, goldRing = true)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(myProfile.username, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            Text("ID: ${myProfile.publicId} • ${myProfile.membershipTier}", style = MaterialTheme.typography.bodySmall, color = ChampagneGold)
                        }
                    }
                }
            }

            SettingsActionRow(
                icon = Icons.Filled.Security,
                title = strings.accountSecurity,
                subtitle = if (strings.isArabic) "هوية جوجل مفعّلة" else "Google Sign-In Active",
                onClick = { showSecurityDialog = true }
            )
            SettingsActionRow(
                icon = Icons.Filled.Notifications,
                title = strings.notificationsPref,
                subtitle = if (localSettings.notifyMessages) "Enabled" else "Muted",
                onClick = { showNotificationsSheet = true }
            )
            SettingsActionRow(
                icon = Icons.Filled.Lock,
                title = strings.privacy,
                subtitle = myProfile?.visibility ?: "PUBLIC",
                onClick = { showPrivacyDialog = true }
            )
            SettingsActionRow(
                icon = Icons.Filled.Language,
                title = strings.language,
                subtitle = if (localSettings.language == "ar") "العربية (RTL)" else "English (LTR)",
                testTag = "settings_language_row",
                onClick = {
                    val nextLang = if (localSettings.language == "ar") "en" else "ar"
                    onUpdateSettings(
                        nextLang,
                        localSettings.darkMode,
                        localSettings.notifyFriendRequests,
                        localSettings.notifyMessages,
                        localSettings.notifyRooms,
                        localSettings.notifyGifts
                    )
                }
            )

            NadiGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DarkMode, contentDescription = null, tint = ChampagneGold)
                        Spacer(Modifier.width(12.dp))
                        Text(strings.darkMode, color = MaterialTheme.colorScheme.onSurface)
                    }
                    Switch(
                        checked = localSettings.darkMode,
                        onCheckedChange = { next ->
                            onUpdateSettings(
                                localSettings.language,
                                next,
                                localSettings.notifyFriendRequests,
                                localSettings.notifyMessages,
                                localSettings.notifyRooms,
                                localSettings.notifyGifts
                            )
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ChampagneGold,
                            checkedTrackColor = PrimaryViolet
                        ),
                        modifier = Modifier.testTag("settings_dark_mode_switch")
                    )
                }
            }

            SettingsActionRow(
                icon = Icons.Filled.Info,
                title = strings.aboutNadi,
                subtitle = "v1.0.0",
                onClick = { showAboutDialog = true }
            )
            SettingsActionRow(
                icon = Icons.Filled.Help,
                title = strings.helpSupport,
                subtitle = if (strings.isArabic) "الأمان والدعم" else "Safety & Audio Help",
                onClick = { showHelpDialog = true }
            )
            SettingsActionRow(
                icon = Icons.AutoMirrored.Filled.ExitToApp,
                title = strings.logOut,
                tint = LiveCrimson,
                testTag = "settings_logout_button",
                onClick = { showSignOutConfirm = true }
            )
            SettingsActionRow(
                icon = Icons.Filled.DeleteForever,
                title = strings.deleteAccount,
                tint = LiveCrimson,
                testTag = "settings_delete_account_button",
                onClick = { showDeleteConfirm = true }
            )
        }
    }

    if (showSecurityDialog) {
        AlertDialog(
            onDismissRequest = { showSecurityDialog = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(strings.accountSecurity, color = ChampagneGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (strings.isArabic) {
                            "تم ربط حسابك بتوثيق جوجل الآمن (Credential Manager). المعرف العام الخاص بك: ${myProfile?.publicId ?: "---"}."
                        } else {
                            "Your account is secured via Google Identity (Credential Manager). Your Public ID: ${myProfile?.publicId ?: "---"}."
                        },
                        color = PrimaryIvory,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = if (strings.isArabic) {
                            "لاستعادة الوصول على جهاز جديد، قم بتسجيل الدخول بنفس حساب جوجل أو إدارة الأمان عبر حساب جوجل الخاص بك."
                        } else {
                            "To recover access on another device, sign in with the same Google Account or manage two-factor security through Google Account settings."
                        },
                        color = SecondaryMist,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showSecurityDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                ) { Text(strings.close) }
            }
        )
    }

    if (showNotificationsSheet) {
        var nf by remember { mutableStateOf(localSettings.notifyFriendRequests) }
        var nm by remember { mutableStateOf(localSettings.notifyMessages) }
        var nr by remember { mutableStateOf(localSettings.notifyRooms) }
        var ng by remember { mutableStateOf(localSettings.notifyGifts) }
        AlertDialog(
            onDismissRequest = { showNotificationsSheet = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(strings.notificationsPref, color = ChampagneGold, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    ToggleLine(if (strings.isArabic) "طلبات الصداقة" else "Friend Requests", nf) { nf = it }
                    ToggleLine(if (strings.isArabic) "الرسائل الخاصة" else "Messages", nm) { nm = it }
                    ToggleLine(if (strings.isArabic) "دعوات الغرف" else "Room Invitations", nr) { nr = it }
                    ToggleLine(if (strings.isArabic) "الهدايا" else "Gifts", ng) { ng = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNotificationsSheet = false
                        onUpdateSettings(localSettings.language, localSettings.darkMode, nf, nm, nr, ng)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryViolet)
                ) { Text(strings.save) }
            }
        )
    }

    if (showPrivacyDialog && myProfile != null) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(strings.privacy, color = ChampagneGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (strings.isArabic) "حالة البحث بالمعرف الدقيق:" else "Exact-ID Search Discoverability:",
                        color = SoftOrchid,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PUBLIC", "PRIVATE").forEach { vis ->
                            val active = myProfile.visibility == vis
                            Button(
                                onClick = { onUpdateVisibility(vis) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) PrimaryViolet else ElevatedAubergine
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(vis, color = PrimaryIvory)
                            }
                        }
                    }
                    Text(
                        text = if (strings.isArabic) {
                            "حتى في الوضع PUBLIC، لا يظهر حسابك في أي دليل عام أو قوائم عشوائية؛ بل فقط عند البحث الدقيق بالمعرف العام أو اسم المستخدم الكامل."
                        } else {
                            "Even in PUBLIC mode, your profile never appears in random directories—only upon an exact Public ID or exact username search."
                        },
                        color = SecondaryMist,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (blockedUsers.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(if (strings.isArabic) "الحسابات المحظورة:" else "Blocked Users:", color = SoftOrchid)
                        blockedUsers.forEach { b ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(b.blockedName, color = PrimaryIvory)
                                TextButton(onClick = { onUnblockUser(b.blockedId) }) { Text("Unblock", color = ChampagneGold) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text(strings.close, color = ChampagneGold) }
            }
        )
    }

    if (showAboutDialog) {
        val agoraConfigured = com.example.BuildConfig.AGORA_APP_ID
            .trim()
            .let { it.length == 32 && it.all(Char::isLetterOrDigit) && !it.startsWith("YOUR_") }
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("NADI EL FAN • نادي الفن", color = ChampagneGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Luxury bilingual Arabic & English social voice salon built with Firebase Auth, Cloud Firestore, and Agora RTC Voice SDK.",
                        color = PrimaryIvory,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = if (agoraConfigured) {
                            if (strings.isArabic) "محرك الصوت Agora: متصل ومُفعّل" else "Agora Voice Engine: Configured & Active"
                        } else {
                            if (strings.isArabic) "محرك الصوت Agora: أضف AGORA_APP_ID في لوحة Secrets لتفعيل البث المباشر" else "Agora Voice Engine: Add AGORA_APP_ID in AI Studio Secrets for cross-device RTC"
                        },
                        color = if (agoraConfigured) OnlineEmerald else ChampagneGold,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text(strings.close, color = ChampagneGold) }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = AubergineSurface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(strings.helpSupport, color = ChampagneGold, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (strings.isArabic) {
                            "• لإضافة صديق، شارك معرفك العام (NF...) أو ابحث عنه من صفحة البحث.\n• في الغرف الصوتية، امنح إذن المايكروفون وتأكد من رفع اليد للانضمام إلى مقاعد المتحدثين.\n• يمكنك حظر أو الإبلاغ عن أي مستخدم أو غرفة من شريط الأدوات العلوي."
                        } else {
                            "• Share your Public ID (NF...) or use the Search screen to find friends intentionally.\n• Inside a voice stage, grant microphone permission and raise your hand to speak.\n• Use Block or Report inside any room or peer profile for immediate moderation."
                        },
                        color = PrimaryIvory,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) { Text(strings.close, color = ChampagneGold) }
            }
        )
    }

    if (showSignOutConfirm) {
        NadiConfirmDialog(
            title = strings.logOut,
            message = if (strings.isArabic) "هل تريد تسجيل الخروج من حسابك في نادي الفن؟" else "Sign out of your NADI EL FAN account?",
            confirmText = strings.logOut,
            cancelText = strings.cancel,
            destructive = true,
            onConfirm = {
                showSignOutConfirm = false
                onSignOut()
            },
            onDismiss = { showSignOutConfirm = false }
        )
    }

    if (showDeleteConfirm) {
        NadiConfirmDialog(
            title = strings.deleteAccount,
            message = if (strings.isArabic) {
                "سيؤدي هذا إلى حذف ملفك الشخصي وإعداداتك ومحفظتك التجريبية نهائياً من نادي الفن."
            } else {
                "This permanently deletes your profile, account settings, and test wallet from NADI EL FAN."
            },
            confirmText = if (strings.isArabic) "حذف نهائي" else "Delete Permanently",
            cancelText = strings.cancel,
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                onDeleteAccount()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String = "",
    tint: androidx.compose.ui.graphics.Color = ChampagneGold,
    testTag: String? = null,
    onClick: () -> Unit
) {
    NadiGlassCard(
        onClick = onClick,
        elevated = true,
        modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = tint)
                Spacer(Modifier.width(12.dp))
                Text(title, color = if (tint == LiveCrimson) LiveCrimson else MaterialTheme.colorScheme.onSurface)
            }
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = SecondaryMist)
            }
        }
    }
}

@Composable
private fun ToggleLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = PrimaryIvory)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = ChampagneGold, checkedTrackColor = PrimaryViolet)
        )
    }
}

package com.example.ui.home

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.NadiSectionHeader
import com.example.ui.theme.AubergineSurface
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ElevatedAubergine
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.MidnightViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnlineEmerald
import com.example.ui.theme.PlatinumSilver
import com.example.ui.theme.PrimaryIvory
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.SecondaryMist
import com.example.ui.theme.SoftOrchid
import com.example.ui.theme.VelvetBorder

@Composable
fun HomeScreen(
    myProfile: UserProfile?,
    roomsState: UiState<List<VoiceRoom>>,
    onOpenSearch: () -> Unit,
    onOpenRoom: (VoiceRoom) -> Unit,
    onOpenCreateRoom: () -> Unit,
    onOpenAllRooms: () -> Unit
) {
    val strings = LocalAppStrings.current
    val categories = listOf("All", "Music", "Culture", "Fun", "Talk", "Poetry")
    var selectedCategory by remember { mutableStateOf("All") }

    val rooms = (roomsState as? UiState.Success)?.data.orEmpty()
    val filteredRooms = remember(rooms, selectedCategory) {
        if (selectedCategory == "All") rooms else rooms.filter { it.category == selectedCategory }
    }
    val featuredRoom = filteredRooms.firstOrNull()
    val secondaryRooms = remember(filteredRooms) {
        if (filteredRooms.size > 1) filteredRooms.drop(1) else emptyList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Premium member welcome card — personal details only, never a public member listing.
        item {
            NadiGlassCard(elevated = true) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (strings.isArabic) "مساحتك الإبداعية" else "YOUR CREATIVE SPACE",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            color = PrimaryViolet.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, PrimaryViolet.copy(alpha = 0.38f))
                        ) {
                            Text(
                                text = if (strings.isArabic) "عضوية نادي الفن" else "NADI EL FAN MEMBER",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftOrchid,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            NadiAvatar(
                                name = myProfile?.username ?: "Nadi",
                                avatarUrl = myProfile?.avatarUrl.orEmpty(),
                                size = 54.dp,
                                online = true,
                                goldRing = true
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (strings.isArabic) {
                                        "أهلاً، ${myProfile?.username ?: "عضو نادي الفن"}"
                                    } else {
                                        "Welcome, ${myProfile?.username ?: "Member"}"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "ID: ${myProfile?.publicId ?: "NF------"}  •  Lv.${myProfile?.level ?: 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold
                                )
                            }
                        }
                        Button(
                            onClick = onOpenCreateRoom,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryViolet,
                                contentColor = PrimaryIvory
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                            modifier = Modifier.testTag("home_quick_create_room")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (strings.isArabic) "أنشئ غرفة" else "Create",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        ChampagneGold.copy(alpha = 0.48f),
                                        PrimaryViolet.copy(alpha = 0.42f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Text(
                        text = if (strings.isArabic) {
                            "اكتشف المجالس الصوتية وابدأ مساحة تجمع أصحاب الاهتمامات المشتركة."
                        } else {
                            "Discover live voice stages and create a space around what inspires you."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Intentional Account Search Trigger
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenSearch)
                    .testTag("home_search_bar")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = strings.search,
                        tint = SoftOrchid
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = strings.searchUserPlaceholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Category pills
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    val selected = cat == selectedCategory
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
                    } else {
                        cat
                    }
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = {
                            Text(
                                text = categoryLabel,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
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
                        modifier = Modifier.testTag("home_cat_$cat")
                    )
                }
            }
        }

        // Hero Featured Live Stage with Bespoke Acoustic Artwork
        item {
            when {
                roomsState is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(224.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = ChampagneGold)
                    }
                }
                featuredRoom != null -> {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onOpenRoom(featuredRoom) }
                            .testTag("home_featured_room")
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AsyncImage(
                                model = R.drawable.img_featured_stage,
                                contentDescription = featuredRoom.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(248.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                ObsidianBg.copy(alpha = 0.40f),
                                                MidnightViolet.copy(alpha = 0.85f),
                                                ObsidianBg.copy(alpha = 0.96f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = LiveCrimson,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(PrimaryIvory)
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Text(
                                                text = strings.liveNow,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PrimaryIvory,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    Surface(
                                        color = AubergineSurface.copy(alpha = 0.86f),
                                        border = BorderStroke(1.dp, VelvetBorder),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = if (featuredRoom.passwordProtected) {
                                                if (strings.isArabic) "خاصة • ${featuredRoom.category}" else "PRIVATE • ${featuredRoom.category}"
                                            } else {
                                                featuredRoom.category
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChampagneGold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    NadiAvatar(
                                        name = featuredRoom.ownerName,
                                        avatarUrl = featuredRoom.ownerAvatarUrl,
                                        size = 58.dp,
                                        speaking = true,
                                        goldRing = true
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = featuredRoom.title,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = PrimaryIvory,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${strings.host}: ${featuredRoom.ownerName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ChampagneGold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.Headphones,
                                                contentDescription = null,
                                                tint = SoftOrchid,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "${featuredRoom.participantCount} ${strings.listeners} • ${featuredRoom.seatCount} seats",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PlatinumSilver
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = PrimaryViolet,
                                        border = BorderStroke(1.dp, SoftOrchid.copy(alpha = 0.55f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (strings.isArabic) "دخول" else "ENTER",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = PrimaryIvory,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                tint = PrimaryIvory,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    NadiEmptyState(
                        icon = Icons.Filled.Mic,
                        title = strings.createVoiceRoom,
                        description = strings.emptyRooms,
                        actionLabel = strings.createRoomBtn,
                        onActionClick = onOpenCreateRoom,
                        modifier = Modifier.testTag("home_launch_room_button")
                    )
                }
            }
        }

        // Live Voice Stages carousel
        item {
            NadiSectionHeader(
                title = strings.popularRooms,
                actionLabel = if (strings.isArabic) "عرض الكل" else "All Rooms",
                onActionClick = onOpenAllRooms
            )
            Spacer(Modifier.height(10.dp))
            if (filteredRooms.isEmpty()) {
                NadiGlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = ChampagneGold)
                        Text(
                            text = strings.emptyRooms,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(filteredRooms, key = { it.id }) { room ->
                        NadiGlassCard(
                            onClick = { onOpenRoom(room) },
                            elevated = true,
                            modifier = Modifier
                                .width(198.dp)
                                .testTag("home_room_card_${room.id}"),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = LiveCrimson.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = if (strings.isArabic) "مباشر" else "LIVE",
                                        color = LiveCrimson,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                                if (room.passwordProtected) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = if (strings.isArabic) "غرفة محمية" else "Password protected",
                                        tint = ChampagneGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(OnlineEmerald)
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                NadiAvatar(
                                    name = room.ownerName,
                                    avatarUrl = room.ownerAvatarUrl,
                                    size = 68.dp,
                                    goldRing = true
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = room.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${strings.host}: ${room.ownerName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${room.participantCount} ${strings.listeners}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold,
                                    maxLines = 1
                                )
                                Text(
                                    text = room.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftOrchid,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Curated Salons (Public Voice Rooms ONLY — NO random user profiles)
        if (secondaryRooms.isNotEmpty()) {
            item {
                NadiSectionHeader(
                    title = strings.curatedStages,
                    subtitle = if (strings.isArabic) "مجالس نشطة حسب الفئة" else "Active salons curated by topic"
                )
            }
            items(secondaryRooms, key = { "curated_${it.id}" }) { room ->
                NadiGlassCard(onClick = { onOpenRoom(room) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        NadiAvatar(
                            name = room.ownerName,
                            avatarUrl = room.ownerAvatarUrl,
                            size = 50.dp,
                            goldRing = true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = room.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${strings.host}: ${room.ownerName} • ${room.category}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = PrimaryViolet.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, PrimaryViolet.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "🎙 ${room.participantCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftOrchid,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Privacy Assurance Banner
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ElevatedAubergine)
                            .border(1.dp, VelvetBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = SoftOrchid,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (strings.isArabic) "خصوصية الحسابات مفعّلة" else "Private Discovery Active",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (strings.isArabic) {
                                "لا يتم عرض أي حسابات عشوائية. استخدم البحث الدقيق بالمعرف العام لإضافة الأصدقاء."
                            } else {
                                "Member accounts stay private and never appear in public carousels. Search intentionally by ID."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryMist
                        )
                    }
                }
            }
        }
    }
}

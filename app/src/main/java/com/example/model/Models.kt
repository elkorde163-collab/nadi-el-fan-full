package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val publicId: String = "",
    val language: String = "en",
    val darkMode: Boolean = true,
    val notifyFriendRequests: Boolean = true,
    val notifyMessages: Boolean = true,
    val notifyRooms: Boolean = true,
    val notifyGifts: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val publicId: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val age: Int? = null,
    val level: Long = 1L,
    val xp: Long = 0L,
    val membershipTier: String = "STANDARD",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val friendsCount: Long = 0L,
    val giftsReceivedCount: Long = 0L,
    val achievements: List<String> = emptyList(),
    val online: Boolean = true,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Wallet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val coins: Long = 12500L,
    val totalSpent: Long = 0L,
    val totalEarned: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoinTransaction(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val recipientId: String = "",
    val recipientName: String = "",
    val roomId: String = "",
    val giftId: String = "",
    val giftName: String = "",
    val amount: Long = 0L,
    val type: String = "GIFT_SENT",
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val fromName: String = "",
    val fromPublicId: String = "",
    val fromAvatarUrl: String = "",
    val toName: String = "",
    val status: String = "PENDING",
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val userIds: List<String> = emptyList(),
    val user1Name: String = "",
    val user1PublicId: String = "",
    val user1AvatarUrl: String = "",
    val user2Name: String = "",
    val user2PublicId: String = "",
    val user2AvatarUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Follower(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val targetId: String = "",
    val followerName: String = "",
    val targetName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockerId: String = "",
    val blockedId: String = "",
    val blockedName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceRoom(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val ownerAvatarUrl: String = "",
    val title: String = "",
    val category: String = "Music",
    val coverUrl: String = "",
    val announcement: String = "",
    val visibility: String = "PUBLIC",
    val passwordProtected: Boolean = false,
    val roomPasscodeHash: String = "",
    val seatCount: Long = 8L,
    val participantCount: Long = 1L,
    val active: Boolean = true,
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val bannedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomParticipant(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val publicId: String = "",
    val avatarUrl: String = "",
    val role: String = "LISTENER",
    val seatIndex: Long = -1L,
    val muted: Boolean = true,
    val speaking: Boolean = false,
    val handRaised: Boolean = false,
    val roomOwnerId: String = "",
    val roomAdminUids: List<String> = emptyList(),
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderAvatarUrl: String = "",
    val text: String = "",
    val type: String = "CHAT",
    val roomOwnerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val user1Id: String = "",
    val user1Name: String = "",
    val user1AvatarUrl: String = "",
    val user2Id: String = "",
    val user2Name: String = "",
    val user2AvatarUrl: String = "",
    val lastMessageText: String = "",
    val lastMessageType: String = "TEXT",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val type: String = "TEXT",
    val mediaUrl: String = "",
    val audioDurationSec: Long = 0L,
    val participantUids: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val avatarUrl: String = "",
    val ownerId: String = "",
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastSenderName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderAvatarUrl: String = "",
    val text: String = "",
    val type: String = "TEXT",
    val mediaUrl: String = "",
    val audioDurationSec: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val type: String = "FRIEND_REQUEST",
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class GiftItem(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val emoji: String,
    val cost: Long,
    val accentHex: Long
)

object GiftCatalog {
    val items = listOf(
        GiftItem("rose", "Rose", "وردة فاخرة", "🌹", 100L, 0xFFE11D48),
        GiftItem("heart", "Love Heart", "قلب المحبة", "💖", 200L, 0xFFEC4899),
        GiftItem("star", "Magic Star", "نجمة السحر", "🌟", 300L, 0xFFF59E0B),
        GiftItem("diamond", "Diamond", "ألماسة", "💎", 500L, 0xFF38BDF8),
        GiftItem("crown", "Royal Crown", "التاج الملكي", "👑", 1000L, 0xFFE6C27A),
        GiftItem("golden_gift", "Golden Gift", "الهدية الذهبية", "🎁", 1500L, 0xFFFBBF24),
        GiftItem("oud", "Royal Oud", "العود الملكي", "🎵", 2500L, 0xFF9333EA),
        GiftItem("falcon", "Falcon Crest", "شعار الصقر", "🦅", 5000L, 0xFFE6C27A)
    )

    fun byId(id: String): GiftItem = items.firstOrNull { it.id == id } ?: items.first()
}

data class AchievementDef(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val badge: String
)

object AchievementCatalog {
    val all = listOf(
        AchievementDef("FIRST_VOICE", "Voice Pioneer", "رائد الصوت", "🎙️"),
        AchievementDef("SOCIAL_STAR", "Social Butterfly", "نجم التواصل", "✨"),
        AchievementDef("GENEROUS_HOST", "Golden Patron", "راعي الذهب", "👑"),
        AchievementDef("ROOM_CREATOR", "Stage Founder", "مؤسس المنصة", "🎭")
    )
}

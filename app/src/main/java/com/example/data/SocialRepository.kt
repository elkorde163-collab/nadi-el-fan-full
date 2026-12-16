package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AppNotification
import com.example.model.BlockedUser
import com.example.model.Follower
import com.example.model.FriendRequest
import com.example.model.Friendship
import com.example.model.UserAccount
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required")

    private fun generatePublicId(): String {
        val number = Random.nextInt(100000, 999999)
        return "NF$number"
    }

    suspend fun ensureUserInitialized(firebaseUser: FirebaseUser): Result<UserProfile> {
        val uid = firebaseUser.uid
        val userRef = db.collection("users").document(uid)
        val profileRef = db.collection("profiles").document(uid)
        val walletRef = db.collection("wallets").document(uid)

        return try {
            val existingProfile = profileRef.get().await()
            if (existingProfile.exists()) {
                val parsed = existingProfile.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (parsed != null) {
                    // Ensure private account & wallet also exist
                    if (!userRef.get().await().exists()) {
                        userRef.set(
                            mapOf(
                                "userId" to uid,
                                "email" to (firebaseUser.email ?: ""),
                                "publicId" to parsed.publicId,
                                "language" to "en",
                                "darkMode" to true,
                                "notifyFriendRequests" to true,
                                "notifyMessages" to true,
                                "notifyRooms" to true,
                                "notifyGifts" to true,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    if (!walletRef.get().await().exists()) {
                        walletRef.set(
                            mapOf(
                                "userId" to uid,
                                "coins" to 12500L,
                                "totalSpent" to 0L,
                                "totalEarned" to 0L,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                    return Result.success(parsed)
                }
            }

            val publicId = generatePublicId()
            val displayName = (firebaseUser.displayName?.trim()?.takeIf { it.length >= 2 } ?: "Nadi Member")
                .take(40)
            val avatarUrl = firebaseUser.photoUrl?.toString()?.take(500)

            val batch = db.batch()
            batch.set(
                userRef,
                mapOf(
                    "userId" to uid,
                    "email" to (firebaseUser.email ?: ""),
                    "publicId" to publicId,
                    "language" to "en",
                    "darkMode" to true,
                    "notifyFriendRequests" to true,
                    "notifyMessages" to true,
                    "notifyRooms" to true,
                    "notifyGifts" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val profilePayload = mapOf(
                "userId" to uid,
                "publicId" to publicId,
                "username" to displayName,
                "usernameLower" to displayName.lowercase(),
                "bio" to "Welcome to NADI EL FAN ✨",
                "avatarUrl" to avatarUrl,
                "level" to 1L,
                "xp" to 0L,
                "membershipTier" to "STANDARD",
                "followersCount" to 0L,
                "followingCount" to 0L,
                "friendsCount" to 0L,
                "giftsReceivedCount" to 0L,
                "achievements" to listOf("FIRST_VOICE"),
                "online" to true,
                "visibility" to "PUBLIC",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            batch.set(profileRef, profilePayload)

            batch.set(
                walletRef,
                mapOf(
                    "userId" to uid,
                    "coins" to 12500L,
                    "totalSpent" to 0L,
                    "totalEarned" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val created = profileRef.get().await().toObject(
                UserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfile(
                id = uid,
                userId = uid,
                publicId = publicId,
                username = displayName,
                usernameLower = displayName.lowercase()
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "profiles/$uid")
            Result.failure(e)
        }
    }

    fun observeMyAccount(userId: String): Flow<UserAccount?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "profiles/$userId"
        emitAll(
            db.collection("profiles").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    suspend fun fetchProfileById(userId: String): Result<UserProfile?> {
        return try {
            requireUserId()
            if (userId.isBlank()) return Result.success(null)
            val snap = db.collection("profiles").document(userId).get().await()
            val parsed = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "profiles/$userId")
            Result.failure(e)
        }
    }

    /**
     * Strict Privacy Account Search:
     * Executes ONLY when the user explicitly submits a query.
     * Matches ONLY exact Public ID (e.g. NF123456) or exact username (case-insensitive).
     * Never exposes bulk member directories or prefix-scraped accounts.
     */
    suspend fun searchUsers(query: String): Result<List<UserProfile>> {
        return try {
            val uid = requireUserId()
            val trimmed = query.trim()
            if (trimmed.length < 2) return Result.success(emptyList())

            val upperId = trimmed.uppercase()
            val lowerName = trimmed.lowercase()

            val byPublicIdTask = db.collection("profiles")
                .whereEqualTo("visibility", "PUBLIC")
                .whereEqualTo("publicId", upperId)
                .limit(5)
                .get()
                .await()

            val byUsernameTask = db.collection("profiles")
                .whereEqualTo("visibility", "PUBLIC")
                .whereEqualTo("usernameLower", lowerName)
                .limit(5)
                .get()
                .await()

            val combined = (
                byPublicIdTask.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) +
                    byUsernameTask.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                )
                .distinctBy { it.userId }
                .filter { it.userId != uid && it.userId.isNotBlank() }

            Result.success(combined)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "profiles")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        username: String,
        bio: String,
        age: Int?,
        avatarUrl: String?,
        visibility: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "profiles/$uid"
        return try {
            val cleanName = username.trim().take(40)
            require(cleanName.length >= 2) { "Username must be at least 2 characters" }
            val payload = mutableMapOf<String, Any>(
                "username" to cleanName,
                "usernameLower" to cleanName.lowercase(),
                "bio" to bio.trim().take(300),
                "visibility" to if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (age != null && age in 13..120) {
                payload["age"] = age
            }
            if (!avatarUrl.isNullOrBlank()) {
                payload["avatarUrl"] = avatarUrl.take(500)
            }
            db.collection("profiles").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccountPreferences(
        language: String,
        darkMode: Boolean,
        notifyFriends: Boolean,
        notifyMessages: Boolean,
        notifyRooms: Boolean,
        notifyGifts: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "language" to if (language == "ar") "ar" else "en",
                    "darkMode" to darkMode,
                    "notifyFriendRequests" to notifyFriends,
                    "notifyMessages" to notifyMessages,
                    "notifyRooms" to notifyRooms,
                    "notifyGifts" to notifyGifts,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeFriendRequests(userId: String): Flow<List<FriendRequest>> = flow {
        val path = "friend_requests"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { it.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeFriendships(userId: String): Flow<List<Friendship>> = flow {
        val path = "friendships"
        emitAll(
            db.collection(path)
                .whereArrayContains("userIds", userId)
                .snapshots()
                .map { it.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeFollowing(userId: String): Flow<List<Follower>> = flow {
        val path = "followers"
        emitAll(
            db.collection(path)
                .whereEqualTo("followerId", userId)
                .snapshots()
                .map { it.toObjects(Follower::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUser>> = flow {
        val path = "blocked_users"
        emitAll(
            db.collection(path)
                .whereEqualTo("blockerId", userId)
                .snapshots()
                .map { it.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val path = "notifications"
        emitAll(
            db.collection(path)
                .whereEqualTo("recipientId", userId)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: com.google.firebase.Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun sendFriendRequest(sender: UserProfile, target: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val reqId = "${uid}_${target.userId}"
        val path = "friend_requests/$reqId"
        return try {
            require(uid != target.userId) { "Cannot add yourself" }
            val payload = mapOf(
                "fromUid" to uid,
                "toUid" to target.userId,
                "fromName" to sender.username.take(40),
                "fromPublicId" to sender.publicId,
                "fromAvatarUrl" to sender.avatarUrl.takeIf { it.isNotBlank() },
                "toName" to target.username.take(40),
                "status" to "PENDING",
                "participantUids" to listOf(uid, target.userId),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("friend_requests").document(reqId).set(payload).await()

            createNotification(
                recipientId = target.userId,
                senderId = uid,
                senderName = sender.username,
                type = "FRIEND_REQUEST",
                title = "Friend Request",
                body = "${sender.username} (${sender.publicId}) wants to connect!",
                targetId = reqId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToFriendRequest(
        request: FriendRequest,
        myProfile: UserProfile,
        accept: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            require(request.toUid == uid) { "Only recipient can respond" }
            val batch = db.batch()
            val reqRef = db.collection("friend_requests").document(request.id)
            batch.update(
                reqRef,
                mapOf(
                    "status" to if (accept) "ACCEPTED" else "REJECTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (accept) {
                val sorted = listOf(request.fromUid, request.toUid).sorted()
                val friendshipId = "${sorted[0]}_${sorted[1]}"
                val isFirst = sorted[0] == request.fromUid
                val friendshipPayload = mapOf(
                    "userIds" to sorted,
                    "user1Name" to if (isFirst) request.fromName else myProfile.username,
                    "user1PublicId" to if (isFirst) request.fromPublicId else myProfile.publicId,
                    "user1AvatarUrl" to (if (isFirst) request.fromAvatarUrl else myProfile.avatarUrl).takeIf { it.isNotBlank() },
                    "user2Name" to if (isFirst) myProfile.username else request.fromName,
                    "user2PublicId" to if (isFirst) myProfile.publicId else request.fromPublicId,
                    "user2AvatarUrl" to (if (isFirst) myProfile.avatarUrl else request.fromAvatarUrl).takeIf { it.isNotBlank() },
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(db.collection("friendships").document(friendshipId), friendshipPayload)
                batch.update(
                    db.collection("profiles").document(request.fromUid),
                    mapOf("friendsCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    db.collection("profiles").document(uid),
                    mapOf("friendsCount" to FieldValue.increment(1), "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            if (accept) {
                createNotification(
                    recipientId = request.fromUid,
                    senderId = uid,
                    senderName = myProfile.username,
                    type = "REQUEST_ACCEPTED",
                    title = "Friend Request Accepted",
                    body = "${myProfile.username} accepted your friend request!",
                    targetId = uid
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "friend_requests/${request.id}")
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendship: Friendship): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val otherId = friendship.userIds.firstOrNull { it != uid } ?: return Result.success(Unit)
            val batch = db.batch()
            batch.delete(db.collection("friendships").document(friendship.id))
            batch.update(
                db.collection("profiles").document(uid),
                mapOf("friendsCount" to FieldValue.increment(-1), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("profiles").document(otherId),
                mapOf("friendsCount" to FieldValue.increment(-1), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "friendships/${friendship.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(myProfile: UserProfile, target: UserProfile, currentlyFollowing: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val followId = "${uid}_${target.userId}"
        return try {
            val batch = db.batch()
            val followRef = db.collection("followers").document(followId)
            val delta = if (currentlyFollowing) -1L else 1L
            if (currentlyFollowing) {
                batch.delete(followRef)
            } else {
                batch.set(
                    followRef,
                    mapOf(
                        "followerId" to uid,
                        "targetId" to target.userId,
                        "followerName" to myProfile.username.take(40),
                        "targetName" to target.username.take(40),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("profiles").document(target.userId),
                mapOf("followersCount" to FieldValue.increment(delta), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("profiles").document(uid),
                mapOf("followingCount" to FieldValue.increment(delta), "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "followers/$followId")
            Result.failure(e)
        }
    }

    suspend fun blockUser(targetUid: String, targetName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val blockId = "${uid}_$targetUid"
        return try {
            db.collection("blocked_users").document(blockId).set(
                mapOf(
                    "blockerId" to uid,
                    "blockedId" to targetUid,
                    "blockedName" to targetName.take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "blocked_users/$blockId")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val blockId = "${uid}_$targetUid"
        return try {
            db.collection("blocked_users").document(blockId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "blocked_users/$blockId")
            Result.failure(e)
        }
    }

    suspend fun reportTarget(
        targetId: String,
        targetType: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val payload = mapOf(
                "reporterId" to uid,
                "targetId" to targetId.take(128),
                "targetType" to targetType,
                "reason" to reason.take(80),
                "details" to details.take(500).takeIf { it.isNotBlank() },
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("reports").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
            Result.failure(e)
        }
    }

    suspend fun createNotification(
        recipientId: String,
        senderId: String,
        senderName: String,
        type: String,
        title: String,
        body: String,
        targetId: String = ""
    ) {
        if (recipientId == senderId) return
        try {
            val payload = mapOf(
                "recipientId" to recipientId,
                "senderId" to senderId,
                "senderName" to senderName.take(40),
                "type" to type,
                "title" to title.take(80),
                "body" to body.take(240),
                "targetId" to targetId.take(128).takeIf { it.isNotBlank() },
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("notifications").document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications")
        }
    }

    suspend fun deleteAccountData(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return try {
            val batch = db.batch()
            batch.delete(db.collection("users").document(uid))
            batch.delete(db.collection("profiles").document(uid))
            batch.delete(db.collection("wallets").document(uid))
            batch.commit().await()
            user.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid")
            Result.failure(e)
        }
    }
}

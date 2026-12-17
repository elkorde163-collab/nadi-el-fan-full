package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.RoomMessage
import com.example.model.RoomParticipant
import com.example.model.UserProfile
import com.example.model.VoiceRoom
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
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
import java.security.MessageDigest

class VoiceRoomRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required")

    fun hashPasscode(raw: String): String {
        if (raw.isBlank()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.trim().toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun observePublicRooms(): Flow<List<VoiceRoom>> = flow {
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active }
                        .sortedByDescending { it.participantCount }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMyOwnedRooms(userId: String): Flow<List<VoiceRoom>> = flow {
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerId", userId)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<VoiceRoom?> = flow {
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { it.toObject(VoiceRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeParticipants(roomId: String, roomOwnerId: String): Flow<List<RoomParticipant>> = flow {
        val path = "rooms/$roomId/participants"
        emitAll(
            db.collection("rooms").document(roomId).collection("participants")
                .whereEqualTo("roomOwnerId", roomOwnerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomParticipant::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.seatIndex }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeRoomMessages(roomId: String, roomOwnerId: String): Flow<List<RoomMessage>> = flow {
        val path = "rooms/$roomId/messages"
        emitAll(
            db.collection("rooms").document(roomId).collection("messages")
                .whereEqualTo("roomOwnerId", roomOwnerId)
                .limit(80)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser != null) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createRoom(
        owner: UserProfile,
        title: String,
        category: String,
        visibility: String,
        seatCount: Int,
        passcode: String,
        announcement: String = "Welcome everyone to ${title.trim()}!"
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val cleanTitle = title.trim().take(60)
            require(cleanTitle.length >= 2) { "Room title must be at least 2 characters" }
            val safeCategory = if (category in listOf("Music", "Culture", "Fun", "Talk", "Poetry")) category else "Music"
            val safeVisibility = if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC"
            val safeSeats = seatCount.coerceIn(4, 12).toLong()

            val safeOwnerName = owner.username.trim().ifBlank { "Nadi Member" }.take(40)
            val safePublicId = owner.publicId.trim().ifBlank { "NF100000" }.take(16)
            val safeAvatar = owner.avatarUrl.trim().takeIf { it.isNotBlank() }?.take(500)

            val roomRef = db.collection("rooms").document()
            val roomPayload = mapOf(
                "ownerId" to uid,
                "ownerName" to safeOwnerName,
                "ownerAvatarUrl" to safeAvatar,
                "title" to cleanTitle,
                "category" to safeCategory,
                "announcement" to announcement.trim().take(240),
                "visibility" to safeVisibility,
                "passwordProtected" to false,
                "seatCount" to safeSeats,
                "participantCount" to 1L,
                "active" to true,
                "memberUids" to listOf(uid),
                "adminUids" to listOf(uid),
                "bannedUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val participantPayload = mapOf(
                "userId" to uid,
                "username" to safeOwnerName,
                "publicId" to safePublicId,
                "avatarUrl" to safeAvatar,
                "role" to "HOST",
                "seatIndex" to 0L,
                "muted" to false,
                "speaking" to false,
                "handRaised" to false,
                "roomOwnerId" to uid,
                "roomAdminUids" to listOf(uid),
                "joinedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val welcomeMsg = mapOf(
                "senderId" to uid,
                "senderName" to safeOwnerName,
                "senderAvatarUrl" to safeAvatar,
                "text" to "Welcome everyone! Enjoy the live stage 🎵",
                "type" to "ANNOUNCEMENT",
                "roomOwnerId" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            // Commit parent room first so subcollection security rules see the persisted room
            roomRef.set(roomPayload).await()

            val batch = db.batch()
            batch.set(roomRef.collection("participants").document(uid), participantPayload)
            batch.set(roomRef.collection("messages").document(), welcomeMsg)
            batch.commit().await()

            Result.success(roomRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms")
            Result.failure(e)
        }
    }

    suspend fun joinRoom(
        room: VoiceRoom,
        profile: UserProfile,
        enteredPasscode: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            if (uid in room.bannedUids) {
                return Result.failure(IllegalStateException("You are banned from this room"))
            }
            if (room.visibility == "PRIVATE" && room.ownerId != uid && uid !in room.memberUids) {
                return Result.failure(IllegalStateException("This private room requires an invitation from its owner."))
            }
            val roomRef = db.collection("rooms").document(room.id)
            val partRef = roomRef.collection("participants").document(uid)
            val existingPart = partRef.get().await()
            val isOwner = room.ownerId == uid

            val batch = db.batch()
            if (room.ownerId == uid && (room.passwordProtected || room.roomPasscodeHash.isNotBlank())) {
                batch.update(roomRef, mapOf(
                    "passwordProtected" to false,
                    "roomPasscodeHash" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }
            if (!existingPart.exists()) {
                val partPayload = mapOf(
                    "userId" to uid,
                    "username" to profile.username.take(40),
                    "publicId" to profile.publicId,
                    "avatarUrl" to profile.avatarUrl.takeIf { it.isNotBlank() },
                    "role" to if (isOwner) "HOST" else "LISTENER",
                    "seatIndex" to if (isOwner) 0L else -1L,
                    "muted" to !isOwner,
                    "speaking" to false,
                    "handRaised" to false,
                    "roomOwnerId" to room.ownerId,
                    "roomAdminUids" to room.adminUids,
                    "joinedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(partRef, partPayload)
                batch.update(
                    roomRef,
                    mapOf(
                        "participantCount" to FieldValue.increment(1),
                        "memberUids" to if (room.visibility == "PUBLIC") FieldValue.arrayUnion(uid) else room.memberUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "rooms/${room.id}/participants/$uid")
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(room: VoiceRoom): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val roomRef = db.collection("rooms").document(room.id)
            val partRef = roomRef.collection("participants").document(uid)
            val snap = partRef.get().await()
            if (snap.exists()) {
                val batch = db.batch()
                batch.delete(partRef)
                val nextCount = (room.participantCount - 1L).coerceAtLeast(0L)
                batch.update(
                    roomRef,
                    mapOf(
                        "participantCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "rooms/${room.id}/participants/$uid")
            Result.failure(e)
        }
    }

    suspend fun toggleHandRaise(roomId: String, handRaised: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("rooms").document(roomId).collection("participants").document(uid)
                .update(
                    mapOf(
                        "handRaised" to handRaised,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId/participants/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateMyAudioState(roomId: String, muted: Boolean, speaking: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("rooms").document(roomId).collection("participants").document(uid)
                .update(
                    mapOf(
                        "muted" to muted,
                        "speaking" to speaking,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId/participants/$uid")
            Result.failure(e)
        }
    }

    suspend fun stepDownToListener(roomId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("rooms").document(roomId).collection("participants").document(uid)
                .update(
                    mapOf(
                        "role" to "LISTENER",
                        "seatIndex" to -1L,
                        "muted" to true,
                        "speaking" to false,
                        "handRaised" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId/participants/$uid")
            Result.failure(e)
        }
    }

    suspend fun promoteToSpeaker(room: VoiceRoom, targetUid: String, seatIndex: Int): Result<Unit> {
        return try {
            requireUserId()
            db.collection("rooms").document(room.id).collection("participants").document(targetUid)
                .update(
                    mapOf(
                        "role" to if (targetUid in room.adminUids && targetUid != room.ownerId) "ADMIN" else "SPEAKER",
                        "seatIndex" to seatIndex.toLong(),
                        "muted" to false,
                        "handRaised" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/${room.id}/participants/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun removeSpeaker(room: VoiceRoom, targetUid: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("rooms").document(room.id).collection("participants").document(targetUid)
                .update(
                    mapOf(
                        "role" to "LISTENER",
                        "seatIndex" to -1L,
                        "muted" to true,
                        "speaking" to false,
                        "handRaised" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/${room.id}/participants/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun muteParticipant(roomId: String, targetUid: String, muted: Boolean): Result<Unit> {
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).collection("participants").document(targetUid)
                .update(
                    mapOf(
                        "muted" to muted,
                        "speaking" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomId/participants/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun toggleRoomAdmin(room: VoiceRoom, targetUid: String, makeAdmin: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (room.ownerId != uid) return Result.failure(IllegalStateException("Only the room owner can manage admins"))
        return try {
            val nextAdmins = if (makeAdmin) {
                (room.adminUids + targetUid).distinct()
            } else {
                room.adminUids.filter { it != targetUid || it == room.ownerId }
            }
            val batch = db.batch()
            batch.update(
                db.collection("rooms").document(room.id),
                mapOf("adminUids" to nextAdmins, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                db.collection("rooms").document(room.id).collection("participants").document(targetUid),
                mapOf(
                    "role" to if (makeAdmin) "ADMIN" else "SPEAKER",
                    "roomAdminUids" to nextAdmins,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/${room.id}")
            Result.failure(e)
        }
    }

    suspend fun banParticipant(room: VoiceRoom, targetUid: String): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("rooms").document(room.id),
                mapOf(
                    "bannedUids" to FieldValue.arrayUnion(targetUid),
                    "participantCount" to (room.participantCount - 1L).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.delete(db.collection("rooms").document(room.id).collection("participants").document(targetUid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/${room.id}")
            Result.failure(e)
        }
    }

    suspend fun updateRoomInfo(
        room: VoiceRoom,
        title: String,
        announcement: String,
        visibility: String
    ): Result<Unit> {
        return try {
            requireUserId()
            db.collection("rooms").document(room.id).update(
                mapOf(
                    "title" to title.trim().take(60),
                    "announcement" to announcement.trim().take(240),
                    "visibility" to if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/${room.id}")
            Result.failure(e)
        }
    }

    suspend fun sendRoomMessage(
        room: VoiceRoom,
        sender: UserProfile,
        text: String,
        type: String = "CHAT"
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val clean = text.trim().take(500)
        if (clean.isEmpty()) return Result.success(Unit)
        return try {
            val payload = mapOf(
                "senderId" to uid,
                "senderName" to sender.username.take(40),
                "senderAvatarUrl" to sender.avatarUrl.takeIf { it.isNotBlank() },
                "text" to clean,
                "type" to type,
                "roomOwnerId" to room.ownerId,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            db.collection("rooms").document(room.id).collection("messages").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rooms/${room.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun inviteUserToRoom(room: VoiceRoom, sender: UserProfile, targetUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid != room.ownerId && uid !in room.adminUids) {
            return Result.failure(IllegalStateException("Only the room owner or an admin can invite members"))
        }
        if (targetUid.isBlank() || targetUid == uid) {
            return Result.failure(IllegalArgumentException("Invalid room invite target"))
        }
        return try {
            db.collection("rooms").document(room.id).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(targetUid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                db.collection("notifications").document().set(
                    mapOf(
                        "recipientId" to targetUid,
                        "senderId" to uid,
                        "senderName" to sender.username.take(40),
                        "type" to "ROOM_INVITE",
                        "title" to "Voice Room Invitation",
                        "body" to "${sender.username} invited you to join '${room.title}'",
                        "targetId" to room.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rooms/${room.id}")
            Result.failure(e)
        }
    }
}

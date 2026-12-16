package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.ChatGroup
import com.example.model.Conversation
import com.example.model.DirectMessage
import com.example.model.GroupMessage
import com.example.model.UserProfile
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

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeDirectMessages(conversationId: String, userId: String): Flow<List<DirectMessage>> = flow {
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("participantUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun ensureConversation(
        myProfile: UserProfile,
        otherProfile: UserProfile,
        isFriend: Boolean,
        isBlocked: Boolean
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (isBlocked) return Result.failure(IllegalStateException("Messaging is blocked between these accounts"))
        if (!isFriend) return Result.failure(IllegalStateException("Accept a friend request first to start a private chat"))

        val sorted = listOf(uid, otherProfile.userId).sorted()
        val convId = "${sorted[0]}_${sorted[1]}"
        return try {
            val convRef = db.collection("conversations").document(convId)
            val snap = convRef.get().await()
            if (!snap.exists()) {
                val isFirstMe = sorted[0] == uid
                val payload = mapOf(
                    "participantUids" to sorted,
                    "user1Id" to sorted[0],
                    "user1Name" to (if (isFirstMe) myProfile.username else otherProfile.username).take(40),
                    "user1AvatarUrl" to (if (isFirstMe) myProfile.avatarUrl else otherProfile.avatarUrl).takeIf { it.isNotBlank() },
                    "user2Id" to sorted[1],
                    "user2Name" to (if (isFirstMe) otherProfile.username else myProfile.username).take(40),
                    "user2AvatarUrl" to (if (isFirstMe) otherProfile.avatarUrl else myProfile.avatarUrl).takeIf { it.isNotBlank() },
                    "lastMessageText" to "",
                    "lastMessageType" to "TEXT",
                    "lastSenderId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                convRef.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun sendDirectMessage(
        conversationId: String,
        sender: UserProfile,
        participantUids: List<String>,
        text: String,
        type: String = "TEXT",
        mediaUrl: String = "",
        audioDurationSec: Long = 0L
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            val previewText = when (type) {
                "IMAGE" -> "📷 Photo"
                "VOICE" -> "🎙️ Voice (${audioDurationSec}s)"
                "FILE" -> "📎 Attachment"
                else -> text.trim().take(500)
            }
            val msgPayload = mapOf(
                "senderId" to uid,
                "senderName" to sender.username.take(40),
                "text" to text.trim().take(2000),
                "type" to type,
                "mediaUrl" to mediaUrl.takeIf { it.isNotBlank() }?.take(500),
                "audioDurationSec" to audioDurationSec.coerceIn(0L, 300L),
                "participantUids" to participantUids,
                "readBy" to listOf(uid),
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageType" to type,
                    "lastSenderId" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val recipientId = participantUids.firstOrNull { it != uid }
            if (recipientId != null) {
                db.collection("notifications").document().set(
                    mapOf(
                        "recipientId" to recipientId,
                        "senderId" to uid,
                        "senderName" to sender.username.take(40),
                        "type" to "MESSAGE",
                        "title" to sender.username,
                        "body" to previewText,
                        "targetId" to conversationId,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$conversationId/messages")
            Result.failure(e)
        }
    }

    suspend fun markDirectMessageRead(conversationId: String, messageId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update("readBy", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun deleteDirectMessage(conversationId: String, messageId: String): Result<Unit> {
        return try {
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update(mapOf("deleted" to true, "text" to "This message was deleted"))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
            Result.failure(e)
        }
    }

    fun observeGroups(userId: String): Flow<List<ChatGroup>> = flow {
        val path = "groups"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeGroupMessages(groupId: String, userId: String): Flow<List<GroupMessage>> = flow {
        val path = "groups/$groupId/messages"
        emitAll(
            db.collection("groups").document(groupId).collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createGroup(
        owner: UserProfile,
        name: String,
        description: String,
        memberUids: List<String>
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val cleanName = name.trim().take(60)
            require(cleanName.length >= 2) { "Group name must be at least 2 characters" }
            val allMembers = (listOf(uid) + memberUids).distinct().take(50)
            val groupRef = db.collection("groups").document()
            val payload = mapOf(
                "name" to cleanName,
                "description" to description.trim().take(200),
                "ownerId" to uid,
                "adminUids" to listOf(uid),
                "memberUids" to allMembers,
                "lastMessageText" to "Group created by ${owner.username}",
                "lastSenderName" to owner.username.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            groupRef.set(payload).await()
            Result.success(groupRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "groups")
            Result.failure(e)
        }
    }

    suspend fun sendGroupMessage(
        group: ChatGroup,
        sender: UserProfile,
        text: String,
        type: String = "TEXT",
        mediaUrl: String = "",
        audioDurationSec: Long = 0L
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val groupRef = db.collection("groups").document(group.id)
            val msgRef = groupRef.collection("messages").document()
            val preview = when (type) {
                "IMAGE" -> "📷 Photo"
                "VOICE" -> "🎙️ Voice (${audioDurationSec}s)"
                else -> text.trim().take(500)
            }
            val msgPayload = mapOf(
                "senderId" to uid,
                "senderName" to sender.username.take(40),
                "senderAvatarUrl" to sender.avatarUrl.takeIf { it.isNotBlank() },
                "text" to text.trim().take(2000),
                "type" to type,
                "mediaUrl" to mediaUrl.takeIf { it.isNotBlank() }?.take(500),
                "audioDurationSec" to audioDurationSec.coerceIn(0L, 300L),
                "memberUids" to group.memberUids,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                groupRef,
                mapOf(
                    "lastMessageText" to preview,
                    "lastSenderName" to sender.username.take(40),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "groups/${group.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun updateGroupMembers(group: ChatGroup, nextMemberUids: List<String>): Result<Unit> {
        return try {
            db.collection("groups").document(group.id).update(
                mapOf(
                    "memberUids" to nextMemberUids.distinct().take(50),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/${group.id}")
            Result.failure(e)
        }
    }
}

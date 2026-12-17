package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.CoinTransaction
import com.example.model.GiftItem
import com.example.model.UserProfile
import com.example.model.Wallet
import com.google.firebase.Firebase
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

class WalletRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun observeWallet(userId: String): Flow<Wallet?> = flow {
        val path = "wallets/$userId"
        emitAll(
            db.collection("wallets").document(userId)
                .snapshots()
                .map { it.toObject(Wallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<CoinTransaction>> = flow {
        val path = "transactions"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", userId)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CoinTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun sendGift(
        sender: UserProfile,
        recipientId: String,
        recipientName: String,
        gift: GiftItem,
        roomId: String = "",
        roomOwnerId: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid == recipientId) {
            return Result.failure(IllegalArgumentException("You cannot send a gift to yourself"))
        }
        return try {
            val senderWalletRef = db.collection("wallets").document(uid)
            val recipientWalletRef = db.collection("wallets").document(recipientId)
            val recipientProfileRef = db.collection("profiles").document(recipientId)
            val txRef = db.collection("transactions").document()
            val transferId = txRef.id

            db.runTransaction { tx ->
                val senderSnap = tx.get(senderWalletRef)
                val currentCoins = senderSnap.getLong("coins") ?: 0L
                val currentSpent = senderSnap.getLong("totalSpent") ?: 0L
                if (currentCoins < gift.cost) {
                    throw IllegalStateException("Insufficient coin balance (${currentCoins} < ${gift.cost})")
                }
                val recWalletSnap = tx.get(recipientWalletRef)
                val recProfileSnap = tx.get(recipientProfileRef)
                if (!recWalletSnap.exists()) {
                    throw IllegalStateException("Recipient wallet is not initialized")
                }

                tx.update(
                    senderWalletRef,
                    mapOf(
                        "coins" to (currentCoins - gift.cost),
                        "totalSpent" to (currentSpent + gift.cost),
                        "lastTransferId" to transferId,
                        "lastTransferRecipientId" to recipientId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                val recCoins = recWalletSnap.getLong("coins") ?: 0L
                val recEarned = recWalletSnap.getLong("totalEarned") ?: 0L
                tx.update(
                    recipientWalletRef,
                    mapOf(
                        "coins" to (recCoins + gift.cost),
                        "totalEarned" to (recEarned + gift.cost),
                        "lastTransferId" to transferId,
                        "lastTransferSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                if (recProfileSnap.exists()) {
                    val recXp = (recProfileSnap.getLong("xp") ?: 0L) + gift.cost
                    val newLevel = (1L + recXp / 1000L).coerceAtMost(999L)
                    val newTier = when {
                        newLevel >= 25L -> "ROYAL"
                        newLevel >= 10L -> "GOLD"
                        else -> "STANDARD"
                    }
                    val recGifts = (recProfileSnap.getLong("giftsReceivedCount") ?: 0L) + 1L
                    tx.update(
                        recipientProfileRef,
                        mapOf(
                            "giftsReceivedCount" to recGifts,
                            "xp" to recXp,
                            "level" to newLevel,
                            "membershipTier" to newTier,
                            "lastGiftTransferId" to transferId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val txPayload = mapOf(
                    "senderId" to uid,
                    "senderName" to sender.username.take(40),
                    "recipientId" to recipientId,
                    "recipientName" to recipientName.take(40),
                    "roomId" to roomId.takeIf { it.isNotBlank() },
                    "giftId" to gift.id,
                    "giftName" to gift.nameEn,
                    "amount" to gift.cost,
                    "type" to "GIFT_SENT",
                    "participantUids" to listOf(uid, recipientId),
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                tx.set(txRef, txPayload)
            }.await()

            if (roomId.isNotBlank() && roomOwnerId.isNotBlank()) {
                val roomMsgPayload = mapOf(
                    "senderId" to uid,
                    "senderName" to sender.username.take(40),
                    "senderAvatarUrl" to sender.avatarUrl.takeIf { it.isNotBlank() },
                    "text" to "Sent ${gift.emoji} ${gift.nameEn} (${gift.cost} coins) to $recipientName!",
                    "type" to "GIFT",
                    "roomOwnerId" to roomOwnerId,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                runCatching {
                    db.collection("rooms").document(roomId).collection("messages").document().set(roomMsgPayload).await()
                }
            }

            val notifPayload = mapOf(
                "recipientId" to recipientId,
                "senderId" to uid,
                "senderName" to sender.username.take(40),
                "type" to "GIFT",
                "title" to "Gift Received ${gift.emoji}",
                "body" to "${sender.username} sent you ${gift.nameEn} (+${gift.cost} Coins)!",
                "targetId" to roomId.takeIf { it.isNotBlank() },
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            runCatching {
                db.collection("notifications").document().set(notifPayload).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "wallets/$uid")
            Result.failure(e)
        }
    }
}

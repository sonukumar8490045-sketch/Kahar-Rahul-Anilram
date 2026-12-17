package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong

class ArenaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun roundCurrency(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filter { it is com.google.firebase.firestore.FirebaseFirestoreException }
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<WalletTransaction>> = flow {
        val path = "users/$userId/transactions"
        emitAll(
            db.collection("users").document(userId).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WalletTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filter { it is com.google.firebase.firestore.FirebaseFirestoreException }
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeGameSessions(userId: String): Flow<List<GameSession>> = flow {
        val path = "users/$userId/gameSessions"
        emitAll(
            db.collection("users").document(userId).collection("gameSessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GameSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filter { it is com.google.firebase.firestore.FirebaseFirestoreException }
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Creates user profile on first login with instant ₹20 Welcome Bonus and initial ledger record.
     * Returns true if this was a brand-new account receiving the ₹20 welcome bonus.
     */
    suspend fun ensureUserProfileAndWelcomeBonus(user: FirebaseUser): Result<Boolean> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "Authenticated user mismatch." }
            val userRef = db.collection("users").document(uid)
            val snapshot = userRef.get().await()
            if (snapshot.exists()) {
                return Result.success(false)
            }

            val cleanName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Arena Player")
                .take(60)
            val cleanEmail = (user.email ?: "").take(120)
            val cleanPhone = (user.phoneNumber ?: "").take(20)
            val referral = "KHEL${uid.replace(Regex("[^A-Za-z0-9]"), "").take(6).uppercase().padEnd(4, '9')}"

            val batch = db.batch()
            val profilePayload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "email" to cleanEmail,
                "phoneNumber" to cleanPhone,
                "walletBalance" to 20.0,
                "bonusClaimed" to true,
                "totalWins" to 0L,
                "totalGamesPlayed" to 0L,
                "totalShares" to 0L,
                "referralCode" to referral,
                "savedUpiId" to "",
                "savedAccountHolder" to "",
                "savedAccountNumber" to "",
                "savedIfscCode" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(userRef, profilePayload)

            val txRef = userRef.collection("transactions").document()
            val bonusTxPayload = mapOf(
                "userId" to uid,
                "type" to TransactionType.WELCOME_BONUS.name,
                "amount" to 20.0,
                "title" to "First Login Welcome Bonus",
                "subtitle" to "Instant ₹20 joining bonus credited",
                "status" to TransactionStatus.COMPLETED.name,
                "method" to PaymentMethod.BONUS.name,
                "referenceId" to "WELCOME20",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(txRef, bonusTxPayload)
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileInfo(
        userId: String,
        displayName: String,
        phoneNumber: String,
        savedUpiId: String,
        savedAccountHolder: String,
        savedAccountNumber: String,
        savedIfscCode: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            val trimmedName = displayName.trim().take(60)
            require(trimmedName.isNotEmpty()) { "Display name cannot be empty" }

            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to trimmedName,
                    "phoneNumber" to phoneNumber.trim().take(20),
                    "savedUpiId" to savedUpiId.trim().take(80),
                    "savedAccountHolder" to savedAccountHolder.trim().take(80),
                    "savedAccountNumber" to savedAccountNumber.trim().take(30),
                    "savedIfscCode" to savedIfscCode.trim().uppercase().take(20),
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

    suspend fun depositFunds(
        userId: String,
        amount: Double,
        method: PaymentMethod,
        referenceId: String
    ): Result<Unit> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            val roundedAmount = roundCurrency(amount)
            require(roundedAmount in 1.0..100000.0) { "Deposit amount must be between ₹1 and ₹1,00,000" }

            val userRef = db.collection("users").document(uid)
            val txRef = userRef.collection("transactions").document()
            val cleanRef = referenceId.trim().ifBlank { "UPI${System.currentTimeMillis().toString().takeLast(8)}" }.take(80)
            val methodLabel = if (method == PaymentMethod.QR_UPI) "QR Code UPI Deposit" else "UPI App Deposit"

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentBalance = snap.getDouble("walletBalance") ?: 0.0
                val newBalance = roundCurrency(currentBalance + roundedAmount)
                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to newBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to TransactionType.DEPOSIT.name,
                        "amount" to roundedAmount,
                        "title" to methodLabel,
                        "subtitle" to "Instant wallet top-up • Ref $cleanRef",
                        "status" to TransactionStatus.COMPLETED.name,
                        "method" to method.name,
                        "referenceId" to cleanRef,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun withdrawFunds(
        userId: String,
        amount: Double,
        method: PaymentMethod,
        destinationLabel: String,
        referenceId: String
    ): Result<Unit> {
        val path = "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            val roundedAmount = roundCurrency(amount)
            require(roundedAmount >= 10.0) { "Minimum withdrawal is ₹10" }

            val userRef = db.collection("users").document(uid)
            val txRef = userRef.collection("transactions").document()
            val cleanRef = referenceId.trim().take(80)
            val title = if (method == PaymentMethod.UPI) "UPI Instant Withdrawal" else "Bank IMPS Withdrawal"

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentBalance = snap.getDouble("walletBalance") ?: 0.0
                if (currentBalance + 0.001 < roundedAmount) {
                    throw IllegalStateException("Insufficient wallet balance (₹$currentBalance)")
                }
                val newBalance = roundCurrency((currentBalance - roundedAmount).coerceAtLeast(0.0))
                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to newBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to TransactionType.WITHDRAWAL.name,
                        "amount" to roundedAmount,
                        "title" to title,
                        "subtitle" to destinationLabel.take(160),
                        "status" to TransactionStatus.COMPLETED.name,
                        "method" to method.name,
                        "referenceId" to cleanRef,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Records a completed game round atomically, adjusting wallet balance and adding session + ledger records.
     * Returns the created gameSession document ID so the user can immediately claim a Share Reward.
     */
    suspend fun recordGameResult(
        userId: String,
        gameType: GameType,
        stakeAmount: Double,
        payoutAmount: Double,
        score: Long,
        multiplier: Double,
        outcome: GameOutcome,
        summary: String
    ): Result<String> {
        val path = "users/$userId/gameSessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            val cleanStake = roundCurrency(stakeAmount.coerceAtLeast(0.0))
            val cleanPayout = roundCurrency(payoutAmount.coerceAtLeast(0.0))
            val cleanMult = roundCurrency(multiplier.coerceAtLeast(0.0))
            val cleanScore = score.coerceAtLeast(0L)
            val cleanSummary = summary.trim().ifBlank { "${gameType.title} round completed" }.take(160)

            val userRef = db.collection("users").document(uid)
            val sessionRef = userRef.collection("gameSessions").document()
            val txStakeRef = userRef.collection("transactions").document()
            val txWinRef = userRef.collection("transactions").document()

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentBalance = snap.getDouble("walletBalance") ?: 0.0
                if (currentBalance + 0.001 < cleanStake) {
                    throw IllegalStateException("Insufficient balance for ₹$cleanStake entry")
                }
                val newBalance = roundCurrency((currentBalance - cleanStake + cleanPayout).coerceAtLeast(0.0))
                val currentWins = snap.getLong("totalWins") ?: 0L
                val currentPlayed = snap.getLong("totalGamesPlayed") ?: 0L
                val isWin = outcome == GameOutcome.WON || (outcome == GameOutcome.CASHED_OUT && cleanPayout > cleanStake)

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to newBalance,
                        "totalWins" to (currentWins + if (isWin) 1L else 0L),
                        "totalGamesPlayed" to (currentPlayed + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    sessionRef,
                    mapOf(
                        "userId" to uid,
                        "gameType" to gameType.name,
                        "stakeAmount" to cleanStake,
                        "payoutAmount" to cleanPayout,
                        "score" to cleanScore,
                        "multiplier" to cleanMult,
                        "outcome" to outcome.name,
                        "summary" to cleanSummary,
                        "sharedRewarded" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (cleanStake > 0.0) {
                    tx.set(
                        txStakeRef,
                        mapOf(
                            "userId" to uid,
                            "type" to TransactionType.GAME_STAKE.name,
                            "amount" to cleanStake,
                            "title" to "${gameType.title} Entry",
                            "subtitle" to cleanSummary,
                            "status" to TransactionStatus.COMPLETED.name,
                            "method" to PaymentMethod.GAME_ARENA.name,
                            "referenceId" to sessionRef.id,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (cleanPayout > 0.0) {
                    tx.set(
                        txWinRef,
                        mapOf(
                            "userId" to uid,
                            "type" to TransactionType.GAME_WIN.name,
                            "amount" to cleanPayout,
                            "title" to "${gameType.title} Winnings",
                            "subtitle" to cleanSummary,
                            "status" to TransactionStatus.COMPLETED.name,
                            "method" to PaymentMethod.GAME_ARENA.name,
                            "referenceId" to sessionRef.id,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(sessionRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Awards ₹5 Share Reward when sharing a game score (once per session) or inviting friends.
     */
    suspend fun claimShareReward(userId: String, sessionId: String?): Result<Double> {
        val path = if (sessionId != null) "users/$userId/gameSessions/$sessionId" else "users/$userId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cross-user write rejected." }
            val rewardAmount = 5.0
            val userRef = db.collection("users").document(uid)
            val txRef = userRef.collection("transactions").document()

            db.runTransaction { tx ->
                val userSnap = tx.get(userRef)
                val currentBalance = userSnap.getDouble("walletBalance") ?: 0.0
                val currentShares = userSnap.getLong("totalShares") ?: 0L

                if (sessionId != null) {
                    val sessionRef = userRef.collection("gameSessions").document(sessionId)
                    val sessionSnap = tx.get(sessionRef)
                    val alreadyRewarded = sessionSnap.getBoolean("sharedRewarded") ?: false
                    if (alreadyRewarded) {
                        throw IllegalStateException("Share reward already claimed for this match")
                    }
                    tx.update(
                        sessionRef,
                        mapOf(
                            "sharedRewarded" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalance" to roundCurrency(currentBalance + rewardAmount),
                        "totalShares" to (currentShares + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "type" to TransactionType.SHARE_REWARD.name,
                        "amount" to rewardAmount,
                        "title" to "Friend Share Reward",
                        "subtitle" to if (sessionId != null) "Shared game score with friends" else "Shared Khel Arena invite",
                        "status" to TransactionStatus.COMPLETED.name,
                        "method" to PaymentMethod.SOCIAL_SHARE.name,
                        "referenceId" to (sessionId ?: "INVITE"),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(rewardAmount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}

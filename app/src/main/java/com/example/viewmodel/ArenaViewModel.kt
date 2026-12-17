package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ArenaRepository
import com.example.data.GameOutcome
import com.example.data.GameSession
import com.example.data.GameType
import com.example.data.PaymentMethod
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WalletTransaction
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ArenaViewModel(
    private val repository: ArenaRepository,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Unable to load profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val transactionsState: StateFlow<UiState<List<WalletTransaction>>> =
        repository.observeTransactions(currentUserId)
            .map<List<WalletTransaction>, UiState<List<WalletTransaction>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing transactions", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Unable to load transactions"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val sessionsState: StateFlow<UiState<List<GameSession>>> =
        repository.observeGameSessions(currentUserId)
            .map<List<GameSession>, UiState<List<GameSession>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing game sessions", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Unable to load game scores"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _welcomeBonusJustClaimed = MutableStateFlow(false)
    val welcomeBonusJustClaimed: StateFlow<Boolean> = _welcomeBonusJustClaimed.asStateFlow()

    private val _lastRecordedSessionId = MutableStateFlow<String?>(null)
    val lastRecordedSessionId: StateFlow<String?> = _lastRecordedSessionId.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        Firebase.auth.currentUser?.let { user ->
            if (user.uid == currentUserId) {
                ensureProfileReady(user)
            }
        }
    }

    fun ensureProfileReady(user: FirebaseUser) {
        viewModelScope.launch {
            val result = repository.ensureUserProfileAndWelcomeBonus(user)
            result.onSuccess { isNewUser ->
                if (isNewUser) {
                    _welcomeBonusJustClaimed.value = true
                }
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not initialize wallet"
            }
        }
    }

    fun dismissWelcomeBonusDialog() {
        _welcomeBonusJustClaimed.value = false
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun clearLastRecordedSession() {
        _lastRecordedSessionId.value = null
    }

    fun recordGameResult(
        gameType: GameType,
        stakeAmount: Double,
        payoutAmount: Double,
        score: Long,
        multiplier: Double,
        outcome: GameOutcome,
        summary: String,
        onComplete: (Result<String>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.recordGameResult(
                userId = currentUserId,
                gameType = gameType,
                stakeAmount = stakeAmount,
                payoutAmount = payoutAmount,
                score = score,
                multiplier = multiplier,
                outcome = outcome,
                summary = summary
            )
            result.onSuccess { sessionId ->
                _lastRecordedSessionId.value = sessionId
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not record match result"
            }
            onComplete(result)
        }
    }

    fun claimShareReward(sessionId: String?, onComplete: (Result<Double>) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.claimShareReward(currentUserId, sessionId)
            result.onSuccess { reward ->
                _actionMessage.value = "Friend share verified! +₹${reward.toInt()} bonus added to your wallet."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Share reward already claimed"
            }
            onComplete(result)
        }
    }

    fun depositFunds(
        amount: Double,
        method: PaymentMethod,
        referenceId: String,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.depositFunds(currentUserId, amount, method, referenceId)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "₹${"%.2f".format(amount)} added to your wallet!"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Deposit failed"
            }
            onResult(result)
        }
    }

    fun withdrawFunds(
        amount: Double,
        method: PaymentMethod,
        destinationLabel: String,
        referenceId: String,
        saveUpiId: String? = null,
        saveBankHolder: String? = null,
        saveBankAccount: String? = null,
        saveBankIfsc: String? = null,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val currentProfile = (profileState.value as? UiState.Success)?.data
            val result = repository.withdrawFunds(
                userId = currentUserId,
                amount = amount,
                method = method,
                destinationLabel = destinationLabel,
                referenceId = referenceId
            )
            if (result.isSuccess && currentProfile != null) {
                val hasUpdates = !saveUpiId.isNullOrBlank() ||
                    (!saveBankAccount.isNullOrBlank() && !saveBankIfsc.isNullOrBlank())
                if (hasUpdates) {
                    repository.updateProfileInfo(
                        userId = currentUserId,
                        displayName = currentProfile.displayName.ifBlank { "Arena Player" },
                        phoneNumber = currentProfile.phoneNumber,
                        savedUpiId = saveUpiId ?: currentProfile.savedUpiId,
                        savedAccountHolder = saveBankHolder ?: currentProfile.savedAccountHolder,
                        savedAccountNumber = saveBankAccount ?: currentProfile.savedAccountNumber,
                        savedIfscCode = saveBankIfsc ?: currentProfile.savedIfscCode
                    )
                }
            }
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "₹${"%.2f".format(amount)} withdrawal processed!"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Withdrawal failed"
            }
            onResult(result)
        }
    }

    fun updateProfile(
        displayName: String,
        phoneNumber: String,
        savedUpiId: String,
        savedAccountHolder: String,
        savedAccountNumber: String,
        savedIfscCode: String,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateProfileInfo(
                userId = currentUserId,
                displayName = displayName,
                phoneNumber = phoneNumber,
                savedUpiId = savedUpiId,
                savedAccountHolder = savedAccountHolder,
                savedAccountNumber = savedAccountNumber,
                savedIfscCode = savedIfscCode
            )
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Profile & payout details saved!"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update profile"
            }
            onResult(result)
        }
    }

    private companion object {
        const val TAG = "ArenaViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

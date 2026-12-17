package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CrimsonFlare
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.VioletPulse
import com.example.ui.theme.WarmAmber
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class GameType(
    val title: String,
    val subtitle: String,
    val badge: String,
    val minStake: Double,
    val maxMultiplierLabel: String,
    val accentColor: Color,
    val livePlayers: Int
) {
    AVIATOR(
        title = "Aviator",
        subtitle = "Live Crash Betting",
        badge = "LIVE",
        minStake = 5.0,
        maxMultiplierLabel = "Up to 50x",
        accentColor = CrimsonFlare,
        livePlayers = 1420
    ),
    LUDO(
        title = "Ludo Arena",
        subtitle = "Royal Dice Duel",
        badge = "HOT",
        minStake = 5.0,
        maxMultiplierLabel = "2.0x Win",
        accentColor = RoyalGold,
        livePlayers = 980
    ),
    TEEN_PATTI(
        title = "Teen Patti",
        subtitle = "3-Card Flush Table",
        badge = "CLASSIC",
        minStake = 5.0,
        maxMultiplierLabel = "Up to 4.0x",
        accentColor = ElectricEmerald,
        livePlayers = 845
    ),
    RUMMY(
        title = "Rummy Blitz",
        subtitle = "Fast 7-Card Meld",
        badge = "SKILL",
        minStake = 5.0,
        maxMultiplierLabel = "2.5x Win",
        accentColor = VioletPulse,
        livePlayers = 630
    ),
    FISH_HUNTER(
        title = "Fish Hunter",
        subtitle = "Ocean Cannon Arcade",
        badge = "ARCADE",
        minStake = 2.0,
        maxMultiplierLabel = "Up to 15x",
        accentColor = NeonCyan,
        livePlayers = 710
    ),
    SLOTS(
        title = "Royal 777 Slots",
        subtitle = "Spin & Jackpot",
        badge = "JACKPOT",
        minStake = 5.0,
        maxMultiplierLabel = "Up to 10x",
        accentColor = WarmAmber,
        livePlayers = 1105
    );

    companion object {
        fun fromRaw(raw: String?): GameType =
            entries.firstOrNull { it.name == raw } ?: AVIATOR
    }
}

enum class TransactionType {
    WELCOME_BONUS,
    DEPOSIT,
    WITHDRAWAL,
    GAME_WIN,
    GAME_STAKE,
    SHARE_REWARD;

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: GAME_WIN
    }
}

enum class TransactionStatus {
    COMPLETED,
    PENDING,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): TransactionStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class PaymentMethod {
    BONUS,
    UPI,
    QR_UPI,
    BANK_TRANSFER,
    GAME_ARENA,
    SOCIAL_SHARE;

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: UPI
    }
}

enum class GameOutcome {
    WON,
    LOST,
    CASHED_OUT;

    companion object {
        fun fromRaw(raw: String?): GameOutcome =
            entries.firstOrNull { it.name == raw } ?: LOST
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val walletBalance: Double = 0.0,
    val bonusClaimed: Boolean = false,
    val totalWins: Long = 0L,
    val totalGamesPlayed: Long = 0L,
    val totalShares: Long = 0L,
    val referralCode: String = "",
    val savedUpiId: String = "",
    val savedAccountHolder: String = "",
    val savedAccountNumber: String = "",
    val savedIfscCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.WELCOME_BONUS.name,
    val amount: Double = 0.0,
    val title: String = "",
    val subtitle: String = "",
    val status: String = TransactionStatus.COMPLETED.name,
    val method: String = PaymentMethod.BONUS.name,
    val referenceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: TransactionType get() = TransactionType.fromRaw(type)
    val parsedStatus: TransactionStatus get() = TransactionStatus.fromRaw(status)
    val parsedMethod: PaymentMethod get() = PaymentMethod.fromRaw(method)
}

@Keep
@IgnoreExtraProperties
data class GameSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val gameType: String = GameType.AVIATOR.name,
    val stakeAmount: Double = 0.0,
    val payoutAmount: Double = 0.0,
    val score: Long = 0L,
    val multiplier: Double = 0.0,
    val outcome: String = GameOutcome.LOST.name,
    val summary: String = "",
    val sharedRewarded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedGameType: GameType get() = GameType.fromRaw(gameType)
    val parsedOutcome: GameOutcome get() = GameOutcome.fromRaw(outcome)
}

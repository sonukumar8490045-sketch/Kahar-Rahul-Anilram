package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.ArenaAudioManager
import com.example.audio.SoundEffect
import com.example.data.GameOutcome
import com.example.data.GameType
import com.example.ui.components.GameTopBar
import com.example.ui.components.MatchResultCard
import com.example.ui.components.StakeSelectorRow
import com.example.ui.components.formatInr
import com.example.ui.components.shareGameScoreWithFriends
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CardIndigo
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun SlotsGameScreen(
    walletBalance: Double,
    referralCode: String,
    lastSessionId: String?,
    onBack: () -> Unit,
    onRecordResult: (
        stakeAmount: Double,
        payoutAmount: Double,
        score: Long,
        multiplier: Double,
        outcome: GameOutcome,
        summary: String
    ) -> Unit,
    onShareReward: (sessionId: String?) -> Unit
) {
    val context = LocalContext.current
    val audio = remember(context) { ArenaAudioManager.getInstance(context) }
    val scope = rememberCoroutineScope()
    val symbols = listOf("777", "👑", "💎", "🔔", "🍒", "🪙")

    var selectedStake by remember { mutableDoubleStateOf(10.0) }
    var reel1 by remember { mutableStateOf("777") }
    var reel2 by remember { mutableStateOf("👑") }
    var reel3 by remember { mutableStateOf("💎") }
    var isSpinning by remember { mutableStateOf(false) }
    var hasResult by remember { mutableStateOf(false) }
    var didWin by remember { mutableStateOf(false) }
    var lastScore by remember { mutableStateOf(0L) }
    var lastPayout by remember { mutableDoubleStateOf(0.0) }
    var resultDetail by remember { mutableStateOf("") }
    var hasShared by remember { mutableStateOf(false) }

    fun spinReels() {
        if (isSpinning || walletBalance < selectedStake) return
        isSpinning = true
        hasResult = false
        hasShared = false

        scope.launch {
            val target1 = symbols[Random.nextInt(symbols.size)]
            val target2 = symbols[Random.nextInt(symbols.size)]
            val target3 = symbols[Random.nextInt(symbols.size)]

            repeat(8) {
                reel1 = symbols.random()
                reel2 = symbols.random()
                reel3 = symbols.random()
                audio.playSfx(SoundEffect.SPIN_TICK, 0.45f)
                delay(65L)
            }
            reel1 = target1
            audio.playSfx(SoundEffect.TAP, 0.7f)
            repeat(5) {
                reel2 = symbols.random()
                reel3 = symbols.random()
                audio.playSfx(SoundEffect.SPIN_TICK, 0.45f)
                delay(65L)
            }
            reel2 = target2
            audio.playSfx(SoundEffect.TAP, 0.7f)
            repeat(5) {
                reel3 = symbols.random()
                audio.playSfx(SoundEffect.SPIN_TICK, 0.45f)
                delay(65L)
            }
            reel3 = target3

            val mult = when {
                reel1 == "777" && reel2 == "777" && reel3 == "777" -> 10.0
                reel1 == reel2 && reel2 == reel3 -> 5.0
                reel1 == reel2 || reel2 == reel3 || reel1 == reel3 -> 2.0
                else -> 0.0
            }
            val payout = selectedStake * mult
            val score = ((mult * 250) + 50).toLong()
            didWin = mult > 0.0
            audio.playSfx(if (didWin) SoundEffect.WIN_FANFARE else SoundEffect.BUST)
            lastScore = score
            lastPayout = payout
            resultDetail = when {
                mult >= 10.0 -> "MEGA 777 JACKPOT! (${mult}x)"
                mult >= 5.0 -> "TRIPLE MATCH! (${mult}x)"
                mult > 0.0 -> "LUCKY PAIR WIN! (${mult}x)"
                else -> "No match this spin — spin again!"
            }
            isSpinning = false
            hasResult = true

            onRecordResult(
                selectedStake,
                payout,
                score,
                mult,
                if (didWin) GameOutcome.WON else GameOutcome.LOST,
                "$reel1 $reel2 $reel3 • $resultDetail"
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        GameTopBar(gameType = GameType.SLOTS, walletBalance = walletBalance, onBack = onBack)

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Slot Machine Cabinet
            Card(
                colors = CardDefaults.cardColors(containerColor = CardIndigo),
                border = BorderStroke(2.dp, WarmAmber.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "ROYAL 777 PAYLINE",
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmAmber,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(reel1, reel2, reel3).forEach { sym ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ElevatedSlate,
                                border = BorderStroke(2.dp, if (didWin && hasResult) ElectricEmerald else RoyalGold.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(110.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = sym,
                                        fontSize = if (sym == "777") 32.sp else 40.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = RoyalGold
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "777x3 = 10x  •  Any 3x = 5x  •  Any Pair = 2x",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = DeepNavy),
                border = BorderStroke(1.dp, BorderSlate),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Bet per Spin", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                    StakeSelectorRow(
                        stakes = listOf(5.0, 10.0, 20.0, 50.0, 100.0),
                        selectedStake = selectedStake,
                        walletBalance = walletBalance,
                        enabled = !isSpinning,
                        onSelectStake = { selectedStake = it }
                    )
                }
            }

            val canSpin = walletBalance >= selectedStake
            Button(
                enabled = !isSpinning && canSpin,
                onClick = { spinReels() },
                colors = ButtonDefaults.buttonColors(containerColor = WarmAmber, contentColor = MidnightObsidian),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("slots_spin_button")
            ) {
                Text(
                    text = when {
                        isSpinning -> "SPINNING..."
                        canSpin -> "SPIN REELS (${formatInr(selectedStake)})"
                        else -> "INSUFFICIENT BALANCE"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (hasResult) {
                MatchResultCard(
                    won = didWin,
                    headline = if (didWin) "Jackpot Spin!" else "Spin Again!",
                    detail = resultDetail,
                    score = lastScore,
                    payoutAmount = lastPayout,
                    canClaimShareReward = !hasShared,
                    onShareScore = {
                        shareGameScoreWithFriends(
                            context = context,
                            gameType = GameType.SLOTS,
                            score = lastScore,
                            payoutAmount = lastPayout,
                            multiplier = if (didWin) lastPayout / selectedStake else 0.0,
                            referralCode = referralCode
                        )
                        if (!hasShared) {
                            hasShared = true
                            onShareReward(lastSessionId)
                        }
                    },
                    onPlayAgain = { spinReels() }
                )
            }
        }
    }
}

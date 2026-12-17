package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.CrimsonFlare
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private enum class LudoState { LOBBY, PLAYING, FINISHED }

@Composable
fun LudoGameScreen(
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
    val trackGoal = 24

    var selectedStake by remember { mutableDoubleStateOf(10.0) }
    var state by remember { mutableStateOf(LudoState.LOBBY) }
    var playerPos by remember { mutableIntStateOf(0) }
    var botPos by remember { mutableIntStateOf(0) }
    var turnsLeft by remember { mutableIntStateOf(10) }
    var diceValue by remember { mutableIntStateOf(6) }
    var isRolling by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Tap Roll Dice to start your Royal Ludo sprint!") }
    var didWin by remember { mutableStateOf(false) }
    var lastScore by remember { mutableStateOf(0L) }
    var lastPayout by remember { mutableDoubleStateOf(0.0) }
    var hasShared by remember { mutableStateOf(false) }

    fun finishMatch(won: Boolean, summary: String) {
        audio.playSfx(if (won) SoundEffect.WIN_FANFARE else SoundEffect.BUST)
        didWin = won
        val score = ((playerPos * 40) + if (won) 350 else 50).toLong()
        val payout = if (won) selectedStake * 2.0 else 0.0
        lastScore = score
        lastPayout = payout
        state = LudoState.FINISHED
        onRecordResult(
            selectedStake,
            payout,
            score,
            if (won) 2.0 else 0.0,
            if (won) GameOutcome.WON else GameOutcome.LOST,
            summary
        )
    }

    fun rollDiceAndPlay() {
        if (isRolling || state != LudoState.PLAYING) return
        isRolling = true
        audio.playSfx(SoundEffect.DICE_ROLL)
        scope.launch {
            repeat(5) {
                diceValue = Random.nextInt(1, 7)
                delay(65L)
            }
            val playerRoll = Random.nextInt(1, 7)
            diceValue = playerRoll
            var nextPlayer = (playerPos + playerRoll).coerceAtMost(trackGoal)
            var note = "You rolled $playerRoll! Moved to tile $nextPlayer/$trackGoal."

            if (nextPlayer == botPos && nextPlayer in 1 until trackGoal) {
                botPos = (botPos - 4).coerceAtLeast(0)
                audio.playSfx(SoundEffect.COIN)
                note = "You rolled $playerRoll & captured Raja Bot! +Bonus push!"
            }
            playerPos = nextPlayer

            if (playerPos >= trackGoal) {
                isRolling = false
                finishMatch(true, "Reached Home first in ${11 - turnsLeft} turns!")
                return@launch
            }

            if (playerRoll == 6) {
                statusText = "Rolled a 6! Bonus roll — tap Roll Dice again!"
                isRolling = false
                return@launch
            }

            delay(300L)
            val botRoll = Random.nextInt(1, 7)
            val nextBot = (botPos + botRoll).coerceAtMost(trackGoal)
            botPos = nextBot
            if (botPos == playerPos && botPos in 1 until trackGoal) {
                playerPos = (playerPos - 3).coerceAtLeast(0)
                note += " Raja Bot rolled $botRoll & bumped you back!"
            } else {
                note += " Raja Bot rolled $botRoll (tile $botPos)."
            }

            if (botPos >= trackGoal) {
                isRolling = false
                finishMatch(false, "Raja Bot reached Home first ($botPos vs $playerPos)")
                return@launch
            }

            turnsLeft -= 1
            if (turnsLeft <= 0) {
                isRolling = false
                val won = playerPos >= botPos
                finishMatch(
                    won,
                    if (won) "Won on points ($playerPos vs $botPos)!" else "Lost on points ($playerPos vs $botPos)"
                )
                return@launch
            }

            statusText = note
            isRolling = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        GameTopBar(gameType = GameType.LUDO, walletBalance = walletBalance, onBack = onBack)

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Visual Ludo Track Board
            Card(
                colors = CardDefaults.cardColors(containerColor = CardIndigo),
                border = BorderStroke(1.5.dp, RoyalGold.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("You: $playerPos/$trackGoal", color = RoyalGold, fontWeight = FontWeight.Bold)
                        Text("Turns: $turnsLeft", color = TextSecondary, fontFamily = JetBrainsMonoFontFamily)
                        Text("Raja Bot: $botPos/$trackGoal", color = CrimsonFlare, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    ) {
                        val cols = 6
                        val rows = 4
                        val cellW = size.width / cols
                        val cellH = size.height / rows

                        for (idx in 0..trackGoal) {
                            val row = idx / cols
                            val rawCol = idx % cols
                            val col = if (row % 2 == 0) rawCol else (cols - 1 - rawCol)
                            if (row >= rows) continue
                            val left = col * cellW + 4f
                            val top = row * cellH + 4f
                            val w = cellW - 8f
                            val h = cellH - 8f

                            val tileColor = when {
                                idx == trackGoal -> ElectricEmerald.copy(alpha = 0.35f)
                                idx == 0 -> RoyalGold.copy(alpha = 0.25f)
                                idx % 6 == 0 -> ElevatedSlate
                                else -> DeepNavy
                            }
                            drawRoundRect(
                                color = tileColor,
                                topLeft = Offset(left, top),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                            drawRoundRect(
                                color = BorderSlate,
                                topLeft = Offset(left, top),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(10f, 10f),
                                style = Stroke(width = 2f)
                            )

                            if (idx == playerPos) {
                                drawCircle(
                                    color = RoyalGold,
                                    radius = minOf(w, h) * 0.26f,
                                    center = Offset(left + w * 0.35f, top + h * 0.5f)
                                )
                            }
                            if (idx == botPos) {
                                drawCircle(
                                    color = CrimsonFlare,
                                    radius = minOf(w, h) * 0.26f,
                                    center = Offset(left + w * 0.65f, top + h * 0.5f)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            if (state == LudoState.LOBBY) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepNavy),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Choose Match Entry (2.0x Win)", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                        StakeSelectorRow(
                            stakes = listOf(5.0, 10.0, 20.0, 50.0),
                            selectedStake = selectedStake,
                            walletBalance = walletBalance,
                            enabled = true,
                            onSelectStake = { selectedStake = it }
                        )
                    }
                }

                val canAfford = walletBalance >= selectedStake
                Button(
                    enabled = canAfford,
                    onClick = {
                        hasShared = false
                        playerPos = 0
                        botPos = 0
                        turnsLeft = 10
                        statusText = "Match live! Roll 6 for a bonus roll or capture Raja Bot!"
                        state = LudoState.PLAYING
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = MidnightObsidian),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("ludo_start_button")
                ) {
                    Text(
                        text = if (canAfford) "START LUDO DUEL (${formatInr(selectedStake)})" else "INSUFFICIENT BALANCE",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (state == LudoState.PLAYING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ElevatedSlate,
                        border = BorderStroke(1.5.dp, RoyalGold),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "$diceValue",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.headlineMedium,
                                color = RoyalGold
                            )
                        }
                    }

                    Button(
                        enabled = !isRolling,
                        onClick = { rollDiceAndPlay() },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = MidnightObsidian),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .testTag("ludo_roll_button")
                    ) {
                        Icon(Icons.Default.Casino, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isRolling) "ROLLING..." else "ROLL DICE",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                MatchResultCard(
                    won = didWin,
                    headline = if (didWin) "Royal Ludo Victory!" else "Raja Bot Won This Round",
                    detail = if (didWin) "Won ${formatInr(lastPayout)} (2.0x payout)" else "Better luck on the next board!",
                    score = lastScore,
                    payoutAmount = lastPayout,
                    canClaimShareReward = !hasShared,
                    onShareScore = {
                        shareGameScoreWithFriends(
                            context = context,
                            gameType = GameType.LUDO,
                            score = lastScore,
                            payoutAmount = lastPayout,
                            multiplier = if (didWin) 2.0 else 0.0,
                            referralCode = referralCode
                        )
                        if (!hasShared) {
                            hasShared = true
                            onShareReward(lastSessionId)
                        }
                    },
                    onPlayAgain = { state = LudoState.LOBBY }
                )
            }
        }
    }
}

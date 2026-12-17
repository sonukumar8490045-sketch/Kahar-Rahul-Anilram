package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletPulse

private enum class RummyPhase { LOBBY, PLAYING, FINISHED }

private fun buildRummyDeck(): List<PlayingCard> {
    val suits = listOf("♠", "♥", "♦", "♣")
    return suits.flatMap { s -> (2..14).map { r -> PlayingCard(r, s) } }.shuffled()
}

/**
 * Counts how many cards in a 7-card hand belong to valid Sets (3+ same rank) or Sequences (3+ consecutive same suit).
 */
private fun analyzeRummyMelds(hand: List<PlayingCard>): Pair<Int, String> {
    val used = BooleanArray(hand.size)
    // Check same-suit sequences of length >= 3
    val bySuit = hand.withIndex().groupBy { it.value.suit }
    bySuit.values.forEach { suitCards ->
        val sorted = suitCards.sortedBy { it.value.rank }
        var i = 0
        while (i < sorted.size) {
            var j = i
            while (j + 1 < sorted.size && sorted[j + 1].value.rank == sorted[j].value.rank + 1) {
                j++
            }
            if (j - i + 1 >= 3) {
                for (k in i..j) used[sorted[k].index] = true
            }
            i = j + 1
        }
    }
    // Check sets of same rank (size >= 3) among remaining cards
    val byRank = hand.withIndex().filter { !used[it.index] }.groupBy { it.value.rank }
    byRank.values.forEach { rankCards ->
        if (rankCards.distinctBy { it.value.suit }.size >= 3) {
            rankCards.forEach { used[it.index] = true }
        }
    }
    val meldedCount = used.count { it }
    val status = when {
        meldedCount >= 7 -> "Pure 7-Card Show Ready! (2.5x)"
        meldedCount >= 6 -> "6-Card Meld Ready! (1.8x)"
        meldedCount >= 3 -> "$meldedCount/7 Cards Melded"
        else -> "Form 3-card Sequences or Sets"
    }
    return meldedCount to status
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RummyGameScreen(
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
    var selectedStake by remember { mutableDoubleStateOf(10.0) }
    var phase by remember { mutableStateOf(RummyPhase.LOBBY) }
    var deck by remember { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var hand by remember { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var openDiscard by remember { mutableStateOf<PlayingCard?>(null) }
    var awaitingDiscard by remember { mutableStateOf(false) }
    var selectedCardIdx by remember { mutableIntStateOf(-1) }
    var turnsLeft by remember { mutableIntStateOf(8) }
    var didWin by remember { mutableStateOf(false) }
    var lastScore by remember { mutableStateOf(0L) }
    var lastPayout by remember { mutableDoubleStateOf(0.0) }
    var resultSummary by remember { mutableStateOf("") }
    var hasShared by remember { mutableStateOf(false) }

    fun finishRummy(declared: Boolean) {
        val (melded, _) = analyzeRummyMelds(hand.take(7))
        val won = (declared && melded >= 6) || (!declared && melded >= 6)
        audio.playSfx(if (won) SoundEffect.WIN_FANFARE else SoundEffect.BUST)
        val mult = when {
            melded >= 7 -> 2.5
            melded >= 6 -> 1.8
            else -> 0.0
        }
        val payout = if (won) selectedStake * mult else 0.0
        val score = (melded * 140L) + if (won) 300L else 50L
        didWin = won
        lastScore = score
        lastPayout = payout
        resultSummary = if (won) "Declared $melded/7 melded cards (${mult}x)" else "Ended with $melded/7 melded cards"
        phase = RummyPhase.FINISHED
        onRecordResult(
            selectedStake,
            payout,
            score,
            mult,
            if (won) GameOutcome.WON else GameOutcome.LOST,
            resultSummary
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        GameTopBar(gameType = GameType.RUMMY, walletBalance = walletBalance, onBack = onBack)

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (phase == RummyPhase.LOBBY) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardIndigo),
                    border = BorderStroke(1.dp, VioletPulse.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("7-Card Blitz Rummy", style = MaterialTheme.typography.titleLarge, color = VioletPulse)
                        Text(
                            text = "Draw from the Deck or Open Pile, discard 1 card per turn, and meld 6 or 7 cards into Sequences (same suit consecutive) or Sets (same rank) to win up to 2.5x!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        StakeSelectorRow(
                            stakes = listOf(5.0, 10.0, 20.0, 50.0),
                            selectedStake = selectedStake,
                            walletBalance = walletBalance,
                            enabled = true,
                            onSelectStake = { selectedStake = it }
                        )
                    }
                }

                val canStart = walletBalance >= selectedStake
                Button(
                    enabled = canStart,
                    onClick = {
                        audio.playSfx(SoundEffect.CARD_DEAL)
                        val fresh = buildRummyDeck()
                        hand = fresh.take(7).sortedBy { it.rank }
                        openDiscard = fresh[7]
                        deck = fresh.drop(8)
                        awaitingDiscard = false
                        selectedCardIdx = -1
                        turnsLeft = 8
                        hasShared = false
                        phase = RummyPhase.PLAYING
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VioletPulse, contentColor = MidnightObsidian),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("rummy_deal_button")
                ) {
                    Text(
                        text = if (canStart) "DEAL 7 CARDS (${formatInr(selectedStake)})" else "INSUFFICIENT BALANCE",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (phase == RummyPhase.PLAYING) {
                val (meldedCount, meldLabel) = analyzeRummyMelds(hand.take(7))

                Card(
                    colors = CardDefaults.cardColors(containerColor = CardIndigo),
                    border = BorderStroke(1.dp, VioletPulse.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(meldLabel, color = if (meldedCount >= 6) ElectricEmerald else RoyalGold, fontWeight = FontWeight.Bold)
                            Text("Turns: $turnsLeft", color = TextMuted)
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("DECK (${deck.size})", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !awaitingDiscard && deck.isNotEmpty()) {
                                            audio.playSfx(SoundEffect.CARD_DEAL)
                                            val drawn = deck.first()
                                            deck = deck.drop(1)
                                            hand = hand + drawn
                                            awaitingDiscard = true
                                        }
                                ) {
                                    PlayingCardView(card = null, faceUp = false)
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("OPEN PILE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !awaitingDiscard && openDiscard != null) {
                                            openDiscard?.let { drawn ->
                                                audio.playSfx(SoundEffect.CARD_DEAL)
                                                hand = hand + drawn
                                                openDiscard = null
                                                awaitingDiscard = true
                                            }
                                        }
                                ) {
                                    PlayingCardView(card = openDiscard, faceUp = openDiscard != null)
                                }
                            }
                        }

                        Text(
                            text = if (awaitingDiscard) "Tap any card below to discard it" else "Tap Deck or Open Pile to draw a card",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ElectricEmerald
                        )
                    }
                }

                // Player Hand
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    hand.forEachIndexed { idx, card ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (awaitingDiscard) {
                                        audio.playSfx(SoundEffect.CARD_DEAL)
                                        val discarded = hand[idx]
                                        hand = hand.filterIndexed { i, _ -> i != idx }.sortedBy { it.rank }
                                        openDiscard = discarded
                                        awaitingDiscard = false
                                        selectedCardIdx = -1
                                        turnsLeft -= 1
                                        if (turnsLeft <= 0) {
                                            finishRummy(declared = false)
                                        }
                                    } else {
                                        selectedCardIdx = if (selectedCardIdx == idx) -1 else idx
                                    }
                                }
                        ) {
                            PlayingCardView(
                                card = card,
                                faceUp = true,
                                selected = selectedCardIdx == idx
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { finishRummy(declared = false) },
                        border = BorderStroke(1.dp, BorderSlate),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text("Drop Round", color = TextSecondary)
                    }

                    Button(
                        enabled = !awaitingDiscard && meldedCount >= 6,
                        onClick = { finishRummy(declared = true) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = MidnightObsidian),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(52.dp)
                            .testTag("rummy_declare_button")
                    ) {
                        Text("DECLARE & WIN", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                MatchResultCard(
                    won = didWin,
                    headline = if (didWin) "Rummy Meld Victory!" else "Round Complete",
                    detail = resultSummary,
                    score = lastScore,
                    payoutAmount = lastPayout,
                    canClaimShareReward = !hasShared,
                    onShareScore = {
                        shareGameScoreWithFriends(
                            context = context,
                            gameType = GameType.RUMMY,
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
                    onPlayAgain = { phase = RummyPhase.LOBBY }
                )
            }
        }
    }
}

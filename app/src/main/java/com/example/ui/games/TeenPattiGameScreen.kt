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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

data class PlayingCard(val rank: Int, val suit: String) {
    val rankLabel: String
        get() = when (rank) {
            14 -> "A"
            13 -> "K"
            12 -> "Q"
            11 -> "J"
            else -> rank.toString()
        }
    val isRed: Boolean get() = suit == "♥" || suit == "♦"
}

private enum class TeenPattiPhase { BETTING, PLAYING, RESULT }

private fun buildShuffledDeck(): List<PlayingCard> {
    val suits = listOf("♠", "♥", "♦", "♣")
    return suits.flatMap { suit -> (2..14).map { rank -> PlayingCard(rank, suit) } }.shuffled()
}

private data class HandEval(val tier: Int, val label: String, val tieBreaker: Long)

private fun evaluateTeenPatti(cards: List<PlayingCard>): HandEval {
    val sorted = cards.sortedByDescending { it.rank }
    val r = sorted.map { it.rank }
    val sameSuit = cards.map { it.suit }.distinct().size == 1
    val isTrail = r[0] == r[1] && r[1] == r[2]
    val isSeq = (r[0] - 1 == r[1] && r[1] - 1 == r[2]) || (r == listOf(14, 3, 2))
    val isPair = r[0] == r[1] || r[1] == r[2] || r[0] == r[2]

    val scoreBase = r[0] * 400L + r[1] * 20L + r[2]
    return when {
        isTrail -> HandEval(6, "Trail (Three of a Kind)", 6_000_000L + scoreBase)
        sameSuit && isSeq -> HandEval(5, "Pure Sequence", 5_000_000L + scoreBase)
        isSeq -> HandEval(4, "Sequence", 4_000_000L + scoreBase)
        sameSuit -> HandEval(3, "Color (Flush)", 3_000_000L + scoreBase)
        isPair -> {
            val pairRank = if (r[0] == r[1]) r[0] else r[2]
            HandEval(2, "Pair", 2_000_000L + pairRank * 1000L + scoreBase)
        }
        else -> HandEval(1, "High Card ${sorted[0].rankLabel}", 1_000_000L + scoreBase)
    }
}

@Composable
fun TeenPattiGameScreen(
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
    var baseStake by remember { mutableDoubleStateOf(10.0) }
    var activePotStake by remember { mutableDoubleStateOf(10.0) }
    var phase by remember { mutableStateOf(TeenPattiPhase.BETTING) }
    var playerCards by remember { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var dealerCards by remember { mutableStateOf<List<PlayingCard>>(emptyList()) }
    var cardsSeen by remember { mutableStateOf(false) }
    var resultHeadline by remember { mutableStateOf("") }
    var resultDetail by remember { mutableStateOf("") }
    var didWin by remember { mutableStateOf(false) }
    var lastScore by remember { mutableStateOf(0L) }
    var lastPayout by remember { mutableDoubleStateOf(0.0) }
    var hasShared by remember { mutableStateOf(false) }

    fun resolveShow(packed: Boolean = false) {
        val pEval = evaluateTeenPatti(playerCards)
        val dEval = evaluateTeenPatti(dealerCards)
        val won = !packed && pEval.tieBreaker >= dEval.tieBreaker
        audio.playSfx(if (won) SoundEffect.WIN_FANFARE else SoundEffect.BUST)
        val mult = when {
            !won -> 0.0
            pEval.tier >= 5 -> 3.5
            pEval.tier >= 3 -> 2.5
            else -> 2.0
        }
        val payout = if (won) activePotStake * mult else 0.0
        val score = (pEval.tier * 250L) + if (won) 400L else 60L
        didWin = won
        lastScore = score
        lastPayout = payout
        resultHeadline = when {
            packed -> "You Packed"
            won -> "You Won with ${pEval.label}!"
            else -> "Dealer Won (${dEval.label})"
        }
        resultDetail = if (packed) {
            "Saved your Chaal chips."
        } else {
            "Your ${pEval.label} vs Dealer's ${dEval.label}"
        }
        phase = TeenPattiPhase.RESULT
        onRecordResult(
            activePotStake,
            payout,
            score,
            mult,
            if (won) GameOutcome.WON else GameOutcome.LOST,
            resultDetail
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        GameTopBar(gameType = GameType.TEEN_PATTI, walletBalance = walletBalance, onBack = onBack)

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Royal Green Felt Table
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepEmerald.copy(alpha = 0.55f)),
                border = BorderStroke(2.dp, RoyalGold.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "DEALER HAND",
                        style = MaterialTheme.typography.labelMedium,
                        color = RoyalGold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val dList = if (dealerCards.isEmpty()) List(3) { null } else dealerCards
                        dList.forEach { card ->
                            PlayingCardView(
                                card = card,
                                faceUp = phase == TeenPattiPhase.RESULT && card != null
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MidnightObsidian.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = if (phase == TeenPattiPhase.BETTING) "ANTE: ${formatInr(baseStake)}" else "ACTIVE STAKE: ${formatInr(activePotStake)}",
                            color = RoyalGold,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    Text(
                        text = if (cardsSeen && playerCards.isNotEmpty()) {
                            "YOUR HAND • ${evaluateTeenPatti(playerCards).label}"
                        } else {
                            "YOUR HAND (BLIND)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricEmerald
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val pList = if (playerCards.isEmpty()) List(3) { null } else playerCards
                        pList.forEach { card ->
                            PlayingCardView(
                                card = card,
                                faceUp = (cardsSeen || phase == TeenPattiPhase.RESULT) && card != null
                            )
                        }
                    }
                }
            }

            if (phase == TeenPattiPhase.BETTING) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepNavy),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Select Table Boot (Ante)", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                        StakeSelectorRow(
                            stakes = listOf(5.0, 10.0, 20.0, 50.0),
                            selectedStake = baseStake,
                            walletBalance = walletBalance,
                            enabled = true,
                            onSelectStake = { baseStake = it }
                        )
                    }
                }

                val canDeal = walletBalance >= baseStake
                Button(
                    enabled = canDeal,
                    onClick = {
                        audio.playSfx(SoundEffect.CARD_DEAL)
                        val deck = buildShuffledDeck()
                        playerCards = deck.subList(0, 3)
                        dealerCards = deck.subList(3, 6)
                        activePotStake = baseStake
                        cardsSeen = false
                        hasShared = false
                        phase = TeenPattiPhase.PLAYING
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricEmerald, contentColor = MidnightObsidian),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("teen_patti_deal_button")
                ) {
                    Text(
                        text = if (canDeal) "DEAL 3 CARDS (${formatInr(baseStake)})" else "INSUFFICIENT BALANCE",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (phase == TeenPattiPhase.PLAYING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !cardsSeen,
                        onClick = {
                            audio.playSfx(SoundEffect.CARD_DEAL)
                            cardsSeen = true
                        },
                        border = BorderStroke(1.dp, RoyalGold),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("teen_patti_see_button")
                    ) {
                        Text(if (cardsSeen) "Seen ✓" else "See Cards", color = RoyalGold)
                    }

                    OutlinedButton(
                        enabled = walletBalance >= activePotStake + baseStake,
                        onClick = {
                            audio.playSfx(SoundEffect.COIN)
                            activePotStake += baseStake
                        },
                        border = BorderStroke(1.dp, ElectricEmerald),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("teen_patti_raise_button")
                    ) {
                        Text("Chaal +${formatInr(baseStake)}", color = ElectricEmerald)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { resolveShow(packed = true) },
                        border = BorderStroke(1.dp, CrimsonFlare),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                    ) {
                        Text("Pack", color = CrimsonFlare, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { resolveShow(packed = false) },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = MidnightObsidian),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(54.dp)
                            .testTag("teen_patti_show_button")
                    ) {
                        Text("SHOWDOWN", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                MatchResultCard(
                    won = didWin,
                    headline = resultHeadline,
                    detail = resultDetail,
                    score = lastScore,
                    payoutAmount = lastPayout,
                    canClaimShareReward = !hasShared,
                    onShareScore = {
                        shareGameScoreWithFriends(
                            context = context,
                            gameType = GameType.TEEN_PATTI,
                            score = lastScore,
                            payoutAmount = lastPayout,
                            multiplier = if (didWin) 2.5 else 0.0,
                            referralCode = referralCode
                        )
                        if (!hasShared) {
                            hasShared = true
                            onShareReward(lastSessionId)
                        }
                    },
                    onPlayAgain = {
                        playerCards = emptyList()
                        dealerCards = emptyList()
                        phase = TeenPattiPhase.BETTING
                    }
                )
            }
        }
    }
}

@Composable
fun PlayingCardView(
    card: PlayingCard?,
    faceUp: Boolean,
    selected: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (faceUp && card != null) Color.White else ElevatedSlate,
        border = BorderStroke(
            width = if (selected) 2.5.dp else 1.5.dp,
            color = when {
                selected -> ElectricEmerald
                faceUp -> RoyalGold
                else -> BorderSlate
            }
        ),
        modifier = modifier
            .width(74.dp)
            .height(104.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (faceUp && card != null) {
                val ink = if (card.isRed) Color(0xFFDC2626) else Color(0xFF0F172A)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = card.rankLabel,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = ink
                    )
                    Text(
                        text = card.suit,
                        style = MaterialTheme.typography.headlineSmall,
                        color = ink
                    )
                }
            } else {
                Text(
                    text = "★",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RoyalGold
                )
            }
        }
    }
}

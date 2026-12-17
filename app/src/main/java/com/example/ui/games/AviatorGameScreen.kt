package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import java.util.Locale
import kotlin.math.pow
import kotlin.random.Random

private enum class AviatorPhase { READY, FLYING, CASHED_OUT, CRASHED }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AviatorGameScreen(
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
    var autoCashOut by remember { mutableDoubleStateOf(0.0) } // 0 = off
    var phase by remember { mutableStateOf(AviatorPhase.READY) }
    var currentMultiplier by remember { mutableDoubleStateOf(1.0) }
    var crashPoint by remember { mutableDoubleStateOf(2.0) }
    var cashedOutMultiplier by remember { mutableDoubleStateOf(0.0) }
    var lastScore by remember { mutableStateOf(0L) }
    var lastPayout by remember { mutableDoubleStateOf(0.0) }
    var hasSharedThisRound by remember { mutableStateOf(false) }

    val recentCrashes = remember {
        mutableStateListOf(2.41, 1.38, 6.15, 1.85, 3.74, 1.19)
    }

    fun generateCrashPoint(): Double {
        val r = Random.nextDouble()
        return when {
            r < 0.14 -> 1.05 + Random.nextDouble(0.0, 0.25)
            r < 0.58 -> 1.30 + Random.nextDouble(0.0, 1.45)
            r < 0.88 -> 2.75 + Random.nextDouble(0.0, 4.50)
            else -> 7.25 + Random.nextDouble(0.0, 14.0)
        }
    }

    fun cashOutNow(mult: Double) {
        if (phase != AviatorPhase.FLYING) return
        audio.playSfx(SoundEffect.WIN_FANFARE)
        cashedOutMultiplier = mult
        val payout = ((selectedStake * mult) * 100.0).toLong() / 100.0
        val score = (mult * 100).toLong()
        lastScore = score
        lastPayout = payout
        phase = AviatorPhase.CASHED_OUT
        recentCrashes.add(0, crashPoint)
        if (recentCrashes.size > 8) recentCrashes.removeAt(recentCrashes.lastIndex)
        onRecordResult(
            selectedStake,
            payout,
            score,
            mult,
            GameOutcome.CASHED_OUT,
            "Cashed out at ${"%.2f".format(Locale.US, mult)}x"
        )
    }

    LaunchedEffect(phase) {
        if (phase == AviatorPhase.FLYING) {
            var elapsedMs = 0L
            while (phase == AviatorPhase.FLYING) {
                delay(40L)
                elapsedMs += 40L
                val nextMult = 1.0 + (elapsedMs / 1000.0).pow(1.42) * 0.36
                if (autoCashOut > 1.0 && nextMult >= autoCashOut && autoCashOut < crashPoint) {
                    currentMultiplier = autoCashOut
                    cashOutNow(autoCashOut)
                    break
                }
                if (nextMult >= crashPoint) {
                    audio.playSfx(SoundEffect.BUST)
                    currentMultiplier = crashPoint
                    phase = AviatorPhase.CRASHED
                    lastScore = (crashPoint * 25).toLong()
                    lastPayout = 0.0
                    recentCrashes.add(0, crashPoint)
                    if (recentCrashes.size > 8) recentCrashes.removeAt(recentCrashes.lastIndex)
                    onRecordResult(
                        selectedStake,
                        0.0,
                        lastScore,
                        crashPoint,
                        GameOutcome.LOST,
                        "Plane flew away at ${"%.2f".format(Locale.US, crashPoint)}x"
                    )
                    break
                } else {
                    currentMultiplier = nextMult
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        GameTopBar(
            gameType = GameType.AVIATOR,
            walletBalance = walletBalance,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Recent crash multiplier pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                recentCrashes.forEach { mult ->
                    val pillColor = when {
                        mult >= 5.0 -> RoyalGold
                        mult >= 2.0 -> ElectricEmerald
                        else -> CrimsonFlare
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = pillColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${"%.2f".format(Locale.US, mult)}x",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = pillColor,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Live Aviator Canvas Radar
            Card(
                colors = CardDefaults.cardColors(containerColor = CardIndigo),
                border = BorderStroke(
                    1.5.dp,
                    when (phase) {
                        AviatorPhase.FLYING -> CrimsonFlare
                        AviatorPhase.CASHED_OUT -> ElectricEmerald
                        AviatorPhase.CRASHED -> CrimsonFlare.copy(alpha = 0.5f)
                        AviatorPhase.READY -> BorderSlate
                    }
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height

                        // Subtle radar grid
                        for (i in 1..4) {
                            val y = h * i / 5f
                            drawLine(
                                color = Color.White.copy(alpha = 0.06f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = 1f
                            )
                        }

                        if (phase == AviatorPhase.FLYING || phase == AviatorPhase.CASHED_OUT) {
                            val progress = ((currentMultiplier - 1.0) / 5.0).coerceIn(0.05, 0.92).toFloat()
                            val endX = w * (0.1f + progress * 0.82f)
                            val endY = h * (0.86f - progress * 0.68f)

                            val fillPath = Path().apply {
                                moveTo(0f, h)
                                lineTo(0f, h * 0.86f)
                                quadraticTo(endX * 0.55f, h * 0.82f, endX, endY)
                                lineTo(endX, h)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        (if (phase == AviatorPhase.CASHED_OUT) ElectricEmerald else CrimsonFlare).copy(alpha = 0.35f),
                                        Color.Transparent
                                    )
                                )
                            )

                            val curvePath = Path().apply {
                                moveTo(0f, h * 0.86f)
                                quadraticTo(endX * 0.55f, h * 0.82f, endX, endY)
                            }
                            drawPath(
                                path = curvePath,
                                color = if (phase == AviatorPhase.CASHED_OUT) ElectricEmerald else CrimsonFlare,
                                style = Stroke(width = 6f, cap = StrokeCap.Round)
                            )

                            // Glowing jet nose
                            drawCircle(
                                color = RoyalGold,
                                radius = 14f,
                                center = Offset(endX, endY)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 6f,
                                center = Offset(endX, endY)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = when (phase) {
                                AviatorPhase.READY -> "READY FOR TAKEOFF"
                                AviatorPhase.FLYING -> "LIVE MULTIPLIER"
                                AviatorPhase.CASHED_OUT -> "CASHED OUT!"
                                AviatorPhase.CRASHED -> "FLEW AWAY!"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = when (phase) {
                                AviatorPhase.CASHED_OUT -> ElectricEmerald
                                AviatorPhase.CRASHED -> CrimsonFlare
                                else -> TextSecondary
                            }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${"%.2f".format(Locale.US, currentMultiplier)}x",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 44.sp,
                            color = when (phase) {
                                AviatorPhase.CASHED_OUT -> ElectricEmerald
                                AviatorPhase.CRASHED -> CrimsonFlare
                                AviatorPhase.FLYING -> RoyalGold
                                AviatorPhase.READY -> Color.White
                            }
                        )
                    }
                }
            }

            // Stake & Auto Cash-out Controls
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepNavy),
                border = BorderStroke(1.dp, BorderSlate),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Select Live Stake",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    StakeSelectorRow(
                        stakes = listOf(5.0, 10.0, 20.0, 50.0, 100.0),
                        selectedStake = selectedStake,
                        walletBalance = walletBalance,
                        enabled = phase != AviatorPhase.FLYING,
                        onSelectStake = { selectedStake = it }
                    )

                    Text(
                        text = "Auto Cash-Out",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.0 to "Off", 1.5 to "1.5x", 2.0 to "2.0x", 3.0 to "3.0x", 5.0 to "5.0x").forEach { (valMult, label) ->
                            val selected = autoCashOut == valMult
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) ElectricEmerald else ElevatedSlate,
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = phase != AviatorPhase.FLYING) { autoCashOut = valMult }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MidnightObsidian else TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Action Button or Result Card
            if (phase == AviatorPhase.READY || phase == AviatorPhase.FLYING) {
                val canStart = walletBalance >= selectedStake
                Button(
                    enabled = if (phase == AviatorPhase.READY) canStart else true,
                    onClick = {
                        if (phase == AviatorPhase.READY) {
                            audio.playSfx(SoundEffect.TAKEOFF)
                            hasSharedThisRound = false
                            currentMultiplier = 1.0
                            crashPoint = generateCrashPoint()
                            phase = AviatorPhase.FLYING
                        } else if (phase == AviatorPhase.FLYING) {
                            cashOutNow(currentMultiplier)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (phase == AviatorPhase.FLYING) ElectricEmerald else CrimsonFlare,
                        contentColor = if (phase == AviatorPhase.FLYING) MidnightObsidian else Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("aviator_action_button")
                ) {
                    val liveReturn = selectedStake * currentMultiplier
                    Text(
                        text = if (phase == AviatorPhase.FLYING) {
                            "CASH OUT ${formatInr(liveReturn)}"
                        } else if (canStart) {
                            "PLACE BET ${formatInr(selectedStake)} & FLY"
                        } else {
                            "INSUFFICIENT BALANCE (DEPOSIT IN WALLET)"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                val won = phase == AviatorPhase.CASHED_OUT
                MatchResultCard(
                    won = won,
                    headline = if (won) "You Cashed Out at ${"%.2f".format(Locale.US, cashedOutMultiplier)}x!" else "Plane Crashed at ${"%.2f".format(Locale.US, crashPoint)}x",
                    detail = if (won) "Won ${formatInr(lastPayout)} on ${formatInr(selectedStake)} stake" else "Better timing next flight!",
                    score = lastScore,
                    payoutAmount = lastPayout,
                    canClaimShareReward = !hasSharedThisRound,
                    onShareScore = {
                        shareGameScoreWithFriends(
                            context = context,
                            gameType = GameType.AVIATOR,
                            score = lastScore,
                            payoutAmount = lastPayout,
                            multiplier = if (won) cashedOutMultiplier else crashPoint,
                            referralCode = referralCode
                        )
                        if (!hasSharedThisRound) {
                            hasSharedThisRound = true
                            onShareReward(lastSessionId)
                        }
                    },
                    onPlayAgain = {
                        currentMultiplier = 1.0
                        phase = AviatorPhase.READY
                    }
                )
            }
        }
    }
}

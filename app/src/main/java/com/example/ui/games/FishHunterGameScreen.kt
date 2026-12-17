package com.example.ui.games

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.random.Random

private data class FishEntity(
    val id: Int,
    var xNorm: Float,
    var yNorm: Float,
    val speedX: Float,
    val radiusDp: Float,
    val multiplier: Int,
    val color: Color,
    val label: String
)

private data class ShotRipple(
    val xNorm: Float,
    val yNorm: Float,
    var ageTicks: Int = 0
)

@Composable
fun FishHunterGameScreen(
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
    var ammoCost by remember { mutableDoubleStateOf(2.0) }
    var isPlaying by remember { mutableStateOf(false) }
    var isFinished by remember { mutableStateOf(false) }
    var shotsLeft by remember { mutableIntStateOf(10) }
    var totalSpent by remember { mutableDoubleStateOf(0.0) }
    var totalWon by remember { mutableDoubleStateOf(0.0) }
    var fishCaughtCount by remember { mutableIntStateOf(0) }
    var lastHitLabel by remember { mutableStateOf("Tap swimming fish to fire your cannon!") }
    var hasShared by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }

    val fishes = remember { mutableStateListOf<FishEntity>() }
    val ripples = remember { mutableStateListOf<ShotRipple>() }

    fun spawnInitialFish() {
        fishes.clear()
        val templates = listOf(
            Triple(2, RoyalGold, "Goldfish"),
            Triple(3, Color(0xFFFB923C), "Clownfish"),
            Triple(5, ElectricEmerald, "Reef Turtle"),
            Triple(8, NeonCyan, "Neon Marlin"),
            Triple(12, CrimsonFlare, "Golden Shark")
        )
        repeat(7) { idx ->
            val t = templates[idx % templates.size]
            val goRight = idx % 2 == 0
            fishes.add(
                FishEntity(
                    id = idx + 1,
                    xNorm = Random.nextFloat() * 0.8f + 0.1f,
                    yNorm = 0.15f + (idx % 5) * 0.14f,
                    speedX = (if (goRight) 1f else -1f) * (0.006f + Random.nextFloat() * 0.006f),
                    radiusDp = if (t.first >= 8) 26f else 20f,
                    multiplier = t.first,
                    color = t.second,
                    label = t.third
                )
            )
        }
    }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (isPlaying) {
                delay(35L)
                tick += 1
                fishes.forEachIndexed { idx, f ->
                    var nx = f.xNorm + f.speedX
                    if (nx > 1.08f) nx = -0.08f
                    if (nx < -0.08f) nx = 1.08f
                    fishes[idx] = f.copy(xNorm = nx)
                }
                val iter = ripples.listIterator()
                while (iter.hasNext()) {
                    val r = iter.next()
                    if (r.ageTicks > 10) iter.remove()
                    else iter.set(r.copy(ageTicks = r.ageTicks + 1))
                }
            }
        }
    }

    fun finishFishingSession() {
        isPlaying = false
        isFinished = true
        val score = (fishCaughtCount * 150L) + (totalWon * 20).toLong()
        val mult = if (totalSpent > 0) totalWon / totalSpent else 0.0
        val won = totalWon >= totalSpent && totalWon > 0.0
        audio.playSfx(if (won) SoundEffect.WIN_FANFARE else SoundEffect.BUST)
        onRecordResult(
            totalSpent,
            totalWon,
            score,
            mult,
            if (won) GameOutcome.WON else GameOutcome.LOST,
            "Caught $fishCaughtCount fish • Won ${formatInr(totalWon)}"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        GameTopBar(gameType = GameType.FISH_HUNTER, walletBalance = walletBalance, onBack = onBack)

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Underwater Tank Canvas
            Card(
                border = BorderStroke(1.5.dp, NeonCyan.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF06203A), Color(0xFF041428))
                            )
                        )
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(isPlaying, shotsLeft) {
                                detectTapGestures { tap ->
                                    if (!isPlaying || shotsLeft <= 0) return@detectTapGestures
                                    audio.playSfx(SoundEffect.CANNON_SHOT)
                                    val xN = (tap.x / size.width).coerceIn(0f, 1f)
                                    val yN = (tap.y / size.height).coerceIn(0f, 1f)
                                    shotsLeft -= 1
                                    ripples.add(ShotRipple(xN, yN))

                                    val hitIdx = fishes.indexOfFirst { fish ->
                                        hypot(fish.xNorm - xN, fish.yNorm - yN) < 0.13f
                                    }
                                    if (hitIdx >= 0) {
                                        val hit = fishes[hitIdx]
                                        val win = ammoCost * hit.multiplier
                                        totalWon += win
                                        fishCaughtCount += 1
                                        audio.playSfx(SoundEffect.COIN)
                                        lastHitLabel = "Caught ${hit.label} (${hit.multiplier}x)! +${formatInr(win)}"
                                        fishes[hitIdx] = hit.copy(
                                            xNorm = if (hit.speedX > 0) -0.06f else 1.06f,
                                            yNorm = 0.15f + Random.nextFloat() * 0.65f
                                        )
                                    } else {
                                        lastHitLabel = "Splash! Aim directly at a fish ($shotsLeft shots left)"
                                    }

                                    if (shotsLeft <= 0) {
                                        finishFishingSession()
                                    }
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val _tick = tick // trigger redraw at ~30fps

                        // Draw fish
                        fishes.forEach { fish ->
                            val cx = fish.xNorm * w
                            val cy = fish.yNorm * h
                            val r = fish.radiusDp * density
                            val dir = if (fish.speedX >= 0) 1f else -1f

                            // Tail fin
                            val tail = Path().apply {
                                moveTo(cx - dir * r * 0.8f, cy)
                                lineTo(cx - dir * r * 1.45f, cy - r * 0.55f)
                                lineTo(cx - dir * r * 1.45f, cy + r * 0.55f)
                                close()
                            }
                            drawPath(tail, color = fish.color.copy(alpha = 0.8f))
                            drawCircle(color = fish.color, radius = r * 0.75f, center = Offset(cx, cy))
                            drawCircle(
                                color = Color.White,
                                radius = r * 0.16f,
                                center = Offset(cx + dir * r * 0.35f, cy - r * 0.15f)
                            )
                        }

                        // Draw net/cannon ripples
                        ripples.forEach { rip ->
                            val rad = (14f + rip.ageTicks * 8f) * density
                            drawCircle(
                                color = NeonCyan.copy(alpha = (1f - rip.ageTicks / 11f).coerceIn(0f, 1f)),
                                radius = rad,
                                center = Offset(rip.xNorm * w, rip.yNorm * h),
                                style = Stroke(width = 4f)
                            )
                        }

                        // Bottom turret
                        drawCircle(
                            color = RoyalGold,
                            radius = 22f * density,
                            center = Offset(w / 2f, h)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isPlaying) "Shots: $shotsLeft" else "10 Cannon Shots",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                        Text(
                            text = "Won: ${formatInr(totalWon)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = ElectricEmerald
                        )
                    }
                }
            }

            Text(
                text = lastHitLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            if (!isPlaying && !isFinished) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DeepNavy),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ammo Cost per Shot (10-Shot Pack)", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                        StakeSelectorRow(
                            stakes = listOf(1.0, 2.0, 5.0),
                            selectedStake = ammoCost,
                            walletBalance = walletBalance / 10.0,
                            enabled = true,
                            onSelectStake = { ammoCost = it }
                        )
                    }
                }

                val packCost = ammoCost * 10.0
                val canStart = walletBalance >= packCost
                Button(
                    enabled = canStart,
                    onClick = {
                        totalSpent = packCost
                        totalWon = 0.0
                        fishCaughtCount = 0
                        shotsLeft = 10
                        hasShared = false
                        spawnInitialFish()
                        isFinished = false
                        isPlaying = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = MidnightObsidian),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("fish_start_button")
                ) {
                    Text(
                        text = if (canStart) "LAUNCH CANNON (${formatInr(packCost)} for 10 shots)" else "NEED ${formatInr(packCost)} TO LAUNCH",
                        fontWeight = FontWeight.Bold
                    )
                }
            } else if (isPlaying) {
                Button(
                    onClick = { finishFishingSession() },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = MidnightObsidian),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text("Collect ${formatInr(totalWon)} & Finish", fontWeight = FontWeight.Bold)
                }
            } else {
                val won = totalWon >= totalSpent && totalWon > 0.0
                val score = (fishCaughtCount * 150L) + (totalWon * 20).toLong()
                MatchResultCard(
                    won = won,
                    headline = if (won) "Great Catch! +${formatInr(totalWon)}" else "Hunt Finished",
                    detail = "Caught $fishCaughtCount fish with ${formatInr(totalSpent)} ammo pack",
                    score = score,
                    payoutAmount = totalWon,
                    canClaimShareReward = !hasShared,
                    onShareScore = {
                        shareGameScoreWithFriends(
                            context = context,
                            gameType = GameType.FISH_HUNTER,
                            score = score,
                            payoutAmount = totalWon,
                            multiplier = if (totalSpent > 0) totalWon / totalSpent else 0.0,
                            referralCode = referralCode
                        )
                        if (!hasShared) {
                            hasShared = true
                            onShareReward(lastSessionId)
                        }
                    },
                    onPlayAgain = {
                        isFinished = false
                        isPlaying = false
                    }
                )
            }
        }
    }
}

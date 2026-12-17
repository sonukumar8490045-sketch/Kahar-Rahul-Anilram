package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.ArenaAudioManager
import com.example.data.GameType
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CardIndigo
import com.example.ui.theme.CrimsonFlare
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun GameTopBar(
    gameType: GameType,
    walletBalance: Double,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val audio = remember(context) { ArenaAudioManager.getInstance(context) }
    val musicEnabled by audio.isMusicEnabled.collectAsStateWithLifecycle()
    val sfxEnabled by audio.isSfxEnabled.collectAsStateWithLifecycle()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("game_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Arena",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Column {
                Text(
                    text = gameType.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = gameType.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = gameType.accentColor
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { audio.toggleMusic() },
                modifier = Modifier.testTag("game_music_toggle")
            ) {
                Icon(
                    imageVector = if (musicEnabled) Icons.Default.MusicNote else Icons.Default.MusicOff,
                    contentDescription = if (musicEnabled) "Mute background music" else "Play background music",
                    tint = if (musicEnabled) RoyalGold else TextMuted
                )
            }

            IconButton(
                onClick = { audio.toggleSfx() },
                modifier = Modifier.testTag("game_sfx_toggle")
            ) {
                Icon(
                    imageVector = if (sfxEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = if (sfxEnabled) "Mute game sounds" else "Enable game sounds",
                    tint = if (sfxEnabled) ElectricEmerald else TextMuted
                )
            }

            Surface(
                shape = RoundedCornerShape(50),
                color = CardIndigo,
                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = "Wallet balance",
                        tint = RoyalGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = formatInr(walletBalance),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = RoyalGold,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StakeSelectorRow(
    stakes: List<Double>,
    selectedStake: Double,
    walletBalance: Double,
    enabled: Boolean,
    onSelectStake: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        stakes.forEach { stake ->
            val isSelected = selectedStake == stake
            val canAfford = walletBalance >= stake
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) RoyalGold else ElevatedSlate,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) RoyalGold else BorderSlate
                ),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled && canAfford) { onSelectStake(stake) }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Text(
                        text = formatInr(stake),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isSelected -> MidnightObsidian
                            canAfford -> MaterialTheme.colorScheme.onSurface
                            else -> TextMuted.copy(alpha = 0.45f)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun MatchResultCard(
    won: Boolean,
    headline: String,
    detail: String,
    score: Long,
    payoutAmount: Double,
    canClaimShareReward: Boolean,
    onShareScore: () -> Unit,
    onPlayAgain: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (won) ElectricEmerald else CrimsonFlare
    Card(
        colors = CardDefaults.cardColors(containerColor = CardIndigo),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = headline,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("SCORE", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text(
                        text = "$score",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (payoutAmount > 0.0) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("PAYOUT", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = "+${formatInr(payoutAmount)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = ElectricEmerald
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onShareScore,
                    border = BorderStroke(1.dp, ElectricEmerald),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("share_match_score_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share score",
                        tint = ElectricEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (canClaimShareReward) "Share +₹5" else "Shared ✓",
                        color = ElectricEmerald,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = onPlayAgain,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalGold,
                        contentColor = MidnightObsidian
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("play_again_button")
                ) {
                    Text(
                        text = "Play Again",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun WelcomeBonusDialog(
    onClaimAndContinue: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClaimAndContinue,
        containerColor = CardIndigo,
        icon = {
            Surface(
                shape = CircleShape,
                color = ElectricEmerald.copy(alpha = 0.18f),
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.CardGiftcard,
                        contentDescription = "Welcome Bonus",
                        tint = ElectricEmerald,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "₹20 Welcome Bonus!",
                style = MaterialTheme.typography.headlineSmall,
                color = RoyalGold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Welcome to Khel Arena! Your ₹20 first-login bonus has been credited to your wallet.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = ElectricEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Share any game score to earn +₹5 extra!",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricEmerald
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onClaimAndContinue,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalGold,
                    contentColor = MidnightObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("welcome_bonus_continue_button")
            ) {
                Text("Start Playing", fontWeight = FontWeight.Bold)
            }
        }
    )
}

/**
 * Renders a crisp deterministic QR matrix visual for UPI scan-and-pay previews.
 */
@Composable
fun UpiQrCodeCanvas(
    upiPayload: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        modifier = modifier
    ) {
        Canvas(
            modifier = Modifier
                .padding(14.dp)
                .size(168.dp)
        ) {
            val grid = 21
            val cell = size.width / grid
            val hash = upiPayload.hashCode()

            fun isFinder(r: Int, c: Int): Boolean {
                val topLeft = r < 7 && c < 7
                val topRight = r < 7 && c >= grid - 7
                val bottomLeft = r >= grid - 7 && c < 7
                return topLeft || topRight || bottomLeft
            }

            fun finderDark(r: Int, c: Int): Boolean {
                val lr = if (r >= grid - 7) r - (grid - 7) else r
                val lc = if (c >= grid - 7) c - (grid - 7) else c
                return lr == 0 || lr == 6 || lc == 0 || lc == 6 || (lr in 2..4 && lc in 2..4)
            }

            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val dark = if (isFinder(r, c)) {
                        finderDark(r, c)
                    } else if (r == 6 || c == 6) {
                        (r + c) % 2 == 0
                    } else {
                        val seed = (r * 31 + c * 17) xor hash
                        (seed and 0x3) != 0 && ((r * c + hash) % 3 != 0)
                    }
                    if (dark) {
                        drawRect(
                            color = Color(0xFF0A0E1A),
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell + 0.5f, cell + 0.5f)
                        )
                    }
                }
            }
        }
    }
}

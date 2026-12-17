package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.GameSession
import com.example.data.TransactionType
import com.example.data.WalletTransaction
import com.example.ui.components.formatInr
import com.example.ui.components.formatTimestamp
import com.example.ui.components.shareGameScoreWithFriends
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CardIndigo
import com.example.ui.theme.CrimsonFlare
import com.example.ui.theme.ElectricEmerald
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun HistoryScreen(
    transactions: List<WalletTransaction>,
    sessions: List<GameSession>,
    referralCode: String,
    onClaimSessionShareReward: (GameSession) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Transactions, 1 = Game Scores
    var txFilter by remember { mutableStateOf("ALL") }

    val filteredTx = remember(transactions, txFilter) {
        when (txFilter) {
            "DEPOSIT" -> transactions.filter { it.parsedType == TransactionType.DEPOSIT }
            "WITHDRAW" -> transactions.filter { it.parsedType == TransactionType.WITHDRAWAL }
            "GAMES" -> transactions.filter {
                it.parsedType == TransactionType.GAME_WIN || it.parsedType == TransactionType.GAME_STAKE
            }
            "REWARDS" -> transactions.filter {
                it.parsedType == TransactionType.WELCOME_BONUS || it.parsedType == TransactionType.SHARE_REWARD
            }
            else -> transactions
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    text = "History & Scores",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = CardIndigo,
                    contentColor = RoyalGold
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Transactions (${transactions.size})") },
                        modifier = Modifier.testTag("history_tab_transactions")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Game Scores (${sessions.size})") },
                        modifier = Modifier.testTag("history_tab_scores")
                    )
                }
            }

            if (selectedTab == 0) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = listOf(
                        "ALL" to "All",
                        "DEPOSIT" to "Deposits",
                        "WITHDRAW" to "Withdrawals",
                        "GAMES" to "Games",
                        "REWARDS" to "Bonuses"
                    )
                    items(chips) { (key, label) ->
                        FilterChip(
                            selected = txFilter == key,
                            onClick = { txFilter = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoyalGold,
                                selectedLabelColor = MidnightObsidian,
                                containerColor = CardIndigo,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (filteredTx.isEmpty()) {
                    EmptyHistoryBox(
                        title = "No transactions yet",
                        subtitle = "Deposits, withdrawals, game winnings, and bonuses will appear here."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filteredTx, key = { it.id.ifBlank { it.hashCode().toString() } }) { tx ->
                            TransactionItemCard(tx = tx)
                        }
                    }
                }
            } else {
                if (sessions.isEmpty()) {
                    EmptyHistoryBox(
                        title = "No game scores yet",
                        subtitle = "Play Ludo, Rummy, Teen Patti, Fish Hunter, Slots, or Aviator to record scores and share for ₹5 rewards!"
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(sessions, key = { it.id.ifBlank { it.hashCode().toString() } }) { session ->
                            GameScoreHistoryCard(
                                session = session,
                                onShare = {
                                    shareGameScoreWithFriends(
                                        context = context,
                                        gameType = session.parsedGameType,
                                        score = session.score,
                                        payoutAmount = session.payoutAmount,
                                        multiplier = session.multiplier,
                                        referralCode = referralCode
                                    )
                                    if (!session.sharedRewarded) {
                                        onClaimSessionShareReward(session)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionItemCard(tx: WalletTransaction) {
    val type = tx.parsedType
    val isCredit = type == TransactionType.WELCOME_BONUS ||
        type == TransactionType.DEPOSIT ||
        type == TransactionType.GAME_WIN ||
        type == TransactionType.SHARE_REWARD
    val accent = when (type) {
        TransactionType.WELCOME_BONUS, TransactionType.SHARE_REWARD -> RoyalGold
        TransactionType.DEPOSIT, TransactionType.GAME_WIN -> ElectricEmerald
        TransactionType.WITHDRAWAL -> NeonCyan
        TransactionType.GAME_STAKE -> CrimsonFlare
    }
    val icon = when (type) {
        TransactionType.WELCOME_BONUS, TransactionType.SHARE_REWARD -> Icons.Default.CardGiftcard
        TransactionType.DEPOSIT -> Icons.Default.ArrowDownward
        TransactionType.WITHDRAWAL -> Icons.Default.ArrowUpward
        TransactionType.GAME_WIN, TransactionType.GAME_STAKE -> Icons.Default.SportsEsports
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CardIndigo),
        border = BorderStroke(1.dp, BorderSlate),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.16f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (tx.subtitle.isNotBlank()) {
                    Text(
                        text = tx.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted
                    )
                }
                Text(
                    text = "${formatTimestamp(tx.createdAt)} • ${tx.status}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (isCredit) "+" else "-"}${formatInr(tx.amount)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (isCredit) ElectricEmerald else Color(0xFFFCA5A5),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = tx.method,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun GameScoreHistoryCard(
    session: GameSession,
    onShare: () -> Unit
) {
    val game = session.parsedGameType
    Card(
        colors = CardDefaults.cardColors(containerColor = CardIndigo),
        border = BorderStroke(1.dp, game.accentColor.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = game.accentColor
                    )
                    Text(
                        text = session.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = formatTimestamp(session.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Score: ${session.score}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = RoyalGold
                    )
                    Text(
                        text = if (session.payoutAmount > 0) "Won ${formatInr(session.payoutAmount)}" else "Entry ${formatInr(session.stakeAmount)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (session.payoutAmount > 0) ElectricEmerald else TextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (!session.sharedRewarded) ElectricEmerald else ElevatedSlate,
                    contentColor = if (!session.sharedRewarded) MidnightObsidian else TextSecondary
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = "Share Score", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (!session.sharedRewarded) "Share Score with Friends (+₹5 Bonus)" else "Share Score Again",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun EmptyHistoryBox(
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.History,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted,
            textAlign = TextAlign.Center
        )
    }
}

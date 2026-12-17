package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.ArenaAudioManager
import com.example.audio.MusicTrack
import com.example.audio.SoundEffect
import com.example.data.ArenaRepository
import com.example.data.GameSession
import com.example.data.GameType
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WalletTransaction
import com.example.ui.auth.AuthScreen
import com.example.ui.components.WelcomeBonusDialog
import com.example.ui.games.AviatorGameScreen
import com.example.ui.games.FishHunterGameScreen
import com.example.ui.games.LudoGameScreen
import com.example.ui.games.RummyGameScreen
import com.example.ui.games.SlotsGameScreen
import com.example.ui.games.TeenPattiGameScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.CardIndigo
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.KhelArenaTheme
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.TextMuted
import com.example.viewmodel.ArenaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KhelArenaTheme {
                AppContent()
            }
        }
    }
}

private enum class ArenaTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("Arena", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports, "nav_home"),
    WALLET("Wallet", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallet"),
    HISTORY("History", Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audio = remember(context) { ArenaAudioManager.getInstance(context) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> audio.onAppForegrounded()
                Lifecycle.Event.ON_PAUSE -> audio.onAppBackgrounded()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        LaunchedEffect(Unit) { audio.setTrack(MusicTrack.LOBBY) }
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedArenaShell(
                currentUserId = user.uid,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun AuthenticatedArenaShell(
    currentUserId: String,
    onSignedOut: () -> Unit
) {
    val viewModel: ArenaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ArenaViewModel(ArenaRepository(db), currentUserId)
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val sessionsState by viewModel.sessionsState.collectAsStateWithLifecycle()
    val welcomeBonusJustClaimed by viewModel.welcomeBonusJustClaimed.collectAsStateWithLifecycle()
    val lastRecordedSessionId by viewModel.lastRecordedSessionId.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val audio = remember(context) { ArenaAudioManager.getInstance(context) }

    var selectedTab by remember { mutableStateOf(ArenaTab.HOME) }
    var walletInitialMode by remember { mutableIntStateOf(0) }
    var activeGame by remember { mutableStateOf<GameType?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(activeGame) {
        audio.setTrack(if (activeGame == null) MusicTrack.LOBBY else MusicTrack.GAME_ARENA)
    }

    LaunchedEffect(welcomeBonusJustClaimed) {
        if (welcomeBonusJustClaimed) {
            audio.playSfx(SoundEffect.WIN_FANFARE)
        }
    }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    val profile: UserProfile? = (profileState as? UiState.Success)?.data
    val transactions: List<WalletTransaction> = (transactionsState as? UiState.Success)?.data ?: emptyList()
    val sessions: List<GameSession> = (sessionsState as? UiState.Success)?.data ?: emptyList()
    val walletBalance = profile?.walletBalance ?: 0.0
    val referralCode = profile?.referralCode?.ifBlank { "KHEL20" } ?: "KHEL20"

    if (welcomeBonusJustClaimed) {
        WelcomeBonusDialog(onClaimAndContinue = {
            audio.playSfx(SoundEffect.COIN)
            viewModel.dismissWelcomeBonusDialog()
        })
    }

    val currentGame = activeGame
    if (currentGame != null) {
        BackHandler {
            viewModel.clearLastRecordedSession()
            activeGame = null
        }

        val exitGame: () -> Unit = {
            viewModel.clearLastRecordedSession()
            activeGame = null
        }
        val onRecord: (Double, Double, Long, Double, com.example.data.GameOutcome, String) -> Unit =
            { stake, payout, score, mult, outcome, summary ->
                viewModel.recordGameResult(
                    gameType = currentGame,
                    stakeAmount = stake,
                    payoutAmount = payout,
                    score = score,
                    multiplier = mult,
                    outcome = outcome,
                    summary = summary
                )
            }
        val onShare: (String?) -> Unit = { sessionId ->
            viewModel.claimShareReward(sessionId)
        }

        when (currentGame) {
            GameType.AVIATOR -> AviatorGameScreen(
                walletBalance = walletBalance,
                referralCode = referralCode,
                lastSessionId = lastRecordedSessionId,
                onBack = exitGame,
                onRecordResult = onRecord,
                onShareReward = onShare
            )
            GameType.LUDO -> LudoGameScreen(
                walletBalance = walletBalance,
                referralCode = referralCode,
                lastSessionId = lastRecordedSessionId,
                onBack = exitGame,
                onRecordResult = onRecord,
                onShareReward = onShare
            )
            GameType.TEEN_PATTI -> TeenPattiGameScreen(
                walletBalance = walletBalance,
                referralCode = referralCode,
                lastSessionId = lastRecordedSessionId,
                onBack = exitGame,
                onRecordResult = onRecord,
                onShareReward = onShare
            )
            GameType.RUMMY -> RummyGameScreen(
                walletBalance = walletBalance,
                referralCode = referralCode,
                lastSessionId = lastRecordedSessionId,
                onBack = exitGame,
                onRecordResult = onRecord,
                onShareReward = onShare
            )
            GameType.FISH_HUNTER -> FishHunterGameScreen(
                walletBalance = walletBalance,
                referralCode = referralCode,
                lastSessionId = lastRecordedSessionId,
                onBack = exitGame,
                onRecordResult = onRecord,
                onShareReward = onShare
            )
            GameType.SLOTS -> SlotsGameScreen(
                walletBalance = walletBalance,
                referralCode = referralCode,
                lastSessionId = lastRecordedSessionId,
                onBack = exitGame,
                onRecordResult = onRecord,
                onShareReward = onShare
            )
        }
        return
    }

    if (selectedTab != ArenaTab.HOME) {
        BackHandler { selectedTab = ArenaTab.HOME }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MidnightObsidian,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = DeepNavy,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        ArenaTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MidnightObsidian,
                                    selectedTextColor = RoyalGold,
                                    indicatorColor = RoyalGold,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = DeepNavy) {
                        ArenaTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MidnightObsidian,
                                    selectedTextColor = RoyalGold,
                                    indicatorColor = RoyalGold,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (profileState is UiState.Loading && profile == null) {
                        CircularProgressIndicator(
                            color = RoyalGold,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        when (selectedTab) {
                            ArenaTab.HOME -> HomeScreen(
                                profile = profile,
                                recentSessions = sessions,
                                onOpenGame = { game ->
                                    audio.playSfx(SoundEffect.TAP)
                                    viewModel.clearLastRecordedSession()
                                    activeGame = game
                                },
                                onOpenWalletDeposit = {
                                    audio.playSfx(SoundEffect.TAP)
                                    walletInitialMode = 0
                                    selectedTab = ArenaTab.WALLET
                                },
                                onShareInviteReward = {
                                    audio.playSfx(SoundEffect.COIN)
                                    viewModel.claimShareReward(sessionId = null)
                                }
                            )
                            ArenaTab.WALLET -> WalletScreen(
                                profile = profile,
                                isBusy = isBusy,
                                initialMode = walletInitialMode,
                                onDeposit = { amount, method, ref ->
                                    audio.playSfx(SoundEffect.COIN)
                                    viewModel.depositFunds(amount, method, ref)
                                },
                                onWithdraw = { amount, method, dest, ref, upi, holder, acc, ifsc ->
                                    audio.playSfx(SoundEffect.COIN)
                                    viewModel.withdrawFunds(
                                        amount = amount,
                                        method = method,
                                        destinationLabel = dest,
                                        referenceId = ref,
                                        saveUpiId = upi,
                                        saveBankHolder = holder,
                                        saveBankAccount = acc,
                                        saveBankIfsc = ifsc
                                    )
                                }
                            )
                            ArenaTab.HISTORY -> HistoryScreen(
                                transactions = transactions,
                                sessions = sessions,
                                referralCode = referralCode,
                                onClaimSessionShareReward = { session ->
                                    viewModel.claimShareReward(session.id)
                                }
                            )
                            ArenaTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                isBusy = isBusy,
                                onSaveProfile = { name, phone, upi, holder, acc, ifsc ->
                                    viewModel.updateProfile(name, phone, upi, holder, acc, ifsc)
                                },
                                onShareInviteReward = {
                                    viewModel.claimShareReward(sessionId = null)
                                },
                                onSignedOut = onSignedOut
                            )
                        }
                    }
                }
            }
        }
    }
}

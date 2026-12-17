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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.ArenaAudioManager
import com.example.audio.SoundEffect
import com.example.data.UserProfile
import com.example.ui.auth.signOut
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatInr
import com.example.ui.components.shareInviteWithFriends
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
fun ProfileScreen(
    profile: UserProfile?,
    isBusy: Boolean,
    onSaveProfile: (
        displayName: String,
        phoneNumber: String,
        savedUpiId: String,
        savedAccountHolder: String,
        savedAccountNumber: String,
        savedIfscCode: String
    ) -> Unit,
    onShareInviteReward: () -> Unit,
    onSignedOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val audio = remember(context) { ArenaAudioManager.getInstance(context) }
    val musicEnabled by audio.isMusicEnabled.collectAsStateWithLifecycle()
    val sfxEnabled by audio.isSfxEnabled.collectAsStateWithLifecycle()

    var displayName by remember { mutableStateOf(profile?.displayName ?: "") }
    var phoneNumber by remember { mutableStateOf(profile?.phoneNumber ?: "") }
    var savedUpiId by remember { mutableStateOf(profile?.savedUpiId ?: "") }
    var savedHolder by remember { mutableStateOf(profile?.savedAccountHolder ?: "") }
    var savedAccount by remember { mutableStateOf(profile?.savedAccountNumber ?: "") }
    var savedIfsc by remember { mutableStateOf(profile?.savedIfscCode ?: "") }
    var formError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile) {
        if (profile != null) {
            if (displayName.isBlank()) displayName = profile.displayName
            if (phoneNumber.isBlank()) phoneNumber = profile.phoneNumber
            if (savedUpiId.isBlank()) savedUpiId = profile.savedUpiId
            if (savedHolder.isBlank()) savedHolder = profile.savedAccountHolder
            if (savedAccount.isBlank()) savedAccount = profile.savedAccountNumber
            if (savedIfsc.isBlank()) savedIfsc = profile.savedIfscCode
        }
    }

    val referralCode = profile?.referralCode?.ifBlank { "KHEL20" } ?: "KHEL20"

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Profile Summary Header
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardIndigo),
                    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = RoyalGold.copy(alpha = 0.2f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Profile avatar",
                                        tint = RoyalGold,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile?.displayName?.ifBlank { "Arena Player" } ?: "Arena Player",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = profile?.email?.ifBlank { "Google Verified Account" } ?: "Google Verified Account",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StatPill("Wallet", formatInr(profile?.walletBalance ?: 0.0), RoyalGold, Modifier.weight(1f))
                            StatPill("Wins", "${profile?.totalWins ?: 0L}", ElectricEmerald, Modifier.weight(1f))
                            StatPill("Shares", "${profile?.totalShares ?: 0L}", NeonCyan, Modifier.weight(1f))
                        }
                    }
                }
            }

            // Referral & Share Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardIndigo),
                    border = BorderStroke(1.dp, ElectricEmerald.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Your Referral & Share Code",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricEmerald
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElevatedSlate,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = referralCode,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = RoyalGold
                                )
                                IconButton(onClick = { copyToClipboard(context, "Referral Code", referralCode) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Code", tint = RoyalGold)
                                }
                            }
                        }
                        Button(
                            onClick = {
                                shareInviteWithFriends(
                                    context = context,
                                    referralCode = referralCode,
                                    totalWins = profile?.totalWins ?: 0L
                                )
                                onShareInviteReward()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricEmerald,
                                contentColor = MidnightObsidian
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("profile_share_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Share with Friends (+₹5 Bonus)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Audio & Background Song Settings
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardIndigo),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Songs & Sound Effects",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MusicNote, contentDescription = null, tint = RoyalGold)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Background Song", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text("Lobby & game arena music", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                                }
                            }
                            Switch(
                                checked = musicEnabled,
                                onCheckedChange = { audio.setMusicEnabled(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = RoyalGold, checkedThumbColor = MidnightObsidian),
                                modifier = Modifier.testTag("profile_music_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = ElectricEmerald)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("Game Sound Effects", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text("Dice, cards, cannon, spins & wins", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                                }
                            }
                            Switch(
                                checked = sfxEnabled,
                                onCheckedChange = {
                                    audio.setSfxEnabled(it)
                                    if (it) audio.playSfx(SoundEffect.WIN_FANFARE)
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = ElectricEmerald, checkedThumbColor = MidnightObsidian),
                                modifier = Modifier.testTag("profile_sfx_switch")
                            )
                        }
                    }
                }
            }

            // Editable Player & Payout Info
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardIndigo),
                    border = BorderStroke(1.dp, BorderSlate),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Player & Saved Payout Details",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it; formError = null },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                        )
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it.filter { ch -> ch.isDigit() || ch == '+' }.take(15); formError = null },
                            label = { Text("Mobile Number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth().testTag("profile_phone_input")
                        )
                        OutlinedTextField(
                            value = savedUpiId,
                            onValueChange = { savedUpiId = it; formError = null },
                            label = { Text("Saved UPI ID (for Fast Withdrawals)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("profile_upi_input")
                        )
                        OutlinedTextField(
                            value = savedHolder,
                            onValueChange = { savedHolder = it; formError = null },
                            label = { Text("Bank Account Holder Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = savedAccount,
                            onValueChange = { savedAccount = it.filter { ch -> ch.isDigit() }.take(20); formError = null },
                            label = { Text("Saved Bank Account Number") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = savedIfsc,
                            onValueChange = { savedIfsc = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(11); formError = null },
                            label = { Text("Saved IFSC Code") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (formError != null) {
                            Text(formError ?: "", color = CrimsonFlare, style = MaterialTheme.typography.bodyMedium)
                        }

                        Button(
                            enabled = !isBusy,
                            onClick = {
                                if (displayName.trim().isEmpty()) {
                                    formError = "Display name cannot be empty"
                                    return@Button
                                }
                                if (savedIfsc.isNotBlank() && !Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(savedIfsc)) {
                                    formError = "IFSC code must be 11 characters (e.g. SBIN0001234)"
                                    return@Button
                                }
                                onSaveProfile(
                                    displayName,
                                    phoneNumber,
                                    savedUpiId,
                                    savedHolder,
                                    savedAccount,
                                    savedIfsc
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoyalGold,
                                contentColor = MidnightObsidian
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_profile_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MidnightObsidian)
                            } else {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Save Profile", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Sign Out
            item {
                OutlinedButton(
                    onClick = {
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = onSignedOut
                        )
                    },
                    border = BorderStroke(1.dp, CrimsonFlare.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Sign Out",
                        tint = CrimsonFlare,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out", color = CrimsonFlare, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ElevatedSlate,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = color,
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

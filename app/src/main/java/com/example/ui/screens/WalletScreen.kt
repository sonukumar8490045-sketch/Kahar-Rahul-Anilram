package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PaymentMethod
import com.example.data.UserProfile
import com.example.ui.components.UpiQrCodeCanvas
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatInr
import com.example.ui.components.launchUpiPaymentIntent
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletScreen(
    profile: UserProfile?,
    isBusy: Boolean,
    initialMode: Int = 0, // 0 = Deposit, 1 = Withdraw
    onDeposit: (amount: Double, method: PaymentMethod, referenceId: String) -> Unit,
    onWithdraw: (
        amount: Double,
        method: PaymentMethod,
        destinationLabel: String,
        referenceId: String,
        saveUpiId: String?,
        saveBankHolder: String?,
        saveBankAccount: String?,
        saveBankIfsc: String?
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val merchantUpi = stringResource(R.string.merchant_upi_id)
    val merchantName = stringResource(R.string.merchant_upi_name)

    var mainMode by remember(initialMode) { mutableIntStateOf(initialMode) } // 0 = Deposit, 1 = Withdraw

    // Deposit state
    var depositAmountText by remember { mutableStateOf("100") }
    var depositTab by remember { mutableIntStateOf(0) } // 0 = UPI App, 1 = QR Code
    var utrReference by remember { mutableStateOf("") }
    var depositError by remember { mutableStateOf<String?>(null) }

    // Withdraw state
    var withdrawAmountText by remember { mutableStateOf("50") }
    var withdrawTab by remember { mutableIntStateOf(0) } // 0 = UPI ID, 1 = Bank + IFSC
    var upiIdInput by remember { mutableStateOf(profile?.savedUpiId ?: "") }
    var accountHolderInput by remember { mutableStateOf(profile?.savedAccountHolder ?: "") }
    var accountNumberInput by remember { mutableStateOf(profile?.savedAccountNumber ?: "") }
    var confirmAccountInput by remember { mutableStateOf(profile?.savedAccountNumber ?: "") }
    var ifscInput by remember { mutableStateOf(profile?.savedIfscCode ?: "") }
    var withdrawError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile?.savedUpiId, profile?.savedAccountNumber, profile?.savedIfscCode) {
        if (upiIdInput.isBlank() && !profile?.savedUpiId.isNullOrBlank()) {
            upiIdInput = profile?.savedUpiId ?: ""
        }
        if (accountHolderInput.isBlank() && !profile?.savedAccountHolder.isNullOrBlank()) {
            accountHolderInput = profile?.savedAccountHolder ?: ""
        }
        if (accountNumberInput.isBlank() && !profile?.savedAccountNumber.isNullOrBlank()) {
            accountNumberInput = profile?.savedAccountNumber ?: ""
            confirmAccountInput = profile?.savedAccountNumber ?: ""
        }
        if (ifscInput.isBlank() && !profile?.savedIfscCode.isNullOrBlank()) {
            ifscInput = profile?.savedIfscCode ?: ""
        }
    }

    val balance = profile?.walletBalance ?: 0.0

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Balance Hero Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(CardIndigo, ElevatedSlate)
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = RoyalGold,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Arena Wallet",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ElectricEmerald.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "FAST PAYOUTS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = formatInr(balance),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.displaySmall,
                            color = RoyalGold
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.demo_wallet_notice),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { mainMode = 0 },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (mainMode == 0) ElectricEmerald else ElevatedSlate,
                                    contentColor = if (mainMode == 0) MidnightObsidian else TextSecondary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("wallet_mode_deposit_button")
                            ) {
                                Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Deposit", fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { mainMode = 1 },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (mainMode == 1) RoyalGold else ElevatedSlate,
                                    contentColor = if (mainMode == 1) MidnightObsidian else TextSecondary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("wallet_mode_withdraw_button")
                            ) {
                                Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Withdraw", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (mainMode == 0) {
                // DEPOSIT FLOW (UPI & QR Code)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardIndigo),
                        border = BorderStroke(1.dp, BorderSlate),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Add Money via UPI or QR Code",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(50, 100, 250, 500, 1000).forEach { preset ->
                                    val selected = depositAmountText == preset.toString()
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) ElectricEmerald else ElevatedSlate,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                depositAmountText = preset.toString()
                                                depositError = null
                                            }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        ) {
                                            Text(
                                                text = "₹$preset",
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) MidnightObsidian else TextSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = depositAmountText,
                                onValueChange = {
                                    depositAmountText = it.filter { ch -> ch.isDigit() || ch == '.' }
                                    depositError = null
                                },
                                label = { Text("Deposit Amount (₹)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("deposit_amount_input")
                            )

                            TabRow(
                                selectedTabIndex = depositTab,
                                containerColor = ElevatedSlate,
                                contentColor = RoyalGold
                            ) {
                                Tab(
                                    selected = depositTab == 0,
                                    onClick = { depositTab = 0 },
                                    text = { Text("UPI App") },
                                    modifier = Modifier.testTag("deposit_tab_upi")
                                )
                                Tab(
                                    selected = depositTab == 1,
                                    onClick = { depositTab = 1 },
                                    text = { Text("Scan QR Code") },
                                    modifier = Modifier.testTag("deposit_tab_qr")
                                )
                            }

                            val parsedAmount = depositAmountText.toDoubleOrNull() ?: 0.0

                            if (depositTab == 0) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = ElevatedSlate,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text("Merchant UPI ID", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                            Text(
                                                text = merchantUpi,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = NeonCyan
                                            )
                                        }
                                        IconButton(onClick = { copyToClipboard(context, "UPI ID", merchantUpi) }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy UPI ID", tint = RoyalGold)
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (parsedAmount < 1.0) {
                                            depositError = "Enter a valid deposit amount (min ₹1)"
                                        } else {
                                            val launched = launchUpiPaymentIntent(
                                                context = context,
                                                upiId = merchantUpi,
                                                payeeName = merchantName,
                                                amount = parsedAmount,
                                                note = "Khel Arena Wallet Top-up"
                                            )
                                            if (!launched) {
                                                depositError = "No external UPI app detected on this device; use Demo Credit below."
                                            }
                                        }
                                    },
                                    border = BorderStroke(1.dp, NeonCyan),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("launch_upi_app_button")
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open UPI App (GPay / PhonePe / Paytm)", color = NeonCyan)
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val qrUri = "upi://pay?pa=$merchantUpi&pn=KhelArena&am=${"%.2f".format(parsedAmount)}&cu=INR"
                                    UpiQrCodeCanvas(upiPayload = qrUri)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Scan to pay ${formatInr(parsedAmount)} to $merchantUpi",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = utrReference,
                                onValueChange = { utrReference = it },
                                label = { Text("UPI Ref / 12-Digit UTR (Optional in Preview)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("deposit_utr_input")
                            )

                            if (depositError != null) {
                                Text(
                                    text = depositError ?: "",
                                    color = CrimsonFlare,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    if (parsedAmount < 1.0 || parsedAmount > 100000.0) {
                                        depositError = "Enter an amount between ₹1 and ₹1,00,000"
                                    } else {
                                        val method = if (depositTab == 1) PaymentMethod.QR_UPI else PaymentMethod.UPI
                                        onDeposit(parsedAmount, method, utrReference)
                                        utrReference = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricEmerald,
                                    contentColor = MidnightObsidian
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("confirm_deposit_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MidnightObsidian)
                                } else {
                                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (depositTab == 1) "Confirm QR Deposit" else "Confirm UPI Deposit",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // WITHDRAW FLOW (UPI ID or Bank Account + IFSC Code)
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = CardIndigo),
                        border = BorderStroke(1.dp, BorderSlate),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "Fast Withdrawal",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            TabRow(
                                selectedTabIndex = withdrawTab,
                                containerColor = ElevatedSlate,
                                contentColor = RoyalGold
                            ) {
                                Tab(
                                    selected = withdrawTab == 0,
                                    onClick = {
                                        withdrawTab = 0
                                        withdrawError = null
                                    },
                                    text = { Text("UPI ID") },
                                    modifier = Modifier.testTag("withdraw_tab_upi")
                                )
                                Tab(
                                    selected = withdrawTab == 1,
                                    onClick = {
                                        withdrawTab = 1
                                        withdrawError = null
                                    },
                                    text = { Text("Bank + IFSC") },
                                    modifier = Modifier.testTag("withdraw_tab_bank")
                                )
                            }

                            OutlinedTextField(
                                value = withdrawAmountText,
                                onValueChange = {
                                    withdrawAmountText = it.filter { ch -> ch.isDigit() || ch == '.' }
                                    withdrawError = null
                                },
                                label = { Text("Withdraw Amount (Min ₹10)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("withdraw_amount_input")
                            )

                            if (withdrawTab == 0) {
                                OutlinedTextField(
                                    value = upiIdInput,
                                    onValueChange = {
                                        upiIdInput = it
                                        withdrawError = null
                                    },
                                    label = { Text("Your UPI ID (e.g. name@okaxis)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_upi_input")
                                )
                            } else {
                                OutlinedTextField(
                                    value = accountHolderInput,
                                    onValueChange = {
                                        accountHolderInput = it
                                        withdrawError = null
                                    },
                                    label = { Text("Account Holder Name") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_holder_input")
                                )
                                OutlinedTextField(
                                    value = accountNumberInput,
                                    onValueChange = {
                                        accountNumberInput = it.filter { ch -> ch.isDigit() }.take(20)
                                        withdrawError = null
                                    },
                                    label = { Text("Bank Account Number") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_account_input")
                                )
                                OutlinedTextField(
                                    value = confirmAccountInput,
                                    onValueChange = {
                                        confirmAccountInput = it.filter { ch -> ch.isDigit() }.take(20)
                                        withdrawError = null
                                    },
                                    label = { Text("Confirm Account Number") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_confirm_account_input")
                                )
                                OutlinedTextField(
                                    value = ifscInput,
                                    onValueChange = {
                                        ifscInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(11)
                                        withdrawError = null
                                    },
                                    label = { Text("IFSC Code (e.g. SBIN0001234)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("withdraw_ifsc_input")
                                )
                            }

                            if (withdrawError != null) {
                                Text(
                                    text = withdrawError ?: "",
                                    color = CrimsonFlare,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    val amount = withdrawAmountText.toDoubleOrNull() ?: 0.0
                                    if (amount < 10.0) {
                                        withdrawError = "Minimum withdrawal is ₹10"
                                        return@Button
                                    }
                                    if (amount > balance) {
                                        withdrawError = "Insufficient wallet balance (${formatInr(balance)})"
                                        return@Button
                                    }
                                    if (withdrawTab == 0) {
                                        val cleanUpi = upiIdInput.trim()
                                        if (!Regex("^[\\w.\\-]+@[\\w]+$").matches(cleanUpi)) {
                                            withdrawError = "Enter a valid UPI ID (e.g. player@ybl)"
                                            return@Button
                                        }
                                        onWithdraw(
                                            amount,
                                            PaymentMethod.UPI,
                                            "Instant payout to $cleanUpi",
                                            cleanUpi,
                                            cleanUpi,
                                            null,
                                            null,
                                            null
                                        )
                                    } else {
                                        val holder = accountHolderInput.trim()
                                        val acc = accountNumberInput.trim()
                                        val conf = confirmAccountInput.trim()
                                        val ifsc = ifscInput.trim().uppercase()
                                        if (holder.length < 2) {
                                            withdrawError = "Enter account holder name"
                                            return@Button
                                        }
                                        if (acc.length < 8) {
                                            withdrawError = "Enter a valid bank account number (8+ digits)"
                                            return@Button
                                        }
                                        if (acc != conf) {
                                            withdrawError = "Account numbers do not match"
                                            return@Button
                                        }
                                        if (!Regex("^[A-Z]{4}0[A-Z0-9]{6}$").matches(ifsc)) {
                                            withdrawError = "Enter valid 11-character IFSC code (e.g. HDFC0001234)"
                                            return@Button
                                        }
                                        val masked = "A/C ••••${acc.takeLast(4)} • $ifsc"
                                        onWithdraw(
                                            amount,
                                            PaymentMethod.BANK_TRANSFER,
                                            "$holder ($masked)",
                                            masked,
                                            null,
                                            holder,
                                            acc,
                                            ifsc
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RoyalGold,
                                    contentColor = MidnightObsidian
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("confirm_withdraw_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MidnightObsidian)
                                } else {
                                    Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Withdraw Instantly", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

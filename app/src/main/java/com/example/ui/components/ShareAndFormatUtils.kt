package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.GameType
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

fun formatInr(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        "₹${amount.toInt()}"
    } else {
        "₹${"%.2f".format(Locale.US, amount)}"
    }
}

fun formatTimestamp(ts: Timestamp?): String {
    val date = ts?.toDate() ?: return "Just now"
    val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    return fmt.format(date)
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied!", Toast.LENGTH_SHORT).show()
}

fun shareGameScoreWithFriends(
    context: Context,
    gameType: GameType,
    score: Long,
    payoutAmount: Double,
    multiplier: Double,
    referralCode: String
) {
    val message = buildString {
        appendLine("🏆 I just scored $score pts in ${gameType.title} on Khel Arena!")
        if (payoutAmount > 0.0) {
            appendLine("💰 Won ${formatInr(payoutAmount)} (${"%.2f".format(Locale.US, multiplier)}x multiplier)")
        }
        appendLine("🎁 Join with my code $referralCode & get ₹20 Welcome Bonus on your first login!")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "My Khel Arena ${gameType.title} Score!")
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, "Share Score with Friends"))
}

fun shareInviteWithFriends(context: Context, referralCode: String, totalWins: Long) {
    val message =
        "🎮 Come play Ludo, Rummy, Teen Patti, Fish Hunter, Slots & Aviator on Khel Arena! " +
            "I already have $totalWins wins. Use my code $referralCode and get ₹20 Welcome Bonus on first login!"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Join Khel Arena & Get ₹20 Bonus")
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, "Share Invite with Friends"))
}

fun launchUpiPaymentIntent(
    context: Context,
    upiId: String,
    payeeName: String,
    amount: Double,
    note: String
): Boolean {
    return try {
        val uri = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", upiId)
            .appendQueryParameter("pn", payeeName)
            .appendQueryParameter("am", "%.2f".format(Locale.US, amount))
            .appendQueryParameter("cu", "INR")
            .appendQueryParameter("tn", note)
            .build()
        val intent = Intent(Intent.ACTION_VIEW, uri)
        val chooser = Intent.createChooser(intent, "Pay with UPI App")
        context.startActivity(chooser)
        true
    } catch (_: Exception) {
        false
    }
}

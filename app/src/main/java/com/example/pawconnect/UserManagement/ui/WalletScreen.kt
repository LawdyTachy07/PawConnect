package com.example.pawconnect.UserManagement.ui

import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pawconnect.data.remote.SupabaseClient
import com.example.pawconnect.data.remote.UserSession
import com.example.pawconnect.ui.theme.PawConnectColors
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class WalletTransaction(
    val id: String,
    val title: String,
    val method: String,
    val amount: Double,
    val isTopUp: Boolean,
    val timestamp: String
)

@Serializable
private data class UserWalletRow(
    @SerialName("account_id") val accountId: String,
    val balance: Double = 0.00
)

@Serializable
private data class WalletTransactionRow(
    @SerialName("txn_id") val txnId: String,
    @SerialName("account_id") val accountId: String,
    val title: String,
    val method: String,
    val amount: Double,
    @SerialName("is_top_up") val isTopUp: Boolean,
    @SerialName("timestamp_text") val timestampText: String
)

/**
 * Shared wallet state holder synced per logged-in account in Supabase,
 * while keeping synchronous balance/deduct/refund APIs for Shop & Service modules.
 */
object WalletManager {
    private const val TAG = "WalletManager"
    private const val INITIAL_BALANCE = 0.00
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var loadedAccountId: String? = null

    var balance by mutableDoubleStateOf(INITIAL_BALANCE)
    val transactions = mutableStateListOf<WalletTransaction>()

    init {
        resetLocalState()
    }

    private fun resetLocalState() {
        balance = INITIAL_BALANCE
        transactions.clear()
    }

    /** Called on logout so the next account never sees the previous user's wallet. */
    fun reset() {
        loadedAccountId = null
        resetLocalState()
    }

    /** Loads this logged-in account's balance & history from Supabase (creates initial RM 0.00 row if new). */
    suspend fun syncWithSupabase(force: Boolean = false) {
        val accountId = UserSession.accountId
        if (accountId.isNullOrBlank()) {
            reset()
            return
        }
        if (!force && loadedAccountId == accountId) return

        try {
            val db = SupabaseClient.client
            val walletRow = db.from("user_wallets")
                .select { filter { eq("account_id", accountId) } }
                .decodeList<UserWalletRow>()
                .firstOrNull()

            if (walletRow != null) {
                val txnRows = db.from("wallet_transactions")
                    .select {
                        filter { eq("account_id", accountId) }
                        order("created_at", Order.DESCENDING)
                    }
                    .decodeList<WalletTransactionRow>()

                // Automatically strip the legacy RM 250 welcome credit from old accounts
                val legacyWelcomeRows = txnRows.filter {
                    it.txnId == "TXN-1001" || it.title.equals("Initial Welcome Credit", ignoreCase = true)
                }
                val cleanedBalance = if (legacyWelcomeRows.isNotEmpty()) {
                    val bonusToRemove = legacyWelcomeRows.sumOf { it.amount }
                    (walletRow.balance - bonusToRemove).coerceAtLeast(0.0)
                } else {
                    walletRow.balance
                }
                val cleanedTxns = txnRows.filterNot {
                    it.txnId == "TXN-1001" || it.title.equals("Initial Welcome Credit", ignoreCase = true)
                }

                if (legacyWelcomeRows.isNotEmpty()) {
                    runCatching {
                        db.from("user_wallets").upsert(
                            UserWalletRow(accountId = accountId, balance = cleanedBalance)
                        )
                        db.from("wallet_transactions").delete {
                            filter {
                                eq("account_id", accountId)
                                eq("title", "Initial Welcome Credit")
                            }
                        }
                    }
                }

                balance = cleanedBalance
                transactions.clear()
                transactions.addAll(
                    cleanedTxns.map {
                        WalletTransaction(
                            id = it.txnId,
                            title = it.title,
                            method = it.method,
                            amount = it.amount,
                            isTopUp = it.isTopUp,
                            timestamp = it.timestampText
                        )
                    }
                )
                loadedAccountId = accountId
            } else {
                // First time this account uses wallet: initialize RM 0.00 in Supabase
                db.from("user_wallets").upsert(
                    UserWalletRow(accountId = accountId, balance = INITIAL_BALANCE)
                )
                resetLocalState()
                loadedAccountId = accountId
            }
        } catch (e: Exception) {
            Log.w(TAG, "Wallet Supabase sync skipped: ${e.message}")
        }
    }

    private fun persistUpdate(newBalance: Double, newTxn: WalletTransaction) {
        val accountId = UserSession.accountId ?: return
        ioScope.launch {
            try {
                val db = SupabaseClient.client
                db.from("user_wallets").upsert(
                    UserWalletRow(accountId = accountId, balance = newBalance)
                )
                db.from("wallet_transactions").insert(
                    WalletTransactionRow(
                        txnId = newTxn.id,
                        accountId = accountId,
                        title = newTxn.title,
                        method = newTxn.method,
                        amount = newTxn.amount,
                        isTopUp = newTxn.isTopUp,
                        timestampText = newTxn.timestamp
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save wallet update: ${e.message}", e)
            }
        }
    }

    private fun nowFormatted(): String {
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
    }

    fun hasRefundFor(referenceId: String): Boolean {
        if (referenceId.isBlank()) return false
        return transactions.any { it.isTopUp && it.title.contains(referenceId, ignoreCase = true) }
    }

    fun topUp(amount: Double, methodLabel: String) {
        if (amount > 0) {
            balance += amount
            val txn = WalletTransaction(
                id = "TXN-${1000 + transactions.size + 1}",
                title = "Wallet Top Up",
                method = methodLabel,
                amount = amount,
                isTopUp = true,
                timestamp = nowFormatted()
            )
            transactions.add(0, txn)
            persistUpdate(balance, txn)
        }
    }

    fun deduct(amount: Double, description: String = "Order / Service Payment"): Boolean {
        if (amount > 0 && amount <= balance) {
            balance -= amount
            val txn = WalletTransaction(
                id = "TXN-${1000 + transactions.size + 1}",
                title = description,
                method = "PawConnect Wallet",
                amount = amount,
                isTopUp = false,
                timestamp = nowFormatted()
            )
            transactions.add(0, txn)
            persistUpdate(balance, txn)
            return true
        }
        return false
    }

    fun refund(amount: Double, description: String = "Order / Booking Refund") {
        if (amount > 0) {
            balance += amount
            val txn = WalletTransaction(
                id = "TXN-${1000 + transactions.size + 1}",
                title = description,
                method = "PawConnect Wallet Refund",
                amount = amount,
                isTopUp = true,
                timestamp = nowFormatted()
            )
            transactions.add(0, txn)
            persistUpdate(balance, txn)
        }
    }
}

private enum class TopUpMethod(val title: String, val subtitle: String, val icon: ImageVector) {
    EWALLET(
        title = "E-Wallet",
        subtitle = "Touch 'n Go, GrabPay, Boost, ShopeePay",
        icon = Icons.Default.AccountBalanceWallet
    ),
    CARD(
        title = "Credit / Debit Card",
        subtitle = "Visa or Mastercard (Instant Top Up)",
        icon = Icons.Default.CreditCard
    )
}

@Composable
fun WalletScreen(
    onBack: () -> Unit
) {
    // Load the current logged-in user's wallet from Supabase whenever WalletScreen opens
    LaunchedEffect(UserSession.accountId) {
        WalletManager.syncWithSupabase()
    }

    var selectedMethod by remember { mutableStateOf(TopUpMethod.EWALLET) }
    var amountInput by remember { mutableStateOf("50") }

    // E-Wallet fields
    val ewalletProviders = listOf("Touch 'n Go eWallet", "GrabPay", "Boost", "ShopeePay")
    var selectedProvider by remember { mutableStateOf(ewalletProviders.first()) }
    var ewalletPhone by remember { mutableStateOf("") }

    // Credit / Debit Card fields
    var cardHolder by remember { mutableStateOf("") }
    var cardNumber by remember { mutableStateOf("") }
    var cardExpiry by remember { mutableStateOf("") }
    var cardCvv by remember { mutableStateOf("") }

    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PawConnectColors.Background)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = PawConnectColors.HeaderBlue
                )
            }
            Text(
                text = "My Wallet & Payment",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = PawConnectColors.HeaderBlue
            )
        }

        // Balance Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PawConnectColors.HeaderBlue)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Available PawConnect Balance",
                    color = PawConnectColors.White.copy(alpha = 0.8f),
                    fontSize = 13.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "RM %.2f".format(WalletManager.balance),
                    color = PawConnectColors.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Use balance for pet shop orders & service bookings",
                    color = PawConnectColors.White.copy(alpha = 0.75f),
                    fontSize = 12.sp
                )
            }
        }

        // Top Up Form Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PawConnectColors.White),
            border = BorderStroke(1.dp, PawConnectColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "1. Select Top Up Amount (RM)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PawConnectColors.TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("20", "50", "100", "200").forEach { preset ->
                        val isSelected = amountInput == preset
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                amountInput = preset
                                errorMessage = null
                                successMessage = null
                            },
                            label = {
                                Text(
                                    text = "RM $preset",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        if (it.length <= 7) {
                            amountInput = it
                            errorMessage = null
                            successMessage = null
                        }
                    },
                    label = { Text("Custom Amount (RM 10 - RM 5,000)") },
                    prefix = { Text("RM ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = PawConnectColors.Border)

                Text(
                    text = "2. Choose Payment Method",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PawConnectColors.TextPrimary
                )

                TopUpMethod.entries.forEach { method ->
                    val selected = selectedMethod == method
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) PawConnectColors.SoftBlue else PawConnectColors.White,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) PawConnectColors.PrimaryBlue else PawConnectColors.Border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedMethod = method
                                errorMessage = null
                                successMessage = null
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    selectedMethod = method
                                    errorMessage = null
                                    successMessage = null
                                }
                            )
                            Icon(
                                imageVector = method.icon,
                                contentDescription = null,
                                tint = PawConnectColors.PrimaryBlue,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = method.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = PawConnectColors.TextPrimary
                                )
                                Text(
                                    text = method.subtitle,
                                    fontSize = 12.sp,
                                    color = PawConnectColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                // Dynamic Method Form
                if (selectedMethod == TopUpMethod.EWALLET) {
                    Text(
                        text = "Select E-Wallet Provider",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PawConnectColors.TextPrimary
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ewalletProviders.chunked(2).forEach { rowProviders ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowProviders.forEach { provider ->
                                    FilterChip(
                                        selected = selectedProvider == provider,
                                        onClick = {
                                            selectedProvider = provider
                                            errorMessage = null
                                        },
                                        label = { Text(provider, fontSize = 12.sp) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = ewalletPhone,
                        onValueChange = {
                            ewalletPhone = it
                            errorMessage = null
                            successMessage = null
                        },
                        label = { Text("Registered Mobile Number") },
                        placeholder = { Text("e.g. 0123456789") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = cardHolder,
                        onValueChange = { cardHolder = it; errorMessage = null; successMessage = null },
                        label = { Text("Cardholder Name") },
                        placeholder = { Text("e.g. HO YONG ZE") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = cardNumber,
                        onValueChange = {
                            val digits = it.filter { ch -> ch.isDigit() }.take(16)
                            cardNumber = digits
                            errorMessage = null
                            successMessage = null
                        },
                        label = { Text("Card Number (16 digits)") },
                        placeholder = { Text("1234 5678 9012 3456") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = cardExpiry,
                            onValueChange = {
                                if (it.length <= 5) {
                                    cardExpiry = it
                                    errorMessage = null
                                    successMessage = null
                                }
                            },
                            label = { Text("Expiry (MM/YY)") },
                            placeholder = { Text("08/29") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )

                        OutlinedTextField(
                            value = cardCvv,
                            onValueChange = {
                                val digits = it.filter { ch -> ch.isDigit() }.take(3)
                                cardCvv = digits
                                errorMessage = null
                                successMessage = null
                            },
                            label = { Text("CVV") },
                            placeholder = { Text("123") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                errorMessage?.let { err ->
                    Surface(
                        color = PawConnectColors.ErrorBackground,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = PawConnectColors.Error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                successMessage?.let { msg ->
                    Surface(
                        color = PawConnectColors.SuccessBackground,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = PawConnectColors.Success,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = msg,
                                color = PawConnectColors.Success,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val parsedAmount = amountInput.trim().toDoubleOrNull()
                        if (parsedAmount == null || parsedAmount < 10.0 || parsedAmount > 5000.0) {
                            errorMessage = "Please enter a valid top-up amount between RM 10.00 and RM 5,000.00."
                            return@Button
                        }

                        if (selectedMethod == TopUpMethod.EWALLET) {
                            val cleanPhone = ewalletPhone.filter { it.isDigit() }
                            if (cleanPhone.length !in 9..11) {
                                errorMessage = "Please enter a valid Malaysian mobile number (9–11 digits) for $selectedProvider."
                                return@Button
                            }
                            WalletManager.topUp(parsedAmount, "$selectedProvider ($cleanPhone)")
                            successMessage = "Topped up RM %.2f via %s!".format(parsedAmount, selectedProvider)
                        } else {
                            if (cardHolder.trim().length < 2) {
                                errorMessage = "Please enter the cardholder name."
                                return@Button
                            }
                            if (cardNumber.length != 16) {
                                errorMessage = "Card number must be 16 digits."
                                return@Button
                            }
                            if (!Regex("^(0[1-9]|1[0-2])/\\d{2}$").matches(cardExpiry.trim())) {
                                errorMessage = "Expiry date must follow MM/YY format (e.g. 08/29)."
                                return@Button
                            }
                            if (cardCvv.length != 3) {
                                errorMessage = "CVV must be 3 digits."
                                return@Button
                            }
                            val lastFour = cardNumber.takeLast(4)
                            WalletManager.topUp(parsedAmount, "Card •••• $lastFour")
                            successMessage = "Topped up RM %.2f via Card ending in %s!".format(parsedAmount, lastFour)
                            cardCvv = ""
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PawConnectColors.ButtonBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text(
                        text = "Confirm Top Up",
                        fontWeight = FontWeight.Bold,
                        color = PawConnectColors.White
                    )
                }
            }
        }

        // Transaction History Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = PawConnectColors.White),
            border = BorderStroke(1.dp, PawConnectColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Recent Transactions",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PawConnectColors.TextPrimary
                )

                if (WalletManager.transactions.isEmpty()) {
                    Text(
                        text = "No transactions yet. Top up your wallet above to get started.",
                        fontSize = 13.sp,
                        color = PawConnectColors.TextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                } else {
                    WalletManager.transactions.forEach { txn ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(PawConnectColors.Background)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = txn.title,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = PawConnectColors.TextPrimary
                                )
                                Text(
                                    text = "${txn.method} • ${txn.timestamp}",
                                    fontSize = 11.sp,
                                    color = PawConnectColors.TextSecondary
                                )
                            }
                            Text(
                                text = if (txn.isTopUp) "+RM %.2f".format(txn.amount) else "-RM %.2f".format(txn.amount),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (txn.isTopUp) PawConnectColors.Success else PawConnectColors.Error
                            )
                        }
                    }
                }
            }
        }
    }
}
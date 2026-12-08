package com.tenge.budget.ui.screens.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenge.budget.data.model.CloudAccount
import com.tenge.budget.data.model.CloudTransaction
import com.tenge.budget.ui.components.CloudAccountRow
import com.tenge.budget.ui.components.CloudErrorRow
import com.tenge.budget.ui.components.CloudLoadingRow
import com.tenge.budget.ui.components.CloudOfflineBanner
import com.tenge.budget.ui.components.CloudSectionHeader
import com.tenge.budget.ui.components.CloudTransactionRow
import com.tenge.budget.ui.components.ConfirmDeleteDialog
import com.tenge.budget.ui.components.EmptyState
import com.tenge.budget.util.formatTenge
import com.tenge.budget.viewmodel.CloudAuthViewModel
import com.tenge.budget.viewmodel.CloudViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val cloudSyncTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, HH:mm")

/**
 * Signed-in Cloud tab: displays Room-cached summary, accounts, and transactions so
 * previously retrieved network data works offline, while supporting automatic & manual
 * refresh against the REST API.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudHomeScreen(
    viewModel: CloudViewModel,
    authViewModel: CloudAuthViewModel,
    username: String,
    onAddTransaction: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val syncMeta by viewModel.syncMeta.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()

    var showAddAccount by rememberSaveable { mutableStateOf(false) }
    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    var deleteAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }

    val hasAnyCachedData = summary != null || accounts.isNotEmpty() || transactions.isNotEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cloud · $username") },
                actions = {
                    IconButton(onClick = { viewModel.refreshAll() }, enabled = !isRefreshing) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh cloud data")
                    }
                    IconButton(onClick = onOpenProfile) {
                        Icon(Icons.Filled.Person, contentDescription = "Profile")
                    }
                    IconButton(onClick = { showLogoutConfirm = true }) {
                        Icon(Icons.Filled.Logout, contentDescription = "Log out")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddTransaction) { Icon(Icons.Filled.Add, contentDescription = "New transaction") }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = innerPadding.calculateTopPadding() + 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isRefreshing) {
                item(key = "sync_progress") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            if (syncError != null && hasAnyCachedData) {
                item(key = "offline_banner") {
                    CloudOfflineBanner(
                        message = syncError.orEmpty(),
                        onRetry = { viewModel.refreshAll() }
                    )
                }
            }

            item(key = "summary") {
                val s = summary
                when {
                    s == null && isRefreshing -> CloudLoadingRow()
                    s == null && syncError != null -> CloudErrorRow(syncError.orEmpty(), onRetry = { viewModel.refreshAll() })
                    s != null -> Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Net this month (server)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                formatTenge(s.netBalance),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Income ${formatTenge(s.totalIncome)} · Expenses ${formatTenge(s.totalExpenses)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Total in accounts: ${formatTenge(s.totalAssets)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            syncMeta.lastSyncAt?.let { millis ->
                                val timeText = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(cloudSyncTimeFormatter)
                                Text(
                                    "Cached · $timeText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item(key = "accounts_header") {
                CloudSectionHeader("Accounts") {
                    TextButton(onClick = { showAddAccount = true }) { Text("Add") }
                }
            }
            if (accounts.isEmpty() && !isRefreshing) {
                item(key = "accounts_empty") {
                    EmptyState(title = "No cloud accounts yet", message = "Add one to start recording transactions on the server.")
                }
            } else {
                items(accounts, key = { "acct_${it.id}" }) { account: CloudAccount ->
                    CloudAccountRow(account = account, onDelete = { deleteAccountId = account.id })
                }
            }

            item(key = "transactions_header") { CloudSectionHeader("Transactions") }
            if (transactions.isEmpty() && !isRefreshing) {
                item(key = "tx_empty") {
                    EmptyState(
                        title = "No cloud transactions yet",
                        message = "Add one with the + button once you have at least one account.",
                        actionLabel = "Add transaction",
                        onAction = onAddTransaction
                    )
                }
            } else {
                val accountsById = accounts.associateBy { it.id }
                val categoriesById = categories.associateBy { it.id }
                items(transactions, key = { "tx_${it.id}" }) { tx: CloudTransaction ->
                    val account = accountsById[tx.accountId]
                    CloudTransactionRow(
                        transaction = tx,
                        accountName = account?.name ?: "Account #${tx.accountId}",
                        accountCurrency = account?.currency ?: "KZT",
                        categoryName = tx.categoryId?.let { categoriesById[it]?.name },
                        onDelete = { deleteTransactionId = tx.id }
                    )
                }
            }
        }
    }

    if (showAddAccount) {
        AddAccountDialog(
            onDismiss = { showAddAccount = false },
            onConfirm = { name, balance ->
                viewModel.createAccount(name, balance, "KZT")
                showAddAccount = false
            }
        )
    }
    if (showLogoutConfirm) {
        ConfirmDeleteDialog(
            title = "Log out?",
            message = "Local Guest data stays on this device. Cached cloud data for this account will be cleared.",
            confirmLabel = "Log out",
            onConfirm = {
                showLogoutConfirm = false
                authViewModel.logout()
                viewModel.logout()
            },
            onDismiss = { showLogoutConfirm = false }
        )
    }
    deleteAccountId?.let { id ->
        ConfirmDeleteDialog(
            title = "Delete account?",
            message = "This removes the account from the server. It must have no transactions.",
            onConfirm = { viewModel.deleteAccount(id); deleteAccountId = null },
            onDismiss = { deleteAccountId = null }
        )
    }
    deleteTransactionId?.let { id ->
        ConfirmDeleteDialog(
            title = "Delete transaction?",
            message = "The server will reverse its effect on the account balance.",
            onConfirm = { viewModel.deleteTransaction(id); deleteTransactionId = null },
            onDismiss = { deleteTransactionId = null }
        )
    }
}

@Composable
private fun AddAccountDialog(onDismiss: () -> Unit, onConfirm: (name: String, balance: Double) -> Unit) {
    var name by remember { mutableStateOf("") }
    var balance by remember { mutableStateOf("0") }
    var nameError by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New cloud account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; nameError = null },
                    label = { Text("Name") },
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it) } },
                    singleLine = true
                )
                OutlinedTextField(
                    value = balance,
                    onValueChange = { v -> balance = v.filter { it.isDigit() || it == '.' } },
                    label = { Text("Opening balance") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        nameError = "Account name is required."
                    } else {
                        onConfirm(trimmed, balance.toDoubleOrNull() ?: 0.0)
                    }
                }
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.tenge.budget.data.remote.ApiResult
import com.tenge.budget.data.remote.dto.AccountDto
import com.tenge.budget.data.remote.dto.TransactionDto
import com.tenge.budget.ui.components.CloudAccountRow
import com.tenge.budget.ui.components.CloudErrorRow
import com.tenge.budget.ui.components.CloudLoadingRow
import com.tenge.budget.ui.components.CloudSectionHeader
import com.tenge.budget.ui.components.CloudTransactionRow
import com.tenge.budget.ui.components.ConfirmDeleteDialog
import com.tenge.budget.ui.components.EmptyState
import com.tenge.budget.util.formatTenge
import com.tenge.budget.viewmodel.CloudAuthViewModel
import com.tenge.budget.viewmodel.CloudViewModel

/**
 * The signed-in Cloud tab: a summary pulled from the server plus the user's own accounts
 * and transactions there, each list independently Loading/Success/Error (Task 4). Reading
 * is automatic; writing (new account, new transaction, delete) goes straight through
 * [CloudViewModel], which re-fetches the affected lists afterwards.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudHomeScreen(
    viewModel: CloudViewModel,
    authViewModel: CloudAuthViewModel,
    username: String,
    onAddTransaction: () -> Unit
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    var showAddAccount by rememberSaveable { mutableStateOf(false) }
    var deleteAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteTransactionId by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Cloud · $username") },
                actions = {
                    IconButton(onClick = { authViewModel.logout(); viewModel.logout() }) {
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
            item(key = "summary") {
                when (val s = summary) {
                    ApiResult.Loading -> CloudLoadingRow()
                    is ApiResult.Error -> CloudErrorRow(s.message, onRetry = viewModel::refreshAll)
                    is ApiResult.Success -> Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Net this month (server)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                formatTenge(s.data.netBalance),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "Income ${formatTenge(s.data.totalIncome)} · Expenses ${formatTenge(s.data.totalExpenses)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                // Same figure as the web dashboard's "Total in accounts": sum of every
                                // account's balance, regardless of currency - not limited to this month.
                                "Total in accounts: ${formatTenge(s.data.totalAssets)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "accounts_header") {
                CloudSectionHeader("Accounts") {
                    TextButton(onClick = { showAddAccount = true }) { Text("Add") }
                }
            }
            when (val a = accounts) {
                ApiResult.Loading -> item(key = "accounts_loading") { CloudLoadingRow() }
                is ApiResult.Error -> item(key = "accounts_error") { CloudErrorRow(a.message, onRetry = viewModel::refreshAll) }
                is ApiResult.Success -> {
                    if (a.data.isEmpty()) {
                        item(key = "accounts_empty") {
                            EmptyState(title = "No cloud accounts yet", message = "Add one to start recording transactions on the server.")
                        }
                    } else {
                        items(a.data, key = { "acct_${it.id}" }) { account: AccountDto ->
                            CloudAccountRow(account = account, onDelete = { deleteAccountId = account.id })
                        }
                    }
                }
            }

            item(key = "transactions_header") { CloudSectionHeader("Transactions") }
            when (val t = transactions) {
                ApiResult.Loading -> item(key = "tx_loading") { CloudLoadingRow() }
                is ApiResult.Error -> item(key = "tx_error") { CloudErrorRow(t.message, onRetry = viewModel::refreshAll) }
                is ApiResult.Success -> {
                    if (t.data.isEmpty()) {
                        item(key = "tx_empty") {
                            EmptyState(
                                title = "No cloud transactions yet",
                                message = "Add one with the + button once you have at least one account.",
                                actionLabel = "Add transaction",
                                onAction = onAddTransaction
                            )
                        }
                    } else {
                        val accountsById = (accounts as? ApiResult.Success)?.data?.associateBy { it.id }.orEmpty()
                        val categoriesById = categories.associateBy { it.id }
                        items(t.data, key = { "tx_${it.id}" }) { tx: TransactionDto ->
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New cloud account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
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
                onClick = { onConfirm(name.trim().ifBlank { "Account" }, balance.toDoubleOrNull() ?: 0.0) }
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

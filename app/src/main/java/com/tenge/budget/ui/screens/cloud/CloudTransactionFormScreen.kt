package com.tenge.budget.ui.screens.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenge.budget.ui.components.ChipOption
import com.tenge.budget.ui.components.EmptyState
import com.tenge.budget.ui.components.OptionChips
import com.tenge.budget.ui.components.SelectableChip
import com.tenge.budget.viewmodel.CloudViewModel
import java.time.LocalDate

private val txTypes = listOf("INCOME", "EXPENSE", "TRANSFER")

/**
 * Creates one transaction on the server (POST /api/transactions). Only shown once at
 * least one cloud account exists, same rule as the local Add-transaction screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudTransactionFormScreen(viewModel: CloudViewModel, onSaved: () -> Unit, onBack: () -> Unit) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    var type by rememberSaveable { mutableStateOf("EXPENSE") }
    var accountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var targetAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var amount by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(accounts) { if (accountId == null) accountId = accounts.firstOrNull()?.id }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add cloud transaction") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { innerPadding ->
        if (session == null) {
            EmptyState(
                title = "Authentication required",
                message = "Sign in on the Cloud tab to create server-backed transactions.",
                modifier = Modifier.padding(innerPadding),
                actionLabel = "Go back",
                onAction = onBack
            )
            return@Scaffold
        }
        if (accounts.isEmpty()) {
            EmptyState(
                title = "Create a cloud account first",
                message = "Every transaction needs a source account on the server.",
                modifier = Modifier.padding(innerPadding),
                actionLabel = "Go back",
                onAction = onBack
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                txTypes.forEach { t ->
                    SelectableChip(t.lowercase().replaceFirstChar { it.uppercase() }, type == t) { type = t; categoryId = null }
                }
            }

            OutlinedTextField(
                value = amount,
                onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' } },
                label = { Text("Amount") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                if (type == "TRANSFER") "From account" else "Account",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OptionChips(
                options = accounts.map { ChipOption(it.id, "${it.name} (${it.currency})") },
                selectedId = accountId,
                onSelect = { accountId = it }
            )

            if (type == "TRANSFER") {
                Text("To account", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OptionChips(
                    options = accounts.filter { it.id != accountId }.map { ChipOption(it.id, "${it.name} (${it.currency})") },
                    selectedId = targetAccountId,
                    onSelect = { targetAccountId = it }
                )
            } else {
                Text("Category (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OptionChips(
                    options = listOf(ChipOption(null, "None")) +
                        categories.filter { it.type == type }.map { ChipOption(it.id, it.name) },
                    selectedId = categoryId,
                    onSelect = { categoryId = it }
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description (optional)") },
                modifier = Modifier.fillMaxWidth()
            )

            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

            Button(
                onClick = {
                    val amountValue = amount.toDoubleOrNull()
                    val account = accountId
                    error = when {
                        amountValue == null || amountValue <= 0.0 -> "Enter an amount greater than 0."
                        account == null -> "Choose an account."
                        type == "TRANSFER" && (targetAccountId == null || targetAccountId == account) ->
                            "Choose a different destination account."
                        else -> null
                    }
                    if (error == null && account != null && amountValue != null) {
                        viewModel.createTransaction(
                            accountId = account,
                            categoryId = if (type == "TRANSFER") null else categoryId,
                            amount = amountValue,
                            type = type,
                            targetAccountId = if (type == "TRANSFER") targetAccountId else null,
                            description = description.ifBlank { null },
                            date = LocalDate.now().toString()
                        )
                        onSaved()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Add transaction") }
        }
    }
}

package com.tenge.budget.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import com.tenge.budget.data.model.UserProfile
import com.tenge.budget.data.remote.SyncMeta
import com.tenge.budget.ui.components.CloudErrorRow
import com.tenge.budget.ui.components.CloudLoadingRow
import com.tenge.budget.ui.components.ConfirmDeleteDialog
import com.tenge.budget.viewmodel.EditProfileDialogState
import com.tenge.budget.viewmodel.ProfileViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val syncTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val syncMeta by viewModel.syncMeta.collectAsStateWithLifecycle()
    val workInfo by viewModel.immediateSyncWorkInfo.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val editDialog by viewModel.editDialog.collectAsStateWithLifecycle()

    var showLogoutConfirm by rememberSaveable { mutableStateOf(false) }
    var notificationsGranted by remember { mutableStateOf(viewModel.hasNotificationPermission()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
    }

    LaunchedEffect(session?.userId) {
        if (session != null) {
            viewModel.refreshProfile(force = false)
        }
        notificationsGranted = viewModel.hasNotificationPermission()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile & Account") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (session != null) {
                        IconButton(onClick = { viewModel.refreshProfile(force = true) }, enabled = !isRefreshing) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh profile")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 12.dp,
                bottom = 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "role_card") {
                RoleBannerCard(
                    isAuthenticated = session != null,
                    username = session?.username
                )
            }

            if (session == null) {
                item(key = "guest_capabilities") {
                    GuestOverviewCard(onOpenAuth = onOpenAuth)
                }
            } else {
                item(key = "remote_profile") {
                    RemoteProfileCard(
                        username = session!!.username,
                        profile = profile,
                        isRefreshing = isRefreshing,
                        error = error,
                        onRetry = { viewModel.refreshProfile(force = true) },
                        onEdit = viewModel::openEditDialog
                    )
                }

                item(key = "background_sync") {
                    BackgroundSyncCard(
                        syncMeta = syncMeta,
                        workInfo = workInfo,
                        onSyncNow = viewModel::triggerBackgroundSync
                    )
                }
            }

            item(key = "notifications_card") {
                NotificationsCard(
                    granted = notificationsGranted,
                    onRequestPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }

            if (session != null) {
                item(key = "logout_action") {
                    OutlinedButton(
                        onClick = { showLogoutConfirm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Log out")
                    }
                }
            }
        }
    }

    editDialog?.let { dialog ->
        EditProfileDialog(
            state = dialog,
            onDismiss = viewModel::dismissEditDialog,
            onFullNameChange = viewModel::onFullNameChange,
            onEmailChange = viewModel::onEmailChange,
            onCurrencyChange = viewModel::onCurrencyChange,
            onBioChange = viewModel::onBioChange,
            onSave = viewModel::saveProfile
        )
    }

    if (showLogoutConfirm) {
        ConfirmDeleteDialog(
            title = "Log out?",
            message = "Your local offline accounts, transactions, budgets, and goals stay on this device. Cached cloud data for this account will be cleared.",
            confirmLabel = "Log out",
            onConfirm = {
                showLogoutConfirm = false
                viewModel.logout()
            },
            onDismiss = { showLogoutConfirm = false }
        )
    }
}

@Composable
private fun RoleBannerCard(isAuthenticated: Boolean, username: String?) {
    val containerColor = if (isAuthenticated) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (isAuthenticated) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.Person, contentDescription = null, tint = contentColor)
            Column {
                Text(
                    if (isAuthenticated) "Authenticated User" else "Guest (Offline Mode)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    if (isAuthenticated) {
                        "Signed in as @$username with full Cloud sync & remote profile access."
                    } else {
                        "Using local offline features. Sign in to unlock Cloud accounts, transactions, and remote profile sync."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun GuestOverviewCard(onOpenAuth: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Guest vs Authenticated Access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "• Guest (current): Create & manage local accounts, income/expense/transfer transactions, categories, monthly budgets, and savings goals completely offline.\n" +
                    "• Authenticated User: Everything above plus remote user profile management, server-synced accounts & transactions, cross-device web sync, and background WorkManager updates.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = onOpenAuth, modifier = Modifier.fillMaxWidth()) {
                Text("Sign in or Create account")
            }
        }
    }
}

@Composable
private fun RemoteProfileCard(
    username: String,
    profile: UserProfile?,
    isRefreshing: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onEdit: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (profile == null && isRefreshing) {
                CloudLoadingRow()
            } else if (profile == null && error != null) {
                CloudErrorRow(message = error, onRetry = onRetry)
            } else {
                val displayName = profile?.fullName?.ifBlank { null } ?: username
                val initials = displayName.trim().take(2).uppercase().ifEmpty { "U" }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                initials,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column {
                            Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("@$username", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = onEdit, enabled = profile != null) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit profile")
                    }
                }

                if (error != null) {
                    Text(
                        "Offline cached profile ($error)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (profile != null) {
                    ProfileDetailRow("Email", profile.email?.ifBlank { null } ?: "Not set")
                    ProfileDetailRow("Preferred currency", profile.preferredCurrency?.ifBlank { null } ?: "KZT")
                    ProfileDetailRow("Bio", profile.bio?.ifBlank { null } ?: "No bio yet")
                    profile.createdAt?.take(10)?.let { ProfileDetailRow("Member since", it) }
                    ProfileDetailRow(
                        "Server totals",
                        "${profile.accountsCount} accounts · ${profile.transactionsCount} transactions"
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun BackgroundSyncCard(
    syncMeta: SyncMeta,
    workInfo: WorkInfo?,
    onSyncNow: () -> Unit
) {
    val lastSyncLabel = syncMeta.lastSyncAt?.let { millis ->
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(syncTimeFormatter)
    } ?: "Never"

    val workerStateLabel = when (workInfo?.state) {
        WorkInfo.State.ENQUEUED -> "Queued (waiting for network)"
        WorkInfo.State.RUNNING -> "Syncing in background…"
        WorkInfo.State.SUCCEEDED -> "Completed"
        WorkInfo.State.FAILED -> "Failed"
        WorkInfo.State.BLOCKED -> "Blocked"
        WorkInfo.State.CANCELLED -> "Cancelled"
        null -> null
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CloudSync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Background Sync (WorkManager)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text("Last synced: $lastSyncLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            syncMeta.lastSyncStatus?.let {
                Text("Status: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            workerStateLabel?.let {
                Text("Job state: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            OutlinedButton(onClick = onSyncNow, modifier = Modifier.fillMaxWidth()) {
                Text("Sync now")
            }
        }
    }
}

@Composable
private fun NotificationsCard(
    granted: Boolean,
    onRequestPermission: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Notifications", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(
                if (granted) {
                    "Enabled for budget limit warnings, savings goal completions, and background cloud sync updates."
                } else {
                    "Notification permission is off. Enable it to receive budget alerts, goal completion notices, and sync status."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) {
                    Text("Enable notifications")
                }
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    state: EditProfileDialogState,
    onDismiss: () -> Unit,
    onFullNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onBioChange: (String) -> Unit,
    onSave: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.fullName,
                    onValueChange = onFullNameChange,
                    label = { Text("Full name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.email,
                    onValueChange = onEmailChange,
                    label = { Text("Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.preferredCurrency,
                    onValueChange = onCurrencyChange,
                    label = { Text("Preferred currency (e.g. KZT)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.bio,
                    onValueChange = onBioChange,
                    label = { Text("Bio") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !state.isSaving) {
                Text(if (state.isSaving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isSaving) { Text("Cancel") }
        }
    )
}

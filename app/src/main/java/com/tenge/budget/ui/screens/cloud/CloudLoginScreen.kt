package com.tenge.budget.ui.screens.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenge.budget.viewmodel.CloudAuthFormState
import com.tenge.budget.viewmodel.CloudAuthViewModel

/**
 * Sign in or create an account on the real Tenge Tracker backend. On success the
 * session flow in [CloudAuthViewModel] flips and the Cloud tab swaps this out for
 * [CloudHomeScreen] by itself - there is nothing to navigate to here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudLoginScreen(viewModel: CloudAuthViewModel) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val isSignup = form.mode == CloudAuthFormState.Mode.SIGNUP

    Scaffold(topBar = { TopAppBar(title = { Text("Cloud account") }) }) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "Sign in or register an account on the Tenge Tracker server to sync cloud accounts, " +
                    "transactions, and your remote user profile. All local tabs remain available offline in Guest mode.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = form.username,
                onValueChange = viewModel::onUsernameChange,
                label = { Text("Username") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = form.password,
                onValueChange = viewModel::onPasswordChange,
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            if (isSignup) {
                OutlinedTextField(
                    value = form.fullName,
                    onValueChange = viewModel::onFullNameChange,
                    label = { Text("Full name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = form.email,
                    onValueChange = viewModel::onEmailChange,
                    label = { Text("Email (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (form.error != null) {
                Text(form.error.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Button(onClick = viewModel::submit, enabled = !form.isSubmitting, modifier = Modifier.fillMaxWidth()) {
                Text(if (form.isSubmitting) "Please wait…" else if (isSignup) "Create account" else "Log in")
            }

            TextButton(
                onClick = {
                    viewModel.switchMode(if (isSignup) CloudAuthFormState.Mode.LOGIN else CloudAuthFormState.Mode.SIGNUP)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isSignup) "Already have an account? Log in" else "No account yet? Sign up")
            }
        }
    }
}

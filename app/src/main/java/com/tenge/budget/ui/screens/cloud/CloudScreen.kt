package com.tenge.budget.ui.screens.cloud

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenge.budget.viewmodel.CloudAuthViewModel
import com.tenge.budget.viewmodel.CloudViewModel

/**
 * Entry point for the bottom-bar "Cloud" tab: shows [CloudLoginScreen] while signed out and
 * [CloudHomeScreen] once [CloudAuthViewModel.session] has a token. This is the only place
 * that branches on auth state, so neither screen needs to know the other exists.
 */
@Composable
fun CloudScreen(authViewModel: CloudAuthViewModel, viewModel: CloudViewModel, onAddTransaction: () -> Unit) {
    val session by authViewModel.session.collectAsStateWithLifecycle()

    val current = session
    if (current == null) {
        CloudLoginScreen(viewModel = authViewModel)
    } else {
        LaunchedEffect(current.userId) { viewModel.loadIfNeeded(current.userId) }
        CloudHomeScreen(
            viewModel = viewModel,
            authViewModel = authViewModel,
            username = current.username,
            onAddTransaction = onAddTransaction
        )
    }
}

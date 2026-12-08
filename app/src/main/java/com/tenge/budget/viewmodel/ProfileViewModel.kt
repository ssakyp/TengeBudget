package com.tenge.budget.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.tenge.budget.data.model.UserProfile
import com.tenge.budget.data.remote.ApiResult
import com.tenge.budget.data.remote.CloudSession
import com.tenge.budget.data.remote.SyncMeta
import com.tenge.budget.data.repository.CloudAuthRepository
import com.tenge.budget.data.repository.CloudRepository
import com.tenge.budget.notifications.NotificationHelper
import com.tenge.budget.ui.SnackbarMessenger
import com.tenge.budget.work.WorkScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditProfileDialogState(
    val fullName: String = "",
    val email: String = "",
    val preferredCurrency: String = "KZT",
    val bio: String = "",
    val error: String? = null,
    val isSaving: Boolean = false
)

/**
 * Drives [com.tenge.budget.ui.screens.ProfileScreen]: role indicator (Guest vs Authenticated),
 * cached & remote user profile from `/api/users/me`, profile editing via `PUT /api/users/me/profile`,
 * WorkManager sync triggers, and notification permission status.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val appContext: Context,
    private val authRepository: CloudAuthRepository,
    private val cloudRepository: CloudRepository,
    private val notificationHelper: NotificationHelper,
    private val messenger: SnackbarMessenger
) : ViewModel() {

    val session: StateFlow<CloudSession?> =
        authRepository.session.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val profile: StateFlow<UserProfile?> = session
        .flatMapLatest { s ->
            if (s == null) flowOf(null) else cloudRepository.observeProfile(s.userId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val syncMeta: StateFlow<SyncMeta> =
        cloudRepository.observeSyncMeta()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncMeta())

    val immediateSyncWorkInfo: StateFlow<WorkInfo?> =
        WorkScheduler.observeImmediateSync(appContext)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _editDialog = MutableStateFlow<EditProfileDialogState?>(null)
    val editDialog: StateFlow<EditProfileDialogState?> = _editDialog.asStateFlow()

    fun hasNotificationPermission(): Boolean = notificationHelper.hasPermission()

    fun refreshProfile(force: Boolean = false) {
        val current = session.value ?: return
        val cached = profile.value
        if (!force && cached != null && System.currentTimeMillis() - cached.syncedAt < STALE_MS) {
            return
        }
        if (_isRefreshing.value) return
        _isRefreshing.value = true
        _error.value = null
        viewModelScope.launch {
            when (val res = cloudRepository.refreshProfile(current.userId)) {
                is ApiResult.Success -> _error.value = null
                is ApiResult.Error -> {
                    if (authRepository.handleUnauthorizedIfNeeded(res)) {
                        messenger.post("Session expired. Please sign in again.")
                    } else {
                        _error.value = res.message
                    }
                }
                ApiResult.Loading -> Unit
            }
            _isRefreshing.value = false
        }
    }

    fun openEditDialog() {
        val p = profile.value
        _editDialog.value = EditProfileDialogState(
            fullName = p?.fullName.orEmpty(),
            email = p?.email.orEmpty(),
            preferredCurrency = p?.preferredCurrency ?: "KZT",
            bio = p?.bio.orEmpty()
        )
    }

    fun dismissEditDialog() {
        _editDialog.value = null
    }

    fun onFullNameChange(v: String) = _editDialog.update { it?.copy(fullName = v.take(80), error = null) }
    fun onEmailChange(v: String) = _editDialog.update { it?.copy(email = v.take(120), error = null) }
    fun onCurrencyChange(v: String) = _editDialog.update {
        it?.copy(preferredCurrency = v.filter { c -> c.isLetter() }.uppercase().take(3), error = null)
    }
    fun onBioChange(v: String) = _editDialog.update { it?.copy(bio = v.take(240), error = null) }

    fun saveProfile() {
        val current = session.value ?: return
        val d = _editDialog.value ?: return
        if (d.isSaving) return

        val trimmedEmail = d.email.trim()
        if (trimmedEmail.isNotEmpty() && !EMAIL_REGEX.matches(trimmedEmail)) {
            _editDialog.update { it?.copy(error = "Enter a valid email address.") }
            return
        }
        val trimmedCurrency = d.preferredCurrency.trim().uppercase()
        if (trimmedCurrency.isNotEmpty() && trimmedCurrency.length != 3) {
            _editDialog.update { it?.copy(error = "Currency must be a 3-letter code (e.g. KZT, USD).") }
            return
        }

        _editDialog.update { it?.copy(isSaving = true, error = null) }
        viewModelScope.launch {
            val res = cloudRepository.updateProfile(
                userId = current.userId,
                fullName = d.fullName,
                email = trimmedEmail,
                preferredCurrency = trimmedCurrency,
                bio = d.bio
            )
            when (res) {
                is ApiResult.Success -> {
                    _editDialog.value = null
                    messenger.post("Profile updated")
                }
                is ApiResult.Error -> {
                    if (authRepository.handleUnauthorizedIfNeeded(res)) {
                        _editDialog.value = null
                        messenger.post("Session expired. Please sign in again.")
                    } else {
                        _editDialog.update { it?.copy(isSaving = false, error = res.message) }
                    }
                }
                ApiResult.Loading -> Unit
            }
        }
    }

    fun triggerBackgroundSync() {
        WorkScheduler.enqueueImmediateSync(appContext)
        messenger.post("Background sync scheduled")
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _error.value = null
            messenger.post("Signed out")
        }
    }

    private companion object {
        const val STALE_MS = 30_000L
        val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}

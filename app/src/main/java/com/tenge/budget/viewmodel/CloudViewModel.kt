package com.tenge.budget.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenge.budget.data.model.CloudAccount
import com.tenge.budget.data.model.CloudCategory
import com.tenge.budget.data.model.CloudSummary
import com.tenge.budget.data.model.CloudTransaction
import com.tenge.budget.data.remote.ApiResult
import com.tenge.budget.data.remote.CloudSession
import com.tenge.budget.data.remote.SyncMeta
import com.tenge.budget.data.repository.CloudAuthRepository
import com.tenge.budget.data.repository.CloudRepository
import com.tenge.budget.ui.SnackbarMessenger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Offline-first ViewModel for the "Cloud" tab.
 * Data lists and summary are observed directly from Room [Flow]s so previously retrieved
 * network data stays available offline, while sync/mutations talk to the REST API via
 * [CloudRepository] and update Room automatically.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CloudViewModel(
    private val authRepository: CloudAuthRepository,
    private val repository: CloudRepository,
    private val messenger: SnackbarMessenger
) : ViewModel() {

    val session: StateFlow<CloudSession?> =
        authRepository.session.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val accounts: StateFlow<List<CloudAccount>> = session
        .flatMapLatest { s ->
            if (s == null) flowOf(emptyList()) else repository.observeAccounts(s.userId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val transactions: StateFlow<List<CloudTransaction>> = session
        .flatMapLatest { s ->
            if (s == null) flowOf(emptyList()) else repository.observeTransactions(s.userId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val summary: StateFlow<CloudSummary?> = session
        .flatMapLatest { s ->
            if (s == null) flowOf(null) else repository.observeSummary(s.userId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val categories: StateFlow<List<CloudCategory>> = repository.observeCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val syncMeta: StateFlow<SyncMeta> = repository.observeSyncMeta()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncMeta())

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private var lastSyncedUserId: Long? = null
    private var lastAttemptAt: Long = 0L

    /** Refreshes when visiting the Cloud tab if not recently synced for this user. */
    fun loadIfNeeded(userId: Long) {
        val now = System.currentTimeMillis()
        if (lastSyncedUserId == userId && now - lastAttemptAt < STALE_MS) return
        lastSyncedUserId = userId
        refreshAll(userId)
    }

    fun refreshAll(explicitUserId: Long? = null) {
        val userId = explicitUserId ?: session.value?.userId ?: return
        if (_isRefreshing.value) return
        lastSyncedUserId = userId
        lastAttemptAt = System.currentTimeMillis()
        _isRefreshing.value = true
        _syncError.value = null
        viewModelScope.launch {
            when (val res = repository.syncAll(userId)) {
                is ApiResult.Success -> _syncError.value = null
                is ApiResult.Error -> handleError(res, showBanner = true)
                ApiResult.Loading -> Unit
            }
            _isRefreshing.value = false
        }
    }

    fun createAccount(name: String, balance: Double, currency: String) {
        val userId = session.value?.userId ?: return
        viewModelScope.launch {
            when (val result = repository.createAccount(userId, name, balance, currency)) {
                is ApiResult.Success -> messenger.post("\"$name\" created on the server")
                is ApiResult.Error -> handleError(result, showBanner = false)
                ApiResult.Loading -> Unit
            }
        }
    }

    fun deleteAccount(id: Long) {
        val userId = session.value?.userId ?: return
        viewModelScope.launch {
            when (val result = repository.deleteAccount(userId, id)) {
                is ApiResult.Success -> messenger.post("Account deleted")
                is ApiResult.Error -> handleError(result, showBanner = false)
                ApiResult.Loading -> Unit
            }
        }
    }

    fun createTransaction(
        accountId: Long,
        categoryId: Long?,
        amount: Double,
        type: String,
        targetAccountId: Long?,
        description: String?,
        date: String
    ) {
        val userId = session.value?.userId ?: return
        viewModelScope.launch {
            val result = repository.createTransaction(
                userId, accountId, categoryId, amount, type, targetAccountId, description, date, tagIds = null
            )
            when (result) {
                is ApiResult.Success -> messenger.post("Transaction added")
                is ApiResult.Error -> handleError(result, showBanner = false)
                ApiResult.Loading -> Unit
            }
        }
    }

    fun deleteTransaction(id: Long) {
        val userId = session.value?.userId ?: return
        viewModelScope.launch {
            when (val result = repository.deleteTransaction(userId, id)) {
                is ApiResult.Success -> messenger.post("Transaction deleted")
                is ApiResult.Error -> handleError(result, showBanner = false)
                ApiResult.Loading -> Unit
            }
        }
    }

    fun logout() {
        lastSyncedUserId = null
        lastAttemptAt = 0L
        _syncError.value = null
        viewModelScope.launch { authRepository.logout() }
    }

    private suspend fun handleError(err: ApiResult.Error, showBanner: Boolean) {
        if (authRepository.handleUnauthorizedIfNeeded(err)) {
            lastSyncedUserId = null
            lastAttemptAt = 0L
            _syncError.value = null
            messenger.post("Session expired. Please sign in again.")
        } else if (showBanner) {
            _syncError.value = err.message
        } else {
            messenger.post(err.message)
        }
    }

    private companion object {
        const val STALE_MS = 30_000L
    }
}

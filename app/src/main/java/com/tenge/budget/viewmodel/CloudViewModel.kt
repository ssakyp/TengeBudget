package com.tenge.budget.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tenge.budget.data.remote.ApiResult
import com.tenge.budget.data.remote.CloudSession
import com.tenge.budget.data.remote.dto.AccountDto
import com.tenge.budget.data.remote.dto.CategoryDto
import com.tenge.budget.data.remote.dto.SummaryDto
import com.tenge.budget.data.remote.dto.TransactionDto
import com.tenge.budget.data.repository.CloudAuthRepository
import com.tenge.budget.data.repository.CloudRepository
import com.tenge.budget.ui.SnackbarMessenger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

/**
 * Drives the "Cloud" tab: everything fetched from or written to the real Tenge Tracker
 * backend over Retrofit (Task 4), as opposed to the rest of the app, which is local-only
 * Room data (Task 3). Each list is its own [ApiResult] so one failing call (say, the token
 * expired) doesn't block the others from showing what they already have.
 */
class CloudViewModel(
    private val authRepository: CloudAuthRepository,
    private val repository: CloudRepository,
    private val messenger: SnackbarMessenger
) : ViewModel() {

    val session: StateFlow<CloudSession?> =
        authRepository.session.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _accounts = MutableStateFlow<ApiResult<List<AccountDto>>>(ApiResult.Loading)
    val accounts: StateFlow<ApiResult<List<AccountDto>>> = _accounts.asStateFlow()

    private val _transactions = MutableStateFlow<ApiResult<List<TransactionDto>>>(ApiResult.Loading)
    val transactions: StateFlow<ApiResult<List<TransactionDto>>> = _transactions.asStateFlow()

    private val _summary = MutableStateFlow<ApiResult<SummaryDto>>(ApiResult.Loading)
    val summary: StateFlow<ApiResult<SummaryDto>> = _summary.asStateFlow()

    private val _categories = MutableStateFlow<List<CategoryDto>>(emptyList())
    val categories: StateFlow<List<CategoryDto>> = _categories.asStateFlow()

    private var loadedForUser: Long? = null

    // Same range the web dashboard uses (see frontend/src/components/format.js
    // currentMonthRange()) - first day of this month through its last day - so the two
    // apps show the same numbers for the same account.
    private fun currentMonthRange(): Pair<String, String> {
        val ym = YearMonth.now()
        return ym.atDay(1).toString() to ym.atEndOfMonth().toString()
    }

    /** Called from the screen whenever the session becomes a logged-in one. Safe to call repeatedly. */
    fun loadIfNeeded(userId: Long) {
        if (loadedForUser == userId) return
        loadedForUser = userId
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            _accounts.value = ApiResult.Loading
            _transactions.value = ApiResult.Loading
            _summary.value = ApiResult.Loading
            _accounts.value = repository.getAccounts()
            _transactions.value = repository.getTransactions()
            refreshSummary()
            (repository.getCategories() as? ApiResult.Success)?.let { _categories.value = it.data }
        }
    }

    private suspend fun refreshSummary() {
        val (start, end) = currentMonthRange()
        _summary.value = repository.getSummary(start, end)
    }

    fun createAccount(name: String, balance: Double, currency: String) {
        viewModelScope.launch {
            when (val result = repository.createAccount(name, balance, currency)) {
                is ApiResult.Success -> {
                    messenger.post("\"$name\" created on the server")
                    _accounts.value = repository.getAccounts()
                }
                is ApiResult.Error -> messenger.post(result.message)
                ApiResult.Loading -> Unit
            }
        }
    }

    fun deleteAccount(id: Long) {
        viewModelScope.launch {
            when (val result = repository.deleteAccount(id)) {
                is ApiResult.Success -> {
                    messenger.post("Account deleted")
                    _accounts.value = repository.getAccounts()
                }
                is ApiResult.Error -> messenger.post(result.message)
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
        viewModelScope.launch {
            val result = repository.createTransaction(
                accountId, categoryId, amount, type, targetAccountId, description, date, tagIds = null
            )
            when (result) {
                is ApiResult.Success -> {
                    messenger.post("Transaction added")
                    _transactions.value = repository.getTransactions()
                    _accounts.value = repository.getAccounts()
                    refreshSummary()
                }
                is ApiResult.Error -> messenger.post(result.message)
                ApiResult.Loading -> Unit
            }
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            when (val result = repository.deleteTransaction(id)) {
                is ApiResult.Success -> {
                    messenger.post("Transaction deleted")
                    _transactions.value = repository.getTransactions()
                    _accounts.value = repository.getAccounts()
                    refreshSummary()
                }
                is ApiResult.Error -> messenger.post(result.message)
                ApiResult.Loading -> Unit
            }
        }
    }

    fun logout() {
        loadedForUser = null
        viewModelScope.launch { authRepository.logout() }
    }
}

package com.tenge.budget.data.repository

import com.tenge.budget.data.remote.ApiResult
import com.tenge.budget.data.remote.ApiService
import com.tenge.budget.data.remote.dto.AccountCreateRequest
import com.tenge.budget.data.remote.dto.AccountDto
import com.tenge.budget.data.remote.dto.BudgetDto
import com.tenge.budget.data.remote.dto.CategoryDto
import com.tenge.budget.data.remote.dto.SummaryDto
import com.tenge.budget.data.remote.dto.TransactionDto
import com.tenge.budget.data.remote.dto.TransactionRequest
import com.tenge.budget.data.remote.safeApiCall

/**
 * Everything the "Cloud" feature fetches or writes through [ApiService]. This is the one
 * place that knows about Retrofit; [com.tenge.budget.viewmodel.CloudViewModel] only sees
 * [ApiResult], never the HTTP layer underneath it.
 */
class CloudRepository(private val api: ApiService) {

    suspend fun getCategories(): ApiResult<List<CategoryDto>> = safeApiCall { api.getCategories() }

    suspend fun getAccounts(): ApiResult<List<AccountDto>> = safeApiCall { api.getAccounts() }

    suspend fun createAccount(name: String, balance: Double?, currency: String?): ApiResult<AccountDto> =
        safeApiCall { api.createAccount(AccountCreateRequest(name, balance, currency)) }

    suspend fun deleteAccount(id: Long): ApiResult<Unit> = safeApiCall { api.deleteAccount(id) }

    suspend fun getTransactions(): ApiResult<List<TransactionDto>> = safeApiCall { api.getTransactions() }

    suspend fun createTransaction(
        accountId: Long,
        categoryId: Long?,
        amount: Double,
        type: String,
        targetAccountId: Long?,
        description: String?,
        date: String,
        tagIds: List<Long>?
    ): ApiResult<TransactionDto> = safeApiCall {
        api.createTransaction(
            TransactionRequest(accountId, categoryId, amount, type, targetAccountId, description, date, tagIds)
        )
    }

    suspend fun deleteTransaction(id: Long): ApiResult<Unit> = safeApiCall { api.deleteTransaction(id) }

    suspend fun getBudgets(): ApiResult<List<BudgetDto>> = safeApiCall { api.getBudgets() }

    /** [startDate]/[endDate] are "YYYY-MM-DD"; the server requires both (inclusive range). */
    suspend fun getSummary(startDate: String, endDate: String): ApiResult<SummaryDto> =
        safeApiCall { api.getSummary(startDate, endDate) }
}

package com.tenge.budget.data.repository

import androidx.room.withTransaction
import com.tenge.budget.data.local.AppDatabase
import com.tenge.budget.data.local.CloudCacheDao
import com.tenge.budget.data.model.CloudAccount
import com.tenge.budget.data.model.CloudCategory
import com.tenge.budget.data.model.CloudSummary
import com.tenge.budget.data.model.CloudTransaction
import com.tenge.budget.data.model.UserProfile
import com.tenge.budget.data.model.toCacheEntity
import com.tenge.budget.data.model.toDomain
import com.tenge.budget.data.remote.ApiResult
import com.tenge.budget.data.remote.ApiService
import com.tenge.budget.data.remote.SyncMeta
import com.tenge.budget.data.remote.TokenStore
import com.tenge.budget.data.remote.dto.AccountCreateRequest
import com.tenge.budget.data.remote.dto.TransactionRequest
import com.tenge.budget.data.remote.dto.UserProfileUpdateRequest
import com.tenge.budget.data.remote.safeApiCall
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.YearMonth

data class SyncReport(
    val accountsCount: Int,
    val transactionsCount: Int,
    val syncedAt: Long
)

/**
 * Offline-first repository for the server-backed Cloud feature.
 * Reads are exposed as Room-backed [Flow]s of domain models, while network calls via [ApiService]
 * update the Room cache atomically so previously fetched data remains available offline.
 */
class CloudRepository(
    private val api: ApiService,
    private val cacheDao: CloudCacheDao,
    private val db: AppDatabase,
    private val tokenStore: TokenStore
) {
    private val syncMutex = Mutex()

    fun observeProfile(userId: Long): Flow<UserProfile?> =
        cacheDao.observeUserProfile(userId).map { it?.toDomain() }

    fun observeAccounts(userId: Long): Flow<List<CloudAccount>> =
        cacheDao.observeAccounts(userId).map { list -> list.map { it.toDomain() } }

    fun observeTransactions(userId: Long): Flow<List<CloudTransaction>> =
        cacheDao.observeTransactions(userId).map { list -> list.map { it.toDomain() } }

    fun observeSummary(userId: Long): Flow<CloudSummary?> =
        cacheDao.observeSummary(userId).map { it?.toDomain() }

    fun observeCategories(): Flow<List<CloudCategory>> =
        cacheDao.observeCategories().map { list -> list.map { it.toDomain() } }

    fun observeSyncMeta(): Flow<SyncMeta> = tokenStore.syncMeta

    private fun currentMonthRange(): Triple<String, String, String> {
        val ym = YearMonth.now()
        return Triple(ym.atDay(1).toString(), ym.atEndOfMonth().toString(), ym.toString())
    }

    /** Synchronizes profile, accounts, transactions, monthly summary, and shared categories into Room. */
    suspend fun syncAll(userId: Long): ApiResult<SyncReport> = syncMutex.withLock {
        val (startDate, endDate, monthKey) = currentMonthRange()

        val profileRes = safeApiCall { api.getCurrentUser() }
        if (profileRes is ApiResult.Error) {
            tokenStore.recordSyncStatus("Sync failed: ${profileRes.message}")
            return@withLock profileRes
        }

        val accountsRes = safeApiCall { api.getAccounts() }
        if (accountsRes is ApiResult.Error) {
            tokenStore.recordSyncStatus("Sync failed: ${accountsRes.message}")
            return@withLock accountsRes
        }

        val txRes = safeApiCall { api.getTransactions(size = 100) }
        if (txRes is ApiResult.Error) {
            tokenStore.recordSyncStatus("Sync failed: ${txRes.message}")
            return@withLock txRes
        }

        val summaryRes = safeApiCall { api.getSummary(startDate, endDate) }
        if (summaryRes is ApiResult.Error) {
            tokenStore.recordSyncStatus("Sync failed: ${summaryRes.message}")
            return@withLock summaryRes
        }

        val categoriesRes = safeApiCall { api.getCategories() }

        val now = System.currentTimeMillis()
        val userDto = (profileRes as ApiResult.Success).data
        val accountDtos = (accountsRes as ApiResult.Success).data
        val txDtos = (txRes as ApiResult.Success).data.content
        val summaryDto = (summaryRes as ApiResult.Success).data

        db.withTransaction {
            cacheDao.upsertUserProfile(userDto.toCacheEntity(now))
            cacheDao.replaceAccountsForUser(userId, accountDtos.map { it.toCacheEntity(userId, now) })
            cacheDao.replaceTransactionsForUser(userId, txDtos.map { it.toCacheEntity(userId, now) })
            cacheDao.upsertSummary(summaryDto.toCacheEntity(userId, monthKey, now))
            if (categoriesRes is ApiResult.Success) {
                cacheDao.replaceCategories(categoriesRes.data.map { it.toCacheEntity() })
            }
        }

        tokenStore.recordSync(now, "Synced")
        ApiResult.Success(SyncReport(accountDtos.size, txDtos.size, now))
    }

    /** Public sync for Guest sessions: caches shared server categories in Room. */
    suspend fun syncPublicCategories(): ApiResult<Int> {
        val result = safeApiCall { api.getCategories() }
        if (result is ApiResult.Success) {
            cacheDao.replaceCategories(result.data.map { it.toCacheEntity() })
            return ApiResult.Success(result.data.size)
        }
        return result as ApiResult.Error
    }

    suspend fun refreshProfile(userId: Long): ApiResult<UserProfile> {
        val res = safeApiCall { api.getCurrentUser() }
        return when (res) {
            is ApiResult.Success -> {
                val entity = res.data.toCacheEntity(System.currentTimeMillis())
                cacheDao.upsertUserProfile(entity)
                ApiResult.Success(entity.toDomain())
            }
            is ApiResult.Error -> res
            ApiResult.Loading -> ApiResult.Loading
        }
    }

    suspend fun updateProfile(
        userId: Long,
        fullName: String?,
        email: String?,
        preferredCurrency: String?,
        bio: String?
    ): ApiResult<UserProfile> {
        val res = safeApiCall {
            api.updateProfile(
                UserProfileUpdateRequest(
                    fullName = fullName?.trim()?.ifBlank { null },
                    email = email?.trim()?.ifBlank { null },
                    preferredCurrency = preferredCurrency?.trim()?.uppercase()?.ifBlank { null },
                    bio = bio?.trim()?.ifBlank { null }
                )
            )
        }
        return when (res) {
            is ApiResult.Success -> {
                val entity = res.data.toCacheEntity(System.currentTimeMillis())
                cacheDao.upsertUserProfile(entity)
                ApiResult.Success(entity.toDomain())
            }
            is ApiResult.Error -> res
            ApiResult.Loading -> ApiResult.Loading
        }
    }

    suspend fun createAccount(userId: Long, name: String, balance: Double?, currency: String?): ApiResult<CloudAccount> {
        val res = safeApiCall { api.createAccount(AccountCreateRequest(name, balance, currency)) }
        if (res is ApiResult.Success) {
            refreshAccountsAndSummary(userId)
            return ApiResult.Success(res.data.toCacheEntity(userId, System.currentTimeMillis()).toDomain())
        }
        return res as ApiResult.Error
    }

    suspend fun deleteAccount(userId: Long, id: Long): ApiResult<Unit> {
        val res = safeApiCall { api.deleteAccount(id) }
        if (res is ApiResult.Success) {
            refreshAccountsAndSummary(userId)
        }
        return res
    }

    suspend fun createTransaction(
        userId: Long,
        accountId: Long,
        categoryId: Long?,
        amount: Double,
        type: String,
        targetAccountId: Long?,
        description: String?,
        date: String,
        tagIds: List<Long>?
    ): ApiResult<CloudTransaction> {
        val res = safeApiCall {
            api.createTransaction(
                TransactionRequest(accountId, categoryId, amount, type, targetAccountId, description, date, tagIds)
            )
        }
        if (res is ApiResult.Success) {
            refreshAfterTransactionChange(userId)
            return ApiResult.Success(res.data.toCacheEntity(userId, System.currentTimeMillis()).toDomain())
        }
        return res as ApiResult.Error
    }

    suspend fun deleteTransaction(userId: Long, id: Long): ApiResult<Unit> {
        val res = safeApiCall { api.deleteTransaction(id) }
        if (res is ApiResult.Success) {
            refreshAfterTransactionChange(userId)
        }
        return res
    }

    private suspend fun refreshAccountsAndSummary(userId: Long) {
        val (startDate, endDate, monthKey) = currentMonthRange()
        val accountsRes = safeApiCall { api.getAccounts() }
        val summaryRes = safeApiCall { api.getSummary(startDate, endDate) }
        val profileRes = safeApiCall { api.getCurrentUser() }
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (accountsRes is ApiResult.Success) {
                cacheDao.replaceAccountsForUser(userId, accountsRes.data.map { it.toCacheEntity(userId, now) })
            }
            if (summaryRes is ApiResult.Success) {
                cacheDao.upsertSummary(summaryRes.data.toCacheEntity(userId, monthKey, now))
            }
            if (profileRes is ApiResult.Success) {
                cacheDao.upsertUserProfile(profileRes.data.toCacheEntity(now))
            }
        }
    }

    private suspend fun refreshAfterTransactionChange(userId: Long) {
        val (startDate, endDate, monthKey) = currentMonthRange()
        val txRes = safeApiCall { api.getTransactions(size = 100) }
        val accountsRes = safeApiCall { api.getAccounts() }
        val summaryRes = safeApiCall { api.getSummary(startDate, endDate) }
        val profileRes = safeApiCall { api.getCurrentUser() }
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (txRes is ApiResult.Success) {
                cacheDao.replaceTransactionsForUser(userId, txRes.data.content.map { it.toCacheEntity(userId, now) })
            }
            if (accountsRes is ApiResult.Success) {
                cacheDao.replaceAccountsForUser(userId, accountsRes.data.map { it.toCacheEntity(userId, now) })
            }
            if (summaryRes is ApiResult.Success) {
                cacheDao.upsertSummary(summaryRes.data.toCacheEntity(userId, monthKey, now))
            }
            if (profileRes is ApiResult.Success) {
                cacheDao.upsertUserProfile(profileRes.data.toCacheEntity(now))
            }
        }
    }
}

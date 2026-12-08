package com.tenge.budget.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/** DAO for the offline Room cache of server-backed user, account, transaction, category, and summary data. */
@Dao
interface CloudCacheDao {

    @Query("SELECT * FROM cached_user_profile WHERE userId = :userId LIMIT 1")
    fun observeUserProfile(userId: Long): Flow<CachedUserProfileEntity?>

    @Query("SELECT * FROM cached_cloud_accounts WHERE userId = :userId ORDER BY name ASC")
    fun observeAccounts(userId: Long): Flow<List<CachedCloudAccountEntity>>

    @Query("SELECT * FROM cached_cloud_transactions WHERE userId = :userId ORDER BY date DESC, id DESC")
    fun observeTransactions(userId: Long): Flow<List<CachedCloudTransactionEntity>>

    @Query("SELECT * FROM cached_cloud_summary WHERE userId = :userId LIMIT 1")
    fun observeSummary(userId: Long): Flow<CachedCloudSummaryEntity?>

    @Query("SELECT * FROM cached_cloud_categories ORDER BY type ASC, name ASC")
    fun observeCategories(): Flow<List<CachedCloudCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: CachedUserProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccounts(accounts: List<CachedCloudAccountEntity>)

    @Query("DELETE FROM cached_cloud_accounts WHERE userId = :userId")
    suspend fun deleteAccountsForUser(userId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(transactions: List<CachedCloudTransactionEntity>)

    @Query("DELETE FROM cached_cloud_transactions WHERE userId = :userId")
    suspend fun deleteTransactionsForUser(userId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSummary(summary: CachedCloudSummaryEntity)

    @Query("DELETE FROM cached_cloud_summary WHERE userId = :userId")
    suspend fun deleteSummaryForUser(userId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategories(categories: List<CachedCloudCategoryEntity>)

    @Query("DELETE FROM cached_cloud_categories")
    suspend fun clearCategories()

    @Query("DELETE FROM cached_user_profile WHERE userId = :userId")
    suspend fun deleteUserProfile(userId: Long)

    @Transaction
    suspend fun replaceAccountsForUser(userId: Long, accounts: List<CachedCloudAccountEntity>) {
        deleteAccountsForUser(userId)
        if (accounts.isNotEmpty()) upsertAccounts(accounts)
    }

    @Transaction
    suspend fun replaceTransactionsForUser(userId: Long, transactions: List<CachedCloudTransactionEntity>) {
        deleteTransactionsForUser(userId)
        if (transactions.isNotEmpty()) upsertTransactions(transactions)
    }

    @Transaction
    suspend fun replaceCategories(categories: List<CachedCloudCategoryEntity>) {
        clearCategories()
        if (categories.isNotEmpty()) upsertCategories(categories)
    }

    @Transaction
    suspend fun clearAllForUser(userId: Long) {
        deleteTransactionsForUser(userId)
        deleteAccountsForUser(userId)
        deleteSummaryForUser(userId)
        deleteUserProfile(userId)
    }
}

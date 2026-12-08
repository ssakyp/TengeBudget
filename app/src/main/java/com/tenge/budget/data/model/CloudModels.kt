package com.tenge.budget.data.model

import com.tenge.budget.data.local.CachedCloudAccountEntity
import com.tenge.budget.data.local.CachedCloudCategoryEntity
import com.tenge.budget.data.local.CachedCloudSummaryEntity
import com.tenge.budget.data.local.CachedCloudTransactionEntity
import com.tenge.budget.data.local.CachedUserProfileEntity
import com.tenge.budget.data.remote.dto.AccountDto
import com.tenge.budget.data.remote.dto.CategoryDto
import com.tenge.budget.data.remote.dto.SummaryDto
import com.tenge.budget.data.remote.dto.TransactionDto
import com.tenge.budget.data.remote.dto.UserDto

/** Domain model for the authenticated user's remote profile (separated from DTO & Room entity). */
data class UserProfile(
    val userId: Long,
    val username: String,
    val createdAt: String?,
    val fullName: String?,
    val email: String?,
    val preferredCurrency: String?,
    val bio: String?,
    val accountsCount: Long,
    val transactionsCount: Long,
    val syncedAt: Long
)

/** Domain model for a server-backed account cached locally. */
data class CloudAccount(
    val id: Long,
    val userId: Long,
    val name: String,
    val balance: Double,
    val currency: String,
    val syncedAt: Long
)

/** Domain model for a shared server category cached locally. */
data class CloudCategory(
    val id: Long,
    val name: String,
    val type: String
)

/** Domain model for a server-backed transaction cached locally. */
data class CloudTransaction(
    val id: Long,
    val userId: Long,
    val accountId: Long,
    val categoryId: Long?,
    val amount: Double,
    val type: String,
    val targetAccountId: Long?,
    val description: String?,
    val date: String,
    val syncedAt: Long
)

/** Domain model for the monthly server summary cached locally. */
data class CloudSummary(
    val userId: Long,
    val monthKey: String,
    val totalIncome: Double,
    val totalExpenses: Double,
    val netBalance: Double,
    val totalAssets: Double,
    val syncedAt: Long
)

// ---- DTO -> Room Entity mappers ----

fun UserDto.toCacheEntity(syncedAt: Long): CachedUserProfileEntity = CachedUserProfileEntity(
    userId = id,
    username = username,
    createdAt = createdAt,
    fullName = profile?.fullName,
    email = profile?.email,
    preferredCurrency = profile?.preferredCurrency,
    bio = profile?.bio,
    accountsCount = accountsCount,
    transactionsCount = transactionsCount,
    syncedAt = syncedAt
)

fun AccountDto.toCacheEntity(ownerUserId: Long, syncedAt: Long): CachedCloudAccountEntity = CachedCloudAccountEntity(
    id = id,
    userId = userId ?: ownerUserId,
    name = name,
    balance = balance,
    currency = currency,
    syncedAt = syncedAt
)

fun CategoryDto.toCacheEntity(): CachedCloudCategoryEntity = CachedCloudCategoryEntity(
    id = id,
    name = name,
    type = type
)

fun TransactionDto.toCacheEntity(ownerUserId: Long, syncedAt: Long): CachedCloudTransactionEntity =
    CachedCloudTransactionEntity(
        id = id,
        userId = ownerUserId,
        accountId = accountId,
        categoryId = categoryId,
        amount = amount,
        type = type,
        targetAccountId = targetAccountId,
        description = description,
        date = date,
        syncedAt = syncedAt
    )

fun SummaryDto.toCacheEntity(userId: Long, monthKey: String, syncedAt: Long): CachedCloudSummaryEntity =
    CachedCloudSummaryEntity(
        userId = userId,
        monthKey = monthKey,
        totalIncome = totalIncome,
        totalExpenses = totalExpenses,
        netBalance = netBalance,
        totalAssets = totalAssets,
        syncedAt = syncedAt
    )

// ---- Room Entity -> Domain Model mappers ----

fun CachedUserProfileEntity.toDomain(): UserProfile = UserProfile(
    userId = userId,
    username = username,
    createdAt = createdAt,
    fullName = fullName,
    email = email,
    preferredCurrency = preferredCurrency,
    bio = bio,
    accountsCount = accountsCount,
    transactionsCount = transactionsCount,
    syncedAt = syncedAt
)

fun CachedCloudAccountEntity.toDomain(): CloudAccount = CloudAccount(
    id = id,
    userId = userId,
    name = name,
    balance = balance,
    currency = currency,
    syncedAt = syncedAt
)

fun CachedCloudCategoryEntity.toDomain(): CloudCategory = CloudCategory(
    id = id,
    name = name,
    type = type
)

fun CachedCloudTransactionEntity.toDomain(): CloudTransaction = CloudTransaction(
    id = id,
    userId = userId,
    accountId = accountId,
    categoryId = categoryId,
    amount = amount,
    type = type,
    targetAccountId = targetAccountId,
    description = description,
    date = date,
    syncedAt = syncedAt
)

fun CachedCloudSummaryEntity.toDomain(): CloudSummary = CloudSummary(
    userId = userId,
    monthKey = monthKey,
    totalIncome = totalIncome,
    totalExpenses = totalExpenses,
    netBalance = netBalance,
    totalAssets = totalAssets,
    syncedAt = syncedAt
)

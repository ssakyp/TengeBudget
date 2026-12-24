package com.tenge.budget.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Locally cached copy of the authenticated user's server profile (`GET /api/users/me`). */
@Entity(tableName = "cached_user_profile")
data class CachedUserProfileEntity(
    @PrimaryKey val userId: Long,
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

/** Locally cached copy of a server-side account (`GET /api/accounts`). */
@Entity(
    tableName = "cached_cloud_accounts",
    indices = [Index(value = ["userId"])]
)
data class CachedCloudAccountEntity(
    @PrimaryKey val id: Long,
    val userId: Long,
    val name: String,
    val balance: Double,
    val currency: String,
    val syncedAt: Long
)

/** Locally cached copy of shared server categories (`GET /api/categories`). */
@Entity(tableName = "cached_cloud_categories")
data class CachedCloudCategoryEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val type: String
)

/** Locally cached copy of a server-side transaction (`GET /api/transactions`). */
@Entity(
    tableName = "cached_cloud_transactions",
    indices = [Index(value = ["userId"]), Index(value = ["accountId"]), Index(value = ["categoryId"])]
)
data class CachedCloudTransactionEntity(
    @PrimaryKey val id: Long,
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

/** Locally cached copy of the user's current-month server summary (`GET /api/summary`). */
@Entity(tableName = "cached_cloud_summary")
data class CachedCloudSummaryEntity(
    @PrimaryKey val userId: Long,
    val monthKey: String,
    val totalIncome: Double,
    val totalExpenses: Double,
    val netBalance: Double,
    val totalAssets: Double,
    val syncedAt: Long
)

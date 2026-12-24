package com.tenge.budget.data.remote.dto

import com.squareup.moshi.JsonClass

/** GET /api/categories - shared across all users, so it needs no token. */
@JsonClass(generateAdapter = true)
data class CategoryDto(
    val id: Long,
    val name: String,
    /** "INCOME" or "EXPENSE". */
    val type: String
)

/** GET /api/tags - shared across all users, so it needs no token. */
@JsonClass(generateAdapter = true)
data class TagDto(
    val id: Long,
    val name: String,
    val color: String = "#64748b"
)

/** The server owns [id] and [userId]; the client only ever sends [name]/[balance]/[currency]. */
@JsonClass(generateAdapter = true)
data class AccountDto(
    val id: Long = 0,
    val name: String,
    val balance: Double = 0.0,
    val currency: String = "KZT",
    val userId: Long? = null
)

/** Body for POST /api/accounts. */
@JsonClass(generateAdapter = true)
data class AccountCreateRequest(
    val name: String,
    val balance: Double? = null,
    val currency: String? = null
)

@JsonClass(generateAdapter = true)
data class TransactionDto(
    val id: Long = 0,
    val accountId: Long,
    val categoryId: Long? = null,
    val amount: Double,
    /** "INCOME", "EXPENSE" or "TRANSFER". */
    val type: String,
    val targetAccountId: Long? = null,
    val description: String? = null,
    /** ISO-8601 "YYYY-MM-DD". */
    val date: String,
    val tags: List<TagDto> = emptyList()
)

/** Body for POST/PUT /api/transactions. */
@JsonClass(generateAdapter = true)
data class TransactionRequest(
    val accountId: Long,
    val categoryId: Long?,
    val amount: Double,
    val type: String,
    val targetAccountId: Long?,
    val description: String?,
    val date: String,
    val tagIds: List<Long>? = null
)

@JsonClass(generateAdapter = true)
data class BudgetDto(
    val id: Long = 0,
    val userId: Long? = null,
    val categoryId: Long,
    val limitAmount: Double,
    val month: Int,
    val year: Int
)

@JsonClass(generateAdapter = true)
data class BudgetCreateRequest(
    val categoryId: Long,
    val limitAmount: Double,
    val month: Int,
    val year: Int
)

@JsonClass(generateAdapter = true)
data class BudgetStatusDto(
    val budgetId: Long,
    val categoryId: Long,
    val limitAmount: Double,
    val spentAmount: Double,
    val remainingAmount: Double,
    val isExceeded: Boolean
)

@JsonClass(generateAdapter = true)
data class SummaryDto(
    val totalIncome: Double,
    val totalExpenses: Double,
    val netBalance: Double,
    val totalAssets: Double
)

@JsonClass(generateAdapter = true)
data class PagedResponseDto<T>(
    val content: List<T> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val first: Boolean = true,
    val last: Boolean = true
)

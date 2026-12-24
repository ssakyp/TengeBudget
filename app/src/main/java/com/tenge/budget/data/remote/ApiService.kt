package com.tenge.budget.data.remote

import com.tenge.budget.data.remote.dto.AccountCreateRequest
import com.tenge.budget.data.remote.dto.AccountDto
import com.tenge.budget.data.remote.dto.AuthResponseDto
import com.tenge.budget.data.remote.dto.BudgetCreateRequest
import com.tenge.budget.data.remote.dto.BudgetDto
import com.tenge.budget.data.remote.dto.BudgetStatusDto
import com.tenge.budget.data.remote.dto.CategoryDto
import com.tenge.budget.data.remote.dto.LoginRequest
import com.tenge.budget.data.remote.dto.PagedResponseDto
import com.tenge.budget.data.remote.dto.SignupRequest
import com.tenge.budget.data.remote.dto.SummaryDto
import com.tenge.budget.data.remote.dto.TagDto
import com.tenge.budget.data.remote.dto.TransactionDto
import com.tenge.budget.data.remote.dto.TransactionRequest
import com.tenge.budget.data.remote.dto.UserDto
import com.tenge.budget.data.remote.dto.UserProfileUpdateRequest
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Retrofit description of the Tenge Tracker REST API (the same backend the web app uses -
 * see /docs/API.md there). Every 🔒 call relies on [AuthInterceptor] to attach the bearer
 * token; it is never passed in by hand here, which is what keeps this interface matching
 * the server's contract one-to-one instead of a client-specific dialect.
 */
interface ApiService {

    // ---- Auth (public) ----------------------------------------------------
    @POST("api/auth/signup")
    suspend fun signup(@Body body: SignupRequest): AuthResponseDto

    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponseDto

    @GET("api/users/me")
    suspend fun getCurrentUser(): UserDto

    @PUT("api/users/me/profile")
    suspend fun updateProfile(@Body body: UserProfileUpdateRequest): UserDto

    // ---- Categories & tags (public reads, shared across users) ------------
    @GET("api/categories")
    suspend fun getCategories(): List<CategoryDto>

    @GET("api/tags")
    suspend fun getTags(): List<TagDto>

    // ---- Accounts (needs auth) ---------------------------------------------
    @GET("api/accounts")
    suspend fun getAccounts(): List<AccountDto>

    @POST("api/accounts")
    suspend fun createAccount(@Body body: AccountCreateRequest): AccountDto

    @DELETE("api/accounts/{id}")
    suspend fun deleteAccount(@Path("id") id: Long)

    // ---- Transactions (needs auth) -----------------------------------------
    @GET("api/transactions")
    suspend fun getTransactions(
        @Query("startDate") startDate: String? = null,
        @Query("endDate") endDate: String? = null,
        @Query("type") type: String? = null,
        @Query("size") size: Int = 100
    ): PagedResponseDto<TransactionDto>

    @POST("api/transactions")
    suspend fun createTransaction(@Body body: TransactionRequest): TransactionDto

    @DELETE("api/transactions/{id}")
    suspend fun deleteTransaction(@Path("id") id: Long)

    // ---- Budgets (needs auth) ------------------------------------------------
    @GET("api/budgets")
    suspend fun getBudgets(
        @Query("month") month: Int? = null,
        @Query("year") year: Int? = null
    ): List<BudgetDto>

    @POST("api/budgets")
    suspend fun createBudget(@Body body: BudgetCreateRequest): BudgetDto

    @GET("api/budgets/{id}/status")
    suspend fun getBudgetStatus(@Path("id") id: Long): BudgetStatusDto

    @DELETE("api/budgets/{id}")
    suspend fun deleteBudget(@Path("id") id: Long)

    // ---- Summary (needs auth) --------------------------------------------
    // The server requires both dates here (unlike the filters on /api/transactions,
    // which are optional) - see SummaryController#getSummary.
    @GET("api/summary")
    suspend fun getSummary(
        @Query("startDate") startDate: String,
        @Query("endDate") endDate: String
    ): SummaryDto
}

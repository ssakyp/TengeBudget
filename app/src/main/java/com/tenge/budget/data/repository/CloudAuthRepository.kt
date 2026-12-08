package com.tenge.budget.data.repository

import com.tenge.budget.data.local.CloudCacheDao
import com.tenge.budget.data.model.toCacheEntity
import com.tenge.budget.data.remote.ApiResult
import com.tenge.budget.data.remote.ApiService
import com.tenge.budget.data.remote.CloudSession
import com.tenge.budget.data.remote.TokenStore
import com.tenge.budget.data.remote.dto.AuthResponseDto
import com.tenge.budget.data.remote.dto.LoginRequest
import com.tenge.budget.data.remote.dto.SignupRequest
import com.tenge.budget.data.remote.safeApiCall
import kotlinx.coroutines.flow.Flow

/**
 * Signs in/up against the real backend and keeps the resulting session in [TokenStore]
 * and cached profile in Room. [session] survives process death.
 */
class CloudAuthRepository(
    private val api: ApiService,
    private val tokenStore: TokenStore,
    private val cacheDao: CloudCacheDao
) {
    val session: Flow<CloudSession?> = tokenStore.session

    suspend fun currentSession(): CloudSession? = tokenStore.currentSession()

    suspend fun login(username: String, password: String): ApiResult<AuthResponseDto> =
        safeApiCall { api.login(LoginRequest(username, password)) }.also { persistIfSuccess(it) }

    suspend fun signup(username: String, password: String, fullName: String?, email: String?): ApiResult<AuthResponseDto> =
        safeApiCall { api.signup(SignupRequest(username, password, fullName?.ifBlank { null }, email?.ifBlank { null })) }
            .also { persistIfSuccess(it) }

    suspend fun logout() {
        val userId = tokenStore.currentSession()?.userId
        tokenStore.clear()
        if (userId != null) {
            cacheDao.clearAllForUser(userId)
        }
    }

    /** Clears an expired/revoked session on HTTP 401 so restricted UI immediately locks down. */
    suspend fun handleUnauthorizedIfNeeded(result: ApiResult<*>): Boolean {
        if (result is ApiResult.Error && result.isUnauthorized) {
            logout()
            return true
        }
        return false
    }

    private suspend fun persistIfSuccess(result: ApiResult<AuthResponseDto>) {
        if (result is ApiResult.Success) {
            val now = System.currentTimeMillis()
            tokenStore.save(result.data.accessToken, result.data.user.id, result.data.user.username)
            cacheDao.upsertUserProfile(result.data.user.toCacheEntity(now))
        }
    }
}

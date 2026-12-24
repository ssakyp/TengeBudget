package com.tenge.budget.data.repository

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
 * Signs in/up against the real backend and keeps the resulting session in [TokenStore].
 * [session] is what the rest of the app (nav host, cloud screens) observes to know whether
 * someone is logged in - it survives process death, unlike [ApiResult] which is per-call.
 */
class CloudAuthRepository(
    private val api: ApiService,
    private val tokenStore: TokenStore
) {
    val session: Flow<CloudSession?> = tokenStore.session

    suspend fun login(username: String, password: String): ApiResult<AuthResponseDto> =
        safeApiCall { api.login(LoginRequest(username, password)) }.also { persistIfSuccess(it) }

    suspend fun signup(username: String, password: String, fullName: String?, email: String?): ApiResult<AuthResponseDto> =
        safeApiCall { api.signup(SignupRequest(username, password, fullName?.ifBlank { null }, email?.ifBlank { null })) }
            .also { persistIfSuccess(it) }

    suspend fun logout() = tokenStore.clear()

    private suspend fun persistIfSuccess(result: ApiResult<AuthResponseDto>) {
        if (result is ApiResult.Success) {
            tokenStore.save(result.data.accessToken, result.data.user.id, result.data.user.username)
        }
    }
}

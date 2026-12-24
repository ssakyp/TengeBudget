package com.tenge.budget.data.remote.dto

import com.squareup.moshi.JsonClass

/** POST /api/auth/signup */
@JsonClass(generateAdapter = true)
data class SignupRequest(
    val username: String,
    val password: String,
    val fullName: String? = null,
    val email: String? = null
)

/** POST /api/auth/login */
@JsonClass(generateAdapter = true)
data class LoginRequest(
    val username: String,
    val password: String
)

/** Returned by signup, login, username change and password change. */
@JsonClass(generateAdapter = true)
data class AuthResponseDto(
    val accessToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long = 0,
    val user: UserDto
)

@JsonClass(generateAdapter = true)
data class UserDto(
    val id: Long,
    val username: String,
    val createdAt: String? = null,
    val profile: UserProfileDto? = null,
    val accountsCount: Long = 0,
    val transactionsCount: Long = 0
)

@JsonClass(generateAdapter = true)
data class UserProfileDto(
    val fullName: String? = null,
    val email: String? = null,
    val preferredCurrency: String? = null,
    val bio: String? = null
)

/** PUT /api/users/me/profile */
@JsonClass(generateAdapter = true)
data class UserProfileUpdateRequest(
    val fullName: String?,
    val email: String?,
    val preferredCurrency: String?,
    val bio: String?
)

/** Shape returned by GlobalExceptionHandler, e.g. {"timestamp":..,"status":401,"error":"..."}
 *  or, for bean-validation failures, {"timestamp":..,"status":400,"errors":{"field":"message"}}. */
@JsonClass(generateAdapter = true)
data class ApiErrorBody(
    val timestamp: String? = null,
    val status: Int? = null,
    val error: String? = null,
    val errors: Map<String, String>? = null
) {
    /** One readable line regardless of which shape the server sent. */
    fun readableMessage(): String =
        error ?: errors?.values?.joinToString("; ") ?: "Request failed"
}

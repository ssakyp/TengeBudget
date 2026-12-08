package com.tenge.budget.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.tenge.budget.data.remote.dto.ApiErrorBody
import retrofit2.HttpException
import java.io.IOException

private val errorAdapter by lazy {
    Moshi.Builder().add(KotlinJsonAdapterFactory()).build().adapter(ApiErrorBody::class.java)
}

/**
 * Runs one suspending Retrofit call and turns every outcome - success, a server-sent error
 * body, or a network failure - into [ApiResult], so ViewModels never touch Retrofit's own
 * exception types. Used by every method on [com.tenge.budget.data.repository.CloudRepository].
 */
suspend fun <T : Any> safeApiCall(block: suspend () -> T): ApiResult<T> {
    return try {
        ApiResult.Success(block())
    } catch (e: HttpException) {
        val body = e.response()?.errorBody()?.string()
        val message = body?.let { raw -> runCatching { errorAdapter.fromJson(raw)?.readableMessage() }.getOrNull() }
            ?: "Server error (${e.code()})"
        ApiResult.Error(message, code = e.code())
    } catch (e: IOException) {
        ApiResult.Error("Can't reach the server. Check that the backend is running and reachable.")
    } catch (e: Exception) {
        ApiResult.Error(e.message ?: "Unexpected error")
    }
}

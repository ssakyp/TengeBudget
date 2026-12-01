package com.tenge.budget.data.remote

/** The three states any screen backed by a network call can be in. */
sealed interface ApiResult<out T> {
    data object Loading : ApiResult<Nothing>
    data class Success<out T>(val data: T) : ApiResult<T>
    data class Error(val message: String) : ApiResult<Nothing>
}

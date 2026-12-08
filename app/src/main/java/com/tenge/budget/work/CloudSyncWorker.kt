package com.tenge.budget.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tenge.budget.TengeApp
import com.tenge.budget.data.remote.ApiResult

/**
 * Background WorkManager task that synchronizes cloud user data (when authenticated)
 * or shared server categories (when in Guest mode) into the Room cache, handling
 * exponential retry on transient network failures and session cleanup on HTTP 401.
 */
class CloudSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as TengeApp).container
        val session = container.cloudAuthRepository.currentSession()

        if (session == null) {
            return when (container.cloudRepository.syncPublicCategories()) {
                is ApiResult.Success -> Result.success()
                is ApiResult.Error -> if (runAttemptCount < 2) Result.retry() else Result.failure()
                ApiResult.Loading -> Result.retry()
            }
        }

        return when (val result = container.cloudRepository.syncAll(session.userId)) {
            is ApiResult.Success -> {
                container.notificationHelper.notifySyncCompleted(
                    accountsCount = result.data.accountsCount,
                    transactionsCount = result.data.transactionsCount
                )
                Result.success()
            }
            is ApiResult.Error -> {
                if (result.isUnauthorized) {
                    container.cloudAuthRepository.logout()
                    container.notificationHelper.notifySessionExpired()
                    Result.failure()
                } else if (runAttemptCount < 3) {
                    Result.retry()
                } else {
                    Result.failure()
                }
            }
            ApiResult.Loading -> Result.retry()
        }
    }
}

package com.tenge.budget.di

import android.content.Context
import com.tenge.budget.data.local.AppDatabase
import com.tenge.budget.data.remote.RetrofitProvider
import com.tenge.budget.data.remote.TokenStore
import com.tenge.budget.data.repository.AccountRepository
import com.tenge.budget.data.repository.BudgetRepository
import com.tenge.budget.data.repository.CategoryRepository
import com.tenge.budget.data.repository.CloudAuthRepository
import com.tenge.budget.data.repository.CloudRepository
import com.tenge.budget.data.repository.GoalRepository
import com.tenge.budget.data.repository.TransactionRepository
import com.tenge.budget.notifications.NotificationHelper
import com.tenge.budget.ui.SnackbarMessenger

/** Hand-rolled dependency container: one database, one repository per feature, one shared messenger. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    private val database: AppDatabase = AppDatabase.create(appContext)

    val accountRepository = AccountRepository(database.accountDao())
    val categoryRepository = CategoryRepository(database.categoryDao())
    val budgetRepository = BudgetRepository(database)
    val transactionRepository = TransactionRepository(database)
    val goalRepository = GoalRepository(database)
    val messenger = SnackbarMessenger()
    val notificationHelper = NotificationHelper(appContext)

    // Retrofit-backed access to the Tenge Tracker REST API with Room offline caching.
    private val tokenStore = TokenStore(appContext)
    private val apiService = RetrofitProvider.create(tokenStore)
    private val cloudCacheDao = database.cloudCacheDao()
    val cloudAuthRepository = CloudAuthRepository(apiService, tokenStore, cloudCacheDao)
    val cloudRepository = CloudRepository(apiService, cloudCacheDao, database, tokenStore)
}

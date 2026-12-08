package com.tenge.budget.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Account::class,
        Category::class,
        Transaction::class,
        Budget::class,
        SavingsGoal::class,
        Contribution::class,
        CachedUserProfileEntity::class,
        CachedCloudAccountEntity::class,
        CachedCloudCategoryEntity::class,
        CachedCloudTransactionEntity::class,
        CachedCloudSummaryEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun transactionDao(): TransactionDao
    abstract fun goalDao(): GoalDao
    abstract fun cloudCacheDao(): CloudCacheDao

    companion object {
        /** Explicit migration from v2 (local finance tables) to v3 (adds cloud offline-cache tables). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_user_profile` (
                        `userId` INTEGER NOT NULL,
                        `username` TEXT NOT NULL,
                        `createdAt` TEXT,
                        `fullName` TEXT,
                        `email` TEXT,
                        `preferredCurrency` TEXT,
                        `bio` TEXT,
                        `accountsCount` INTEGER NOT NULL,
                        `transactionsCount` INTEGER NOT NULL,
                        `syncedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_cloud_accounts` (
                        `id` INTEGER NOT NULL,
                        `userId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `balance` REAL NOT NULL,
                        `currency` TEXT NOT NULL,
                        `syncedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_cloud_accounts_userId` ON `cached_cloud_accounts` (`userId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_cloud_categories` (
                        `id` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_cloud_transactions` (
                        `id` INTEGER NOT NULL,
                        `userId` INTEGER NOT NULL,
                        `accountId` INTEGER NOT NULL,
                        `categoryId` INTEGER,
                        `amount` REAL NOT NULL,
                        `type` TEXT NOT NULL,
                        `targetAccountId` INTEGER,
                        `description` TEXT,
                        `date` TEXT NOT NULL,
                        `syncedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_cloud_transactions_userId` ON `cached_cloud_transactions` (`userId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_cloud_transactions_accountId` ON `cached_cloud_transactions` (`accountId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_cloud_transactions_categoryId` ON `cached_cloud_transactions` (`categoryId`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cached_cloud_summary` (
                        `userId` INTEGER NOT NULL,
                        `monthKey` TEXT NOT NULL,
                        `totalIncome` REAL NOT NULL,
                        `totalExpenses` REAL NOT NULL,
                        `netBalance` REAL NOT NULL,
                        `totalAssets` REAL NOT NULL,
                        `syncedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`userId`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "tenge_budget.db")
                .addMigrations(MIGRATION_2_3)
                // Version 1 (pre-accounts) only existed during initial development; preserve v2+ data via migrations.
                .fallbackToDestructiveMigrationFrom(1)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        seed(db)
                    }
                })
                .build()

        /** Starter categories and two accounts, inserted once when the database file is first created. */
        private fun seed(db: SupportSQLiteDatabase) {
            val income = listOf("Salary", "Freelance & Consulting", "Investments & Dividends", "Cashback & Rewards")
            val expense = listOf(
                "Groceries & Supermarket", "Restaurants & Dining", "Housing & Rent", "Utilities & Internet",
                "Transport & Auto", "Shopping & Retail", "Subscriptions & Software", "Education & Courses",
                "Healthcare & Pharmacy", "Entertainment & Leisure", "Family & Childcare"
            )
            income.forEach { db.execSQL("INSERT INTO categories (name, type) VALUES (?, 'INCOME')", arrayOf<Any>(it)) }
            expense.forEach { db.execSQL("INSERT INTO categories (name, type) VALUES (?, 'EXPENSE')", arrayOf<Any>(it)) }
            db.execSQL("INSERT INTO accounts (name, balance, currency) VALUES ('Cash', 45000.0, 'KZT')")
            db.execSQL("INSERT INTO accounts (name, balance, currency) VALUES ('Kaspi Gold', 345000.0, 'KZT')")
        }
    }
}

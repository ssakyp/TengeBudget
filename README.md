# Tenge Budget

## i. Application Name, Purpose, and Description

**Tenge Budget** is an Android personal finance and budgeting application built with **Kotlin** and **Jetpack Compose**, paired with the **Tenge Tracker** Spring Boot REST API. It helps users track multi-account balances (KZT and foreign currencies), record income, expenses, and inter-account transfers, manage monthly category budgets, track savings goals, and optionally synchronize accounts, transactions, and user profile data with the remote backend.

---

## ii. Implemented Features

- **Dashboard**: Month selector, monthly income/expense/net summary cards, total assets roll-up across accounts, active budgets overview with exceeded warnings, savings goals progress summary, recent activity list, and quick access to the **Profile & Account** screen (`Guest` or `@username`).
- **Accounts & Transfers**: Create, edit, and delete accounts with currency validation, opening balance support, and full transaction history per account (both as source and transfer destination). Accounts with transactions cannot be deleted, and currencies are locked once used.
- **Transactions**: Full CRUD for `INCOME`, `EXPENSE`, and `TRANSFER` transactions with search, filters (type, account, category), date picker, input validation, confirmation dialogs, and Snackbar **Undo** on deletion. Every balance change is executed atomically inside a Room database transaction with automatic reversal and negative-balance rollback.
- **Categories**: User-managed income and expense categories with in-use checks preventing deletion or type changes while referenced by transactions or budgets.
- **Monthly Budgets**: Per-category monthly spending limits (`EXPENSE` categories) with live spent / remaining / exceeded progress bars computed reactively from Room `Flow`s.
- **Savings Goals**: Goal creation/editing, deposit and withdrawal history, summary statistics, and a state workflow (`ACTIVE ⇄ PAUSED`, `ACTIVE → COMPLETED`, reopening on withdrawal or higher target).
- **Authentication & Remote User Profile**: Sign up, sign in, and log out against the Tenge Tracker backend (`/api/auth/signup`, `/api/auth/login`), JWT session persistence across app restarts via DataStore, remote profile retrieval (`GET /api/users/me`), and profile editing (`PUT /api/users/me/profile`).
- **Cloud Sync (Offline-First)**: View and manage server-backed accounts, transactions, monthly summary, and shared categories on the **Cloud** tab, cached locally in Room so previously retrieved network data stays accessible offline.
- **Notifications & Background Sync**: Event-driven Android notifications for budget warnings/exceeded limits, savings goal completions, and background sync results, powered by **WorkManager**.

---

## iii. Guest and Authenticated User Functionality

| Capability | Guest (Offline Mode) | Authenticated User |
|---|---|---|
| Local Accounts, Transactions & Transfers | Full CRUD (Room) | Full CRUD (Room) |
| Local Categories, Monthly Budgets & Goals | Full CRUD (Room) | Full CRUD (Room) |
| Budget & Goal Completion Notifications | Supported | Supported |
| Public Server Categories Sync (WorkManager) | Supported | Supported |
| Sign Up / Sign In / Persistent JWT Session | Available on Cloud & Profile | Active |
| Remote User Profile (`GET`/`PUT /api/users/me`) | Protected (prompts sign-in) | Full view & edit |
| Cloud Accounts, Transactions & Server Summary | Protected (prompts sign-in) | Full CRUD + Room offline cache |
| On-demand & Periodic Cloud Sync + Sync Alerts | Public categories only | Full user account & transaction sync |

Protected Cloud routes and actions (such as creating Cloud transactions or accessing `/api/users/me`) check for a valid session before dispatching and automatically lock/clear expired sessions on HTTP `401`.

---

## iv. Screenshots

Existing application screenshots in `screenshots/`:

| Screen | File |
|---|---|
| Dashboard / Overview | `screenshots/TASK3_1.png` |
| Transactions & Filters | `screenshots/TASK3_2.png` |
| Accounts / Budgets | `screenshots/TASK3_3.png` |
| Goals / Details | `screenshots/TASK3_4.png` |
| Earlier UI Captures | `screenshots/Screenshot_20261020_195741.png`, `screenshots/Screenshot_20261020_195813.png`, `screenshots/Screenshot_20261020_195829.png` |

*(Capture additional screenshots of the updated `ProfileScreen` and offline-first `CloudHomeScreen` from Android Studio Emulator into `screenshots/` before final submission if desired.)*

---

## v. Offline Functionality, Network Integration, Notifications, and Background Tasks

- **Offline Functionality & Room Database (`version = 3`)**:
  - All local budgeting features (accounts, transactions, categories, budgets, savings goals, contributions) work 100% offline in Room (`AppDatabase`).
  - Remote data (`CachedUserProfileEntity`, `CachedCloudAccountEntity`, `CachedCloudCategoryEntity`, `CachedCloudTransactionEntity`, `CachedCloudSummaryEntity`) is cached in Room via `CloudCacheDao` and exposed reactively as `Flow`s, allowing users to browse previously retrieved Cloud accounts, transactions, monthly summaries, and profile details even without network connectivity.
  - Explicit database migration `MIGRATION_2_3` preserves existing user data from database version 2 when upgrading to version 3.
- **Network Integration (Retrofit + OkHttp + Moshi + Coroutines)**:
  - `ApiService` connects to the Tenge Tracker Spring Boot REST API (`/api/auth/*`, `/api/users/me`, `/api/users/me/profile`, `/api/categories`, `/api/accounts`, `/api/transactions` `PagedResponse`, `/api/summary`).
  - `AuthInterceptor` attaches `Authorization: Bearer <token>` from DataStore `TokenStore`.
  - `safeApiCall` wraps network and HTTP responses into `ApiResult<T>` (`Loading`, `Success`, `Error` with HTTP status code), supporting retry actions, staleness guards (avoiding redundant network requests), and automatic `401` session expiration handling.
- **Notifications (`NotificationHelper`)**:
  - Registers two channels on app startup: `budget_alerts` (*Budget & Goal Alerts*, default importance) and `cloud_sync` (*Cloud Sync & Account Alerts*, low importance).
  - Checks and requests runtime `POST_NOTIFICATIONS` permission on Android 13+ (API 33+) directly from the Profile screen.
  - Triggered by real application events: saving a local expense reaching ≥80% or >100% of a monthly budget, completing a savings goal (100%), completing background cloud sync, or detecting an expired cloud session (`401`).
- **Background Tasks (`WorkManager`)**:
  - `CloudSyncWorker` (`CoroutineWorker`) runs periodically every 6 hours (requiring `NetworkType.CONNECTED` and `requiresBatteryNotLow = true`) and on-demand via `WorkScheduler.enqueueImmediateSync(...)`.
  - Uses exponential backoff (`Result.retry()`) for transient network errors up to 3 attempts, and clears expired sessions with a notification on `401`.

---

## vi. Technologies Used and Application Architecture

- **Tech Stack**: Kotlin, Jetpack Compose, Material 3, Navigation Compose, Lifecycle / `collectAsStateWithLifecycle`, Coroutines & `StateFlow` / `Flow`, Room (KSP), Retrofit 2, OkHttp Logging Interceptor, Moshi, Jetpack DataStore (Preferences), WorkManager (`work-runtime-ktx`).
- **Architecture (MVVM + Repository Pattern)**:
  - `ui/` — Stateless/hoisted Jetpack Compose screens, reusable components (`ui/components/`), navigation (`AppNavHost`), and Material 3 theme.
  - `viewmodel/` — `StateFlow`-driven ViewModels (`DashboardViewModel`, `TransactionsViewModel`, `AccountsViewModel`, `BudgetsViewModel`, `GoalsViewModel`, `CloudAuthViewModel`, `CloudViewModel`, `ProfileViewModel`, etc.) handling validation and user actions.
  - `data/model/` — Clean domain models (`UserProfile`, `CloudAccount`, `CloudCategory`, `CloudTransaction`, `CloudSummary`) separated from network DTOs and Room entities.
  - `data/remote/` — `ApiService`, `AuthInterceptor`, `TokenStore`, `SafeApiCall`, `ApiResult`, and Moshi DTOs (`data/remote/dto/`).
  - `data/local/` — `AppDatabase` (with `MIGRATION_2_3`), Room entities, and DAOs returning `Flow`.
  - `data/repository/` — Repositories (`AccountRepository`, `TransactionRepository`, `BudgetRepository`, `CategoryRepository`, `GoalRepository`, `CloudAuthRepository`, `CloudRepository`) coordinating business rules, Room caching, and network calls.
  - `notifications/` & `work/` — `NotificationHelper`, `CloudSyncWorker`, and `WorkScheduler`.
  - `di/` — `AppContainer` instantiated in `TengeApp`.

---

## vii. Installation and Configuration Instructions

### 1. Start the Backend (`tenge-tracker-midterm`)
In the backend repository directory (`tenge-tracker-midterm`):
```bash
docker compose up --build
```
The Spring Boot API listens on port `3000` (`http://localhost:3000`, Swagger UI at `http://localhost:3000/swagger-ui/index.html`). Create your own user account through the Android app's **Sign up** flow on the **Cloud** tab (or via `POST /api/auth/signup`).

### 2. Run the Android App (`tenge-budget-android`)
- **Android Studio**: Open the project, allow Gradle sync (JDK 17+ / Android SDK 35, `minSdk = 26`), and run on an emulator or device.
- **Emulator URL**: Uses `http://10.0.2.2:3000/` by default (`app/build.gradle.kts`), which routes to the host machine's `localhost:3000`.
- **Physical device**: Pass your machine's LAN IP via Gradle property and ensure it is permitted in `app/src/main/res/xml/network_security_config.xml`:
  ```bash
  ./gradlew assembleDebug -PapiBaseUrl=http://<YOUR_LAN_IP>:3000/
  ```

# HisabFlow — Feature Completion Report

**Version:** 1.1.0 (versionCode 2) · **Min SDK:** 26 (Android 8.0) · **Target/Compile SDK:** 34
**Stack:** Kotlin, Jetpack Compose (Material 3), Room, DataStore, Coroutines/Flow, manual DI (no Hilt), offline-first.
**Repo:** https://github.com/mr44253990-del/hisabflow

## v1.1.0 — Neon liquid-glass redesign (user feedback, tested on his phone)

- **Splash redesigned:** animated neon wave background + vector wallet logo reveal (scale/fade/glow pulse), gradient wordmark. No emoji anywhere in the app (verified: Python emoji scan over `app/src/main` returns 0 hits; decorative symbols replaced with Material icons).
- **Dynamic liquid glass system:** `WaveBackground` (slow-drifting blue/purple/pink Canvas blobs, `infiniteTransition`, no heavy blur), `NeonGlassCard` (translucent surface, gradient border, soft glow), `GlassPill`, glowing floating bottom nav with gradient centre + button, vector `WalletArt` (no raster asset, no emoji). Applied to Home, Transactions, Analysis, Notes, dialogs and bottom sheets.
- **Home redesigned to the reference image:** greeting top-left + live HH:mm clock top-right (green dot, updates every minute); big glowing Total Balance card with vector wallet art and Income/Expense as two side-by-side pills (cyan / pink, vertical accent bars); eye toggle to hide balance. **The full Accounts list is removed from Home** — instead an "Accounts" header with a "View All" pill plus ONE compact summary strip ("N accounts • Total ৳X"), both navigating to the full Accounts screen (`Routes.ACCOUNTS`), which still exists with list/detail/add/archive.
- **Smart Insights on Home** (all from real Room data via shared `util.computeInsights`, never hardcoded): top spending category, daily average spend, savings rate, income/expense vs last month, budget alerts (≥80%), projected month spend at current pace.
- **New Analytics (Insights tab):** weekly income-vs-expense trend chart (tap a day for amounts), spending heatmap by weekday (Mon–Sun), top 5 merchants, forecast/pace card ("At this pace you will spend ৳X this month", days elapsed/remaining). 9 new unit tests for Insights.
- **Share — real PDF + formatted text + WhatsApp:** Share button on Home balance card, Analytics and Export. Scope picker (this month / all time / custom range), format picker (real PDF via `android.graphics.pdf.PdfDocument` — A4, 48pt margins, header, summary, category breakdown with %, top transactions, multi-page — or beautifully formatted plain text with aligned columns and section dividers), destination picker (system share sheet or direct WhatsApp via `setPackage("com.whatsapp")` with fallback to the sheet when WhatsApp is not installed). PDF is shared via FileProvider (`cacheDir/reports/`); works fully offline. CSV/JSON export still works.
- **Wiring fixed in integration:** `AppViewModelFactory` now passes `budgetRepository` + `categoryRepository` to `HomeViewModel` and `budgetRepository` to `AnalyticsViewModel`, so budget alerts and top-category names actually work; NavHost wires `onNavigateToAccounts` and the shared share dialog.
- **Build (v1.1):** GitHub Actions run 46141121722 GREEN (head `2326a03`; first two runs failed on compile errors — duplicate `ExportViewModel` import, typed 9-flow `combine` not resolving, `Size` has no `+` operator — all fixed). Unit tests passed (incl. 9 new Insights tests). Debug APK 18,050,196 bytes (~17.2 MB), release APK 11,721,063 bytes (~11.2 MB), both verified valid APKs (AndroidManifest.xml, classes.dex, v2/v3 signing block) at `~/workspace/exports/hisabflow-v11/debug/app-debug.apk` and `~/workspace/exports/hisabflow-v11/release/app-release.apk`.

> Money is stored as minor units (`Long`, paisa) everywhere — never `Double`/`Float` for amounts.
> All balance/income/expense math goes through the single layer `domain/FinanceCalculator`.
> No fake transactions, no hardcoded balances: every number on the dashboard comes from Room.

## What is complete

### Foundation & onboarding
- Splash, Welcome, Permission setup, Initial setup (name, currency, initial balance, start date, default account, theme). Default currency BDT (৳); USD/EUR/INR and others selectable.
- Permissions are only asked when the feature needs them (notification permission is explained, receipt attachment uses the Android Photo Picker — no storage permission). The app works fully without granting them.

### Core finance (the part this merge finished)
- **Add Income / Add Expense** — full forms: amount (strictly validated, > 0, max 2 decimals), title, category (+ create-new-category dialog with icon/color), sub-category, account, date/time (defaults to now, past dates allowed), description, payment method, merchant, reference, receipt attachment (Photo Picker URI only).
- **Transfer** — atomic two-leg Room transaction (out-leg + in-leg). **Transfer-balance fix (this merge):** the in-leg now carries `toAccountId = NULL`; `sumTransfersIn` counts only legs with `toAccountId IS NULL`, `sumTransfersOut` only legs with `toAccountId IS NOT NULL`. Before this fix every transfer netted to zero on both accounts. Overall balance is unchanged by a transfer and transfers are never double-counted as income/expense.
- **Accounts** — Cash, Bank, bKash, Nagad, Rocket, Card + custom accounts; per-account balance, totals, transaction history, archive, delete-if-empty (accounts with transactions are archived, not hard-deleted).
- **Transactions** — grouped list, search, category/account/type/amount filters, sort (newest/oldest/highest/lowest), detail screen with in-place edit, duplicate, share, soft-delete with Recently Deleted (restore / purge one / purge all).
- **Centre Add button** opens a glass chooser sheet: Add Income, Add Expense, Transfer, Add Note, Quick Entry (fast expense).

### Dashboard
- Total balance (hide/show eye toggle), month income/expense/savings, today's income/expense, month totals, income-vs-expense chart, recent transactions, category donut, goals progress, dashboard section visibility from Settings.

### Analytics
- Monthly / yearly / daily / category analysis, custom date range, this-month-vs-last-month and this-year-vs-last-year comparisons, savings rate (0.0 when income is 0 — no division by zero), average daily expense, highest/lowest expense day. All from real Room data; charts are interactive.

### Notes, Calendar, Planning
- Notes with title/body/date/tags/amount (amount on a note **never** changes the balance), favorites, pin, archive, search, calendar view (income/expense/note day markers, tap a day to add income/expense/note — the form prefills that date).
- Budgets per category per month with upsert (saving twice for the same category+month updates instead of duplicating), 80% warning and over-budget state.
- Savings goals with progress and contribution history; a contribution writes a real TRANSFER leg linked by reference so deleting the contribution removes the leg (no double-counting).
- Loans/debts (lent/borrowed, partial payments, remaining balance), reminders (daily/weekly/monthly/yearly/custom).

### Tools, Search, Security, Settings
- 12 tools: expense/income/percentage/split-bill/savings/daily-spending/monthly-budget calculators, loan/EMI, profit-loss, date calculator, currency converter, quick amount, balance adjustment.
- Global search across transactions, notes, categories, accounts (recent searches kept, last 10).
- PIN lock (lock screen on launch when enabled), hide balance, security settings.
- Settings: theme (8 themes), accent/card color, glass strength, animation level, compact mode, dashboard sections, currency, date/time format, first day of week, default account/category, financial month start day, notification toggles, data management, About ("Developed by Rakibul — I love developing apps").

### Export / Backup / Restore
- CSV and Excel-compatible CSV export, JSON backup (versioned, `version: 1`, one array per table) with validation on restore (rejects files without a version or missing required arrays), restore modes (replace/merge), backup history, automatic local backup, Storage Access Framework file picking.

## What was tested

- **CI (GitHub Actions, this merge):** `./gradlew testDebugUnitTest` + `assembleDebug` + `assembleRelease` — see the run linked in Build status below.
- **Unit tests in repo (3 files):** `FinanceCalculatorTest` (balance math, transfer in/out netting to zero, savings rate with zero income, amount validation), `MoneyTest` (amount parsing to minor units), `CalculatorsTest` (tool calculators).
- **Manual verification in this merge:** transfer-leg SQL read back after the fix (`toAccountId IS NULL` / `IS NOT NULL`, in-leg `toAccountId = null`, `purgeOne` present); Budget upsert and NoteRepository date-range/archived paths confirmed present; NavHost wiring checked against every finance screen's actual composable signature; duplicate-name check between `ui.components.FormComponents` and `ui.screens.finance` helpers (no file imports both).
- **Not tested:** no on-device run was done in this merge (no Android device/emulator in this environment); no instrumented/Room DAO test exists, so the transfer-leg SQL is verified by reading, not by executing against a database. Real-device testing of the APK is still needed.

## Honest limitations (not hidden)

1. **PDF export is now real (v1.1).** The old HTML-report path still exists in Export, but Share now generates a genuine PDF via `android.graphics.pdf.PdfDocument`.
2. **Reminders are in-app only.** There is no WorkManager/AlarmManager/system-notification scheduling; reminders appear in the Reminders list and the notification toggles are stored but do not post system notifications.
3. **Language preference is saved but the UI is English-only.** `language` is stored in DataStore; there is no Bengali (`values-bn`) translation yet.
4. **Glass-strength setting is saved but not yet applied.** `glassStrength` is stored in AppSettings and included in backup/restore, but `GlassCard` does not read it yet — the slider changes a stored value with no visual effect.
5. **No dedicated Categories screen.** `Categories` / `Add Category` routes still show a "Coming soon" placeholder. Categories are created, edited and used from the income/expense form's New Category dialog.
6. **Currency converter is offline-only.** It uses a last-known rate and labels it "Offline — last-known rate, not live". It never presents a stale rate as live.
7. **Calendar prefill is best-effort.** The calendar passes the chosen day to the income/expense form (now honoured) and to Add Note; the prefill travels via `SavedStateHandle`.
8. **No real-device performance data.** Low-end-device FPS / smoothness has not been measured; animations have an animation-level setting and a reduce-motion path, but nothing is benchmarked.
9. **Release APK signing:** the CI release build uses the default debug-style signing from the workflow (no uploaded release keystore); a proper release keystore should be added before Play Store distribution.

## Build status

- **Merge commit:** `7613b47` (merges `feature/analytics-notes` 25be82b and `feature/tools-settings` f9d3fe8 into `main`, plus core-finance wiring and the transfer fix).
- **CI fixes after the merge:** `5eda234` (AppButton onClick ordering, missing imports, array-form `combine`), `105f7b7` (hoist `MaterialTheme` read out of Canvas DrawScope). Two earlier runs failed on compile errors (65 errors, then 1); both were fixed from the real log, never by skipping.
- **CI run (GREEN):** https://github.com/mr44253990-del/hisabflow/actions/runs/46138487464 — head `105f7b7`, `testDebugUnitTest` + `assembleDebug` + `assembleRelease` all passed.
- **APKs (from that green run, verified locally):**
  - Debug: `~/workspace/exports/hisabflow/debug/app-debug.apk` — 17,918,468 bytes (~17.1 MB), SHA-256 `bcd3fe6b12ad4bb99cab797db400a547508a07a26a02c0b61760d4a189ba46cb`
  - Release: `~/workspace/exports/hisabflow/release/app-release.apk` — 11,654,899 bytes (~11.1 MB), SHA-256 `5a1a713f26d04482d3b1c817f57dc2b89a40f3c03e135d3aa2808ba26f4ab682`
  - Both verified: valid ZIP, `AndroidManifest.xml` present with package `com.rakibul.hisabflow` and `MainActivity`, `classes.dex` present (debug 13 dex files, release 3 minified), `resources.arsc` present, APK Signature Scheme v2/v3 signing block present. Note: no v1 JAR-signature files (`CERT.RSA` etc.) — installable on Android 7+, which covers the minSdk 26 target.
- **Local copies:** `~/workspace/exports/hisabflow/debug/app-debug.apk` and `~/workspace/exports/hisabflow/release/app-release.apk`.

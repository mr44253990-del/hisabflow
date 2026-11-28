# HisabFlow — Feature Completion Report

**Version:** 1.3.0 (versionCode 4) · **Min SDK:** 26 (Android 8.0) · **Target/Compile SDK:** 34
**Stack:** Kotlin, Jetpack Compose (Material 3), Room, DataStore, Coroutines/Flow, manual DI (no Hilt), offline-first.
**Repo:** https://github.com/mr44253990-del/hisabflow

## v1.3.0 — Onboarding bug fixed, global menu, Transactions/Share redesign, 3 PDF styles, SMS import, new tools + icon

- **CRITICAL BUG FIXED — setup no longer repeats:** root cause found in the real code: `MainViewModel.setupComplete` was a cold DataStore `Flow<Boolean>` whose `collectAsState()` default was `false` while DataStore was still loading, and `SplashScreen`'s `LaunchedEffect(Unit)` captured that stale `false` and sent every launch to Welcome (asking for the name again). Fixed with a tri-state `StateFlow<Boolean?>` (`null` = still loading; splash waits for the real value), and setup counts as done when the flag is set **or** a `UserProfile` row already exists (heals v1.2 installs). `SetupViewModel` already saved profile → flag → navigate in order. Regression tests: flag true → Home; flag false + no profile → Welcome; flag false + profile → Home; PIN locked + setup done → Lock.
- **Global menu on every screen:** hamburger button in a single `HisabFlowTopBar` (NavHost Scaffold, `ModalNavigationDrawer`) on Home and every screen except Splash/Welcome/Permission/Setup/Lock — Settings, Accounts, Categories, Budgets, Goals, Loans, Reminders, Backup, Export, Security, AI Assistant, About (Categories routes to the existing Coming Soon screen). Drawer header shows user name + live total balance (masked when Hide Balance is on). Settings is reachable in 2 taps from any page. Duplicate local `ScreenTopBar` removed from Search/About/Security/AI screens (v1.3 Agent A) and from Settings/Export/Backup (integration) — the global bar provides Back there; Tools screens + the Share-Customize dialog overlay keep their local bar (their back behaviour is local state, not NavHost).
- **Transactions page redesigned:** date-grouped headers with weekday (English + Bengali) and per-day running balance underneath, colourful signed amount pills (green income `+`, pink/red expense `−`, neutral transfer), filter chips (All/Income/Expense/Transfer) + category quick chips, `animateItem()` animations, vector empty state (no emoji). All existing behaviour kept: search, category/account/type/amount filters, sort, detail/edit/delete/duplicate, Recently Deleted restore. Running balance is cumulative net movement from the first filtered day (opening balance is not in this ViewModel — documented in code).
- **Share redesigned:** glass dialog with segmented Period/Format/Send-via controls, a live preview card (period, format, destination + real income/expense/net totals, transaction count, first 3 report lines — loaded per selected scope via `ExportViewModel.loadShareReportData`, so preview and file always agree), and a prominent Customize row. **Share button is now small:** a compact 44dp circular glass icon-button at the top-right edge of the Home balance card, next to the eye toggle — the wide button is gone.
- **PDF — three styles** (picker in Customize → "PDF Style", saved as the default template; all respect section choices + filters): **Normal** = v1.2 colourful PDF unchanged; **Advanced** = the user's own reference report, in full Bengali (Bengali digits ১২৩, month/weekday names via `BengaliFormat.kt`, system Noto Sans Bengali fallback — no font bundled, so a device without a Bengali font shows boxes, never crashes): summary page with 4 cards + income-vs-expense + category breakdown, daily-analysis page (trend bars, daily table with running balance, food breakdown, income sources), full transaction list newest-first grouped by date with +/− amounts and running balance per row, final page (monthly trend, budgets/goals, notes, all 5 "হিসাব মিলিয়ে দেখা" verification equations computed from real data, glossary), footer + page numbers + diagonal "Rakibul" watermark on every page; **Minimal** = plain black-on-white (title, totals, simple list, no colours/charts/watermark). Text share has the same three-way dispatch (Advanced text is fully Bengali).
- **Settings completion — added list:** app lock timeout picker (Never/1/5/15/30 min, `AppSettings.autoLockMinutes`), default income/expense category pickers (new DataStore keys), storage usage estimate (real `hisabflow.db` + wal/shm + cache sizes with row counts), clear-cache button (reports freed space), Export-all-data shortcut. Already present and verified: notification toggles, daily summary toggle, hide balance, language (saved; UI stays English, labelled honestly), date/time format, first day of week, default account, financial month start day (1–28).
- **New tools:** Zakat calculator (2.5% above nisab, cash/gold/silver/business breakdown), Salary breakdown (gross → basic/house rent/medical/conveyance/tax estimate/net), Compound interest (principal/rate/years/frequency, maturity + interest + year-by-year table). **SMS import (optional, read-only):** `READ_SMS` declared and asked ONLY inside the tool after the user taps "Enable SMS import", with a plain-language explanation; scans max 500 inbox SMS, filters bank/MFS senders (bKash, Nagad, Rocket, DBBL, BRAC, EBL, IFIC, Islami, Upay, SureCash + short codes), parses amount + merchant + type + date into a preview list — user ticks which to import and picks the target account, nothing auto-added; stable `SMS-<date>-<amount>` reference prevents double import; denied permission shows an explanation + Try again. No `RECEIVE_SMS`.
- **New app icon:** user did not like the v1.2 neon wallet — fresh smiling-coin character (soft mint-teal + warm gold gradient) on a dark squircle; vector adaptive icon + regenerated legacy PNGs (48–192px); in-app `WalletArt` logo matches the new concept.
- **Build (v1.3):** GitHub Actions run 46161154409 GREEN (head `de40ea1`; 2 earlier runs failed and were fixed from the real logs: `AccountRepository` constructions in `SmsImportScreen`/`ToolsScreen` missing the `transactionDao` argument; `SmsParser` merchant regex missing "sent Tk X to <Name>" — real bKash format puts the amount between "sent" and "to"). 159 unit tests passed (incl. 5 StartDestination, 6 TransactionsRunningBalance, 55 BengaliFormat/PdfStyle, 12 new-calculator, 13 SmsParser tests). Debug APK 19,396,434 bytes (~18.5 MB), release APK 12,767,347 bytes (~12.2 MB), both verified valid APKs (AndroidManifest.xml, classes.dex, resources.arsc, v2/v3 signing block) at `~/workspace/exports/hisabflow-v13/debug/app-debug.apk` and `~/workspace/exports/hisabflow-v13/release/app-release.apk`.
- **Honest limits (v1.3):** not tested on a real phone/emulator (compile + unit tests + APK verification in CI only); Bengali PDF rendering relies on the device's system Bengali font; Advanced PDF category breakdown shows amount + % (per-category transaction counts are not in `ReportTransactionRow`); running balance in Transactions/Advanced PDF starts at 0 for the report scope (period savings by construction); Tools grid + its local tools and the Share-Customize dialog still show a local top bar under the global bar; SMS import reads only the inbox on demand (no live receiving); Categories screen is still Coming Soon; reminders are in-app only; UI is English-only.

## v1.2.0 — AI Assistant, colorful multi-page PDF, report customization, backup in Settings, new icon + themes

- **AI Assistant (Settings → AI Assistant):** chat/agent screen + provider setup (OpenRouter, Google Gemini, Custom OpenAI-compatible base URL + model). API key stored only in EncryptedSharedPreferences (AES-256-GCM, Android Keystore), never logged, never in backups/exports/git (excluded via `ai_backup_rules.xml`). OpenRouter free models fetched from `https://openrouter.ai/api/v1/models` (pricing 0 or `:free`), cached, tap to select; offline/no-key shows a clear message, never a fake list. User types Bengali/English ("আজ ৫০০ টাকা খাবারে খরচ হয়েছে, গতকাল ১০০০ টাকা বেতন পেয়েছি") → editable preview list → "Add all" inserts each as a real transaction/note (10–20 entries in one message each become separate entries). Follow-up questions ("এই মাসে মোট কত খরচ?") answered from real Room aggregates — full transaction history is never sent to any provider. Ambiguous input triggers a clarifying question. **Offline fallback works with no key at all:** built-in Bengali+English money parser (Bengali digits ০-৯, "টাকা", আজ/গতকাল/গত পরশু/weekdays, category keywords); every reply is labelled "Local parser" vs "Cloud model (provider — model)". Conversation persisted in Room table `ai_chat_messages`; finance context passed to the model is aggregates only. **DB migration 1→2 is real** (CREATE TABLE ai_chat_messages) — upgrading from v1.1 keeps all user data.
- **Backup & Restore in Settings:** new section reusing the same `BackupManager`/`BackupViewModel` as Tools: Create Backup (SAF, full JSON of accounts/transactions/categories/notes/budgets/goals/loans/reminders/settings), Restore with validation (rejects corrupt/wrong-version backups) + Replace vs Merge confirm, backup history with date + file size, Auto Local Backup toggle (daily auto backup to app-private storage, keeps last 7 days).
- **Report customization (Share dialog + Export → "Customize report"):** pick which of 8 sections appear and their order (up/down): Summary, Income vs Expense, Category breakdown, Top transactions, Budgets, Goals, Monthly trend, Notes. Filters like the Transactions page (account, category, type, date range, amount range) apply to the shared/exported report. Saved as the default template in DataStore. Home/Analytics share now uses the saved template too.
- **Rich colorful PDF (PdfDocument, offline):** gradient header band (blue→purple→pink), colored section headers, income green / expense pink-red / savings cyan, category bars in each category's real color, month trend bars mirroring Analytics, page numbers ("Page X of Y", two-pass render), diagonal translucent "Rakibul" watermark on every page. **Multi-page:** cover/summary page for multi-month reports, then one page run per month (month summary + its transactions, spilling to extra pages when needed). Plain-text share keeps aligned columns and respects the same sections + filters. ExportViewModel now receives budget/goal/note repositories, so Budgets/Goals/Notes sections show real data.
- **New launcher icon:** glossy neon liquid-glass wallet (blue→purple→pink gradient, white card peeking out, gloss band, clasp, sparkle) on a dark rounded background — vector adaptive icon (mipmap-anydpi-v26) + legacy PNGs rendered from the same design (48–192px); in-app WalletArt logo matches.
- **5 new themes (8 → 13):** Aurora, Rose Gold, Midnight Neon, Candy Pop, Lime Zest — each changes the whole app (wave background blobs now read the active theme's primary/secondary/tertiary, card accents, nav glow). Theme picker shows a live gradient preview swatch per theme.
- **Design — all remaining pages:** Accounts, Add Income/Expense/Transfer, Transaction Detail, Budgets, Goals, Loans, Reminders, Calendar, Search, Tools/Calculators, Export, Backup, Security, Lock, Settings, About (WaveBackground + NeonGlassCard hero) now use the same neon liquid-glass system. Zero emoji in the whole codebase (verified: Python emoji scan over `app/src/main` returns 0 hits).
- **About rewritten:** "Hi, I'm Rakibul — a college student who loves developing apps…", contact email mr4425390@gmail.com (tappable mailto), real installed version from PackageManager (never hardcoded), "Developed by Rakibul — I love developing apps."
- **Build (v1.2):** GitHub Actions run 46149374389 GREEN (head `d30c6d1`; 3 earlier runs failed and were fixed: CloudAiClient `as?` + newline-`?.` parse error, BudgetRow/GoalRow name collision between ExportViewModel and Budgets/GoalsViewModel, `roundToLong`/`launch` imports, inline-lambda `continue`, 2 test bugs — parser counted date parts as amounts, unicode test digits). 96 unit tests passed (incl. 28 AI/parser tests + 29 report template/pagination tests). Debug APK 19,222,602 bytes (~18.3 MB), release APK 12,641,479 bytes (~12.1 MB), both verified valid APKs (AndroidManifest.xml, classes.dex — debug 14, release 3 minified — resources.arsc, v2/v3 signing block) at `~/workspace/exports/hisabflow-v12/debug/app-debug.apk` and `~/workspace/exports/hisabflow-v12/release/app-release.apk`.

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

0. **v1.2 — AI cloud calls not tested on a real device.** EncryptedSharedPreferences, OpenRouter fetch and the chat UI compile and pass unit tests, but no live provider call has been made from a phone; the user must enter their own key in Settings. The offline local parser works with no key and is unit-tested (28 AI tests). **Local parser limits:** number words ("পাঁচশো টাকা") are not parsed — digits are required; a bare "পরশু" is treated as the past day-before-yesterday; AI preview entries live only in memory (chat messages are in Room, previews are not). **No real-device testing for v1.2** — no Android device/emulator in this environment; compile + 96 unit tests + APK verification happened in CI only.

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

- **v1.2.0 CI run (GREEN):** https://github.com/mr44253990-del/hisabflow/actions/runs/46149374389 — head `d30c6d1`, `testDebugUnitTest` (96 tests) + `assembleDebug` + `assembleRelease` all passed.
- **APKs (from that green run, verified locally):**
  - Debug: `~/workspace/exports/hisabflow-v12/debug/app-debug.apk` — 19,222,602 bytes (~18.3 MB)
  - Release: `~/workspace/exports/hisabflow-v12/release/app-release.apk` — 12,641,479 bytes (~12.1 MB)
  - Both verified: valid ZIP, `AndroidManifest.xml` present, `classes.dex` present (debug 14 dex files, release 3 minified), `resources.arsc` present, APK Signature Scheme v2/v3 signing block present.
- **Merge commit:** `7613b47` (merges `feature/analytics-notes` 25be82b and `feature/tools-settings` f9d3fe8 into `main`, plus core-finance wiring and the transfer fix).
- **CI fixes after the merge:** `5eda234` (AppButton onClick ordering, missing imports, array-form `combine`), `105f7b7` (hoist `MaterialTheme` read out of Canvas DrawScope). Two earlier runs failed on compile errors (65 errors, then 1); both were fixed from the real log, never by skipping.
- **CI run (GREEN):** https://github.com/mr44253990-del/hisabflow/actions/runs/46138487464 — head `105f7b7`, `testDebugUnitTest` + `assembleDebug` + `assembleRelease` all passed.
- **APKs (from that green run, verified locally):**
  - Debug: `~/workspace/exports/hisabflow/debug/app-debug.apk` — 17,918,468 bytes (~17.1 MB), SHA-256 `bcd3fe6b12ad4bb99cab797db400a547508a07a26a02c0b61760d4a189ba46cb`
  - Release: `~/workspace/exports/hisabflow/release/app-release.apk` — 11,654,899 bytes (~11.1 MB), SHA-256 `5a1a713f26d04482d3b1c817f57dc2b89a40f3c03e135d3aa2808ba26f4ab682`
  - Both verified: valid ZIP, `AndroidManifest.xml` present with package `com.rakibul.hisabflow` and `MainActivity`, `classes.dex` present (debug 13 dex files, release 3 minified), `resources.arsc` present, APK Signature Scheme v2/v3 signing block present. Note: no v1 JAR-signature files (`CERT.RSA` etc.) — installable on Android 7+, which covers the minSdk 26 target.
- **Local copies:** `~/workspace/exports/hisabflow/debug/app-debug.apk` and `~/workspace/exports/hisabflow/release/app-release.apk`.

---

## v1.3 — New icon, Tools, SMS import, Settings completion (Agent D)

Branch: `feature/icon-tools-sms` (not pushed; not yet merged).

### New app icon + in-app logo
- Fresh concept replacing the v1.2 neon wallet: a friendly rounded smiling
  coin character — gold coin, mint-teal ring, eyes, smile, blush — on a
  dark teal squircle background with mint + gold glows.
- `ic_launcher_foreground.xml` / `ic_launcher_background.xml` rewritten as
  vectors; `mipmap-anydpi-v26` adaptive-icon XMLs unchanged (still point at
  them). Legacy `mipmap-*/ic_launcher.png` + `ic_launcher_round.png`
  regenerated from the same design with a PIL render script
  (`/tmp/render_icon.py`, kept out of the repo) at 48/72/96/144/192 px;
  the xxxhdpi render was visually checked — coin, face and glows correct.
- `WalletArt.kt` (in-app logo) redrawn as the same smiling-coin character
  so app icon and logo match.

### New tools (Tools grid, all existing tools kept)
- **Zakat calculator** — cash / gold / silver / business breakdown, nisab
  input in BDT (default 80,000), 2.5% due only at/above nisab.
- **Salary breakdown calculator** — gross to basic 60%, house rent 50% of
  basic, medical 10% of basic, conveyance 5% of basic, other allowances,
  rough monthly tax estimate from the 350,000 annual tax-free threshold
  (10% on the first 100,000 above it, 15% after), net salary. Labelled as
  a standard-structure estimate, not a payslip.
- **Compound interest calculator** — principal, annual rate, years,
  compounding frequency (yearly / half-yearly / quarterly / monthly),
  maturity + interest earned + year-by-year balance table.
- New tools render inside `ToolsScreen` via local state (no NavHost route)
  because the NavHost is owned by another workstream; back behaviour is
  the same as the routed tools.

### SMS import tool (optional, read-only)
- `SmsImportScreen.kt` + `util/SmsParser.kt`. `READ_SMS` declared in the
  manifest and asked ONLY inside this tool, only after the user taps
  "Enable SMS import", with a plain-language explanation card first.
- Reads `Telephony.Sms.Inbox` (max 500 scanned), filters bank / MFS
  senders (bKash, Nagad, Rocket, DBBL, BRAC, EBL, IFIC, Islami, Upay,
  SureCash + short codes 16216/16247/16277/16236/16259/16497/16246),
  parses amount + merchant + type + date (SMS timestamp) into a preview
  list. The user ticks which to import and picks the target account —
  nothing is auto-added. Each import is stored with a stable
  `SMS-<date>-<amount>` reference and skipped on re-import if already
  present. Denied permission shows an explanation + "Try again"; the rest
  of the app is unaffected. Friendly empty state when no bank SMS exist.
- No `RECEIVE_SMS` — live receiving was not implemented; import is
  read-only on demand.

### Settings completion — full added list
Added in this merge (each backed by DataStore or the AppSettings Room row):
- **App lock timeout picker** — Never / 1 / 5 / 15 / 30 minutes, stored in
  `AppSettings.autoLockMinutes` (same value the Security screen uses).
- **Default income category picker** — new DataStore key
  `default_income_category_id` (SettingsRepository, appended).
- **Default expense category picker** — new DataStore key
  `default_expense_category_id` (SettingsRepository, appended).
- **Storage usage estimate** — real size of `hisabflow.db` + `-wal`/`-shm`
  files plus cache size, shown in the Data section next to row counts.
- **Clear cache button** — deletes the app cache directory contents and
  reports how much was freed.
- **Export-all-data shortcut** — the Data section's Export row is now
  labelled "Export all data" and opens the Export screen.
- Already present and verified (no change needed): notification settings
  (daily summary, budget alerts, payment reminders toggles), daily
  summary toggle, hide-balance toggle, language choice (saved; UI stays
  English, labelled honestly), date format picker, time format picker
  (12h/24h), first day of week picker, default account picker, financial
  month start day (1–28).

### Tests added (v1.3)
- `NewCalculatorsTest` (12 tests): zakat above/below nisab, wealth
  breakdown, salary split + tax estimate + below-threshold case,
  compound interest yearly/monthly/zero-rate/yearly balances.
- `SmsParserTest` (13 tests): bank-sender recognition incl. short codes,
  bKash cash-in / payment, Nagad cash-out, Rocket received with dotted
  merchant name, BRAC debit, EBL credit, date numbers not mistaken for
  amounts, non-bank and amount-less SMS rejected, Bengali-digit amounts,
  stable import reference.
- Not verified locally: no Java/Android SDK in this environment, so
  `./gradlew testDebugUnitTest` was NOT run here — CI must run it.
  No on-device run was done; SMS import, icon rendering on a launcher,
  and the new Settings controls are compile-verified only until CI/device
  testing.

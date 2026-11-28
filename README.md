# HisabFlow

A complete Android money-manager app: income, expenses, transfers, budgets,
savings goals, loans, reminders, financial notes, analytics and more — fully
offline, with a PIN lock and 13 themes.

> **v1.3.0 — Onboarding bug fixed, global menu, Transactions/Share redesign, 3 PDF styles, SMS import, new tools + icon.**
> Settings now has an AI Assistant (OpenRouter / Google / custom provider,
> free-model picker, Bengali+English chat that adds transactions — with a
> fully offline local parser that works with no API key), a Backup & Restore
> section, report section/filter customization, a rich colorful PDF (one page
> per month, "Rakibul" watermark), a new neon wallet app icon, 5 new themes,
> and every page redesigned in the neon liquid-glass system.
>
> **v1.1.0 — neon liquid-glass redesign.** Animated wave background, glowing
> glass cards and bottom nav, Home rebuilt to the user's reference image
> (live clock, big balance card with income/expense pills, accounts list
> removed from Home — one summary strip + View All), Smart Insights, new
> Analytics (weekly trend, weekday heatmap, top merchants, spend forecast),
> and real PDF + formatted-text sharing via share sheet or WhatsApp.
> No emoji anywhere in the app.

## Architecture

- **UI (Jetpack Compose + Material3):** `ui/screens`, `ui/components`
  (glass cards, animated amounts), `ui/theme` (8 named themes),
  `ui/navigation` (40 routes, bottom nav with centre Add button).
- **ViewModels:** manual DI factory (`AppViewModelFactory`), no Hilt.
- **Domain:** `FinanceCalculator` is the single calculation layer — every
  balance, total and savings rate goes through it.
- **Data:** Room (`HisabFlowDatabase`, v1, `fallbackToDestructiveMigration`
  for v1 only — real migrations before v2), repositories wrapping DAOs,
  DataStore Preferences for theme/currency/language/setup state.
- **Money:** stored as `Long` minor units (paisa ×100). See `util/Money.kt`.

## Features (planned / in progress)

- Accounts (Cash, Bank, bKash, Nagad, Rocket, Card) with live balances
- Income / expense / transfer (atomic two-leg transfers)
- Categories, budgets, savings goals, loans & repayments, reminders
- Financial notes, calendar, search, analytics
- Export / backup, PIN + biometric lock, 8 themes, glass UI

## Build

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease   # release reuses the debug keystore in v1
```

No local Android SDK is needed for the GitHub Actions build: push to `main`
and download the APKs from the Actions run artifacts
(`hisabflow-debug-apk`, `hisabflow-release-apk`, kept 30 days).

## Requirements

- minSdk 26, targetSdk / compileSdk 34
- Kotlin 1.9.24, AGP 8.4.2, Gradle 8.6, JDK 17

## License

MIT — see `LICENSE`.

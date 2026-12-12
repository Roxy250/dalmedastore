# D Almeda Store — Credit Ledger (Android)

A lightweight, offline-first digital replacement for the shop's paper credit
notebook: customers, credit ("udhaar") entries, partial payments, a price list,
daily summaries, backups, and (later) sync across the shop's phones.

**Status:** Phase 1 of 8 complete — see [docs/PROGRESS.md](docs/PROGRESS.md).

## Tech stack

| Area | Choice |
|---|---|
| Language / UI | Kotlin 2.0, Jetpack Compose, Material 3 |
| Navigation | Navigation Compose 2.8 (type-safe routes) |
| Local DB | Room 2.6 (SQLite) — source of truth |
| Settings | DataStore Preferences |
| DI | Manual `AppContainer` (no Hilt) |
| Min / target SDK | 24 (Android 7.0) / 35 |
| Cloud sync (Phase 7) | Supabase (Postgres) recommended, Firebase the alternative — confirmed before Phase 7 |

## Build & run

1. Install **Android Studio** (Ladybug 2024.2 or newer) with **JDK 17** (bundled).
2. *File → Open* → select this `DAlmedaStore` folder. Let Gradle sync
   (first sync downloads Gradle 8.11.1 and dependencies).
3. Press **Run** on an emulator or a phone with USB debugging on.

Command line:

```bash
./gradlew assembleDebug          # APK at app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # JVM unit tests
./gradlew connectedDebugAndroidTest   # device tests (from Phase 2)
```

The debug build installs as `com.dalmeda.store.debug`, so it can sit beside the
real shop app without touching its data.

## Project layout

```
app/src/main/java/com/dalmeda/store/
├── DAlmedaApp.kt            Application; owns the AppContainer
├── MainActivity.kt          Single activity, edge-to-edge, sets Compose content
├── di/AppContainer.kt       Manual DI: repositories, clock, app scope
├── core/
│   ├── money/Money.kt       Paise-based money type, Indian formatting, input parsing
│   └── time/TimeProvider.kt Injectable clock + date/time display formats
├── data/                    (Phase 2+) Room entities, DAOs, repositories
├── ui/
│   ├── AppRoot.kt           Scaffold + bottom navigation
│   ├── navigation/          Type-safe routes, NavHost, tab switching
│   ├── components/          Shared UI: top bar, amounts, balance label, search, empty state
│   └── theme/               Colours (incl. ledger credit/payment colours), type, theme
└── feature/
    ├── ledger/              Home / credit ledger tab
    ├── pricelist/           Price list tab
    └── settings/            Settings tab
docs/
├── ARCHITECTURE.md          Decisions (ADRs), data model, sync plan
└── PROGRESS.md              Checklist of done / remaining work
```

## Conventions

- **Money is always `Money` (paise in a `Long`).** Never `Float`/`Double`.
- **Balances are computed from transactions**, never stored and edited directly.
- **Financial records are never hard-deleted.** Corrections are reversal/adjustment entries.
- Feature code depends on repositories, never on DAOs directly.
- Each screen = `XScreen` (stateless UI) + `XViewModel` (state, from Phase 2).

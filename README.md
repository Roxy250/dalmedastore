# D Almeda Store — Credit Ledger (Android)

A lightweight, offline-first digital replacement for the shop's paper credit
notebook: customers, credit ("udhaar") entries, partial payments, a price list,
daily summaries, backups, and (later) sync across the shop's phones.

**Status:** Phase 1 verified on device; Phase 2 (customers) built — see [docs/PROGRESS.md](docs/PROGRESS.md).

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
./gradlew connectedDebugAndroidTest   # Room tests on a connected phone/emulator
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
├── data/
│   ├── db/                  Room AppDatabase, entities, DAOs
│   ├── customer/            Customer model, rules (phone/name/validation), repository
│   ├── ledger/              Entries, balance maths, report maths, LedgerRepository
│   ├── product/             Categories, products, rules, ProductRepository
│   └── photo/PhotoStore.kt  Customer photo capture, resize, storage, thumbnails
├── ui/
│   ├── AppRoot.kt           Scaffold + bottom navigation
│   ├── navigation/          Type-safe routes, NavHost, tab switching
│   ├── components/          Shared UI: top bar, amounts, balance label, search, empty state
│   └── theme/               Colours (incl. ledger credit/payment colours), type, theme
└── feature/
    ├── ledger/              Home tab: dashboard, customer list + search
    ├── entry/               Give credit / Receive payment / Correct, product picker
    ├── reports/             Daily closing, period totals, top balances
    ├── customer/            Add/edit customer, customer profile
    ├── pricelist/           Price list tab: products and categories
    └── settings/            Settings tab
docs/
├── ARCHITECTURE.md          Decisions (ADRs), data model, sync plan
└── PROGRESS.md              Checklist of done / remaining work
```

Room writes the database schema to `app/schemas/` on each build. Keep that
folder (and commit it if you use Git): it is needed to write and test migrations.

## Conventions

- **Money is always `Money` (paise in a `Long`).** Never `Float`/`Double`.
- **Balances are computed from transactions**, never stored and edited directly.
- **Financial records are never hard-deleted.** Corrections are reversal/adjustment entries.
- Feature code depends on repositories, never on DAOs directly.
- Each screen = `XScreen` (stateless UI) + `XViewModel` (state, from Phase 2).


## v0.8.0
- Any number of other prices per item, as chips.
- Bulk prices (cheaper per unit for bigger quantities) and a per-bill price change; discounts are shown on the bill.
- Settings → Bill format: A4 PDF or slim black-and-white receipt image.

## v0.7.3
- Locked screens stay quiet: edit controls are simply hidden.
- Items can have several prices (₹10 and ₹35 soap); billing asks which one.
- An item added while billing appears in the picker straight away.

## v0.7.2
- Mobile numbers: exactly 10 digits.
- Add a category straight from the product form.
- Lock / Unlock for the Price List and Billing (3-dot menu).
- Edit and delete bills (the customer ledger keeps the history).
- New PDF design; the footer shows payment details (UPI QR, UPI ID, note) set in Settings.
- Backup & restore to one file; pick Google Drive in the file picker.

## v0.7 — Billing
- Billing tab: pick customer + products (type 500g, 250ml), generate an A4 PDF bill, preview, share (WhatsApp/Gmail/…), save a copy, find old bills.
- Settings → Shop / Business Details feeds the PDF letterhead; Kannada product names print correctly (bundled Noto Sans Kannada, OFL).
- Language option now translates menus and buttons; product names stay exactly as saved.

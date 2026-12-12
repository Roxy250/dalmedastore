# Progress

Legend: [x] done and verified · [~] written, awaiting on-device verification · [ ] to do

## Phase 1 — Project setup, architecture, navigation, UI foundation

- [x] Gradle project (Kotlin DSL), version catalog, Gradle 8.11.1 wrapper
- [x] Dependencies: Compose BOM, Material 3, Navigation (type-safe), Room + KSP, DataStore, coroutines, desugaring
- [x] Release build: R8 minify + resource shrinking; debug build uses `.debug` app ID
- [x] `Money` type (paise, Indian formatting, strict parsing, overflow-safe) — **8 unit tests pass**
- [x] `TimeProvider` + date/time formatting in shop time zone — **3 unit tests pass**
- [~] Manifest, launcher icon (adaptive + API 24-25 fallback), backup rules
- [~] Theme: brand colours, light/dark, ledger credit/payment colours, typography
- [~] Navigation: bottom bar (Ledger, Price List, Settings), per-tab back stacks, bottom bar hidden on detail screens
- [~] Shared components: AppTopBar, EmptyState, AmountText, BalanceLabel, SearchField
- [~] Tab screens: Ledger home (empty state + colour key), Price List (empty state), Settings (About + build status)
- [x] README, ARCHITECTURE (ADRs, data model, sync plan), this checklist
- [x] GitHub Actions workflow to build + unit test on every push

**Verification note:** the `core/` package was compiled (warnings as errors) and
its unit tests run. The Android/Compose layer could not be compiled in the
development sandbox (no Android SDK access), so the first full build happens in
Android Studio or CI. Items marked [~] become [x] after that build and a run on a phone.

## Phase 2 — Local database, customers  ← NEXT
- [ ] Room `AppDatabase` v1 with `customers`, schema export, migration test scaffold
- [ ] `CustomerRepository` (add, edit, archive, search by name/phone, duplicate detection)
- [ ] Add/Edit customer screen with validation (phone normalisation, duplicate warning)
- [ ] Customer list on Ledger home with search
- [ ] Customer detail screen (contact info; balance/history wired in Phase 3)
- [ ] Optional photo (camera/gallery → app-private storage, compressed)
- [ ] DAO + repository tests

## Phase 3 — Credit ledger
- [ ] `ledger_entries` table (append-only), migration 1→2
- [ ] New credit / Receive payment flows (amount keypad, note, auto timestamp)
- [ ] Balance computed from entries; outstanding / advance / settled display
- [ ] Customer statement view (chronological, running balance)
- [ ] Correct/reverse entry with reason; audit trail visible
- [ ] Warnings: payment exceeding balance (advance), unusually large amounts

## Phase 4 — Price list
- [ ] Categories + products CRUD, search, price updates
- [ ] Product picker in credit entry, quantities, auto total, item snapshots

## Phase 5 — Dashboard & reports
- [ ] Home summary: total outstanding, customers owing, today's credit/payments
- [ ] Daily closing summary; weekly/monthly; top balances; filters
- [ ] PDF customer statement

## Phase 6 — Backup, restore, export
- [ ] Local backup file + restore (with validation), CSV/Excel export, share sheet

## Phase 7 — Sync
- [ ] Supabase project, auth, RLS; sync columns; WorkManager sync; pending indicator

## Phase 8 — Security & polish
- [ ] PIN / biometric lock, performance pass, accessibility, remove build-status card, release signing

# Progress

Legend: [x] done and verified · [~] written, awaiting on-device verification · [ ] to do

## Phase 1 — Project setup, architecture, navigation, UI foundation ✅
- [x] Gradle project, version catalog, wrapper, dependencies, R8 release config
- [x] `Money` (paise, Indian format, strict parsing) and `TimeProvider` — unit tested
- [x] Theme, ledger colours, bottom navigation with per-tab back stacks
- [x] Shared components, three tab screens, docs, CI workflow
- [x] **Verified:** built in Android Studio and run on a real phone (11 Dec 2026)

## Phase 2 — Local database, customers  ← CURRENT (awaiting on-device check)
- [~] Room `AppDatabase` v1: `customers` table, indexes, schema export to `app/schemas/`
- [~] `CustomerRepository`: create, update, archive/restore, search, duplicate lookup
- [x] Customer rules: Indian mobile normalisation, name cleaning, validation, LIKE escaping — **13 unit tests pass**
- [~] Ledger home: customer list, search by name or mobile, count, "Show archived" menu, empty states, Add customer button
- [~] Add/Edit customer form: validation messages, duplicate warning (open existing / save anyway), discard-changes guard, survives app being killed while camera is open
- [~] Customer photo: camera or gallery, EXIF rotation fixed, resized to 720px, app-private storage, cached thumbnails
- [~] Customer profile: photo, name, customer-since date, tap-to-call, address, notes, archive/restore
- [~] On-device Room tests: `CustomerDaoTest` (6 tests) — run `./gradlew connectedDebugAndroidTest`

**To verify Phase 2:** register customers with and without phone/photo, search by name and by
part of a number, try a duplicate phone, edit, archive, show archived, restore, take a photo with the camera.

## Phase 3 — Credit ledger  ← NEXT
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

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

## Phase 3 — Credit ledger  ← CURRENT (written in one batch with 4 & 5, awaiting on-device check)
- [~] `ledger_entries` + `ledger_entry_items` tables (append-only), migration 1→2 keeps Phase 2 customers
- [~] Give credit / Receive payment screen: customer picker, big amount field, note, back-dating, coloured Save
- [~] Double-tap Save can't record twice (entry id fixed per form)
- [~] Balance always computed from entries; outstanding / advance / settled labels
- [~] Customer history grouped by day with running balance; tap an entry for details
- [~] Correct (reverse + replacement) and Reverse, both need a reason; originals stay visible, crossed out
- [~] Warnings: payment bigger than balance (advance), amounts over ₹50,000
- [~] Send reminder (share text, e.g. WhatsApp)
- [x] Ledger maths, quantities, entry rules — unit tested (41 JVM tests pass in total)
- [~] On-device `LedgerRepositoryTest` (4 tests)

## Phase 4 — Price list
- [~] Categories: add, rename, remove (products stay, uncategorised)
- [~] Products: add, edit, remove, search, filter by category, unit chips, duplicate-name check
- [~] Product picker while giving credit; quantity −/+ or typed (0.5 kg works); auto total; name/price copied into the entry

## Phase 5 — Dashboard & reports
- [~] Home card: total outstanding, customers owing, advance, credit/received today; Owing filter
- [~] Reports: Today / Yesterday / This week / This month / Last month; totals, net, day-by-day
- [~] Highest balances (top 10); transaction list with type filter and search; share daily closing summary
- [~] Customer statement PDF (share/print)

**To verify Phases 3–5:** give credit to a customer, receive a partial payment, check the balance
(500 + 300 − 200 = 600); correct an entry and reverse one; add products in Price List and give credit
by picking them; open Reports (calendar icon on Ledger) and share today's summary; make a statement PDF.

## Update 0.6.0 — Kannada option and Aadhaar  ← CURRENT (awaiting on-device check)
- [~] Settings → Language: English (default) / ಕನ್ನಡ, saved, changes UI immediately, ignores phone language
- [~] Kannada: Give credit → ಬಾಕಿ, Receive payment → ಕಟ್ (buttons, entry screen, history, filters)
- [~] Optional Aadhaar on customer form: 12 digits, auto `XXXX XXXX XXXX`, red when invalid, blocked from saving, editable
- [~] Profile shows Aadhaar masked, tap to reveal; not in reminders or PDFs
- [~] Database v3 migration keeps all customers; `MigrationTest` added
- [x] Aadhaar rules unit-tested (49 JVM tests pass)

## Phase 6 — Backup, restore, export
- [ ] Local backup file + restore (with validation), CSV/Excel export, share sheet

## Phase 7 — Sync
- [ ] Supabase project, auth, RLS; sync columns; WorkManager sync; pending indicator

## Phase 8 — Security & polish
- [ ] PIN / biometric lock, performance pass, accessibility, remove build-status card, release signing

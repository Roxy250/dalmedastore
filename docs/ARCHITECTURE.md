# Architecture & Decisions

## Overview

Single-module Android app, layered:

```
feature/* (Compose screens + ViewModels)
        │  observes StateFlow, calls suspend functions
        ▼
data/repository (business rules: validation, balance maths, audit)
        │
        ▼
Room DAOs ── SQLite on device  ← source of truth, works fully offline
        │
        ▼ (Phase 7)
SyncWorker ⇄ cloud DB, Supabase recommended (push local outbox, pull remote changes)
```

The UI never waits on the network. Every write goes to Room first; sync
copies it to the cloud later.

## Decision records

### ADR-001 — Native Kotlin + Jetpack Compose
Android-only shop app; Compose is the current standard toolkit, needs no XML
layouts, and gives a small, fast APK. Cross-platform frameworks add a second
runtime for no benefit here.

### ADR-002 — Money as paise in `Long`
Floating point cannot represent ₹0.10 exactly. All amounts are integer paise
wrapped in the `Money` value class (zero runtime cost). Arithmetic uses
`Math.addExact` etc. so overflow throws instead of silently wrapping.
Display uses Indian grouping (₹1,23,456.50). Typed input is parsed strictly:
negatives, more than two decimals and malformed commas are rejected; one entry
is capped at ₹99,99,99,999.99.

### ADR-003 — Manual DI instead of Hilt
The app has a handful of repositories. A plain `AppContainer` created in
`Application.onCreate` is easy to read, has no annotation processing cost, and
is trivial to swap in tests. Revisit only if the graph grows a lot.

### ADR-004 — Single module
One `:app` module with package-level separation (`core`, `data`, `feature`,
`ui`). Multi-module builds pay off for large teams; here they would only slow
builds and add boilerplate.

### ADR-005 — Type-safe navigation with one nested graph per tab
Routes are `@Serializable` objects/classes, so arguments like `customerId` are
checked at compile time. Each tab has its own graph and its back stack is
saved/restored on tab switch. The bottom bar shows only on the three tab start
screens so entry forms get the full screen.

### ADR-006 — Fixed brand colours, ledger semantic colours
Dynamic (wallpaper) colour is off so every shop phone looks the same.
Credit given = red family, payment received = green family, applied through
`AppTheme.ledger` everywhere. Credit amounts show `+₹`, payments `−₹`.

### ADR-007 — Core library desugaring
`java.time` is used for all dates (reports need correct day/week/month
boundaries in shop time). Desugaring makes it available on API 24–25.

### ADR-008 — Injectable clock
All "now" values come from `TimeProvider`, so timestamps are testable and
"today" is always calculated in the shop's time zone, not UTC.

### ADR-009 — Android Auto Backup as a safety net only
The database is included in Android's own backup so an accidental uninstall
on a phone with Google backup enabled can recover it. The app's explicit
backup/restore/export (Phase 6) is the primary protection.

### ADR-010 — Duplicate customers: warn, don't block
Same mobile number or same normalised name shows a warning listing the
matches, with "Open" and "Save anyway". Family members often share one
phone, so a hard unique constraint on phone would stop real registrations.

### ADR-011 — Archive instead of delete
Customers are never deleted (ledger entries will reference them). Archived
customers are hidden from the list, can be shown from the menu, and restored.

### ADR-012 — Customer photos
Camera (via FileProvider, no CAMERA permission needed) or system photo picker.
Photos are rotated upright, resized to 720px JPEG and kept in app-private
`files/customer_photos/`. The database stores only the file name, so a restored
backup on a new phone (Phase 6) resolves photos correctly. A new file name is
used on every change so cached thumbnails never go stale.

### ADR-013 — Form state survives process death
On low-memory phones Android may kill the app while the camera is open. The
add/edit form mirrors its fields and staged photo into `SavedStateHandle`, so
the user returns to exactly what they typed.

### ADR-014 — Append-only ledger; corrections are reversal + replacement
Entries are never edited or deleted. Reverse writes a REVERSAL row (unique per original). Correct writes
a reversal and a new entry (`replaces_entry_id`) in one transaction. Balance = `SUM(delta_paise)`.
The entry id is created when the form opens, so a double-tapped Save is idempotent (also prepares sync).

### ADR-015 — Product snapshots and milli-quantities
Credit entry items copy product name, unit and price, so changing the price list never changes old bills.
Quantities are stored as thousandths (1000 = 1) so 0.5 kg or 250 g work without floating point.

### ADR-016 — Reports computed live, PDF via Android PdfDocument
Reports query entries by time range and sum in Kotlin (`ReportMath`, unit tested). No summary tables to
keep in sync. Statements use the built-in `PdfDocument` (no library), written to cache and shared.

### ADR-017 — Optional Aadhaar (schema v3)
Added at the shop's request. Optional, exactly 12 digits, stored without spaces, shown as `XXXX XXXX XXXX` while
typing. The profile shows it masked (`XXXX XXXX 1234`); tap to reveal. It is excluded from reminder messages,
PDF statements and (Phase 6) exports. Migration 2→3 is `ALTER TABLE ... ADD COLUMN`, existing customers keep NULL.
Note: the database is in Android Auto Backup (ADR-009), so Aadhaar is included there; revisit with encryption in Phase 8.

### ADR-018 — Language: English default, Kannada only for credit/payment wording
Choice is stored in SharedPreferences (`AppSettings`) and never follows the phone language. Kannada terms live in code
(`KannadaTerms`, not `values-kn`) so the system locale can't switch the UI. Only the credit/payment words change
(ಬಾಕಿ / ಕಟ್). Customer data, numbers and ₹ formatting stay as stored; the database is never translated.
Product names are shown exactly as entered (type them in Kannada if wanted).

## Data model (schema v3: customers, ledger entries, items, categories, products)

All primary keys are **UUID strings** generated on the device, so records
created offline on two phones never collide when synced (Phase 7).

```
customers                            -- Room v1 (Phase 2)
  id TEXT PK (UUID)        name TEXT            name_normalized TEXT (search/dup check)
  phone TEXT NULL (10-digit Indian mobile; duplicates warned, not blocked)
  address TEXT NULL        notes TEXT NULL      photo_file TEXT NULL (file name only)
  created_at INTEGER       updated_at INTEGER   archived INTEGER (0/1)
  aadhaar TEXT NULL (v3; optional, 12 digits, no spaces; sensitive, never shared/exported)

ledger_entries                       -- append-only; never UPDATEd or DELETEd
  id TEXT PK (UUID)
  customer_id TEXT FK → customers.id
  type TEXT  CREDIT | PAYMENT | ADJUSTMENT
  amount_paise INTEGER (> 0; sign comes from type, ADJUSTMENT may be ±)
  note TEXT NULL
  occurred_at INTEGER     created_at INTEGER     device_id TEXT
  reverses_entry_id TEXT NULL FK → ledger_entries.id   -- correction link
  reason TEXT NULL        -- required when reversing

ledger_entry_items                   -- products on a credit entry (Phase 4)
  id TEXT PK   entry_id TEXT FK   product_id TEXT NULL
  name_snapshot TEXT   unit_price_paise INTEGER   quantity INTEGER

categories (id, name, sort_order, archived)
products   (id, category_id, name, price_paise, unit, archived, updated_at)
```

**Balance** = Σ CREDIT − Σ PAYMENT ± Σ ADJUSTMENT for the customer, computed by
a SQL aggregate (indexed on `customer_id`), never stored as an editable field.

**Editing an entry** = insert a reversing entry (linked via
`reverses_entry_id`, with a reason) and, if needed, a new corrected entry.
History stays complete and auditable.

**Product snapshots:** a credit entry stores the product name and price *at the
time of sale*, so later price changes don't rewrite old bills.

## Offline-first & sync plan (Phase 7)

- Each table gets `updated_at`, `device_id`, `sync_state` (PENDING/SYNCED).
- Writes go to Room and mark rows PENDING; a WorkManager job pushes PENDING
  rows when online, then pulls rows changed since the last sync cursor.
- Ledger entries are immutable and UUID-keyed → syncing is a conflict-free
  union; duplicates are impossible because the same UUID upserts once.
- Customers/products are mutable → last-writer-wins on `updated_at`, with the
  previous version kept in an audit table.
- Backend access rules (Supabase Row Level Security, or Firestore rules) limit every row to the shop's account; devices
  sign in with a shop account.
- UI shows a pending-sync count/indicator.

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

## Update 0.6.0 — Kannada option and Aadhaar (awaiting on-device check)
- [~] Settings → Language: English (default) / ಕನ್ನಡ, saved, changes UI immediately, ignores phone language
- [~] Kannada: Give credit → ಬಾಕಿ, Receive payment → ಕಟ್ (buttons, entry screen, history, filters)
- [~] Optional Aadhaar on customer form: 12 digits, auto `XXXX XXXX XXXX`, red when invalid, blocked from saving, editable
- [~] Profile shows Aadhaar masked, tap to reveal; not in reminders or PDFs
- [~] Database v3 migration keeps all customers; `MigrationTest` added
- [x] Aadhaar rules unit-tested (49 JVM tests pass)

## Update 0.8.0 — Price variants, bulk prices, manual price, slim receipt  ← CURRENT (not yet compiled)
- [~] Other prices: no more 6-price limit (20), edited as removable chips
- [~] Bulk price per product ("from 3 kg ₹48, from 5 kg ₹46"), applies to the usual price only, whole line gets the tier price
- [~] Billing and credit entry: tap a line's price to change it for this bill only; "Use price list price" goes back
- [~] Discounts shown: struck-through list price, "Saved ₹x" per line, "You saved" under the total, Discount rows on the PDF and receipt
- [~] Bill and ledger lines keep the list price (schema v7); old rows show no discount
- [~] Settings → Bill format: A4 PDF (default) or slim black-and-white receipt image; the other is in the bill's ⋮ menu
- [~] Receipt image: narrow, pure black on white, wraps long names, height follows content, QR turned black and white, drawn from the saved bill
- [~] Database v7 migration; `MigrationTest` 6→7 and 1→7
- [x] Price engine, bulk rows and discount rules unit-tested (82 JVM tests pass)

## Update 0.7.3 — Quiet locks, several prices per item, new items in the picker
- [~] Lock banners removed: locked simply hides the edit controls, no message
- [~] Products can have other prices (₹10 and ₹35 soap): "Other prices" field in the product form; the picker asks "Which price?"
- [~] Same product at two prices makes two bill lines; same product and price merges
- [~] Item typed while billing is saved to the Price List (also when locked), linked to the bill line, shown as Added in the picker; search and category filters reset
- [~] A typed name that already exists adds the new price to that product instead of an error
- [~] Database v6 migration (`products.extra_prices`); `MigrationTest` 5→6 and 1→6
- [x] Price parsing unit-tested (72 JVM tests pass)

## Update 0.7.2 — Fixes, locks, bill edit/delete, payment footer, backup
- [~] Mobile number: exactly 10 digits (+91 / 0 prefix dropped while typing)
- [~] Product form: "Add new category" at the end of the category list
- [~] Price List and Billing: Lock / Unlock in the 3-dot menu (unlock asks to confirm)
- [~] Bills: Edit (ledger entry corrected, old one kept as reversed) and Delete (soft delete + credit reversed)
- [~] New A4 design: green letterhead band, big shop name, zebra table, total box
- [~] Footer = payment details (UPI QR, note, UPI ID), no repeated shop name / phone
- [~] Settings: shop UPI QR picture, UPI ID, payment note
- [~] Backup & restore as one zip through the Android file picker (Google Drive works), safety copy before restore
- [~] Database v5 migration; `MigrationTest` 4→5 and 1→5
- [x] Mobile / UPI rules unit-tested (70 JVM tests pass)

## Update 0.7.1 — Billing polish, quantities, custom items (compiled, tested by owner)
- [~] Photos: all 8 EXIF orientations handled (rotated and mirrored)
- [~] Products sold by kg/L/g/ml/dozen ask "How much?" (250 g, 500 g, 1 kg, 2 kg, or type 750g / 0.5); quick chips on each line; +/− steps 0.25 kg / 0.25 L
- [~] "Not in the list? Add an item" in the product picker (billing and credit entry): name, price, unit, quantity, optional save to Price List
- [~] Billing: picker opens right after choosing the customer; total and Generate always visible at the bottom; asks before discarding a bill; empty state
- [x] Quantity quick-pick and step rules unit-tested (67 JVM tests pass)

## Update 0.7.0 — Billing, PDF invoices, shop details
- [~] Billing tab (Ledger | Price List | Billing | Settings): customer, products, quantities like 500g/250ml, auto total
- [~] A4 PDF with letterhead, item table, total, thank-you footer, multi-page, Kannada names render
- [~] Preview, share sheet, save a copy, bill history (search), share again
- [~] Settings → Shop / Business Details (defaults 9980881206, Pelathije, Hirgana, Karkala); old bills unchanged
- [~] Language now translates menus/buttons; product names always as saved
- [~] Database v4 migration; `MigrationTest` 3→4 and 1→4
- [x] Quantity-unit and shop-rule logic unit-tested (62 JVM tests pass)

## Phase 6 — Backup, restore, export
- [x] Local backup file + restore (done in 0.7.2)
- [ ] CSV/Excel export, PDF customer statements

## Phase 7 — Sync
- [ ] Supabase project, auth, RLS; sync columns; WorkManager sync; pending indicator

## Phase 8 — Security & polish
- [ ] PIN / biometric lock, performance pass, accessibility, release signing

## Update 0.9.0 (not compiled in the authoring environment — build in Android Studio)
- Billing: typing a name and pressing Enter adds a new customer instantly, only when nothing matches; an exact existing name selects that customer. "+ Add customer" opens the form pre-filled. Toast confirms.
- Product picker is now a non-modal panel: half height below the "add to credit" card, full screen on swipe up or when search is tapped. Opening is delayed ~320 ms after choosing a customer so the keyboard and form settle first.
- Quick-add unknown item (name, optional quantity, price for the line); saved to the Price List without a unit.
- Customer form: centred photo with tap menu (take / gallery / remove); only the bottom Save button.
- Settings: shop profile card on top, Theme (Light / Dark / AMOLED), Language and Bill format as toggles, small version text at the bottom, build-status card removed.
- Next (0.10.0): product variants with optional barcodes (DB v8), barcode lookup in billing; scanner trial app first.

## Update 0.10.0 (not compiled in the authoring environment — build in Android Studio)
- DB v8: `product_variants` (label, price, optional barcode, sort order). Every product has at least one variant; the first is the default (its price is cached in `products.price_paise`). Old prices and "other prices" migrate automatically; old backups (v7 and older) are converted on restore.
- Barcodes: normalised (UPC-A stored as EAN-13), NULL when empty, unique among active products, wrong check digit only warns.
- Product form: variants editor (label, price, barcode, scan icon). Billing: choose a variant ("Name (Label)" is printed on bills), scan icon beside search (Google code scanner), Enter on 8+ digits looks up the barcode (works with Bluetooth/USB scanners), unknown barcode offers "Add item" with the barcode saved on it. Price List search also takes a scan.
- Bulk tiers apply only to the default variant.
- Tests: 87 JVM tests; instrumented migration test 7→8 added (needs `app/schemas/.../7.json` and `8.json` from a build).

# Changelog

All notable changes to NexusPOS will be documented in this file.

## Unreleased

## v1.13.2 (Build 11302)
### Firestore Optimization & Security
- **Paginated Sync Queries:** Delta and full cloud sync now read collections in cursor-paginated batches of 250 documents instead of pulling entire histories at once, cutting timeouts and memory spikes.
- **Bounded Realtime Listeners:** Live listeners now track recent windows (300 products/customers, 200 stock/khata entries, 150 sales/expenses, 100 held bills) while paginated delta sync catches older changes.
- **Atomic & Batched Writes:** Staff shop-code joins now commit org membership and user link in a single atomic `WriteBatch`; bulk sync uploads for products, sales, customers, and held bills batch up to 400 writes per commit (with per-document fallback); and business deletion cleans up all synced subcollections in chunked batches.
- **Cache-First Idempotency:** Append-only stock movements, khata entries, and expenses check local cache before issuing a server existence read, avoiding redundant reads during overlapping syncs.
- **Composite Indexes:** Added `firestore.indexes.json` (linked in `firebase.json`) for multi-field queries across audit logs, products, customers, held bills, expenses, stock movements, credit ledger, and sales.
- **Hardened Security Rules:** Blocked expired shop-code joins and third-party UID injection, prevented staff audit-log ownership spoofing, enforced strict field allow-lists (`hasAll`/`hasOnly`) and actor UID checks across all synced subcollections, and locked `createdAtMs` against mutation on updates.
### Cloud Connectivity & Sync Reliability
- **Network Stability & Single-Flight Sync:** Fixed false offline flips on multi-network devices using default network callbacks, debounced reconnect syncs, added single-flight mutexes to prevent duplicate sync stampedes, kept WorkManager uploads from cancelling mid-flight, and propagated listener/pull errors cleanly.
- **Zero-Data-Loss Watermarks & Queue Health:** Push watermarks now advance only when every upload succeeds; retry queue uses SQL-filtered ready batches, short-circuits after repeated failures, and coalesces background retry scheduling.

## v1.12.8 (Build 11208)
### UI & Accessibility Fixes
- **Minimum 48dp Touch Targets:** Fixed Debit/Credit toggle buttons in the ledger manual-entry dialog so they keep full `48.dp` height instead of being clamped to `44.dp`.
- **Expense Row Layout:** Reflowed expense rows so titles and amounts sit cleanly on the top line with metadata and Edit/Delete actions below, preventing narrow-screen title squeezing and uneven trailing padding.
- **Stock Adjustment Units:** Fixed `StockAdjustDialog` to display current stock balance in the base unit instead of the selected entry UOM, and reset entry UOM to base when tapping **Reset to 0**.
- **Overflow & Label Guards:** Added spacing and ellipsis guards on Finance Analytics hero (`Net Profit` / `Expenses · Loss`), Cash tab buttons, Suppliers hero/overdue badges, archived supplier rows, and Purchase Order headers/metadata; added `testTag`s on branch filter chips and export buttons.
- **AutoMirrored Icons:** Replaced deprecated `Icons.Rounded.*` usages with `Icons.AutoMirrored.Rounded.*` across updated screens.
### Accounting, Backup & Validation Fixes
- **Encrypted Backup & Cash Drawer:** Included `cash_drawer_movements` in encrypted org backups and tightened cash drawer `REVERSAL` queries to only deduct reversals of `PAYMENT`/`ADVANCE` entries.
- **GRN & Supplier Payables:** Prorated PO tax/discount across partial and full GRN deliveries and implemented multi-PO FIFO rollback when reversing supplier ledger entries.
- **Returns, POs & Customer Forms:** Fixed remaining paid/credit totals and `round2` refund math in return dialogs, variance rounding in cash reconciliation, variant cost/tax/discount/duplicate-line checks in PO forms, reversal hiding on already-reversed vendor entries, and opening due/advance validation in customer forms.

## v1.12.0 (Build 11200)
### POS & Checkout
- **Smart Customer Selector at Top of POS:** Added a smart search customer box at the top of the POS billing screen showing live Khata due balance, credit limit, loyalty tier, ranked search (name, phone, code, company), one-tap Walk-in reset, and quick customer creation.
- **Credit (Khata) Everywhere:** Added a **Credit** quick option to the mobile floating checkout bar and cart panel, plus an always-visible **Cash / UPI / Card / Credit** row in Checkout & Payment with inline customer selection.
- **Faster Checkout & Split Payments:** Tightened the checkout header so payment modes appear higher on screen, added one-tap **Fill** buttons for remaining split balances, field clear buttons, a live **Khata Balance Update** preview, and context-aware confirm labels (**Bill on Credit**, **Complete Split + Credit**, **Save Quotation**, **Save Order**, **Complete Sale**).
- **Cart, Grid, History & Receipts:** Added quantity steppers, quick `0%–20%` discount chips, live line-total/savings previews, and below-cost warnings in cart dialogs; quick `−` decrement buttons on POS grid cards; empty-state filter reset; live search and payment-mode badges (`CREDIT`, `SPLIT + CREDIT`, `UPI`, `CASH`, `CARD`) on Orders & History tabs; and a **Billed to Khata Credit** banner on receipts.

## v1.11.0 (Build 11100)
### Multi-Device Sync & Held Bills
- **Delta Sync & Background Retries:** Switched to incremental cloud listeners with per-branch server-timestamp watermarks, 15-minute WorkManager background sync with exponential-backoff retries, and transparent GZIP compression for large bills and held carts.
- **Field-Level Merge & Conflict Log:** Products and customers now merge non-overlapping metadata edits, preserve local photo/image paths, and log same-field collisions for review.
- **Shared Branch Held Bills:** Parked bills now sync across counters at the same branch with active/resumed/discarded tombstones (7-day lifecycle) plus updated Operations Hub and Sync Wizard status views.
- **Automatic Retention Pruning:** Periodically prunes synced queue entries after 7 days and resolved conflict logs after 30 days while keeping full financial ledgers intact.
### UI & Navigation
- **Dock, Welcome & Theme Polish:** Updated the bottom dock with an active pill wrapping icon + side label (inactive tabs icon-only), added a welcome screen, refined light/dark color palettes with softer light-mode surfaces, streamlined optional fields in popups/creation forms, and upgraded Held Orders UI.

## v1.10.0 (Build 11000)
### Performance & UI Improvements
- Faster startup and tab switching, preserved tab state, slimmer 54dp bottom dock, compact Home Dashboard and POS catalog, and lighter motion/charts while keeping 48dp touch targets.
### Features & Improvements
- Customer company name & staff-only identity title, automated credit-sale SMS with toggles, SMS preset editor & Help guides, and reorganized Settings dark-mode palettes.
### Bug Fixes
- Fixed missing `shopPhone` build error, wired store phone into receipt sharing, fixed SMS/Help unit test assertions, updated version metadata to v1.10.0 (11000), and switched button scaling to GPU-accelerated transforms.

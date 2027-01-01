# Changelog

All notable changes to NexusPOS will be documented in this file.

## Unreleased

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

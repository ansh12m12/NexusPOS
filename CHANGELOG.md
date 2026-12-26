# Changelog

All notable changes to **NexusPOS** are documented in this file.

## [1.0.0] — 2026-12-26

### Added
- **Offline-First Retail POS**: Grid/list billing counter, inline expandable variant chips, CameraX + ML Kit barcode/QR scanning, split tenders (Cash, Card, UPI, Credit), held orders, billing history, and PDF invoice export.
- **Custom Store UPI ID & QR Payments**: Configurable VPA and payee name in Settings with live QR generation and direct **Open Payment App** deep links (`upi://pay`).
- **Inventory, Batches & Suppliers**: SKU/barcode catalog, stock adjustments, movement ledger, Pharmacy Mode (batch/expiry alerts, expired-stock block, Schedule H/H1 dispense register), dedicated **Suppliers** workspace with PO & GRN flows.
- **Khata (Customer Credit Ledger) & Loyalty**: Append-only credit ledger, overdue ageing buckets, batch payment reminders, and optional QR Loyalty module.
- **Restaurant & Café Mode**: Optional table management, Dine-In / Takeaway / Delivery flows, and KOT / Kitchen Display System (KDS).
- **Reports, Finance & Insights**: On-device deterministic period comparisons, peak-hour blocks, category margins, expenses, and cash register reconciliation.
- **Multi-Business & RBAC**: Multiple businesses per account (Cloud and Local-Only), edit/switch/two-step delete flows, salted PBKDF2 staff PIN lock (optional toggle), and Security Audit Log.
- **Restructured Settings & Customizable Bottom Dock**: Four pinned tabs (**Store**, **Dock**, **Look**, **Admin**), live dock preview with pin/unpin & Up/Down reordering (up to 4 pinned items), smart **More** menu, 5 color palettes, Light/Dark/OLED modes, and reduced-motion support.
- **Branding & Production Essentials**: Custom NexusPOS geometric logo and adaptive launcher icons, multi-language support (EN / HI / GU), masked error diagnostics, ProGuard/R8 rules, Privacy Policy, Security Policy, MIT License, and GitHub Actions beta release automation.

<p align="center">
  <img src="docs/images/logo.png" alt="NexusPOS Logo" width="116" height="116" />
</p>

# NexusPOS

**Offline-first Android retail, restaurant POS, credit ledger, and inventory OS**

[![Version](https://img.shields.io/badge/version-1.0.0-0C614C?style=flat-square)](https://github.com/ansh12m12/NexusPOS/releases)
[![License](https://img.shields.io/badge/license-MIT-0C614C?style=flat-square)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%207.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/ansh12m12/NexusPOS)
[![Built with](https://img.shields.io/badge/built%20with-Kotlin%20%26%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://github.com/ansh12m12/NexusPOS)
[![Mode](https://img.shields.io/badge/mode-Offline--First-1F2937?style=flat-square)](https://github.com/ansh12m12/NexusPOS)

[GitHub Repository](https://github.com/ansh12m12/NexusPOS) · [Download Releases](https://github.com/ansh12m12/NexusPOS/releases) · [Report an Issue](https://github.com/ansh12m12/NexusPOS/issues) · [Privacy Policy](PRIVACY_POLICY.md)

NexusPOS is a fast, modern Android point-of-sale and store-management app for everyday counters, including grocery, apparel, electronics, pharmacy, and cafe businesses. It works completely offline using an on-device Room (SQLite WAL) database and supports optional Google Sign-In with Firebase Firestore sync for multi-business and multi-device backups.

## Screenshots

| Sign In & Offline Mode | Home Dashboard | Khata (Credit Ledger) | Business Settings |
|:---:|:---:|:---:|:---:|
| <img src="docs/images/screen_signin.png" alt="NexusPOS Sign In Screen" width="210" /> | <img src="docs/images/screen_home.png" alt="NexusPOS Home Dashboard" width="210" /> | <img src="docs/images/screen_khata.png" alt="NexusPOS Khata Credit Ledger" width="210" /> | <img src="docs/images/screen_settings.png" alt="NexusPOS Business Settings" width="210" /> |
| Google Sign-In or zero-account local mode | Live sales, credit, stock, and revenue pulse | Append-only dues, ageing, and reminders | UPI QR, tax profile, dock, and themes |

## Features

### Point of Sale and Payments

- Fast billing counter with grid/list toggle, live cart badge, barcode/QR camera scanner (CameraX + ML Kit), and optional scan-beep feedback.
- Inline product variants displayed as expandable chips directly inside parent product cards for rapid selection without popups.
- Split payments and receipts: cash, card, UPI, and credit tenders; thermal ESC/POS and PDF invoice export via Android `PdfDocument` and Storage Access Framework.
- Custom store UPI ID and QR payments: configure a VPA (GPay, PhonePe, Paytm, BHIM) in Settings, render payment QR codes at checkout and in reminders, and launch installed UPI apps with one tap.
- Held orders and billing history with quick resume and return support.

### Inventory, Batches, and Suppliers

- Complete product catalog with SKU, barcode, HSN/tax rates, MRP, wholesale price, unit/weight selling, stock adjustments, and movement ledger.
- Batch and expiry safeguards (Pharmacy Mode): expiry alerts, expired-stock blocking at billing, and Schedule H/H1 dispense register.
- Dedicated suppliers and procurement workspace: vendor profiles, credit terms, payables, purchase orders (PO), and goods received notes (GRN).

### Customer Credit Ledger and Loyalty

- Append-only credit ledger with overdue ageing buckets and accurate balance reconciliation.
- Payment reminders: one-tap WhatsApp/SMS payment links with configurable country code and templates.
- Optional QR loyalty module: customer points ledger, tiers, and reward redemptions.

### Restaurant and Cafe Mode

- Table floor management, dine-in/takeaway/delivery order flows, and kitchen order tickets (KOT) routed to a live kitchen display system (KDS) with open-ticket badges.

### Reports, Finance, and On-Device Analytics

- Deterministic on-device business insights: period revenue/profit deltas, peak-hour sales blocks, category margins, receivables ageing, and stock alerts computed locally with zero external analytics calls.
- Expenses and cash-register reconciliation: opening float, expected cash, actual count, variance tracking, and historical reconciliations.

### Multi-Business, Security, and Access Control

- Multiple businesses per account (Cloud and Local-Only mode): create, switch, edit profile details, or permanently delete a business with two-step confirmation.
- Role-based access control (RBAC): owner, manager, cashier, and inventory roles with optional 4-6 digit salted PBKDF2 counter PIN lock and full security audit log.
- Built-in diagnostics: local error and crash log viewer with automatic masking (emails, PINs, tokens, API keys, and full phone numbers redacted) and export support.

### Navigation, Customization, and Localization

- Customizable floating bottom dock: in **Settings > Dock**, preview the dock live, pin up to four major functions (`Home`, `POS`, `Stock`, `Khata`, `Suppliers`, `Restaurant`, `Reports`, `Loyalty`), reorder them with Up/Down controls, or reset to defaults.
- Smart More menu: compact floating menu listing unpinned major pages alongside **Settings**.
- Structured four-tab settings: `Store`, `Dock`, `Look`, and `Admin` with grouped cards, collapsible automation, and an **About** section linking directly to the repository, updates, issues, and privacy policy.
- Adaptive layout: floating ceramic bottom dock on phones and matching navigation rail on tablets/foldables (`>= 600dp`), honoring system reduced-motion preferences.
- Multi-language support: English, Hindi (हिन्दी), and Gujarati (ગુજરાતી).

## Tech Stack

- **Language and UI:** Kotlin, Jetpack Compose, Material Design 3
- **Architecture:** MVVM with `StateFlow`, `collectAsStateWithLifecycle`, and manual `AppContainer` DI
- **Local persistence:** Room (SQLite WAL), Jetpack DataStore Preferences
- **Scanning and QR:** CameraX, ML Kit Barcode Scanning, ZXing Core
- **Images:** Coil 2 (`AsyncImage` with preview-safe placeholders)
- **Cloud sync (optional):** Firebase Authentication (Google Sign-In via Credential Manager) and Cloud Firestore
- **PDF and printing:** Android `PdfDocument`, Storage Access Framework, Bluetooth ESC/POS printing
- **Testing:** JUnit 4, Robolectric, Jetpack Compose UI Test

## Getting Started

1. Clone the repository:

   ```bash
   git clone https://github.com/ansh12m12/NexusPOS.git
   cd NexusPOS
   ```

2. Open the project in Android Studio or download a prebuilt beta APK from [GitHub Releases](https://github.com/ansh12m12/NexusPOS/releases).
3. Choose **Continue Offline (Local Only)** to start billing immediately with zero cloud setup. All data remains on the device.
4. For optional cloud sync and Google Sign-In, or automated CI builds, see [GITHUB_SETUP.md](GITHUB_SETUP.md).

## Project Documentation

- [CHANGELOG.md](CHANGELOG.md) — Release history and recent changes
- [GITHUB_SETUP.md](GITHUB_SETUP.md) — Secrets and GitHub Actions APK release setup
- [PRIVACY_POLICY.md](PRIVACY_POLICY.md) — Permissions, storage, and privacy details
- [SECURITY.md](SECURITY.md) — Vulnerability reporting and secret hygiene
- [LICENSE](LICENSE) — MIT License

## License

Copyright © 2026 ansh12m12. Licensed under the MIT License. See [LICENSE](LICENSE) for full details.

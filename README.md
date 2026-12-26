<p align="center">
  <img src="docs/images/logo.png" alt="NexusPOS Logo" width="116" height="116" />
</p>

<h1 align="center">NexusPOS</h1>

<p align="center">
  <strong>Offline-first Android Retail, Restaurant POS, Credit Ledger &amp; Inventory OS</strong>
</p>

<p align="center">
  <a href="https://github.com/ansh12m12/NexusPOS/releases"><img src="https://img.shields.io/badge/version-1.0.0-0C614C?style=flat-square" alt="Version 1.0.0" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-0C614C?style=flat-square" alt="MIT License" /></a>
  <img src="https://img.shields.io/badge/platform-Android%207.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/built%20with-Kotlin%20%26%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin & Jetpack Compose" />
  <img src="https://img.shields.io/badge/mode-Offline--First-1F2937?style=flat-square" alt="Offline-First" />
</p>

<p align="center">
  <a href="https://github.com/ansh12m12/NexusPOS">GitHub Repository</a> ·
  <a href="https://github.com/ansh12m12/NexusPOS/releases">Download Releases</a> ·
  <a href="https://github.com/ansh12m12/NexusPOS/issues">Report Issue</a> ·
  <a href="PRIVACY_POLICY.md">Privacy Policy</a>
</p>

---

NexusPOS is a fast, modern Android point-of-sale and store management app built for everyday counters—from grocery, apparel, and electronics stores to pharmacies and cafés. It works completely offline using an on-device Room (SQLite WAL) database and supports optional Google Sign-In with Firebase Firestore sync for multi-business and multi-device backups.

Built and maintained by **[ansh12m12](https://github.com/ansh12m12/NexusPOS)**.

---

## Screenshots

| Sign In &amp; Offline Mode | Home Dashboard | Khata (Credit Ledger) | Business Settings |
|:---:|:---:|:---:|:---:|
| <img src="docs/images/screen_signin.png" alt="NexusPOS Sign In Screen" width="210" /> | <img src="docs/images/screen_home.png" alt="NexusPOS Home Dashboard" width="210" /> | <img src="docs/images/screen_khata.png" alt="NexusPOS Khata Credit Ledger" width="210" /> | <img src="docs/images/screen_settings.png" alt="NexusPOS Business Settings" width="210" /> |
| Google Sign-In or zero-account local mode | Live sales, credit, stock &amp; revenue pulse | Append-only dues, ageing &amp; reminders | UPI QR, tax profile, dock &amp; themes |

---

## Brand Identity

| Element | Specification |
|---|---|
| **App Name** | NexusPOS |
| **Author** | [ansh12m12](https://github.com/ansh12m12/NexusPOS) |
| **Tagline** | Offline-first POS, Credit Ledger & Retail OS |
| **Primary Brand Color** | Deep Emerald-Teal (`#0C614C`) |
| **Accent Facet** | Fresh Mint (`#6EE7B7`) |
| **Neutral Surface** | Warm Ceramic Ivory (`#FBF9F4`) |
| **App Icon** | Geometric interlocking **N** ribbon mark with adaptive launcher icon (`mipmap-anydpi-v26`) + circular/square density PNGs (`mdpi`–`xxxhdpi`) |
| **Themes** | 5 switchable palettes (Ceramic, Indigo, Emerald, Cobalt, Terracotta) with Automatic, Light, Dark, and OLED True-Black modes |

---

## Features

### Point of Sale (POS) & Payments
- **Fast billing counter** with grid/list toggle, live cart badge, barcode/QR camera scanner (CameraX + ML Kit), and optional scan beep feedback.
- **Inline product variants** displayed as expandable chips directly inside parent product cards for rapid selection without popups.
- **Split payments & receipts**: Cash, Card, UPI, and Credit tenders; thermal ESC/POS and PDF invoice export via Android `PdfDocument` and Storage Access Framework.
- **Custom Store UPI ID & QR Payments**: Configure your own VPA (GPay, PhonePe, Paytm, BHIM) in Settings, render live payment QR codes on checkout and reminders, and launch any installed UPI app directly with one tap.
- **Held orders & billing history** with quick resume and return support.

### Inventory, Batches & Suppliers
- **Complete product catalog** with SKU, barcode, HSN/tax rates, MRP, wholesale price, unit/weight selling, stock adjustments, and movement ledger.
- **Batch & expiry safeguards (Pharmacy Mode)**: Expiry alerts, expired-stock blocking at billing, and Schedule H/H1 dispense register.
- **Dedicated Suppliers & Procurement workspace**: Vendor profiles, credit terms, payables, Purchase Orders (PO), and Goods Received Notes (GRN).

### Customer Credit Ledger (Khata) & Loyalty
- **Append-only credit ledger** with overdue ageing buckets and accurate balance reconciliation.
- **Payment reminders**: One-tap WhatsApp/SMS payment links with configurable country code and templates.
- **QR Loyalty module** (optional): Customer points ledger, tiers, and reward redemptions.

### Restaurant & Café Mode (Optional)
- **Table floor management**, **Dine-In / Takeaway / Delivery** order flows, and **Kitchen Order Tickets (KOT)** routed to a live Kitchen Display System (KDS) with open-ticket badges.

### Reports, Finance & On-Device Analytics
- **Deterministic on-device Business Insights**: Period revenue/profit deltas, peak-hour sales blocks, category margins, receivables ageing, and stock alerts—computed locally with zero external analytics calls.
- **Expenses & Cash Register reconciliation**: Opening float, expected cash, actual count, variance tracking, and historical reconciliations.

### Multi-Business, Security & Access Control
- **Multiple businesses per account** (Cloud and Local-Only mode): Create, switch, edit profile details, or permanently delete a business with two-step confirmation.
- **Role-Based Access Control (RBAC)**: Owner, Manager, Cashier, and Inventory roles with optional 4–6 digit salted PBKDF2 counter PIN lock and full **Security Audit Log**.
- **Built-in Diagnostics**: Local error & crash log viewer with automatic masking (emails, PINs, tokens, API keys, and full phone numbers redacted) and export support.

### Navigation, Customization & Localization
- **Customizable Floating Bottom Dock**: In **Settings → Dock**, preview the dock live, pin up to 4 major functions (`Home`, `POS`, `Stock`, `Khata`, `Suppliers`, `Restaurant`, `Reports`, `Loyalty`), reorder them with Up/Down controls, or reset to defaults.
- **Smart More Menu**: Compact floating menu listing unpinned major pages alongside **Settings**.
- **Structured 4-Tab Settings**: `Store`, `Dock`, `Look`, and `Admin` with grouped cards, collapsible automation, and an **About** section linking directly to the repository, updates, issues, and privacy policy.
- **Adaptive Layout**: Floating ceramic bottom dock on phones and matching navigation rail on tablets/foldables (`>= 600dp`), honoring system reduced-motion preferences.
- **Multi-Language Support**: English, हिन्दी (Hindi), and ગુજરાતી (Gujarati).

---

## Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3
- **Architecture**: MVVM with `StateFlow`, `collectAsStateWithLifecycle`, and manual `AppContainer` DI
- **Local Persistence**: Room (SQLite WAL), Jetpack DataStore Preferences
- **Scanning & QR**: CameraX, ML Kit Barcode Scanning, ZXing Core
- **Images**: Coil 2 (`AsyncImage` with preview-safe placeholders)
- **Cloud Sync (Optional)**: Firebase Authentication (Google Sign-In via Credential Manager) & Cloud Firestore
- **PDF & Printing**: Android `PdfDocument`, Storage Access Framework, Bluetooth ESC/POS printing
- **Testing**: JUnit 4, Robolectric, Jetpack Compose UI Test

---

## Getting Started

1. Clone the repository:
   ```bash
   git clone https://github.com/ansh12m12/NexusPOS.git
   ```
2. Open it in Android Studio or download a prebuilt beta APK from **[GitHub Releases](https://github.com/ansh12m12/NexusPOS/releases)**.
3. Choose **Continue Offline (Local Only)** to start billing immediately with zero cloud setup—all data stays on device.
4. For optional **Cloud Sync & Google Sign-In** or automated CI builds, see [`GITHUB_SETUP.md`](GITHUB_SETUP.md).

---

## Project Documentation

- [`CHANGELOG.md`](CHANGELOG.md) — Release history & what's new
- [`GITHUB_SETUP.md`](GITHUB_SETUP.md) — Secrets & GitHub Actions APK release setup
- [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md) — Permissions, storage & privacy details
- [`SECURITY.md`](SECURITY.md) — Vulnerability reporting & secret hygiene
- [`LICENSE`](LICENSE) — MIT License

---

## License

Copyright © 2026 **ansh12m12** — Licensed under the **MIT License**. See [`LICENSE`](LICENSE) for full details.

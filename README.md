<p align="center">
  <img src="docs/images/logo.png" alt="NexusPOS Logo" width="112" height="112" />
</p>

<h1 align="center">NexusPOS</h1>

<p align="center">
  <strong>Offline-first Android Retail, Restaurant POS, Credit Ledger &amp; Inventory OS</strong>
</p>

NexusPOS is a fast, modern Android point-of-sale and store management app built for everyday counters—from grocery, apparel, and electronics stores to pharmacies and cafés. It works completely offline using an on-device Room (SQLite WAL) database and supports optional Google Sign-In with Firebase Firestore sync for multi-business and multi-device backups.

---

## Brand Identity

| Element | Specification |
|---|---|
| **App Name** | NexusPOS |
| **Tagline** | Offline-first POS, Credit Ledger & Retail OS |
| **Primary Brand Color** | Deep Emerald-Teal (`#0C614C`) |
| **Accent Facet** | Fresh Mint (`#6EE7B7`) |
| **Neutral Surface** | Warm Ceramic Ivory (`#FBF9F4`) |
| **App Icon** | Geometric interlocking **N** ribbon mark with receipt-notch vertex, adaptive launcher icon (`mipmap-anydpi-v26`) + circular/square density PNGs (`mdpi`–`xxxhdpi`) |
| **Themes** | 5 switchable palettes (Ceramic, Indigo, Emerald, Cobalt, Terracotta) with Automatic, Light, Dark, and OLED True-Black modes |

---

## Features

### Point of Sale (POS) & Payments
- **Fast billing counter** with grid/list toggle, live cart badge, barcode/QR camera scanner (CameraX + ML Kit), and optional scan beep feedback.
- **Inline product variants** displayed as expandable chips directly inside parent product cards for rapid selection without interrupting checkout.
- **Split payments & receipts**: Cash, Card, UPI, and Credit tenders; thermal/PDF invoice export via Android `PdfDocument` and Storage Access Framework.
- **Custom Store UPI ID & QR Payments**: Configure your own VPA (GPay, PhonePe, Paytm, BHIM) in Settings, render live payment QR codes on checkout and credit reminders, and launch any installed UPI app directly with one tap.
- **Held orders & billing history** with quick resume and return support.

### Inventory, Batches & Suppliers
- **Complete product catalog** with SKU, barcode, HSN/tax rates, MRP, wholesale price, unit/weight selling, stock adjustments, and movement ledger.
- **Batch & expiry safeguards (Pharmacy Mode)**: Expiry alerts, expired-stock blocking at billing, and Schedule H/H1 dispense register.
- **Dedicated Suppliers & Procurement workspace**: Manage vendor profiles, credit terms, payables, Purchase Orders (PO), and Goods Received Notes (GRN).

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
- **Multiple businesses per account** (both Cloud and Local-Only mode): Create, switch, edit profile details, or permanently delete a business with two-step confirmation.
- **Role-Based Access Control (RBAC)**: Owner, Manager, Cashier, and Inventory roles with optional 4–6 digit salted counter PIN lock and full **Security Audit Log**.
- **Built-in Diagnostics**: Local error & crash log viewer with privacy masking (emails, PINs, tokens, and full phone numbers redacted) and export support.

### Navigation, Customization & Localization
- **Customizable Floating Bottom Dock**: In **Settings → Dock**, preview the dock live, pin up to 4 major functions (`Home`, `POS`, `Stock`, `Khata`, `Suppliers`, `Restaurant`, `Reports`, `Loyalty`), reorder them with Up/Down controls, or reset to defaults.
- **Smart More Menu**: Compact floating menu listing unpinned major pages alongside **Settings**.
- **Structured 4-Tab Settings**: `Store`, `Dock`, `Look`, and `Admin` with grouped cards and collapsible automation options.
- **Adaptive Layout**: Floating ceramic bottom dock on phones and matching navigation rail on tablets/foldables (`>= 600dp`), honoring system reduced-motion preferences.
- **Multi-Language Support**: English, हिन्दी (Hindi), and ગુજરાતી (Gujarati).

---

## Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3
- **Architecture**: MVVM with `StateFlow`, `collectAsStateWithLifecycle`, and manual `AppContainer` dependency injection
- **Local Persistence**: Room (SQLite WAL), Jetpack DataStore Preferences
- **Scanning & QR**: CameraX, ML Kit Barcode Scanning, ZXing Core
- **Images**: Coil 2 (`AsyncImage` with preview-safe placeholders)
- **Cloud Sync (Optional)**: Firebase Authentication (Google Sign-In via Credential Manager) & Cloud Firestore
- **PDF & Printing**: Android `PdfDocument`, Storage Access Framework, Bluetooth ESC/POS printing
- **Testing**: JUnit 4, Robolectric, Jetpack Compose UI Test

---

## Getting Started

1. Clone this repository and open it in Android Studio (or build via GitHub Actions).
2. Run **Local-Only Mode** immediately with zero cloud configuration—all data stays on device.
3. For optional **Cloud Sync & Google Sign-In**, see [`GITHUB_SETUP.md`](GITHUB_SETUP.md) for configuring `app/google-services.json` and CI secrets.

> **Security note:** Never commit `google-services.json`, `firebase_applet_config.xml`, keystores, or service-account keys. All sensitive files are excluded via `.gitignore`.

---

## License

This project is licensed under the **MIT License**. See the [`LICENSE`](LICENSE) file for the full text.

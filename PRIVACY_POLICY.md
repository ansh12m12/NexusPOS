# Privacy Policy — NexusPOS

**Last updated:** December 26, 2026  
**Developer:** [ansh12m12](https://github.com/ansh12m12/NexusPOS)

NexusPOS is designed to run **offline-first** with strong respect for store and customer privacy.

## 1. Data Storage
- **Local-Only Mode:** All store data (products, sales, invoices, customers, suppliers, staff PIN hashes, and audit logs) is stored strictly on your device in a local Room (SQLite WAL) database. No account or internet connection is required.
- **Optional Google Sign-In & Cloud Sync:** If you choose to sign in with Google, your store records sync only to your configured Firebase Firestore workspace so you can manage multiple businesses or back up across devices.
- **Counter PINs:** Staff PINs are stored as salted PBKDF2 hashes—never as plain text.

## 2. Permissions Used
- **Camera:** Used only for on-device barcode and QR code scanning. Camera frames are not uploaded or recorded.
- **Internet & Network State:** Used only when optional Google Sign-In / Cloud Sync is active or when you tap an external link.
- **Bluetooth:** Optional, used only for connecting to thermal ESC/POS receipt printers.
- **SMS / WhatsApp / UPI Intents:** Messages and payment requests are prepared locally and opened in your chosen app only when you explicitly tap Send or Open Payment App.

## 3. Advertising & Tracking
NexusPOS contains **no ads**, **no third-party ad SDKs**, and **no behavioral tracking or telemetry**.

## 4. Error Logs & Diagnostics
Diagnostic logs recorded locally on device automatically redact emails, PINs, tokens, API keys, and full phone numbers before display or export to `Downloads/NexusPOS/`.

## 5. Contact & Questions
Open an issue on the project repository: [https://github.com/ansh12m12/NexusPOS/issues](https://github.com/ansh12m12/NexusPOS/issues).

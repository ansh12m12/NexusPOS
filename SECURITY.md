# Security Policy

## Reporting a Vulnerability
If you discover a security issue in **NexusPOS**, please report it responsibly via GitHub:
- Prefer [GitHub Security Advisories](https://github.com/ansh12m12/NexusPOS/security) (private report) if enabled.
- Alternatively, open a general issue without posting sensitive credentials or store data at [https://github.com/ansh12m12/NexusPOS/issues](https://github.com/ansh12m12/NexusPOS/issues).

## Secret Hygiene
- Never commit `app/google-services.json`, `app/src/main/res/values/firebase_applet_config.xml`, `debug.keystore`, `debug.keystore.base64`, `.env`, or any `firebase-adminsdk-*.json` service-account key.
- All local signing and Firebase config files are excluded via `.gitignore` and should be supplied through GitHub Actions Secrets for CI builds (see [`GITHUB_SETUP.md`](GITHUB_SETUP.md)).

## Security Practices in NexusPOS
- Salted PBKDF2 counter PIN hashing with Role-Based Access Control (Owner, Manager, Cashier, Inventory).
- Immutable append-only audit log and ledger entries.
- Local-only mode with zero mandatory cloud dependency.
- Automatic masking of emails, PINs, tokens, API keys, and full phone numbers in diagnostic error reports.

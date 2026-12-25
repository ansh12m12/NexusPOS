# GitHub & Automated Build Setup (NexusPOS)

## Important Security Rule
Never commit real secret files to GitHub:
- **Never commit** `firebase-adminsdk-*.json` or any service-account private key. Android apps do **not** use Admin SDK keys—those stay strictly on servers or inside CI secrets.
- `app/google-services.json`, `app/src/main/res/values/firebase_applet_config.xml`, `debug.keystore`, `debug.keystore.base64`, `.env`, local databases, and APKs are all excluded by `.gitignore`.

## What to Add in GitHub Secrets
Open your GitHub repository → **Settings → Secrets and variables → Actions → New repository secret**:

| Secret Name | Value | Required? |
|---|---|---|
| `GOOGLE_SERVICES_JSON` | Full JSON contents of your `app/google-services.json` (see `app/google-services.json.example` for format). | Recommended for Firebase Auth & Firestore |
| `FIREBASE_APPLET_CONFIG_XML` | Full XML contents of your `app/src/main/res/values/firebase_applet_config.xml` (see `app/firebase_applet_config.xml.example`). | Recommended for named Firestore DB ID |
| `DEBUG_KEYSTORE_B64` | Base64 string of your debug keystore (so Google Sign-In SHA-1 stays consistent across CI builds). | Optional (workflow auto-generates a temp keystore if omitted) |

> **Tip**: If Copilot asked for a "Firebase secret JSON" for **App Distribution** or **Firebase Hosting**, store that service-account JSON strictly as a GitHub Secret (e.g. `FIREBASE_SERVICE_ACCOUNT`)—never as a file inside this project.

## If Any File Was Pushed Earlier
Run these commands locally so Git stops tracking previously committed files (without deleting them from your computer):
```bash
git rm --cached app/google-services.json debug.keystore.base64 2>/dev/null || true
git rm --cached app/src/main/res/values/firebase_applet_config.xml 2>/dev/null || true
git commit -m "chore: stop tracking local Firebase and signing files"
```
If a **service-account private key** (`firebase-adminsdk-*.json`) was ever committed, revoke and rotate it immediately in Google Cloud Console → IAM & Admin → Service Accounts.

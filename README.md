# VEXORA — SMART BUSINESS MANAGEMENT

**Your Business. One Smart Platform.**

Native Android application (Kotlin, Jetpack Compose, Material 3, MVVM) with
Firebase Authentication, Cloud Firestore and a Room offline cache.
Android only for the first release — this is not a web app.

![VEXORA logo](assets/vexora-logo.png)

Brand: Premium Electric Blue · Metallic Silver · Chrome · Orange · Gold.
Official VEXORA 3D logo assets live in `assets/`
(`vexora-logo-original.jpg`, transparent `vexora-logo.png`, emblem
`vexora-mark.png`); the launcher icon is generated from the official logo.

## What is included (v1.6.0)

1. Professional VEXORA app icon (adaptive + legacy mipmaps)
2. Premium animated splash screen
3. Welcome screen
4. Login screen (email/password, show/hide password, forgot password)
5. Google Sign-In (Credential Manager → Firebase Auth)
6. Company registration (3 steps)
7. Business type selection (Retail, Wholesale, Inventory/Warehouse,
   Restaurant, Services, Manufacturing, Pharmacy, Salon, Other)
8. Admin account creation (the creator becomes **Owner / Admin**)
9. Firebase Authentication architecture
10. Secure multi-tenant database foundation (Tenant ID isolation)
11. Role-based access architecture
    (Owner/Admin, Admin, Manager, Staff, Viewer + permission matrix)
12. Dashboard showing company, role, Tenant ID and modules filtered by
    the signed-in user's permissions
13. **Inventory** — items, categories, stock adjust, low-stock alerts
14. **Customers** — ledger, opening balance, dues, record payments
15. **Sales / POS** — billing from inventory (stock auto-decrements),
    sequential invoices (INV-0001…), discount/tax, credit dues,
    shareable receipt, void sale with stock restore
16. **Staff & Roles** — member list, email invites (invited staff join
    automatically on login/registration), role change, deactivate, remove
17. **Reports** — today/month sales, dues, stock value, 7-day chart,
    top items, payment breakdown, date-range filter
18. **Settings** — company profile edit (cascading country/state/district),
    my profile, app info, sign out
19. Cascading Country → State → District selection in registration
    (India districts and UAE emirates embedded)
20. **Receipt printing** — ESC/POS thermal printer over Bluetooth (paired
    devices) or Wi-Fi/LAN (IP:9100), 58/80 mm paper, auto-print after
    saving a bill, reprint from sale detail, test print in
    Settings → Printer
21. **Tax-ready, global** — built-in standard tax name/rate dataset for
    100+ countries (UAE VAT 5%, India GST 18%, Saudi VAT 15%, EU 17–27%,
    Qatar/Kuwait/USA 0% editable…). Company toggle **"I have a Tax Number
    (TRN/GSTIN)"**: off = plain bills with no tax line; on = Tax ID +
    country default rate (always editable, standard-rate suggestion only).
    Per-item tax %, per-bill **Apply tax** toggle, tax breakup on printed
    and shared receipts (India CGST/SGST vs IGST split by customer state),
    buyer Tax ID on customers, tax-collected totals in Reports
22. **Global multi-language** — 27 languages (English, Tamil, Arabic,
    Hindi, Malayalam, Telugu, Kannada, Bengali, Urdu, Spanish, French,
    Portuguese, Indonesian, German, Turkish, Russian, Chinese, Japanese,
    Korean, Thai, Vietnamese, Filipino, Nepali, Sinhala, Pashto, Persian,
    Swahili) with full UI translation and RTL layout for Arabic/Urdu/
    Pashto/Persian. Pick in Settings → Language (each language shown in
    its own script, plus System default); registration suggests the
    language from the selected country. Thermal receipts still print in
    English (printer limit)
23. **New flat logo** — blue/gold V-arrow icon for launcher/headers,
    full lockup on splash and welcome
24. **PDF receipt sharing** — Share receipt generates a professional A4
    PDF invoice (navy/gold branding, logo, items table, tax breakup,
    highlighted grand total, VOID watermark, multi-page) and shares it
    via WhatsApp/email/Drive; Share as text remains as fallback
25. **Purchases & Suppliers** — supplier ledger with payable balance and
    payments, New Purchase (PUR-0001…) that increases stock, updates item
    cost price to the latest purchase price and tracks supplier dues,
    void purchase (blocked when stock already sold), purchases/payables
    cards in Reports. MANAGE_PURCHASES permission (Owner/Admin/Manager/
    Staff; Viewer no access)
26. **Item expiry dates** — optional expiry per item, EXPIRED / EXPIRING
    SOON (30 days) badges in inventory, "Expiring soon" filter
27. **Sales Return / Replacement** — from sale detail: return items
    (max sold minus already returned) as Replacement (same item), Refund
    (due reduced first, then cash) or Exchange (different item, price
    difference payable/refund), with reason + condition (resaleable back
    to stock; damaged/expired not), RET-0001 records and returns history
    on the sale

## Preview mode vs Firebase mode

The project builds and runs **before** Firebase is configured:

- **Preview mode** (no `app/google-services.json`): company creation works
  locally on the device (Room only), clearly labelled in the UI. The typed
  password is never stored anywhere.
- **Firebase mode** (real `google-services.json` added): email/password and
  Google accounts, cloud tenant provisioning, Firestore sync, multi-device
  login.

No Firebase credentials or API keys are hardcoded anywhere in this repo.
`app/google-services.json` and `local.properties` are git-ignored.

## Multi-tenant data model

Every business record belongs to exactly one tenant and carries its
`tenantId`. Firestore layout:

```
tenants/{tenantId}                    company document
tenants/{tenantId}/users/{uid}        membership + role inside the tenant
users/{uid}                           pointer: tenantId + role
tenants/{tenantId}/inventory/...      business modules, always under the tenant
tenants/{tenantId}/customers/...
tenants/{tenantId}/sales/...
tenants/{tenantId}/payments/...
tenants/{tenantId}/suppliers/...      supplier ledger (payable balance)
tenants/{tenantId}/supplierPayments/...
tenants/{tenantId}/purchases/...      stock-in purchases (PUR-0001…)
tenants/{tenantId}/returns/...        sales returns/replacements (RET-0001…)
tenants/{tenantId}/invites/...
tenants/{tenantId}/meta/counters      invoice/purchase/return counters
inviteLookup/{email}                  pending staff invite (only that email reads it)
```

`firestore.rules` enforces isolation: a user can only read/write under a
tenant where an active membership document exists; VIEWER is read-only;
only admins manage users; only the owner can delete the tenant.
Room tables are likewise indexed/scoped by `tenantId`.

## Firebase setup (one time)

1. Create a project at <https://console.firebase.google.com>.
2. Add an Android app with package name **`com.vexora.app`**.
3. Download **`google-services.json`** and place it in `app/`
   (do not commit it).
4. In Firebase console → Authentication → Sign-in method, enable
   **Email/Password** and **Google**.
5. Add your SHA-1 (and SHA-256) signing fingerprints to the Android app in
   Firebase project settings — required for Google Sign-In.
   Debug SHA-1: `./gradlew signingReport`
6. Create a Cloud Firestore database, then deploy the rules:
   `firebase deploy --only firestore:rules` (uses `firestore.rules`).
7. Rebuild. The google-services Gradle plugin is applied automatically
   when `app/google-services.json` exists, and the Google Sign-In web
   client ID is read from the generated `default_web_client_id` string.
   To override it, set `GOOGLE_WEB_CLIENT_ID` in `local.properties`
   (see `local.properties.example`) or the environment.

## Build

Requirements: JDK 17+, Android SDK 36.

```bash
./gradlew testDebugUnitTest   # unit tests (roles, validators)
./gradlew assembleDebug       # debug APK
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Release signing is supplied by the owner via environment variables
(`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`); no
keystore is committed.

## GitHub Actions

`.github/workflows/android.yml` runs unit tests and builds the debug APK
on every push/PR to `main`, uploading it as the `vexora-debug-apk`
artifact. To build with Firebase in CI, add a repository secret
`GOOGLE_SERVICES_JSON_BASE64` containing `base64 -w0 app/google-services.json`.

## Project structure

```
app/src/main/java/com/vexora/app/
  MainActivity.kt, VexoraApp.kt
  core/model/Models.kt            Tenant, UserProfile, roles, permissions
  data/local/LocalDatabase.kt     Room entities/DAO (tenant-scoped)
  data/repository/VexoraRepository.kt
                                  Firebase Auth + Firestore provisioning,
                                  Google token login, preview mode
  ui/theme/Theme.kt               Brand colours + Material 3 theme
  ui/components/Components.kt     Logo, gradient buttons, text fields
  ui/screens/                     Splash, Welcome, Login, Register, Dashboard
  ui/navigation/VexoraNav.kt      Navigation graph
  ui/AppViewModel.kt              MVVM state holder
firestore.rules                   Tenant isolation security rules
docs/ARCHITECTURE.md              Architecture notes
```

Package: `com.vexora.app` · minSdk 26 · compileSdk/targetSdk 36 · version 1.7.0 (9)

## v1.7.0 world-class POS

Barcode field + scan-to-bill (installed scanner app intent; manual entry
always works), quick/favourite items, retail/wholesale price toggle,
hold/resume bills, split payment (cash/card/UPI/bank), expenses module,
day closing Z report (share/print), loyalty points (earn + redeem,
configurable in Settings, off by default), low-stock/expiring dashboard
alerts, share VEXORA referral, in-app privacy policy (EN/TA/AR) and
account deletion (Settings > Delete my account; owner deletion removes
the company and all its data).

## Play Store readiness / data safety

- targetSdk 36, minSdk 26. No ads, no data selling.
- Data collected: account (name, email, company details) and the
  business records the user creates (inventory, sales, purchases,
  customers, suppliers, expenses). Stored in Firebase Auth + Firestore
  with tenant isolation; only company members can access company data.
- Account + data deletion is available in-app (Settings).
- Release signing: set `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`,
  `KEY_PASSWORD` in environment or `local.properties` (git-ignored), then
  `./gradlew bundleRelease`. No keystore/password is committed.
- Firebase Analytics is not bundled in this build (dependency not
  available offline); add `firebase-analytics` + enable Analytics in
  Firebase before relying on usage metrics.
- Firestore rules: generic tenant module match covers new `expenses`
  collection; republish `firestore.rules` for the account self-delete
  rules added in v1.7.0.

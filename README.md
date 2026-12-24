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

## What is included (v1.0.0 foundation)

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
12. Foundation dashboard showing company, role, Tenant ID and modules
    filtered by the signed-in user's permissions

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
tenants/{tenantId}/inventory/...      future modules, always under the tenant
tenants/{tenantId}/sales/...
tenants/{tenantId}/customers/...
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

Package: `com.vexora.app` · minSdk 26 · compileSdk/targetSdk 36 · version 1.0.0 (1)

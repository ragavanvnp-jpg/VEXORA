# VEXORA Architecture

**SMART BUSINESS MANAGEMENT — Your Business. One Smart Platform.**

## Layers (MVVM)

- **UI (Compose + Material 3):** Splash, Welcome, Login, Register
  (company → business type → admin), Dashboard. Screens are stateless
  renderers of `AppUiState`.
- **ViewModel:** `AppViewModel` holds `StateFlow<AppUiState>` (session,
  loading, error/info, Firebase configured) and delegates all work to the
  repository.
- **Repository:** `VexoraRepository` is the single entry point for
  authentication and tenant provisioning. It hides Firebase vs local
  preview mode from the UI.
- **Data:** Firebase Authentication (email/password + Google via
  Credential Manager), Cloud Firestore (tenant documents), Room
  (offline cache + session restore).

## Tenant isolation

- Tenant ID format: `tenant_<20 hex chars>`, generated at registration.
- All Firestore business data lives under `tenants/{tenantId}/...` and
  every document carries the matching `tenantId` field (enforced by
  `firestore.rules`).
- Membership is `tenants/{tenantId}/users/{uid}` with a `role` and
  `active` flag; `users/{uid}` is a pointer used at login to find the
  tenant. Login verifies the profile is active before caching a session.
- Room rows are scoped/indexed by `tenantId`; the session row stores the
  active tenant + uid + auth mode. Passwords are never stored locally.

## Roles & permissions

`OWNER_ADMIN > ADMIN > MANAGER > STAFF > VIEWER`
(`core/model/Models.kt`, `RolePermissions`). The dashboard shows modules
only when the role has the module's permission; Firestore rules enforce
the same boundaries server-side (VIEWER read-only, admins manage users,
owner deletes tenant). A user can never grant a role above their own.

## Registration flow

1. Company details → 2. Business type → 3. Admin account.
   In Firebase mode this creates the Auth user, then one atomic batch:
   `tenants/{id}`, `tenants/{id}/users/{uid}` (OWNER_ADMIN),
   `users/{uid}`. In preview mode the tenant + owner profile are saved
   to Room only and the UI labels the session PREVIEW MODE.

## Security notes

- No hardcoded Firebase credentials/API keys; `google-services.json` is
  git-ignored and supplied locally or via the CI secret
  `GOOGLE_SERVICES_JSON_BASE64`.
- Google Sign-In uses Credential Manager; the ID token is exchanged for
  a Firebase credential. The web client ID comes from the generated
  `default_web_client_id` resource or a local override.
- Release signing keys come from environment/CI secrets only.

## Next modules (plug into the dashboard)

Inventory, Sales/POS, Customers, Staff invites, Reports — each as
`tenants/{tenantId}/<module>` collections + Room cache tables scoped by
`tenantId`, gated by the existing permission matrix.

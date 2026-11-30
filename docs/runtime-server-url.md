# Runtime server URL configuration (mobile)

**Status:** planned — not implemented yet.
**Scope:** Android app (`mobileapp`). Web is unaffected.

Make the backend server URL configurable at runtime, keeping the build-time URL
as the default.

## Current state

- `app/build.gradle.kts` defines `val baseUrl = "https://my.cashbookbd.com/api/"`
  and exposes it as `BuildConfig.BASE_URL` (buildConfigField, several build
  types). Keep this exactly as it is — it becomes the **DEFAULT**.
- Branding (logo, launcher icon) is chosen at build time from the URL's
  subdomain (`tenantKey` → `src/tenants/<key>/res`). Do NOT change this
  mechanism.
- `BuildConfig.BASE_URL` is read directly in many places, not only Retrofit.
  Find every usage first:

  ```bash
  grep -rn "BASE_URL" app/src/main
  ```

  Known files: `data/remote/NetworkModule.kt`, `AdminNotificationsApiService.kt`,
  `ReportApiService.kt`, `TransactionApiService.kt`, `core/VoucherImages.kt`,
  `ui/customer/CustomerPhoto.kt`, `report/ReportConfig.kt`,
  `report/ReportEndpoints.kt`, `sdk/CashbookSdk.kt`,
  `ui/reports/ChallanPrintScreen.kt`, `ui/asset/AssetLabelsPrintScreen.kt`,
  `applist/AppLists.kt`, `navigation/AppNavigation.kt`, `ui/login/LoginScreen.kt`.
- `NetworkModule` has a local-dev DNS override (`VhostDns` / `LOCAL_HOST_IP`) for
  `BASE_URL`'s host — it must keep working for the default URL.

## What to build

### 1. ServerConfig (single source of truth)

- Persist an optional override URL (DataStore, or the app's existing preference
  storage if there is one — reuse it).
- `currentBaseUrl` = saved override `?:` `BuildConfig.BASE_URL`. Expose it
  synchronously (cached in memory, loaded at app start) plus as a Flow.
- `setServerUrl(url)` and `resetToDefault()`.
- Replace **every** direct `BuildConfig.BASE_URL` read in app code with
  `ServerConfig.currentBaseUrl` (images, report URLs, print screens, SDK, etc.),
  so nothing keeps pointing at the old server.

### 2. Input normalization

- Accept a full URL (`https://aft.cashbookbd.com/api/`) or just a company code
  (`aft`) → expand to `https://<code>.cashbookbd.com/api/`.
- Trim spaces, force a trailing `/api/`, lowercase the host.
- Allow only `https`. Allow `http` only in debug builds (for
  `cashbook_api.test`).

### 3. Networking

- Retrofit's baseUrl is fixed at creation. Add an OkHttp interceptor that
  rewrites scheme/host/port of each request to `ServerConfig.currentBaseUrl`
  (keep path and query). Keep the original Retrofit baseUrl =
  `BuildConfig.BASE_URL`.
- Do not break the existing `VhostDns` / `LOCAL_HOST_IP` behavior.

### 4. Validation before saving

- Before saving a new URL, make a lightweight request to it (use an existing
  public/unauthenticated endpoint; if none exists, try the login endpoint and
  treat any HTTP response from the server, even 401/422, as "reachable", but
  treat DNS/connection/SSL errors and non-JSON HTML pages as invalid).
- Show a loading state and a clear error message on failure; do not save on
  failure.

### 5. UI

- Login screen: show the current server (e.g. "সার্ভার: my.cashbookbd.com") with a
  "সার্ভার পরিবর্তন / Change server" link that opens a dialog. In the dialog: a
  text field pre-filled with the current URL, "Save", "Reset to default",
  "Cancel".
- Settings screen (wherever app settings live; find it via `AppNavigation.kt`):
  the same option.
- No separate first-launch screen: on first launch the default is used silently.
- Use the app's existing i18n system for all strings (English + বাংলা) — follow
  how other strings are translated in this repo; do not hard-code text.

### 6. Switching servers safely

- If the URL actually changes while logged in: log the user out, clear auth
  token, cached user/company data, and any Room/disk caches that belong to the
  old server. Then go to the login screen.
- A token from one server must never be sent to another server.

## Constraints

- Do not touch the tenant branding / `prepareTenantRes` logic in
  `build.gradle.kts`.
- Keep changes minimal and consistent with the existing architecture (DI style,
  ViewModel patterns, Compose style already used).
- No new third-party libraries unless DataStore is not already present (then add
  `androidx.datastore:datastore-preferences` only).

## Done when

- The project builds (`./gradlew assembleDebug`) with no new warnings related to
  these changes.
- With no override: the app behaves exactly as before.
- Entering `aft` in the dialog → validates → saves
  `https://aft.cashbookbd.com/api/` → logs out → login and all API calls, images
  and report/print URLs go to the aft server.
- "Reset to default" returns to `BuildConfig.BASE_URL`.
- An invalid URL shows an error and changes nothing.
- `grep` shows no remaining `BuildConfig.BASE_URL` reads outside `ServerConfig`
  and `NetworkModule`'s Retrofit builder.

## Final deliverable

Give a short summary of the files changed and anything that could not be
verified.

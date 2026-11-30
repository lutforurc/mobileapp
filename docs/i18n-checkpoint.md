# i18n checkpoint — 2026-11-30 (b)

This marks the state of the Bangla/English work so the next pass starts exactly
here.

- Full notes and the machine-readable twin live in the web repository:
  `cashbookbd_react/docs/i18n-checkpoint.md` and
  `cashbookbd_react/docs/i18n-checkpoint.json`.
- Git tag on both repositories: `i18n-checkpoint-2026-11-30b`
  (web `Reseller-ui`, mobile `main`); supersedes `i18n-checkpoint-2026-11-30`.

## Current shape

| What | Where |
| --- | --- |
| English keys (source) | `cashbookbd_react/src/locales/en/common.json` |
| Bangla values (source of truth) | `cashbookbd_react/src/locales/bn/common.json` |
| Mobile asset (generated, committed) | `app/src/main/assets/i18n_bn.json` |

- Web dictionary: **3762** keys; mobile asset: **3254** entries.
- The mobile app draws every screen's `Text` through
  `ui/components/LocalizedText.kt` → `NavigationLabels` → asset dictionary, and
  Bangla mode also draws digits/dates in Bangla.
- English mode bypasses the dictionary and shows the original strings.

## To continue

1. Add the key to both web locale files.
2. `npm run i18n:check` (web) and `npm run i18n:mobile` (web) — or
   `node scripts/sync-i18n.mjs` here.
3. Rebuild both apps.
4. Update the counts in this file and in the web checkpoint, then tag again.

See [`docs/i18n.md`](./i18n.md) for the workflow details.

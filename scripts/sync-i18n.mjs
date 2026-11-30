import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

/**
 * Pulls the ONE English → Bangla table into the app's asset.
 *
 * The web client's `src/locales/bn/common.json` is the source of truth. Edit a
 * label there (or with the web running), then run this and commit the asset:
 *
 *     node scripts/sync-i18n.mjs
 *
 * The web checkout defaults to the sibling folder (`../cashbookbd_react`); set
 * WEB_APP_DIR to point somewhere else. The app reads the asset once at start
 * (see core/UiDictionary.kt), so a translation added to the shared table reaches
 * every screen that draws that exact word.
 */
const here = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(here, '..');

const WEB_APP_DIR = process.env.WEB_APP_DIR || path.resolve(repoRoot, '..', 'cashbookbd_react');
const SOURCE = path.join(WEB_APP_DIR, 'src/locales/bn/common.json');
const TARGET = path.join(repoRoot, 'app/src/main/assets/i18n_bn.json');
const NAMESPACES = ['menuLabel', 'tabLabel', 'uiLabel', 'reportLabel'];

if (!fs.existsSync(SOURCE)) {
  console.error(`Source dictionary not found at ${SOURCE}. Set WEB_APP_DIR to the web checkout.`);
  process.exit(1);
}

const bn = JSON.parse(fs.readFileSync(SOURCE, 'utf8'));
const table = {};
for (const ns of NAMESPACES) {
  const dict = bn[ns];
  if (!dict || typeof dict !== 'object') continue;
  for (const [key, value] of Object.entries(dict)) {
    if (typeof value === 'string' && value.trim() !== '') table[key] = value;
  }
}

const previous = fs.existsSync(TARGET) ? JSON.parse(fs.readFileSync(TARGET, 'utf8')) : {};
const added = Object.keys(table).filter((key) => !(key in previous));
const removed = Object.keys(previous).filter((key) => !(key in table));

fs.mkdirSync(path.dirname(TARGET), { recursive: true });
fs.writeFileSync(TARGET, `${JSON.stringify(table)}\n`);

console.log(
  `i18n: ${Object.keys(table).length} entries — ${added.length} added, ${removed.length} removed.`,
);
if (added.length) console.log(`  added: ${added.slice(0, 12).join(' | ')}${added.length > 12 ? ' …' : ''}`);
if (removed.length) console.log(`  removed: ${removed.slice(0, 12).join(' | ')}${removed.length > 12 ? ' …' : ''}`);
console.log(`  written to ${TARGET}`);

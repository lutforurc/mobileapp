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
 *
 * Two sources, in this order:
 *  1. The label namespaces (menuLabel, tabLabel, uiLabel, reportLabel), keyed
 *     by the English itself. These win every clash.
 *  2. Every other leaf string in `en/common.json` whose key path in
 *     `bn/common.json` holds Bangla: the English value becomes the key. Values
 *     with interpolation braces, HTML, or over MAX_LENGTH characters are left
 *     out, and so is any English that maps to two different Bangla values.
 *
 * The app looks words up by exact text, then by lower case (UiDictionary.of),
 * so keys are written trimmed, as screens draw them.
 */
const here = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(here, '..');

const WEB_APP_DIR = process.env.WEB_APP_DIR || path.resolve(repoRoot, '..', 'cashbookbd_react');
const SOURCE = path.join(WEB_APP_DIR, 'src/locales/bn/common.json');
const SOURCE_EN = path.join(WEB_APP_DIR, 'src/locales/en/common.json');
const TARGET = path.join(repoRoot, 'app/src/main/assets/i18n_bn.json');
const NAMESPACES = ['menuLabel', 'tabLabel', 'uiLabel', 'reportLabel'];
const MAX_LENGTH = 120;

if (!fs.existsSync(SOURCE)) {
  console.error(`Source dictionary not found at ${SOURCE}. Set WEB_APP_DIR to the web checkout.`);
  process.exit(1);
}

/** Rra, Rha and Ya as letter + nukta (Unicode NFC): the NikoshBAN font cannot draw the single letters U+09DC/09DD/09DF. */
const normalise = (text) =>
  text
    .replace(/\u09DF/g, '\u09AF\u09BC')
    .replace(/\u09DC/g, '\u09A1\u09BC')
    .replace(/\u09DD/g, '\u09A2\u09BC');

const bn = JSON.parse(fs.readFileSync(SOURCE, 'utf8'));
const table = {};
for (const ns of NAMESPACES) {
  const dict = bn[ns];
  if (!dict || typeof dict !== 'object') continue;
  for (const [key, value] of Object.entries(dict)) {
    if (typeof value === 'string' && value.trim() !== '') table[key] = normalise(value);
  }
}
const fromNamespaces = Object.keys(table).length;

// Pass 2: every other English leaf whose twin in bn/common.json is Bangla.
const BANGLA = /[\u0980-\u09FF]/;
const unusable = (text) => /[{}]/.test(text) || /<\/?[a-z][^>]*>/i.test(text) || text.length > MAX_LENGTH;
const candidates = new Map(); // English → Set of Bangla
let skippedUnusable = 0;
if (fs.existsSync(SOURCE_EN)) {
  const en = JSON.parse(fs.readFileSync(SOURCE_EN, 'utf8'));
  const walk = (enNode, bnNode, depth) => {
    if (!enNode || typeof enNode !== 'object' || !bnNode || typeof bnNode !== 'object') return;
    for (const [key, enValue] of Object.entries(enNode)) {
      if (depth === 0 && NAMESPACES.includes(key)) continue;
      const bnValue = bnNode[key];
      if (typeof enValue === 'object' && enValue !== null) {
        walk(enValue, bnValue, depth + 1);
        continue;
      }
      if (typeof enValue !== 'string' || typeof bnValue !== 'string') continue;
      const english = enValue.trim();
      const bangla = normalise(bnValue.trim());
      if (!english || !BANGLA.test(bangla) || english === bangla) continue;
      if (unusable(english) || unusable(bangla)) {
        skippedUnusable += 1;
        continue;
      }
      if (!candidates.has(english)) candidates.set(english, new Set());
      candidates.get(english).add(bangla);
    }
  };
  walk(en, bn, 0);
} else {
  console.warn(`English dictionary not found at ${SOURCE_EN}; only the label namespaces were read.`);
}

let addedFromLeaves = 0;
let keptNamespace = 0;
const ambiguous = [];
for (const [english, banglas] of candidates) {
  if (english in table) {
    keptNamespace += 1;
    continue;
  }
  if (banglas.size > 1) {
    ambiguous.push(english);
    continue;
  }
  table[english] = [...banglas][0];
  addedFromLeaves += 1;
}

// The server's sentences (toasts, refusals) the web translates from
// locales/bn/messages.json. Only the exact ones: a {slot} pattern is the web's
// own matcher's business. A label pair above always wins.
const SOURCE_MESSAGES = path.join(WEB_APP_DIR, 'src/locales/bn/messages.json');
let addedFromMessages = 0;
if (fs.existsSync(SOURCE_MESSAGES)) {
  for (const [english, bangla] of Object.entries(JSON.parse(fs.readFileSync(SOURCE_MESSAGES, 'utf8')))) {
    const key = english.trim();
    if (!key || /[{}]/.test(key) || key in table || typeof bangla !== 'string' || !bangla.trim()) continue;
    table[key] = normalise(bangla.trim());
    addedFromMessages += 1;
  }
}
console.log(`  server messages added: ${addedFromMessages}`);

// App-only words (screens the web lays out differently) live in their own file
// so a sync from the web never drops them. A web pair always wins.
const APP_EXTRA = path.join(repoRoot, 'scripts/i18n_app_extra.json');
let addedFromApp = 0;
if (fs.existsSync(APP_EXTRA)) {
  for (const [english, bangla] of Object.entries(JSON.parse(fs.readFileSync(APP_EXTRA, 'utf8')))) {
    if (english.startsWith('//') || english in table) continue;
    table[english] = normalise(bangla);
    addedFromApp += 1;
  }
}

const previousText = fs.existsSync(TARGET) ? fs.readFileSync(TARGET, 'utf8') : '';
const previous = previousText ? JSON.parse(previousText) : {};
const eol = previousText.endsWith('\r\n') ? '\r\n' : '\n';
const added = Object.keys(table).filter((key) => !(key in previous));
const removed = Object.keys(previous).filter((key) => !(key in table));

fs.mkdirSync(path.dirname(TARGET), { recursive: true });
// Leaf pairs first, namespaces last: UiDictionary's lower-case fallback keeps
// the last key it reads, so a namespace word wins a clash that differs only in case.
const ordered = {};
for (const key of Object.keys(table).slice(fromNamespaces)) ordered[key] = table[key];
for (const key of Object.keys(table).slice(0, fromNamespaces)) ordered[key] = table[key];
fs.writeFileSync(TARGET, `${JSON.stringify(ordered)}${eol}`);

console.log(`  app-only pairs added: ${addedFromApp}`);
console.log(
  `i18n: ${Object.keys(table).length} entries (before ${Object.keys(previous).length}) — ${added.length} added, ${removed.length} removed.`,
);
console.log(
  `  ${fromNamespaces} from label namespaces, ${addedFromLeaves} from other leaves; ` +
    `${keptNamespace} leaves already covered by a namespace, ${ambiguous.length} English with two Bangla values skipped, ` +
    `${skippedUnusable} leaves skipped (braces, HTML or over ${MAX_LENGTH} characters).`,
);
if (added.length) console.log(`  added: ${added.slice(0, 12).join(' | ')}${added.length > 12 ? ' …' : ''}`);
if (removed.length) console.log(`  removed: ${removed.slice(0, 12).join(' | ')}${removed.length > 12 ? ' …' : ''}`);
if (ambiguous.length) console.log(`  ambiguous: ${ambiguous.slice(0, 12).join(' | ')}${ambiguous.length > 12 ? ' …' : ''}`);
console.log(`  written to ${TARGET}`);

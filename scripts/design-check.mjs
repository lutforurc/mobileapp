import fs from 'node:fs';
import path from 'node:path';

/**
 * Fails when a screen bypasses the shared design components.
 *
 *     node scripts/design-check.mjs
 *
 * Today it guards dialogs: a raw Material `AlertDialog(` is allowed only inside
 * ui/components/AppAlertDialog.kt — every other dialog goes through
 * AppAlertDialog / AppDialog / AppDialogFrame (docs/central-design-system-plan.md,
 * step 1). Add further rules to RULES as more of the plan lands.
 */
const ROOT = path.resolve('app/src/main/java/com/example/cashbookbd');

const RULES = [
  {
    name: 'raw AlertDialog',
    pattern: /\bAlertDialog\(/g,
    allowed: ['ui/components/AppAlertDialog.kt'],
    hint: 'use AppAlertDialog, AppDialog or AppDialogFrame',
  },
  {
    name: 'raw CircularProgressIndicator',
    pattern: /\bCircularProgressIndicator\(/g,
    allowed: ['ui/components/AppLoader.kt'],
    hint: 'use AppLoader, the logo spinner',
  },
];

function walk(dir, out = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(full, out);
    else if (entry.name.endsWith('.kt')) out.push(full);
  }
  return out;
}

let failures = 0;
for (const file of walk(ROOT)) {
  const rel = path.relative(ROOT, file).split(path.sep).join('/');
  const text = fs.readFileSync(file, 'utf8');
  for (const rule of RULES) {
    if (rule.allowed.includes(rel)) continue;
    const lines = text.split('\n');
    lines.forEach((line, i) => {
      if (line.trimStart().startsWith('//') || line.trimStart().startsWith('*')) return;
      if (rule.pattern.test(line)) {
        failures++;
        console.log(`${rel}:${i + 1}: ${rule.name} — ${rule.hint}`);
      }
      rule.pattern.lastIndex = 0;
    });
  }
}

if (failures > 0) {
  console.log(`\ndesign-check: ${failures} problem(s).`);
  process.exit(1);
}
console.log('design-check: OK');

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const pwaRoot = path.resolve(__dirname, '..');
const repoRoot = path.resolve(pwaRoot, '..');

const SEED_FILES = [
  path.join(repoRoot, 'app/src/main/kotlin/com/abacatudo/fit/domain/catalog/ExerciseCatalogUpperSeed.kt'),
  path.join(repoRoot, 'app/src/main/kotlin/com/abacatudo/fit/domain/catalog/ExerciseCatalogLowerCoreSeed.kt'),
  path.join(repoRoot, 'app/src/main/kotlin/com/abacatudo/fit/domain/catalog/ExerciseCatalogCardioMobilitySeed.kt'),
];

const VIEWER3D_SRC = path.join(repoRoot, 'app/src/main/assets/viewer3d');
const VIEWER3D_DEST = path.join(pwaRoot, 'public/viewer3d');
const CATALOG_OUT = path.join(pwaRoot, 'src/data/catalogSeed.json');
const ICONS_OUT = path.join(pwaRoot, 'public/icons');
const MASCOT_SRC = path.join(repoRoot, 'app/src/main/res/drawable-nodpi/mascote_abacatudo_fit.jpg');
const FALLBACK_ICON_SRC = path.join(repoRoot, 'app/src/main/res/mipmap-xxxhdpi/ic_launcher.png');

function unescapeKotlinString(raw) {
  let out = '';
  for (let i = 0; i < raw.length; i++) {
    const ch = raw[i];
    if (ch === '\\' && i + 1 < raw.length) {
      const next = raw[i + 1];
      if (next === 'n') {
        out += '\n';
        i++;
      } else if (next === 't') {
        out += '\t';
        i++;
      } else if (next === 'r') {
        out += '\r';
        i++;
      } else if (next === '"' || next === '\\' || next === '$') {
        out += next;
        i++;
      } else {
        out += next;
        i++;
      }
    } else {
      out += ch;
    }
  }
  return out;
}

function readBalancedArgs(source, openParenIdx) {
  let depth = 0;
  let inString = false;
  let inLineComment = false;
  for (let i = openParenIdx; i < source.length; i++) {
    const ch = source[i];
    const prev = source[i - 1];
    if (inLineComment) {
      if (ch === '\n') inLineComment = false;
      continue;
    }
    if (inString) {
      if (ch === '"' && prev !== '\\') {
        let backslashes = 0;
        let k = i - 1;
        while (k >= 0 && source[k] === '\\') {
          backslashes++;
          k--;
        }
        if (backslashes % 2 === 0) inString = false;
      }
      continue;
    }
    if (ch === '/' && source[i + 1] === '/') {
      inLineComment = true;
      i++;
      continue;
    }
    if (ch === '"') {
      inString = true;
      continue;
    }
    if (ch === '(') depth++;
    if (ch === ')') {
      depth--;
      if (depth === 0) {
        return { content: source.slice(openParenIdx + 1, i), endIdx: i };
      }
    }
  }
  throw new Error(`Unbalanced parenthesis starting at index ${openParenIdx}`);
}

function splitTopLevelArgs(argStr) {
  const parts = [];
  let start = 0;
  let depth = 0;
  let inString = false;
  for (let i = 0; i < argStr.length; i++) {
    const ch = argStr[i];
    if (inString) {
      if (ch === '"') {
        let backslashes = 0;
        let k = i - 1;
        while (k >= 0 && argStr[k] === '\\') {
          backslashes++;
          k--;
        }
        if (backslashes % 2 === 0) inString = false;
      }
      continue;
    }
    if (ch === '"') {
      inString = true;
      continue;
    }
    if (ch === '(') depth++;
    if (ch === ')') depth--;
    if (ch === ',' && depth === 0) {
      const piece = argStr.slice(start, i).trim();
      if (piece) parts.push(piece);
      start = i + 1;
    }
  }
  const tail = argStr.slice(start).trim();
  if (tail) parts.push(tail);
  return parts;
}

function parseValue(rawVal) {
  const trimmed = rawVal.trim();
  if (trimmed.startsWith('"') && trimmed.endsWith('"')) {
    return unescapeKotlinString(trimmed.slice(1, -1));
  }
  if (/^-?\d+$/.test(trimmed)) {
    return Number.parseInt(trimmed, 10);
  }
  if (trimmed.startsWith('listOf(') && trimmed.endsWith(')')) {
    const inner = trimmed.slice('listOf('.length, -1).trim();
    if (!inner) return [];
    return splitTopLevelArgs(inner).map((item) => parseEnum(item));
  }
  if (trimmed === 'emptyList()') return [];
  if (trimmed.includes('.')) {
    return parseEnum(trimmed);
  }
  return trimmed;
}

function parseEnum(expr) {
  const parts = expr.trim().split('.');
  return parts[parts.length - 1].toLowerCase();
}

export function parseSeedExercisesFromFile(source, fileLabel) {
  const results = [];
  const callRegex = /seedExercise\s*\(/g;
  let match;
  while ((match = callRegex.exec(source)) !== null) {
    // Skip the function declaration `internal fun seedExercise(`
    const prefix = source.slice(Math.max(0, match.index - 24), match.index);
    if (/\bfun\s+$/.test(prefix)) continue;

    const openParenIdx = match.index + match[0].length - 1;
    const { content, endIdx } = readBalancedArgs(source, openParenIdx);
    callRegex.lastIndex = endIdx + 1;

    const fields = {};
    for (const part of splitTopLevelArgs(content)) {
      const eqIdx = part.indexOf('=');
      if (eqIdx === -1) {
        throw new Error(`Expected named argument in ${fileLabel}: ${part.slice(0, 60)}`);
      }
      const key = part.slice(0, eqIdx).trim();
      const value = part.slice(eqIdx + 1).trim();
      fields[key] = parseValue(value);
    }

    if (!fields.slug || !fields.name || !fields.primaryMuscle || !fields.equipment || !fields.illustrationKey || !fields.viewPairType || !fields.instructionsText) {
      throw new Error(`Missing required field in ${fileLabel} for slug=${fields.slug ?? 'unknown'}`);
    }

    results.push({
      id: `seed_${fields.slug}`,
      slug: String(fields.slug),
      name: String(fields.name),
      primaryMuscle: String(fields.primaryMuscle),
      secondaryMuscles: Array.isArray(fields.secondaryMuscles) ? fields.secondaryMuscles : [],
      equipment: String(fields.equipment),
      trackingType: fields.trackingType ? String(fields.trackingType) : 'weight_reps',
      illustrationKey: String(fields.illustrationKey),
      viewPairType: String(fields.viewPairType),
      instructionsText: String(fields.instructionsText),
      commonMistakesText: fields.commonMistakesText ? String(fields.commonMistakesText) : '',
      defaultRestSec: typeof fields.defaultRestSec === 'number' ? fields.defaultRestSec : 90,
      externalVideoUrl: null,
      notes: '',
      isCustom: false,
      isArchived: false,
      updatedAtEpochMs: 0,
    });
  }
  return results;
}

function syncCatalog() {
  const all = [];
  for (const file of SEED_FILES) {
    if (!fs.existsSync(file)) {
      throw new Error(`Seed file not found: ${file}`);
    }
    const content = fs.readFileSync(file, 'utf8');
    const items = parseSeedExercisesFromFile(content, path.basename(file));
    all.push(...items);
  }

  if (all.length !== 121) {
    throw new Error(`Expected exactly 121 seed exercises, got ${all.length}`);
  }

  const seen = new Set();
  for (const ex of all) {
    if (seen.has(ex.slug)) {
      throw new Error(`Duplicate exercise slug found: ${ex.slug}`);
    }
    seen.add(ex.slug);
  }

  fs.mkdirSync(path.dirname(CATALOG_OUT), { recursive: true });
  fs.writeFileSync(CATALOG_OUT, JSON.stringify(all, null, 2), 'utf8');
  console.log(`[sync-shared-assets] Extracted ${all.length} exercises -> ${path.relative(pwaRoot, CATALOG_OUT)}`);
}

function syncViewer3d() {
  if (!fs.existsSync(VIEWER3D_SRC)) {
    throw new Error(`viewer3d source not found: ${VIEWER3D_SRC}`);
  }
  fs.rmSync(VIEWER3D_DEST, { recursive: true, force: true });
  fs.mkdirSync(path.dirname(VIEWER3D_DEST), { recursive: true });
  fs.cpSync(VIEWER3D_SRC, VIEWER3D_DEST, { recursive: true });

  const required = [
    path.join(VIEWER3D_DEST, 'index.html'),
    path.join(VIEWER3D_DEST, 'models/human_athletic.glb'),
  ];
  for (const p of required) {
    if (!fs.existsSync(p)) {
      throw new Error(`Required viewer3d asset missing after copy: ${p}`);
    }
  }
  console.log(`[sync-shared-assets] Copied viewer3d/ -> ${path.relative(pwaRoot, VIEWER3D_DEST)}`);
}

async function syncIcons() {
  fs.mkdirSync(ICONS_OUT, { recursive: true });
  const src = fs.existsSync(MASCOT_SRC) ? MASCOT_SRC : FALLBACK_ICON_SRC;
  if (!fs.existsSync(src)) {
    throw new Error(`No source icon found at ${MASCOT_SRC} or ${FALLBACK_ICON_SRC}`);
  }

  try {
    const sharpMod = await import('sharp');
    const sharp = sharpMod.default;
    const targets = [
      { file: 'apple-touch-icon.png', size: 180, maskable: false },
      { file: 'icon-192.png', size: 192, maskable: false },
      { file: 'icon-512.png', size: 512, maskable: false },
      { file: 'icon-512-maskable.png', size: 512, maskable: true },
    ];

    for (const target of targets) {
      const outPath = path.join(ICONS_OUT, target.file);
      if (target.maskable) {
        const innerSize = Math.round(target.size * 0.82);
        const inner = await sharp(src)
          .resize(innerSize, innerSize, { fit: 'cover', position: 'centre' })
          .png()
          .toBuffer();
        await sharp({
          create: {
            width: target.size,
            height: target.size,
            channels: 4,
            background: '#568F2D',
          },
        })
          .composite([{ input: inner, gravity: 'center' }])
          .png()
          .toFile(outPath);
      } else {
        await sharp(src)
          .resize(target.size, target.size, { fit: 'cover', position: 'centre' })
          .png()
          .toFile(outPath);
      }
    }
    console.log(`[sync-shared-assets] Generated 4 PNG icons from ${path.basename(src)}`);
  } catch (err) {
    console.warn(`[sync-shared-assets] sharp unavailable (${err.message}), falling back to copying launcher PNG`);
    if (!fs.existsSync(FALLBACK_ICON_SRC)) {
      throw err;
    }
    for (const file of ['apple-touch-icon.png', 'icon-192.png', 'icon-512.png', 'icon-512-maskable.png']) {
      fs.copyFileSync(FALLBACK_ICON_SRC, path.join(ICONS_OUT, file));
    }
  }
}

async function main() {
  syncCatalog();
  syncViewer3d();
  await syncIcons();
}

if (process.argv[1] && path.resolve(process.argv[1]) === __filename) {
  main().catch((err) => {
    console.error('[sync-shared-assets] ERROR:', err);
    process.exit(1);
  });
}

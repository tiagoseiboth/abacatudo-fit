import fs from 'fs';
import path from 'path';
import crypto from 'crypto';
import { loadCatalogSeeds } from './audit_kinematics_121.mjs';
import { resolveExerciseAnimationSpec } from '../app/src/main/assets/viewer3d/animations.js';

const REPO_ROOT = path.resolve(import.meta.dirname, '..');
const DEFAULT_SPEC_PATH = 'C:\\Users\\tiago\\.gemini\\antigravity\\brain\\41660f70-1c4b-4b3f-af5e-8ace36d89a64\\.user_uploaded\\media_1797383188887_cd7c88ff.md';
const REVIEW_NOTES_PATH = 'C:\\Users\\tiago\\.gemini\\antigravity\\brain\\41660f70-1c4b-4b3f-af5e-8ace36d89a64\\scratch\\review_notes_121.json';

const CACHE_ROOT = path.join(REPO_ROOT, '.cache', 'gemini_validation');
const SHEETS_DIR = path.join(CACHE_ROOT, 'sheets');
const API_CACHE_DIR = path.join(CACHE_ROOT, 'cache');
const NATIVE_ROOT = path.join(CACHE_ROOT, 'native_audit');
const RESULTS_DIR = path.join(NATIVE_ROOT, 'results');
const BATCHES_DIR = path.join(NATIVE_ROOT, 'batches');
const INDEX_PATH = path.join(NATIVE_ROOT, 'catalog_index.json');
const REPORT_PATH = path.join(REPO_ROOT, 'validation_report_121.json');

const VIEW_LABELS_PT = {
  iso: '3/4 Iso',
  side: 'Lateral',
  front: 'Frente',
  top: 'Superior',
};

const REQUIRED_CHECKS = [
  'not_static',
  'equipment_geometry_and_orientation',
  'no_mesh_clipping',
  'anatomical_posture_and_rom',
  'ik_contacts_feet_hands',
  'unilateral_muscle_highlight_ok',
  'review_note_fully_addressed',
];

function loadSpecRowsById(specPath = DEFAULT_SPEC_PATH) {
  const txt = fs.readFileSync(specPath, 'utf8');
  const map = new Map();
  for (const line of txt.split(/\r?\n/)) {
    const m = line.match(/^\|\s*\*\*(\d{3})\*\*\s*\|/);
    if (m) map.set(m[1], line.trim());
  }
  return map;
}

function loadReviewNotes() {
  if (!fs.existsSync(REVIEW_NOTES_PATH)) return {};
  return JSON.parse(fs.readFileSync(REVIEW_NOTES_PATH, 'utf8'));
}

function fileSha256(filePath) {
  const buf = fs.readFileSync(filePath);
  return crypto.createHash('sha256').update(buf).digest('hex');
}

function computeQuadrantPlan(spec) {
  const canonicalPreset = spec?.defaultPreset || 'iso';
  const compPreset = canonicalPreset === 'side' ? 'front' : 'side';
  const kfs = spec?.keyframes || [];
  let maxAct = -1;
  let peakPhase = 0.5;
  let phase1Peak = 0.35;
  for (let i = 0; i < kfs.length; i++) {
    const k = kfs[i];
    if ((k.activation ?? 0) > maxAct && k.t > 0.02 && k.t < 0.98) {
      maxAct = k.activation ?? 0;
      peakPhase = k.t;
    }
    if (i === 1 && k.t > 0.05 && k.t <= 0.45) {
      phase1Peak = k.t;
    }
  }
  const q2Phase = Math.abs(phase1Peak - 0.35) < 0.08 ? phase1Peak : 0.35;
  const q3Phase = (peakPhase >= 0.62 && peakPhase <= 0.78) ? peakPhase : 0.70;
  return [
    `Q1 • 0% (${VIEW_LABELS_PT[canonicalPreset] || canonicalPreset})`,
    `Q2 • ${Math.round(q2Phase * 100)}% (${VIEW_LABELS_PT[canonicalPreset] || canonicalPreset})`,
    `Q3 • ${Math.round(q3Phase * 100)}% (${VIEW_LABELS_PT[canonicalPreset] || canonicalPreset})`,
    `Q4 • ${Math.round(peakPhase * 100)}% (${VIEW_LABELS_PT[compPreset] || compPreset})`,
  ];
}

function buildCatalogMeta() {
  const seeds = loadCatalogSeeds();
  const specRows = loadSpecRowsById();
  const notes = loadReviewNotes();

  const byKey = {};
  const byEquip = {};
  const enriched = seeds.map((item) => {
    const { resolvedKey, spec } = resolveExerciseAnimationSpec({
      exerciseSlug: item.slug,
      illustrationKey: item.illustrationKey,
      exerciseName: item.name,
      equipmentText: item.equipment,
      primaryMuscle: item.primaryMuscle,
    });
    const equipmentKind = spec?.equipment?.kind || 'none';
    const sheetPath = path.join(SHEETS_DIR, `${item.id}_${item.slug}.png`);
    const sheetSha256 = fs.existsSync(sheetPath) ? fileSha256(sheetPath) : null;
    const rawNote = notes[item.id] || notes[String(item.numId)] || notes[item.slug] || null;
    const reviewNote = rawNote
      ? { status: rawNote.status || 'ok', comment: (rawNote.comment || '').trim() }
      : { status: 'ok', comment: '' };

    if (!byKey[resolvedKey]) byKey[resolvedKey] = [];
    byKey[resolvedKey].push(item.id);
    if (!byEquip[equipmentKind]) byEquip[equipmentKind] = [];
    byEquip[equipmentKind].push(item.id);

    return {
      ...item,
      resolvedKey,
      equipmentKind,
      sheetPath,
      sheetSha256,
      specRow: specRows.get(item.id) || '',
      reviewNote,
      quadTitles: computeQuadrantPlan(spec),
    };
  });

  fs.mkdirSync(NATIVE_ROOT, { recursive: true });
  fs.writeFileSync(INDEX_PATH, JSON.stringify({ byKey, byEquip }, null, 2));
  return { enriched, byKey, byEquip };
}

function resultPathFor(item) {
  return path.join(RESULTS_DIR, `${item.id}_${item.slug}.json`);
}

function seedFromApiCache(metaMap) {
  if (!fs.existsSync(API_CACHE_DIR)) return 0;
  let seeded = 0;
  for (const f of fs.readdirSync(API_CACHE_DIR).filter((n) => n.endsWith('.json'))) {
    const raw = JSON.parse(fs.readFileSync(path.join(API_CACHE_DIR, f), 'utf8'));
    const r = raw?.result || raw;
    if (!r?.id || !r?.status) continue;
    const id = String(r.id).padStart(3, '0');
    const meta = metaMap.get(id);
    if (!meta) continue;
    const dest = resultPathFor(meta);
    if (fs.existsSync(dest)) continue;
    const record = {
      id: meta.id,
      slug: meta.slug,
      name: meta.name,
      resolvedKey: meta.resolvedKey,
      equipmentKind: meta.equipmentKind,
      status: r.status,
      score: Number(r.score ?? 0),
      initialScore: Number(r.score ?? 0),
      checks: r.checks,
      issues: Array.isArray(r.issues) ? r.issues : [],
      fix_instructions: String(r.fix_instructions || ''),
      sheetPath: meta.sheetPath,
      sheetSha256: meta.sheetSha256,
      source: r.model || 'gemini-4-hydrogen-cache',
      updatedAt: new Date().toISOString(),
      history: [{ score: Number(r.score ?? 0), status: r.status, source: r.model || 'gemini-4-hydrogen-cache' }],
    };
    fs.writeFileSync(dest, JSON.stringify(record, null, 2));
    seeded++;
  }
  return seeded;
}

function cmdSeedAndSlice(args) {
  let batches = 7;
  let onlyStale = false;
  for (const a of args) {
    if (a.startsWith('--batches=')) batches = Math.max(1, parseInt(a.slice('--batches='.length), 10) || 7);
    else if (a === '--only-stale') onlyStale = true;
  }

  fs.mkdirSync(RESULTS_DIR, { recursive: true });
  fs.mkdirSync(BATCHES_DIR, { recursive: true });

  const { enriched } = buildCatalogMeta();
  const metaMap = new Map(enriched.map((m) => [m.id, m]));
  const seededCount = seedFromApiCache(metaMap);

  const pending = [];
  for (const m of enriched) {
    const rp = resultPathFor(m);
    if (!fs.existsSync(rp)) {
      pending.push(m);
      continue;
    }
    if (onlyStale) {
      const existing = JSON.parse(fs.readFileSync(rp, 'utf8'));
      if (!existing.sheetSha256 || existing.sheetSha256 !== m.sheetSha256) {
        pending.push(m);
      }
    }
  }

  // Clear old batch files so stale slices are never reused accidentally
  for (const old of fs.readdirSync(BATCHES_DIR).filter((n) => n.endsWith('.json'))) {
    fs.unlinkSync(path.join(BATCHES_DIR, old));
  }

  const actualBatches = pending.length === 0 ? 0 : Math.min(batches, pending.length);
  const buckets = Array.from({ length: actualBatches }, () => []);
  pending.forEach((item, idx) => {
    buckets[idx % actualBatches].push({
      id: item.id,
      slug: item.slug,
      name: item.name,
      primaryMuscle: item.primaryMuscle,
      secondaryMuscles: item.secondaryMuscles,
      sheetPath: item.sheetPath,
      sheetSha256: item.sheetSha256,
      resolvedKey: item.resolvedKey,
      equipmentKind: item.equipmentKind,
      specRow: item.specRow,
      reviewNote: item.reviewNote,
      quadTitles: item.quadTitles,
    });
  });

  buckets.forEach((bucket, i) => {
    const batchFile = path.join(BATCHES_DIR, `batch_${i + 1}.json`);
    fs.writeFileSync(batchFile, JSON.stringify(bucket, null, 2));
  });

  console.log(`Seeded from Gemini API cache: ${seededCount} results`);
  console.log(`Total catalog: ${enriched.length} | Pending audit: ${pending.length} | Batches written: ${actualBatches}`);
  buckets.forEach((b, i) => {
    const first = b[0]?.id;
    const last = b[b.length - 1]?.id;
    console.log(`  batch_${i + 1}.json: ${b.length} items (${first}..${last})`);
  });
}

function validateRecord(rec) {
  if (!rec || typeof rec !== 'object') throw new Error('Record is not an object');
  const id = String(rec.id || '').padStart(3, '0');
  if (!/^\d{3}$/.test(id)) throw new Error(`Invalid id: ${rec.id}`);
  if (!rec.slug || typeof rec.slug !== 'string') throw new Error(`Missing slug on ${id}`);
  if (rec.status !== 'APPROVED' && rec.status !== 'NEEDS_FIX') {
    throw new Error(`Invalid status on ${id}: ${rec.status}`);
  }
  const score = Number(rec.score);
  if (!Number.isInteger(score) || score < 0 || score > 100) {
    throw new Error(`Invalid integer score 0..100 on ${id}: ${rec.score}`);
  }
  if (!rec.checks || typeof rec.checks !== 'object') throw new Error(`Missing checks on ${id}`);
  for (const k of REQUIRED_CHECKS) {
    if (typeof rec.checks[k] !== 'boolean') {
      throw new Error(`Missing/non-boolean check "${k}" on ${id}`);
    }
  }
  if (!Array.isArray(rec.issues)) throw new Error(`issues must be array on ${id}`);
  if (typeof rec.fix_instructions !== 'string') throw new Error(`fix_instructions must be string on ${id}`);
  return { ...rec, id, score };
}

function cmdIngest(files) {
  if (!files.length) throw new Error('Usage: ingest <file1.json> [file2.json ...]');
  fs.mkdirSync(RESULTS_DIR, { recursive: true });
  const { enriched } = buildCatalogMeta();
  const metaMap = new Map(enriched.map((m) => [m.id, m]));

  let ingested = 0;
  for (const fp of files) {
    const abs = path.resolve(fp);
    let rawText = fs.readFileSync(abs, 'utf8').trim();
    if (rawText.startsWith('```')) {
      rawText = rawText.replace(/^```(?:json)?\s*/i, '').replace(/```\s*$/, '').trim();
    }
    const arr = JSON.parse(rawText);
    if (!Array.isArray(arr)) throw new Error(`${abs} is not a JSON array`);
    for (const rawRec of arr) {
      const rec = validateRecord(rawRec);
      const meta = metaMap.get(rec.id);
      if (!meta) throw new Error(`Unknown id ${rec.id}`);
      const dest = resultPathFor(meta);
      let prev = null;
      if (fs.existsSync(dest)) {
        prev = JSON.parse(fs.readFileSync(dest, 'utf8'));
      }
      const history = Array.isArray(prev?.history) ? [...prev.history] : [];
      history.push({ score: rec.score, status: rec.status, source: 'native_multimodal', at: new Date().toISOString() });
      const merged = {
        id: meta.id,
        slug: meta.slug,
        name: meta.name,
        resolvedKey: meta.resolvedKey,
        equipmentKind: meta.equipmentKind,
        status: rec.status,
        score: rec.score,
        initialScore: prev?.initialScore ?? rec.score,
        checks: rec.checks,
        issues: rec.issues.map((s) => String(s)),
        fix_instructions: rec.fix_instructions,
        sheetPath: meta.sheetPath,
        sheetSha256: meta.sheetSha256,
        source: 'native_multimodal',
        updatedAt: new Date().toISOString(),
        history,
      };
      fs.writeFileSync(dest, JSON.stringify(merged, null, 2));
      ingested++;
    }
  }
  console.log(`Ingested ${ingested} records cleanly.`);
  cmdMerge();
}

function cmdMerge() {
  fs.mkdirSync(RESULTS_DIR, { recursive: true });
  const resultFiles = fs.readdirSync(RESULTS_DIR).filter((n) => n.endsWith('.json')).sort();
  const results = resultFiles.map((f) => JSON.parse(fs.readFileSync(path.join(RESULTS_DIR, f), 'utf8')));
  results.sort((a, b) => Number(a.id) - Number(b.id));

  const auditedCount = results.length;
  const approvedCount = results.filter((r) => r.status === 'APPROVED').length;
  const needsFix = results.filter((r) => r.status === 'NEEDS_FIX');
  const needsFixCount = needsFix.length;
  const approvalRatePct = auditedCount ? Number(((approvedCount / 121) * 100).toFixed(1)) : 0;
  const averageScore = auditedCount
    ? Number((results.reduce((acc, r) => acc + Number(r.score || 0), 0) / auditedCount).toFixed(1))
    : 0;

  const report = {
    generatedAt: new Date().toISOString(),
    auditorMode: 'native_multimodal + cached_gemini',
    totalCatalog: 121,
    auditedCount,
    approvedCount,
    needsFixCount,
    approvalRatePct,
    averageScore,
    results,
  };
  fs.writeFileSync(REPORT_PATH, JSON.stringify(report, null, 2));

  console.log(`Report written: ${REPORT_PATH}`);
  console.log(`Summary: APPROVED=${approvedCount}/121 (${approvalRatePct}%), NEEDS_FIX=${needsFixCount}, audited=${auditedCount}/121, avgScore=${averageScore}`);

  if (needsFix.length) {
    const byEquip = new Map();
    const byKey = new Map();
    for (const r of needsFix) {
      const eq = r.equipmentKind || 'none';
      if (!byEquip.has(eq)) byEquip.set(eq, []);
      byEquip.get(eq).push(`${r.id}:${r.slug}(${r.score})`);
      const rk = r.resolvedKey || r.slug;
      if (!byKey.has(rk)) byKey.set(rk, []);
      byKey.get(rk).push(`${r.id}(${r.score})`);
    }
    console.log('NEEDS_FIX clusters by equipmentKind:');
    for (const [eq, list] of [...byEquip.entries()].sort((a, b) => b[1].length - a[1].length)) {
      console.log(`  [${eq}] (${list.length}): ${list.join(', ')}`);
    }
    console.log('NEEDS_FIX clusters by resolvedKey (>1 item or low score):');
    for (const [rk, list] of [...byKey.entries()].sort((a, b) => b[1].length - a[1].length)) {
      if (list.length > 1) console.log(`  {${rk}} (${list.length}): ${list.join(', ')}`);
    }
  }
}

function cmdAffected(args) {
  let keys = [];
  let equips = [];
  let ids = [];
  for (const a of args) {
    if (a.startsWith('--keys=')) keys = a.slice('--keys='.length).split(',').map((s) => s.trim()).filter(Boolean);
    else if (a.startsWith('--equip=')) equips = a.slice('--equip='.length).split(',').map((s) => s.trim()).filter(Boolean);
    else if (a.startsWith('--ids=')) ids = a.slice('--ids='.length).split(',').map((s) => s.trim().padStart(3, '0')).filter(Boolean);
  }
  const { byKey, byEquip } = fs.existsSync(INDEX_PATH)
    ? JSON.parse(fs.readFileSync(INDEX_PATH, 'utf8'))
    : buildCatalogMeta();

  const hit = new Set(ids);
  for (const k of keys) {
    for (const id of (byKey[k] || [])) hit.add(id);
  }
  for (const eq of equips) {
    for (const id of (byEquip[eq] || [])) hit.add(id);
  }
  const sorted = [...hit].sort((a, b) => Number(a) - Number(b));
  console.log(sorted.join(','));
}

const [, , cmd, ...rest] = process.argv;
if (cmd === 'seed-and-slice') cmdSeedAndSlice(rest);
else if (cmd === 'ingest') cmdIngest(rest);
else if (cmd === 'merge') cmdMerge();
else if (cmd === 'affected') cmdAffected(rest);
else {
  console.error('Commands: seed-and-slice [--batches=7] [--only-stale] | ingest <files...> | merge | affected --keys=... --equip=... --ids=...');
  process.exit(1);
}

import fs from 'fs';
import path from 'path';
import http from 'http';
import crypto from 'crypto';
import { chromium } from 'playwright-core';
import { GoogleGenAI } from '@google/genai';
import { loadCatalogSeeds } from './audit_kinematics_121.mjs';
import { resolveExerciseAnimationSpec } from '../app/src/main/assets/viewer3d/animations.js';

const REPO_ROOT = path.resolve(import.meta.dirname, '..');
const ASSETS_DIR = path.join(REPO_ROOT, 'app', 'src', 'main', 'assets');

const DEFAULT_SPEC_PATH = 'C:\\Users\\tiago\\.gemini\\antigravity\\brain\\41660f70-1c4b-4b3f-af5e-8ace36d89a64\\.user_uploaded\\media_1797383188887_cd7c88ff.md';
const REVIEW_NOTES_PATH = 'C:\\Users\\tiago\\.gemini\\antigravity\\brain\\41660f70-1c4b-4b3f-af5e-8ace36d89a64\\scratch\\review_notes_121.json';

const CACHE_ROOT = path.join(REPO_ROOT, '.cache', 'gemini_validation');
const SHEETS_DIR = path.join(CACHE_ROOT, 'sheets');
const RESULTS_CACHE_DIR = path.join(CACHE_ROOT, 'cache');
const REPORT_PATH = path.join(REPO_ROOT, 'validation_report_121.json');

// gemini-2.5-* is deprecated/legacy; default to gemini-4-hydrogen (override via GEMINI_MODEL).
const DEFAULT_MODEL = process.env.GEMINI_MODEL || 'gemini-4-hydrogen';
const RECHECK_MODEL = process.env.GEMINI_RECHECK_MODEL || 'gemini-4-neon';
const PROMPT_VERSION = 'v1.0-121-2x2';
const CONCURRENCY = 3;

const VIEW_LABELS_PT = {
  iso: '3/4 Iso',
  side: 'Lateral',
  front: 'Frente',
  top: 'Superior',
};

const VALIDATION_RESPONSE_SCHEMA = {
  type: 'object',
  properties: {
    id: { type: 'string' },
    slug: { type: 'string' },
    status: { type: 'string', enum: ['APPROVED', 'NEEDS_FIX'] },
    score: { type: 'integer', minimum: 0, maximum: 100 },
    checks: {
      type: 'object',
      properties: {
        not_static: { type: 'boolean' },
        equipment_geometry_and_orientation: { type: 'boolean' },
        no_mesh_clipping: { type: 'boolean' },
        anatomical_posture_and_rom: { type: 'boolean' },
        ik_contacts_feet_hands: { type: 'boolean' },
        unilateral_muscle_highlight_ok: { type: 'boolean' },
        review_note_fully_addressed: { type: 'boolean' },
      },
      required: [
        'not_static',
        'equipment_geometry_and_orientation',
        'no_mesh_clipping',
        'anatomical_posture_and_rom',
        'ik_contacts_feet_hands',
        'unilateral_muscle_highlight_ok',
        'review_note_fully_addressed',
      ],
    },
    issues: {
      type: 'array',
      items: { type: 'string' },
    },
    fix_instructions: { type: 'string' },
  },
  required: ['id', 'slug', 'status', 'score', 'checks', 'issues', 'fix_instructions'],
};

function parseArgs(argv) {
  const opts = {
    captureOnly: false,
    force: false,
    recheckPro: false,
    only: null,
    specPath: DEFAULT_SPEC_PATH,
  };
  for (const a of argv) {
    if (a === '--capture-only') opts.captureOnly = true;
    else if (a === '--force') opts.force = true;
    else if (a === '--recheck-pro') opts.recheckPro = true;
    else if (a.startsWith('--only=')) {
      opts.only = new Set(
        a.slice('--only='.length).split(',').map((s) => s.trim().toLowerCase()).filter(Boolean),
      );
    } else if (a.startsWith('--spec=')) {
      opts.specPath = a.slice('--spec='.length);
    }
  }
  return opts;
}

function loadSpecRowsById(specPath) {
  const txt = fs.readFileSync(specPath, 'utf8');
  const map = new Map();
  for (const line of txt.split(/\r?\n/)) {
    const m = line.match(/^\|\s*\*\*(\d{3})\*\*\s*\|/);
    if (m) {
      map.set(m[1], line.trim());
    }
  }
  return map;
}

function loadReviewNotes() {
  if (!fs.existsSync(REVIEW_NOTES_PATH)) return {};
  return JSON.parse(fs.readFileSync(REVIEW_NOTES_PATH, 'utf8'));
}

function findBrowserExecutable() {
  const candidates = [
    process.env.CHROME_PATH,
    'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
  ].filter(Boolean);
  for (const p of candidates) {
    if (fs.existsSync(p)) return p;
  }
  return null;
}

function startStaticServer(rootDir) {
  const mime = {
    '.html': 'text/html; charset=utf-8',
    '.js': 'application/javascript; charset=utf-8',
    '.css': 'text/css; charset=utf-8',
    '.json': 'application/json; charset=utf-8',
    '.glb': 'model/gltf-binary',
    '.png': 'image/png',
    '.svg': 'image/svg+xml',
  };
  return new Promise((resolve) => {
    const server = http.createServer((req, res) => {
      const urlPath = decodeURIComponent((req.url || '/').split('?')[0]);
      if (urlPath === '/favicon.ico') {
        res.writeHead(204);
        res.end();
        return;
      }
      const rel = urlPath.replace(/^\/+/, '');
      const filePath = path.resolve(rootDir, rel);
      if (!filePath.startsWith(rootDir) || !fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
        res.writeHead(404);
        res.end('Not found');
        return;
      }
      const ext = path.extname(filePath).toLowerCase();
      res.writeHead(200, { 'Content-Type': mime[ext] || 'application/octet-stream' });
      fs.createReadStream(filePath).pipe(res);
    });
    server.listen(0, '127.0.0.1', () => {
      const addr = server.address();
      resolve({ server, baseUrl: `http://127.0.0.1:${addr.port}` });
    });
  });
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

  return {
    canonicalPreset,
    compPreset,
    quads: [
      { id: 'Q1', phase: 0.0, preset: canonicalPreset, title: `Q1 • 0% (${VIEW_LABELS_PT[canonicalPreset] || canonicalPreset})` },
      { id: 'Q2', phase: q2Phase, preset: canonicalPreset, title: `Q2 • ${Math.round(q2Phase * 100)}% (${VIEW_LABELS_PT[canonicalPreset] || canonicalPreset})` },
      { id: 'Q3', phase: q3Phase, preset: canonicalPreset, title: `Q3 • ${Math.round(q3Phase * 100)}% (${VIEW_LABELS_PT[canonicalPreset] || canonicalPreset})` },
      { id: 'Q4', phase: peakPhase, preset: compPreset, title: `Q4 • ${Math.round(peakPhase * 100)}% (${VIEW_LABELS_PT[compPreset] || compPreset})` },
    ],
  };
}

async function captureContactSheets(items) {
  fs.mkdirSync(SHEETS_DIR, { recursive: true });
  const exePath = findBrowserExecutable();
  if (!exePath) throw new Error('Chrome or Edge executable not found on system.');

  const { server, baseUrl } = await startStaticServer(ASSETS_DIR);
  let browser;
  const outMap = new Map();
  try {
    browser = await chromium.launch({
      executablePath: exePath,
      headless: true,
      args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-webgl', '--ignore-gpu-blocklist'],
    });
    const page = await browser.newPage({ viewport: { width: 640, height: 640 } });
    await page.addInitScript(() => {
      window.__captureLog = [];
      window.__lastHud = { phase: 0, label: '', cue: '' };
      window.AndroidBridge = {
        onPhaseUpdate: (phase, label, cue) => {
          window.__lastHud = { phase, label: label || '', cue: cue || '' };
        },
        onWebGlError: (msg) => {
          window.__captureLog.push(msg);
        },
      };
    });
    await page.goto(`${baseUrl}/viewer3d/index.html?playing=0&theme=light`, { waitUntil: 'domcontentloaded' });
    await page.waitForFunction(() => window.fit3d && window.fit3d.isLoaded === true, { timeout: 25000 });

    // Create reusable offscreen 1280x1280 2D compositor canvas
    await page.evaluate(() => {
      const c = document.createElement('canvas');
      c.width = 1280;
      c.height = 1280;
      window.__sheetCanvas = c;
      window.__sheetCtx = c.getContext('2d');
    });

    for (let idx = 0; idx < items.length; idx++) {
      const item = items[idx];
      const { resolvedKey, spec } = resolveExerciseAnimationSpec({
        exerciseSlug: item.slug,
        illustrationKey: item.illustrationKey,
        exerciseName: item.name,
        equipmentText: item.equipment,
        primaryMuscle: item.primaryMuscle,
      });
      const plan = computeQuadrantPlan(spec);

      const dataUrl = await page.evaluate(({ item, plan }) => {
        const app = window.fit3d;
        const ctx = window.__sheetCtx;
        const glCanvas = app.canvas;

        ctx.fillStyle = '#f0f7e2';
        ctx.fillRect(0, 0, 1280, 1280);

        app.setExercise({
          illustrationKey: item.illustrationKey,
          primaryMuscle: item.primaryMuscle,
          secondaryMuscles: item.secondaryMuscles,
          exerciseName: item.name,
          equipmentText: item.equipment,
          exerciseSlug: item.slug,
        });

        const offsets = [
          [0, 0],
          [640, 0],
          [0, 640],
          [640, 640],
        ];

        for (let q = 0; q < 4; q++) {
          const qp = plan.quads[q];
          const [ox, oy] = offsets[q];
          app.setCameraPreset(qp.preset, true);
          app.setPhase(qp.phase);
          app._tick();
          app.renderer.render(app.scene, app.camera);

          ctx.drawImage(glCanvas, ox, oy, 640, 640);

          // Quadrant top badge
          ctx.fillStyle = 'rgba(22, 32, 22, 0.80)';
          ctx.fillRect(ox + 12, oy + 12, 290, 32);
          ctx.fillStyle = '#e8f5d6';
          ctx.font = 'bold 16px sans-serif';
          ctx.fillText(qp.title, ox + 22, oy + 34);

          // Bottom HUD strip per quadrant (captures synced label & cue)
          const hudLabel = window.__lastHud?.label || '';
          ctx.fillStyle = 'rgba(22, 32, 22, 0.72)';
          ctx.fillRect(ox, oy + 604, 640, 36);
          ctx.fillStyle = '#ffffff';
          ctx.font = '14px sans-serif';
          ctx.fillText(`#${item.id} ${item.slug} | ${hudLabel}`.slice(0, 74), ox + 14, oy + 627);
        }

        // Crisp divider lines between quadrants
        ctx.strokeStyle = 'rgba(40, 60, 40, 0.55)';
        ctx.lineWidth = 3;
        ctx.beginPath();
        ctx.moveTo(640, 0); ctx.lineTo(640, 1280);
        ctx.moveTo(0, 640); ctx.lineTo(1280, 640);
        ctx.stroke();

        return window.__sheetCanvas.toDataURL('image/png');
      }, { item, plan });

      const pngBuf = Buffer.from(dataUrl.split(',')[1], 'base64');
      const pngPath = path.join(SHEETS_DIR, `${item.id}_${item.slug}.png`);
      fs.writeFileSync(pngPath, pngBuf);
      outMap.set(item.id, { pngPath, pngBuf, resolvedKey, plan });

      if ((idx + 1) % 20 === 0 || idx === items.length - 1) {
        console.log(`Captured contact sheets: ${idx + 1}/${items.length}`);
      }
    }
  } finally {
    await browser?.close();
    server.close();
  }
  return outMap;
}

function buildAuditorPrompt(item, specRow, reviewNote, plan) {
  const noteText = reviewNote?.comment?.trim()
    ? `Status atual em review_notes_121.json: "${reviewNote.status}" | Nota humana: ${reviewNote.comment.trim()}`
    : 'Sem nota pendente em review_notes_121.json.';

  return [
    `Você é o Auditor Especialista em Biomecânica 3D do catálogo Abacatudo Fit.`,
    `Analise a Contact Sheet 2x2 (1280x1280) do exercício #${item.id} (${item.slug} — "${item.name}").`,
    `Grupo muscular principal: ${item.primaryMuscle} | Secundários: ${item.secondaryMuscles.join(', ') || 'nenhum'}.`,
    `Quadrantes capturados: ${plan.quads.map((q) => q.title).join(' | ')}.`,
    ``,
    `REFERÊNCIA BIOMECÂNICA OFICIAL (linha da especificação):`,
    specRow || `(Linha da especificação não encontrada para ID ${item.id})`,
    ``,
    `HISTÓRICO DE REVISÃO HUMANA:`,
    noteText,
    ``,
    `REGRAS RIGOROSAS DE APROVAÇÃO/REPROVAÇÃO:`,
    `Marque "NEEDS_FIX" sempre que observar QUALQUER um dos seguintes problemas:`,
    `1. Movimento estático ou quase idêntico entre Q1, Q2 e Q3 (salvo exercícios static-* com respiração sutil explícita).`,
    `2. Mãos ou pés flutuando sem apoio real em barra, manoplas, alças laterais, banco ou solo.`,
    `3. Equipamento invertido, desalinhado dos pivôs anatômicos, em orientação errada ou atravessando o corpo (clipping).`,
    `4. Pernas em valgo / efeito "pernas em A" (especialmente em abdutora/adutora) ou lombar colapsada/curvada sob carga axial.`,
    `5. Curva guia verde atravessando o tronco/cabeça/membros do atleta.`,
    `6. Destaque muscular bilateral quando o exercício for unilateral (ex.: 043, 068, 075, 078, 116, 121).`,
    `7. Algum ponto da nota humana acima que não tenha sido claramente atendido na animação.`,
    ``,
    `Responda ESTRITAMENTE no JSON especificado, citando quadrantes (Q1-Q4) em "issues" e fornecendo eixos X/Y/Z, ângulos ou ajustes precisos em "fix_instructions" se status="NEEDS_FIX".`,
  ].join('\n');
}

function sha256Hex(parts) {
  const h = crypto.createHash('sha256');
  for (const p of parts) h.update(p);
  return h.digest('hex');
}

async function callGeminiWithRetry(ai, model, prompt, pngBuf) {
  const base64Png = pngBuf.toString('base64');
  let lastErr;
  for (let attempt = 0; attempt < 5; attempt++) {
    try {
      let textOut = '';
      try {
        const interaction = await ai.interactions.create({
          model,
          input: [
            { type: 'text', text: prompt },
            { type: 'image', data: base64Png, mime_type: 'image/png' },
          ],
          response_format: {
            type: 'text',
            mime_type: 'application/json',
            schema: VALIDATION_RESPONSE_SCHEMA,
          },
        });
        textOut = interaction.output_text || '';
      } catch (interErr) {
        const msg = String(interErr?.message || interErr || '');
        if (/interactions|not supported|404/i.test(msg)) {
          const resp = await ai.models.generateContent({
            model,
            contents: [
              { text: prompt },
              { inlineData: { mimeType: 'image/png', data: base64Png } },
            ],
            config: {
              responseMimeType: 'application/json',
              responseSchema: VALIDATION_RESPONSE_SCHEMA,
            },
          });
          textOut = resp.text || '';
        } else {
          throw interErr;
        }
      }
      return JSON.parse(textOut);
    } catch (err) {
      lastErr = err;
      const msg = String(err?.message || err || '');
      const status = err?.status || err?.code || 0;
      const retryable = status === 429 || status >= 500 || /429|rate|quota|503|500|ECONNRESET|ETIMEDOUT/i.test(msg);
      if (!retryable || attempt === 4) break;
      const delayMs = Math.min(32000, 2000 * Math.pow(2, attempt)) + Math.floor(Math.random() * 600);
      console.warn(`Retryable Gemini API error (${status || msg.slice(0, 80)}); waiting ${delayMs}ms...`);
      await new Promise((r) => setTimeout(r, delayMs));
    }
  }
  throw lastErr;
}

async function main() {
  const opts = parseArgs(process.argv.slice(2));
  const fullCatalog = loadCatalogSeeds();
  const specRows = loadSpecRowsById(opts.specPath);
  const reviewNotes = loadReviewNotes();

  const targetItems = opts.only
    ? fullCatalog.filter((c) => opts.only.has(c.id.toLowerCase()) || opts.only.has(c.slug.toLowerCase()) || opts.only.has(String(c.numId)))
    : fullCatalog;

  console.log(`Phase 3 Pipeline: ${targetItems.length}/${fullCatalog.length} exercises selected (mode=${opts.captureOnly ? 'capture-only' : `gemini:${DEFAULT_MODEL}`}).`);

  const captured = await captureContactSheets(targetItems);
  console.log(`All ${captured.size} 2x2 PNG contact sheets saved under ${SHEETS_DIR}`);

  if (opts.captureOnly) {
    return;
  }

  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey || !apiKey.trim()) {
    console.error('\n[BLOCKED] process.env.GEMINI_API_KEY is not set. Export GEMINI_API_KEY in your shell environment (never commit it) and re-run.');
    process.exit(2);
  }

  fs.mkdirSync(RESULTS_CACHE_DIR, { recursive: true });
  const ai = new GoogleGenAI({ apiKey: apiKey.trim() });

  let existingReport = { items: {} };
  if (fs.existsSync(REPORT_PATH)) {
    try { existingReport = JSON.parse(fs.readFileSync(REPORT_PATH, 'utf8')); } catch {}
  }
  const resultsById = { ...(existingReport.items || {}) };

  let apiCalls = 0;
  let cacheHits = 0;

  let cursor = 0;
  async function worker() {
    while (cursor < targetItems.length) {
      const i = cursor++;
      const item = targetItems[i];
      const cap = captured.get(item.id);
      const specRow = specRows.get(item.id) || '';
      const reviewNote = reviewNotes[item.slug] || null;
      const modelToUse = opts.recheckPro ? RECHECK_MODEL : DEFAULT_MODEL;
      const cacheKey = sha256Hex([
        cap.pngBuf,
        specRow,
        JSON.stringify(reviewNote || {}),
        modelToUse,
        PROMPT_VERSION,
      ]);
      const cacheFile = path.join(RESULTS_CACHE_DIR, `${item.id}_${item.slug}.json`);

      if (!opts.force && fs.existsSync(cacheFile)) {
        try {
          const cached = JSON.parse(fs.readFileSync(cacheFile, 'utf8'));
          if (cached.cacheKey === cacheKey && cached.result?.status === 'APPROVED') {
            resultsById[item.id] = { ...cached.result, sheetPath: cap.pngPath, model: modelToUse, cached: true };
            cacheHits++;
            continue;
          }
        } catch {}
      }

      if (opts.recheckPro) {
        const prev = resultsById[item.id];
        if (prev && prev.status === 'APPROVED' && (prev.score ?? 100) >= 85) {
          continue;
        }
      }

      const prompt = buildAuditorPrompt(item, specRow, reviewNote, cap.plan);
      const res = await callGeminiWithRetry(ai, modelToUse, prompt, cap.pngBuf);
      apiCalls++;
      const record = {
        ...res,
        id: item.id,
        slug: item.slug,
        sheetPath: cap.pngPath,
        model: modelToUse,
        cached: false,
      };
      resultsById[item.id] = record;
      fs.writeFileSync(cacheFile, JSON.stringify({ cacheKey, result: record }, null, 2), 'utf8');
      console.log(`[${i + 1}/${targetItems.length}] ${item.id} ${item.slug} -> ${record.status} (score=${record.score})`);
    }
  }

  await Promise.all(Array.from({ length: CONCURRENCY }, () => worker()));

  const orderedItems = Object.values(resultsById).sort((a, b) => Number(a.id) - Number(b.id));
  const approvedCount = orderedItems.filter((r) => r.status === 'APPROVED').length;
  const needsFixItems = orderedItems.filter((r) => r.status === 'NEEDS_FIX');
  const avgScore = orderedItems.length
    ? Number((orderedItems.reduce((acc, r) => acc + (r.score || 0), 0) / orderedItems.length).toFixed(2))
    : 0;

  const finalReport = {
    generatedAt: new Date().toISOString(),
    modelDefault: DEFAULT_MODEL,
    summary: {
      totalEvaluated: orderedItems.length,
      approved: approvedCount,
      needsFix: needsFixItems.length,
      averageScore: avgScore,
      apiCallsThisRun: apiCalls,
      cacheHitsThisRun: cacheHits,
    },
    needsFixIds: needsFixItems.map((r) => r.id),
    items: Object.fromEntries(orderedItems.map((r) => [r.id, r])),
  };
  fs.writeFileSync(REPORT_PATH, JSON.stringify(finalReport, null, 2), 'utf8');
  console.log(`\nValidation complete: ${approvedCount}/${orderedItems.length} APPROVED | avg score=${avgScore} | apiCalls=${apiCalls} | cacheHits=${cacheHits}`);
  console.log(`Report saved to ${REPORT_PATH}`);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});

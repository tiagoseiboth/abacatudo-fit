import fs from 'fs';
import path from 'path';
import http from 'http';
import { chromium } from 'playwright-core';
import * as THREE from '../app/src/main/assets/viewer3d/vendor/three.module.js';
import { HumanRig } from '../app/src/main/assets/viewer3d/human_rig.js';
import { HybridIKSolver } from '../app/src/main/assets/viewer3d/ik_solver.js';
import {
  ANIMATION_SPECS,
  sampleSpecAtPhase,
  resolveExerciseAnimationSpec,
} from '../app/src/main/assets/viewer3d/animations.js';
import { DEDICATED_VARIANT_SLUGS } from '../app/src/main/assets/viewer3d/exercise_specs_121.js';
import { EquipmentManager } from '../app/src/main/assets/viewer3d/equipment.js';
import { decomposeSwingTwist } from '../app/src/main/assets/viewer3d/joint_constraints.js';

const REPO_ROOT = path.resolve(import.meta.dirname, '..');
const ASSETS_DIR = path.join(REPO_ROOT, 'app', 'src', 'main', 'assets');
const CATALOG_DIR = path.join(REPO_ROOT, 'app', 'src', 'main', 'kotlin', 'com', 'abacatudo', 'fit', 'domain', 'catalog');

export function loadCatalogSeeds() {
  const files = [
    'ExerciseCatalogUpperSeed.kt',
    'ExerciseCatalogLowerCoreSeed.kt',
    'ExerciseCatalogCardioMobilitySeed.kt',
  ];
  const list = [];
  for (const f of files) {
    const txt = fs.readFileSync(path.join(CATALOG_DIR, f), 'utf8');
    const blocks = txt.split(/\bseedExercise\s*\(/g).slice(1);
    for (const blk of blocks) {
      const slug = blk.match(/slug\s*=\s*"([^"]+)"/)?.[1];
      const name = blk.match(/name\s*=\s*"([^"]+)"/)?.[1];
      const illustrationKey = blk.match(/illustrationKey\s*=\s*"([^"]+)"/)?.[1];
      const equipment = blk.match(/equipment\s*=\s*"([^"]+)"/)?.[1] || '';
      const primaryMuscle = blk.match(/primaryMuscle\s*=\s*MuscleGroup\.([A-Z_]+)/)?.[1]?.toLowerCase() || '';
      const secBlock = blk.match(/secondaryMuscles\s*=\s*listOf\(([^)]*)\)/)?.[1] || '';
      const secondaryMuscles = [...secBlock.matchAll(/MuscleGroup\.([A-Z_]+)/g)].map((m) => m[1].toLowerCase());
      if (slug && name && illustrationKey) {
        list.push({
          id: String(list.length + 1).padStart(3, '0'),
          numId: list.length + 1,
          slug,
          name,
          illustrationKey,
          equipment,
          primaryMuscle,
          secondaryMuscles,
        });
      }
    }
  }
  return list;
}

function segSegDist(a0, a1, b0, b1) {
  const u = a1.clone().sub(a0), v = b1.clone().sub(b0), w = a0.clone().sub(b0);
  const a = u.dot(u), b = u.dot(v), c = v.dot(v), d = u.dot(w), e = v.dot(w), D = a * c - b * b;
  let sc, sN, sD = D, tc, tN, tD = D;
  if (D < 1e-7) { sN = 0; sD = 1; tN = e; tD = c; }
  else {
    sN = (b * e - c * d); tN = (a * e - b * d);
    if (sN < 0) { sN = 0; tN = e; tD = c; }
    else if (sN > sD) { sN = sD; tN = e + b; tD = c; }
  }
  if (tN < 0) { tN = 0; if (-d < 0) sN = 0; else if (-d > a) sN = sD; else { sN = -d; sD = a; } }
  else if (tN > tD) { tN = tD; if ((-d + b) < 0) sN = 0; else if ((-d + b) > a) sN = sD; else { sN = (-d + b); sD = a; } }
  sc = Math.abs(sN) < 1e-7 ? 0 : sN / sD;
  tc = Math.abs(tN) < 1e-7 ? 0 : tN / tD;
  return w.addScaledVector(u, sc).addScaledVector(v, -tc).length();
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

const LOOP_BONES = [
  'spine05', 'spine01', 'head',
  'upperarm01L', 'lowerarm01L', 'wristL',
  'upperarm01R', 'lowerarm01R', 'wristR',
  'upperleg01L', 'lowerleg01L', 'footL',
  'upperleg01R', 'lowerleg01R', 'footR',
];

function snapshotPosePoints(rig) {
  const out = {};
  for (const bn of LOOP_BONES) {
    const b = rig.getBone(bn);
    if (b) out[bn] = b.getWorldPosition(new THREE.Vector3());
  }
  const gL = new THREE.Vector3(), gR = new THREE.Vector3();
  rig.getGripPositions(gL, gR);
  const fL = new THREE.Vector3(), fR = new THREE.Vector3();
  rig.getSolePositions(fL, fR);
  out.handL = gL;
  out.handR = gR;
  out.soleL = fL;
  out.soleR = fR;
  return out;
}

async function runKinematicsAudit() {
  const catalog = loadCatalogSeeds();
  if (catalog.length !== 121) {
    console.error(`Expected 121 seed exercises, found ${catalog.length}`);
    process.exit(1);
  }

  const glbPath = path.join(ASSETS_DIR, 'viewer3d', 'models', 'human_athletic.glb');
  const buf = fs.readFileSync(glbPath);
  const rig = await HumanRig.loadFromArrayBuffer(buf.buffer.slice(buf.byteOffset, buf.byteOffset + buf.byteLength));
  const solver = new HybridIKSolver(rig);
  const eq = new EquipmentManager();

  rig.resetToRestPose();
  const restHingeFA = {};
  for (const side of ['L', 'R']) {
    const sP = rig.getBone(`upperarm01${side}`).getWorldPosition(new THREE.Vector3());
    const eP = rig.getBone(`lowerarm01${side}`).getWorldPosition(new THREE.Vector3());
    const wP = rig.getBone(`wrist${side}`).getWorldPosition(new THREE.Vector3());
    const bendN = eP.clone().sub(sP).normalize().cross(wP.clone().sub(eP).normalize()).normalize();
    const qFAInv = rig.getBone(`lowerarm01${side}`).getWorldQuaternion(new THREE.Quaternion()).invert();
    restHingeFA[side] = bendN.applyQuaternion(qFAInv).normalize();
  }

  const SAFE_KNEE_10_SLUGS = new Set([
    'leg_press_45', 'leg_press_horizontal', 'panturrilha_leg_press', 'bicicleta_ergometrica', 'air_bike',
  ]);
  const AXIAL_NEUTRAL_SPINE_SLUGS = new Set([
    'agachamento_livre', 'agachamento_smith', 'agachamento_hack', 'agachamento_frontal',
    'agachamento_taca', 'levantamento_terra', 'stiff_barra', 'stiff_halteres',
    'terra_romeno', 'bom_dia_barra', 'remada_curvada_barra', 'remada_cavalinho',
    'desenvolvimento_barra',
  ]);
  const ACTIVE_WRIST_SLUGS = new Set(['rosca_punho', 'rosca_punho_invertida', 'along_antebraco_punhos']);
  const DEPRESSED_SCAPULA_SLUGS = new Set([
    'supino_maquina', 'desenvolvimento_maquina', 'elevacao_lateral_maquina', 'mergulho_paralelas', 'triceps_banco',
  ]);
  const RIGID_BAR_PROPS = new Set(['barbell', 'ez_bar', 'stick', 'cable_bar', 'cable_vbar', 'barbell_front']);
  const NON_STATIONARY_FOOT_SLUGS = new Set([
    'afundo_halteres', 'passada_caminhando', 'agachamento_bulgaro', 'caminhada_fazendeiro',
    'panturrilha_em_pe', 'panturrilha_leg_press', 'panturrilha_unilateral', 'mob_tornozelo_parede',
    'esteira_caminhada_corrida', 'bicicleta_ergometrica', 'eliptico', 'simulador_escada',
    'remo_ergometro', 'pular_corda', 'air_bike', 'corrida_ar_livre',
    'supino_declinado', 'leg_press_45', 'leg_press_horizontal', 'agachamento_hack',
    'cadeira_extensora', 'mesa_flexora', 'cadeira_flexora', 'flexora_em_pe',
    'cadeira_abdutora', 'cadeira_adutora', 'panturrilha_sentado', 'elevacao_pelvica_maquina',
  ]);
  const SINGLE_FOOT_L_SLUGS = new Set(['gluteo_polia_coice', 'along_quadriceps_pe', 'agachamento_bulgaro', 'flexora_em_pe']);
  const UNILATERAL_MUSCLE_SIDE_SLUGS = {
    rosca_concentrada: 'R',
    agachamento_bulgaro: 'L',
    flexora_em_pe: 'R',
    gluteo_polia_coice: 'R',
    along_quadriceps_pe: 'R',
    along_antebraco_punhos: 'R',
  };

  const failures = [];
  let variantDistinctCount = 0;

  for (const item of catalog) {
    const { id, slug, name, illustrationKey, equipment: equipText, primaryMuscle } = item;
    const tag = `${id} ${slug}`;
    const resolved = resolveExerciseAnimationSpec({
      exerciseSlug: slug,
      illustrationKey,
      exerciseName: name,
      equipmentText: equipText,
      primaryMuscle,
    });
    const spec = resolved.spec;
    if (!spec) {
      failures.push(`${tag}: resolveExerciseAnimationSpec returned null`);
      continue;
    }

    if (DEDICATED_VARIANT_SLUGS.has(slug)) {
      const baseSpec = ANIMATION_SPECS[illustrationKey];
      if (JSON.stringify(spec) !== JSON.stringify(baseSpec)) {
        variantDistinctCount++;
      } else {
        failures.push(`${tag}: variant spec identical to base ${illustrationKey}`);
      }
    }

    if (UNILATERAL_MUSCLE_SIDE_SLUGS[slug]) {
      const expected = UNILATERAL_MUSCLE_SIDE_SLUGS[slug];
      if (spec.activeMuscleSide !== expected) {
        failures.push(`${tag}: activeMuscleSide=${spec.activeMuscleSide} != ${expected}`);
      }
    }

    eq.buildForSpec(spec.equipment);
    const anchors = eq.getAnchors();
    const PHASES = 72;

    let nonFinite = false;
    let maxElbMis = 0, maxKneeMis = 0;
    let minElb = 180, maxElb = 0, minKnee = 180, maxKnee = 0;
    let maxSpineAbs = 0, maxLumbarTwistDeg = 0;
    let maxShElevDeg = 0, maxScapElev = 0;
    let maxWristPinch = 0, maxIntendedWrist = 0, maxWristJump = 0;
    let prevQL = null, prevQR = null;
    let gripMin = 99, gripMax = 0;
    let footLStart = null, footRStart = null, maxFootLSlipMm = 0, maxFootRSlipMm = 0;
    let floorPenMm = 0, maxSelfClipMm = 0;
    let maxShinXDiff = 0;
    let handMinY = Infinity, handMaxY = -Infinity;

    // Track per-joint/effector min/max for anti-static check
    const trackedPts = {};
    for (const k of ['handL', 'handR', 'soleL', 'soleR', 'spine01', 'spine05', 'head']) {
      trackedPts[k] = { minX: Infinity, maxX: -Infinity, minY: Infinity, maxY: -Infinity, minZ: Infinity, maxZ: -Infinity };
    }
    const minAng = { elbL: 180, elbR: 180, knL: 180, knR: 180 };
    const maxAng = { elbL: 0, elbR: 0, knL: 0, knR: 0 };

    // Loop closure check: phase 0 vs phase 1 - 1e-7
    const s0 = sampleSpecAtPhase(spec, 0.0);
    solver.applyPoseSpec(spec, s0, {}, anchors);
    const snapStart = snapshotPosePoints(rig);

    const sEnd = sampleSpecAtPhase(spec, 1.0 - 1e-7);
    solver.applyPoseSpec(spec, sEnd, {}, anchors);
    const snapEnd = snapshotPosePoints(rig);

    let maxLoopErrM = 0;
    let loopErrBone = '';
    for (const k of Object.keys(snapStart)) {
      if (!snapEnd[k]) continue;
      const d = snapStart[k].distanceTo(snapEnd[k]);
      if (d > maxLoopErrM) {
        maxLoopErrM = d;
        loopErrBone = k;
      }
    }
    if (maxLoopErrM >= 1e-3) {
      failures.push(`${tag}: loopClosure(${loopErrBone})=${maxLoopErrM.toFixed(5)}m >= 0.001m`);
    }

    for (let i = 0; i < PHASES; i++) {
      const ph = i / PHASES;
      const s = sampleSpecAtPhase(spec, ph);
      solver.applyPoseSpec(spec, s, {}, anchors);

      const snap = snapshotPosePoints(rig);
      for (const k of Object.keys(trackedPts)) {
        const p = snap[k];
        if (!p) continue;
        const tp = trackedPts[k];
        tp.minX = Math.min(tp.minX, p.x); tp.maxX = Math.max(tp.maxX, p.x);
        tp.minY = Math.min(tp.minY, p.y); tp.maxY = Math.max(tp.maxY, p.y);
        tp.minZ = Math.min(tp.minZ, p.z); tp.maxZ = Math.max(tp.maxZ, p.z);
      }

      if (slug === 'crucifixo_inverso_maquina' || slug === 'pallof_press') {
        handMinY = Math.min(handMinY, snap.handR.y);
        handMaxY = Math.max(handMaxY, snap.handR.y);
      }

      if (slug === 'cadeira_abdutora' || slug === 'cadeira_adutora') {
        for (const side of ['L', 'R']) {
          const kx = rig.getBone(`lowerleg01${side}`).getWorldPosition(new THREE.Vector3()).x;
          const fx = rig.getBone(`foot${side}`).getWorldPosition(new THREE.Vector3()).x;
          maxShinXDiff = Math.max(maxShinXDiff, Math.abs(kx - fx));
        }
      }

      // Measure actual lumbar (spine05 + spine04) axial twist vs rest pose
      let lumbarTwistDeg = 0;
      for (const lbn of ['spine05', 'spine04']) {
        const b = rig.getBone(lbn);
        const rst = rig.restState[lbn];
        const axes = solver.restAnatAxes?.[lbn];
        if (b && rst && axes) {
          const qRel = rst.quat.clone().invert().multiply(b.quaternion).normalize();
          const { twistAngleRad } = decomposeSwingTwist(qRel, axes.y);
          lumbarTwistDeg += Math.abs(twistAngleRad * 180 / Math.PI);
        }
      }
      maxLumbarTwistDeg = Math.max(maxLumbarTwistDeg, lumbarTwistDeg);

      for (const side of ['L', 'R']) {
        const ua = rig.getBone(`upperarm01${side}`);
        const fa = rig.getBone(`lowerarm01${side}`);
        const wr = rig.getBone(`wrist${side}`);
        const sP = ua.getWorldPosition(new THREE.Vector3());
        const eP = fa.getWorldPosition(new THREE.Vector3());
        const wP = wr.getWorldPosition(new THREE.Vector3());
        if (![sP.x, sP.y, sP.z, eP.x, eP.y, eP.z, wP.x, wP.y, wP.z].every(Number.isFinite)) nonFinite = true;

        const u = eP.clone().sub(sP).normalize();
        const f = wP.clone().sub(eP).normalize();
        const elbDeg = Math.acos(Math.max(-1, Math.min(1, u.dot(f)))) * 180 / Math.PI;
        minElb = Math.min(minElb, elbDeg);
        maxElb = Math.max(maxElb, elbDeg);
        minAng[`elb${side}`] = Math.min(minAng[`elb${side}`], elbDeg);
        maxAng[`elb${side}`] = Math.max(maxAng[`elb${side}`], elbDeg);
        const cross = u.clone().cross(f);
        if (cross.length() > 0.25) {
          const ax = restHingeFA[side].clone().applyQuaternion(fa.getWorldQuaternion(new THREE.Quaternion())).normalize();
          maxElbMis = Math.max(maxElbMis, Math.acos(Math.max(-1, Math.min(1, cross.normalize().dot(ax)))) * 180 / Math.PI);
        }

        const hp = rig.getBone(`upperleg01${side}`).getWorldPosition(new THREE.Vector3());
        const kp = rig.getBone(`lowerleg01${side}`).getWorldPosition(new THREE.Vector3());
        const ap = rig.getBone(`foot${side}`).getWorldPosition(new THREE.Vector3());
        const th = kp.clone().sub(hp).normalize();
        const sh = ap.clone().sub(kp).normalize();
        const knDeg = Math.acos(Math.max(-1, Math.min(1, th.dot(sh)))) * 180 / Math.PI;
        minKnee = Math.min(minKnee, knDeg);
        maxKnee = Math.max(maxKnee, knDeg);
        minAng[`kn${side}`] = Math.min(minAng[`kn${side}`], knDeg);
        maxAng[`kn${side}`] = Math.max(maxAng[`kn${side}`], knDeg);
        const kc = th.clone().cross(sh);
        if (kc.length() > 0.25) {
          const ka = new THREE.Vector3(1, 0, 0).applyQuaternion(rig.getBone(`lowerleg01${side}`).getWorldQuaternion(new THREE.Quaternion())).normalize();
          maxKneeMis = Math.max(maxKneeMis, Math.acos(Math.max(-1, Math.min(1, kc.normalize().dot(ka)))) * 180 / Math.PI);
        }

        const sp05 = rig.getBone('spine05');
        const downWorld = new THREE.Vector3(0, -1, 0).applyQuaternion(sp05.getWorldQuaternion(new THREE.Quaternion())).normalize();
        const armElevDeg = Math.acos(Math.max(-1, Math.min(1, u.dot(downWorld)))) * 180 / Math.PI;
        maxShElevDeg = Math.max(maxShElevDeg, armElevDeg);
        const scapVal = typeof solver.lastScapulaElevDeg === 'object'
          ? Math.max(solver.lastScapulaElevDeg?.L || 0, solver.lastScapulaElevDeg?.R || 0)
          : (solver.lastScapulaElevDeg || 0);
        maxScapElev = Math.max(maxScapElev, scapVal);

        const gModeSide = typeof s.pose.gripMode === 'object' ? s.pose.gripMode[side] : s.pose.gripMode;
        if (gModeSide !== 'flat_floor' && gModeSide !== 'flat_bench_forward' && gModeSide !== 'flat_wall_front' && gModeSide !== 'flat_wall_right') {
          maxWristPinch = Math.max(maxWristPinch, wr.quaternion.angleTo(rig.restState[wr.name].quat) * 180 / Math.PI);
        }
        if (s.pose.wristFlex !== undefined) {
          const wfVal = Array.isArray(s.pose.wristFlex) ? (side === 'L' ? s.pose.wristFlex[0] : s.pose.wristFlex[1]) : s.pose.wristFlex;
          maxIntendedWrist = Math.max(maxIntendedWrist, Math.abs(wfVal || 0));
        }
      }

      maxSpineAbs = Math.max(maxSpineAbs, Math.abs(s.pose.spineFlex || 0));

      const qL = rig.getBone('wristL').getWorldQuaternion(new THREE.Quaternion());
      const qR = rig.getBone('wristR').getWorldQuaternion(new THREE.Quaternion());
      if (prevQL) {
        maxWristJump = Math.max(maxWristJump, prevQL.angleTo(qL) * 180 / Math.PI, prevQR.angleTo(qR) * 180 / Math.PI);
      }
      prevQL = qL;
      prevQR = qR;

      const gL = new THREE.Vector3(), gR = new THREE.Vector3();
      rig.getGripPositions(gL, gR);
      const gd = gL.distanceTo(gR);
      gripMin = Math.min(gripMin, gd);
      gripMax = Math.max(gripMax, gd);

      const fL = new THREE.Vector3(), fR = new THREE.Vector3();
      rig.getSolePositions(fL, fR);
      if (!footLStart) footLStart = fL.clone();
      if (!footRStart) footRStart = fR.clone();
      maxFootLSlipMm = Math.max(maxFootLSlipMm, fL.distanceTo(footLStart) * 1000);
      maxFootRSlipMm = Math.max(maxFootRSlipMm, fR.distanceTo(footRStart) * 1000);

      const caps = rig.getBodyCapsules();
      for (const c of caps) {
        const capBottom = Math.min(c.a.y, c.b.y) - c.radius;
        if (capBottom < 0) floorPenMm = Math.max(floorPenMm, -capBottom * 1000);
      }
      const torso = caps.filter((c) => c.name === 'torsoUpper' || c.name === 'torsoLower' || c.name === 'head');
      const limbs = caps.filter((c) => c.name.startsWith('forearm') || c.name.startsWith('upperArm') || c.name.startsWith('thigh'));
      for (const t of torso) {
        for (const l of limbs) {
          if (t.name === 'torsoUpper' && l.name.startsWith('upperArm')) continue;
          if (t.name === 'torsoLower' && l.name.startsWith('thigh')) continue;
          const pen = (t.radius + l.radius) - segSegDist(t.a, t.b, l.a, l.b);
          if (pen > maxSelfClipMm / 1000) maxSelfClipMm = pen * 1000;
        }
      }
    }

    // Anti-static calculation across limbs & torso
    let maxTravel = 0;
    for (const tp of Object.values(trackedPts)) {
      const diag = Math.hypot(tp.maxX - tp.minX, tp.maxY - tp.minY, tp.maxZ - tp.minZ);
      maxTravel = Math.max(maxTravel, diag);
    }
    const maxAngleSpan = Math.max(
      maxAng.elbL - minAng.elbL,
      maxAng.elbR - minAng.elbR,
      maxAng.knL - minAng.knL,
      maxAng.knR - minAng.knR,
    );
    const isStaticBreath = !!spec.tempo?.isStaticLoop;
    const minTravelReq = isStaticBreath ? 0.012 : 0.05;
    const minAngleReq = isStaticBreath ? 1.5 : 10.0;
    if (maxTravel < minTravelReq && maxAngleSpan < minAngleReq) {
      failures.push(`${tag}: STATIC motion detected (maxTravel=${maxTravel.toFixed(4)}m, maxAngleSpan=${maxAngleSpan.toFixed(1)}deg)`);
    }

    const gripDriftMm = (gripMax - gripMin) * 1000;
    const checksBarGrip = RIGID_BAR_PROPS.has(spec.equipment?.handProp) || spec.equipment?.kind === 'pullup_bar';

    if (nonFinite) failures.push(`${tag}: non-finite bone transform`);
    if (maxLumbarTwistDeg > 15.3) failures.push(`${tag}: lumbarTwist=${maxLumbarTwistDeg.toFixed(2)}deg > 15.3deg`);
    if (maxElbMis > 2.5) failures.push(`${tag}: maxElbMis=${maxElbMis.toFixed(2)}deg > 2.5`);
    if (maxKneeMis > 2.5) failures.push(`${tag}: maxKneeMis=${maxKneeMis.toFixed(2)}deg > 2.5`);
    if (minElb < 1.5 || maxElb > 145) failures.push(`${tag}: elbowROM=[${minElb.toFixed(1)},${maxElb.toFixed(1)}]`);
    if (minKnee < 1.5 || maxKnee > 142) failures.push(`${tag}: kneeROM=[${minKnee.toFixed(1)},${maxKnee.toFixed(1)}]`);
    if (SAFE_KNEE_10_SLUGS.has(slug) && minKnee < 10) failures.push(`${tag}: minKnee=${minKnee.toFixed(1)}deg < 10 safe lock limit`);
    if (AXIAL_NEUTRAL_SPINE_SLUGS.has(slug) && maxSpineAbs > 5.5) failures.push(`${tag}: spineFlex=${maxSpineAbs.toFixed(1)}deg > 5.5 neutral`);
    if (!DEPRESSED_SCAPULA_SLUGS.has(slug) && maxShElevDeg > 60 && maxScapElev < 5) {
      failures.push(`${tag}: shElev=${maxShElevDeg.toFixed(1)}deg but scapElev=${maxScapElev.toFixed(1)}deg < 5`);
    }
    if (ACTIVE_WRIST_SLUGS.has(slug) && maxIntendedWrist < 30) {
      failures.push(`${tag}: expected active wrist flexion >= 30deg, got ${maxIntendedWrist}`);
    }
    if (maxWristPinch > 36 + Math.min(48, maxIntendedWrist)) {
      failures.push(`${tag}: wristPinch=${maxWristPinch.toFixed(1)}deg > ${36 + Math.min(48, maxIntendedWrist)}`);
    }
    if (maxWristJump > 32) failures.push(`${tag}: wristJump=${maxWristJump.toFixed(1)}deg > 32`);
    if (checksBarGrip && gripDriftMm > 2.5) failures.push(`${tag}: gripDrift=${gripDriftMm.toFixed(2)}mm > 2.5mm`);
    if (floorPenMm > 20) failures.push(`${tag}: floorPen=${floorPenMm.toFixed(1)}mm > 20mm`);
    if (maxSelfClipMm > 18) failures.push(`${tag}: selfClip=${maxSelfClipMm.toFixed(1)}mm > 18mm`);

    if ((slug === 'cadeira_abdutora' || slug === 'cadeira_adutora') && maxShinXDiff > 0.04) {
      failures.push(`${tag}: vertical shin violated (max |X_knee - X_foot|=${maxShinXDiff.toFixed(3)}m > 0.04m)`);
    }
    if ((slug === 'crucifixo_inverso_maquina' || slug === 'pallof_press') && (handMaxY - handMinY) > 0.025) {
      failures.push(`${tag}: horizontal plane lock violated (deltaY=${(handMaxY - handMinY).toFixed(3)}m > 0.025m)`);
    }

    if (spec.groundMode === 'feet' && !NON_STATIONARY_FOOT_SLUGS.has(slug)) {
      if (SINGLE_FOOT_L_SLUGS.has(slug)) {
        if (maxFootLSlipMm > 2.5) failures.push(`${tag}: footLSlip=${maxFootLSlipMm.toFixed(2)}mm > 2.5mm`);
      } else if (Math.max(maxFootLSlipMm, maxFootRSlipMm) > 2.5) {
        failures.push(`${tag}: footSlip=${Math.max(maxFootLSlipMm, maxFootRSlipMm).toFixed(2)}mm > 2.5mm`);
      }
    }
  }

  console.log(`Math audit complete: ${catalog.length} exercises (${variantDistinctCount}/${DEDICATED_VARIANT_SLUGS.size} distinct variants)`);

  // Headless WebGL / JS console check across all 121 exercises
  const exePath = findBrowserExecutable();
  if (!exePath) {
    failures.push('No Chrome or Edge executable found for WebGL console audit');
  } else {
    const { server, baseUrl } = await startStaticServer(ASSETS_DIR);
    let browser;
    try {
      browser = await chromium.launch({
        executablePath: exePath,
        headless: true,
        args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-webgl', '--ignore-gpu-blocklist'],
      });
      const page = await browser.newPage({ viewport: { width: 640, height: 640 } });
      const consoleErrors = [];
      page.on('console', (msg) => {
        if (msg.type() === 'error') consoleErrors.push(msg.text());
      });
      page.on('pageerror', (err) => consoleErrors.push(String(err)));

      await page.goto(`${baseUrl}/viewer3d/index.html?playing=0&theme=light`, { waitUntil: 'domcontentloaded' });
      await page.waitForFunction(() => window.fit3d && window.fit3d.isLoaded === true, { timeout: 20000 });

      for (const item of catalog) {
        await page.evaluate((payload) => {
          window.fit3d.setExercise(payload);
          for (const ph of [0.0, 0.35, 0.70, 0.99]) {
            window.fit3d.setPhase(ph);
          }
          window.fit3d.renderer.render(window.fit3d.scene, window.fit3d.camera);
        }, {
          illustrationKey: item.illustrationKey,
          primaryMuscle: item.primaryMuscle,
          secondaryMuscles: item.secondaryMuscles,
          exerciseName: item.name,
          equipmentText: item.equipment,
          exerciseSlug: item.slug,
        });
      }
      if (consoleErrors.length > 0) {
        failures.push(`WebGL/JS console errors (${consoleErrors.length}): ${consoleErrors.slice(0, 5).join(' | ')}`);
      } else {
        console.log(`WebGL/JS headless audit complete: 121/121 rendered, 0 console/page errors.`);
      }
    } finally {
      await browser?.close();
      server.close();
    }
  }

  if (failures.length > 0) {
    console.log(`\nFAILURES (${failures.length}):`);
    failures.forEach((f) => console.log('  [FAIL]', f));
    process.exit(1);
  } else {
    console.log(`\nALL ${catalog.length} EXERCISES PASSED PHASE 2 (0 failures)!`);
  }
}

const isMain = process.argv[1] && path.resolve(process.argv[1]) === path.resolve(import.meta.filename);
if (isMain) {
  runKinematicsAudit().catch((err) => {
    console.error(err);
    process.exit(1);
  });
}

// Biblioteca completa de especificações 3D para todas as 77 chaves únicas (121 exercícios)
// + fallback automático por grupo muscular para exercícios customizados.
import {
  smootherStep,
  evalEasing,
  buildTempoTimeline,
  slerpEulerQuat,
} from './biomech_interpolator.js';
import { clampPoseSpec } from './joint_constraints.js';

function lerpVal(a, b, t) {
  return a + (b - a) * t;
}

function lerpPairOrNum(a, b, t) {
  const arrA = Array.isArray(a) ? [a[0], a[1]] : [a, a];
  const arrB = Array.isArray(b) ? [b[0], b[1]] : [b, b];
  const x = lerpVal(arrA[0], arrB[0], t);
  const y = lerpVal(arrA[1], arrB[1], t);
  return Math.abs(x - y) < 0.0001 ? x : [x, y];
}

function lerpVec3(a, b, t) {
  return [
    lerpVal(a[0], b[0], t),
    lerpVal(a[1], b[1], t),
    lerpVal(a[2], b[2], t),
  ];
}

function lerpIkEndpoint(ea, eb, t) {
  if (!ea && !eb) return null;
  if (!ea) return eb;
  if (!eb) return ea;
  const out = { ...ea };
  if (ea.pos && eb.pos) out.pos = lerpVec3(ea.pos, eb.pos, t);
  if (ea.pole && eb.pole) out.pole = lerpVec3(ea.pole, eb.pole, t);
  if (ea.anklePos && eb.anklePos) out.anklePos = lerpVec3(ea.anklePos, eb.anklePos, t);
  if (ea.handAxis && eb.handAxis) out.handAxis = lerpVec3(ea.handAxis, eb.handAxis, t);
  if (ea.forward && eb.forward) out.forward = lerpVec3(ea.forward, eb.forward, t);
  return out;
}

function lerpIkMap(ma, mb, t) {
  if (!ma && !mb) return null;
  const a = ma || mb;
  const b = mb || ma;
  return {
    L: lerpIkEndpoint(a.L, b.L, t),
    R: lerpIkEndpoint(a.R, b.R, t),
  };
}

export function smoothEase(t) {
  return smootherStep(t);
}

const STRING_OR_BOOL_POSE_KEYS = new Set([
  'mocapId', 'gripMode', 'floorRef', 'forceGripMode', 'footFlat', 'disableBarTrajectory',
]);

export function interpolatePose(poseA = {}, poseB = {}, rawT, easingName = 'smoother') {
  const t = evalEasing(easingName, rawT);
  const keys = new Set([...Object.keys(poseA), ...Object.keys(poseB)]);
  const out = {};
  for (const k of keys) {
    const va = poseA[k];
    const vb = poseB[k];
    if (STRING_OR_BOOL_POSE_KEYS.has(k)) {
      out[k] = rawT < 0.5 ? (va ?? vb) : (vb ?? va);
    } else if (k === 'ikFeet' || k === 'ikHands' || k === 'ikKnees') {
      out[k] = lerpIkMap(va, vb, t);
    } else if (k === 'rootPos') {
      out[k] = lerpVec3(va || [0, 0, 0], vb || [0, 0, 0], t);
    } else if (k === 'mocapPhase') {
      out[k] = lerpVal(va ?? 0, vb ?? 0, rawT);
    } else if (k === 'fingerCurl') {
      if ((va && typeof va === 'object') || (vb && typeof vb === 'object')) {
        const aL = typeof va === 'object' ? (va.L ?? 0) : (va ?? 0);
        const aR = typeof va === 'object' ? (va.R ?? 0) : (va ?? 0);
        const bL = typeof vb === 'object' ? (vb.L ?? 0) : (vb ?? 0);
        const bR = typeof vb === 'object' ? (vb.R ?? 0) : (vb ?? 0);
        out[k] = { L: lerpVal(aL, bL, t), R: lerpVal(aR, bR, t) };
      } else {
        out[k] = lerpVal(va ?? 0, vb ?? 0, t);
      }
    } else {
      const def = k === 'shoulderAbd' ? 10 : (k === 'elbowFlex' ? 10 : (k === 'hipAbd' ? 4 : (k === 'kneeFlex' ? 4 : 0)));
      out[k] = lerpPairOrNum(va ?? def, vb ?? def, t);
    }
  }
  // Shortest-path quaternion angle recovery for root trunk pitch/roll when both poses define them
  if (poseA.bodyPitch !== undefined && poseB.bodyPitch !== undefined &&
      poseA.bodyRoll !== undefined && poseB.bodyRoll !== undefined) {
    const q = slerpEulerQuat(
      [poseA.bodyPitch, 0, poseA.bodyRoll],
      [poseB.bodyPitch, 0, poseB.bodyRoll],
      t,
    );
    const eul = q && Math.abs(poseA.bodyRoll - poseB.bodyRoll) > 1 ? null : null;
    if (eul) out.bodyPitch = eul.x;
  }
  return clampPoseSpec(out);
}

export function sampleSpecAtPhase(spec, phase) {
  const p = ((phase % 1) + 1) % 1;
  const kfs = spec.keyframes;
  if (!kfs || kfs.length === 0) {
    return { phase: p, pose: {}, label: 'Execução', cue: '', activation: 0.4 };
  }
  if (kfs.length === 1) {
    return {
      phase: p,
      pose: clampPoseSpec(kfs[0].pose),
      label: kfs[0].phaseLabel,
      cue: kfs[0].cue,
      activation: kfs[0].activation ?? 0.5,
    };
  }
  let a = kfs[0];
  let b = kfs[kfs.length - 1];
  for (let i = 0; i < kfs.length - 1; i++) {
    if (p >= kfs[i].t && p <= kfs[i + 1].t) {
      a = kfs[i];
      b = kfs[i + 1];
      break;
    }
  }
  const span = Math.max(0.0001, b.t - a.t);
  const localT = (p - a.t) / span;
  const easingName = a.ease || b.easeIn || 'smoother';
  const pose = interpolatePose(a.pose, b.pose, localT, easingName);
  const act = lerpVal(a.activation ?? 0.3, b.activation ?? 0.3, evalEasing(easingName, localT));
  const useNext = localT > 0.35 && b.t < 0.99;
  const activeKf = useNext ? b : a;
  return {
    phase: p,
    pose,
    label: activeKf.phaseLabel || 'Execução',
    cue: activeKf.cue || '',
    activation: act,
  };
}

function makeRepSpec({
  defaultPreset = 'iso',
  cameraDist = null,
  cameraTargetY = null,
  durationSec = null,
  eccentricSec = 2.0,
  bottomPauseSec = 0.5,
  concentricSec = 1.5,
  topPauseSec = 0.4,
  startsAtTop = false,
  groundMode = 'feet',
  equipment = { kind: 'none', handProp: 'none' },
  trailBone = null,
  startPose,
  peakPose,
  startLabel = 'Posição inicial',
  eccentricLabel = 'Fase excêntrica',
  peakLabel = 'Pico de contração',
  returnLabel = 'Retorno controlado',
  startCue = '',
  peakCue = '',
  barTrajectory = null,
}) {
  const tl = buildTempoTimeline({ eccentricSec, bottomPauseSec, concentricSec, topPauseSec, startsAtTop });
  const out = {
    defaultPreset,
    cameraDist,
    cameraTargetY,
    durationSec: durationSec ?? tl.durationSec,
    groundMode,
    equipment,
    trailBone,
    tempo: tl,
    keyframes: [
      { t: 0.0, ease: startsAtTop ? 'eccentric' : 'concentric', pose: startPose, phaseLabel: startLabel, cue: startCue, activation: 0.25 },
      { t: tl.t1, ease: 'smoother', pose: peakPose, phaseLabel: peakLabel, cue: peakCue, activation: 1.0 },
      { t: tl.t2, ease: startsAtTop ? 'concentric' : 'eccentric', pose: peakPose, phaseLabel: peakLabel, cue: peakCue, activation: 0.94 },
      { t: tl.t3, ease: 'smoother', pose: startPose, phaseLabel: returnLabel, cue: startCue || peakCue, activation: 0.28 },
      { t: 1.0, pose: startPose, phaseLabel: startLabel, cue: startCue, activation: 0.25 },
    ],
  };
  if (barTrajectory) out.barTrajectory = barTrajectory;
  return out;
}

function makeStretchSpec({
  defaultPreset = 'iso',
  durationSec = null,
  eccentricSec = 2.2,
  bottomPauseSec = 1.2,
  concentricSec = 1.8,
  topPauseSec = 0.5,
  groundMode = 'floor',
  equipment = { kind: 'mat', handProp: 'none' },
  trailBone = null,
  basePose,
  deepPose,
  holdLabel = 'Alongamento controlado',
  cue = '',
}) {
  return makeRepSpec({
    defaultPreset,
    durationSec,
    eccentricSec,
    bottomPauseSec,
    concentricSec,
    topPauseSec,
    startsAtTop: true,
    groundMode,
    equipment,
    trailBone,
    startPose: basePose,
    peakPose: deepPose,
    startLabel: 'Preparação',
    peakLabel: holdLabel,
    returnLabel: 'Respiração e soltura',
    startCue: cue,
    peakCue: cue,
  });
}

function makeBarRepSpec({
  defaultPreset = 'iso',
  cameraDist = null,
  cameraTargetY = null,
  eccentricSec = 2.0,
  bottomPauseSec = 0.5,
  concentricSec = 1.5,
  topPauseSec = 0.4,
  startsAtTop = true,
  groundMode = 'feet',
  equipment,
  trailBone = 'barMid',
  startPose,
  peakPose = null,
  gripWidth = 0.56,
  axis = 'x',
  gripMode = 'bar_locked',
  fingerCurl = 0.90,
  clearTorso = false,
  torsoClearRadius = 0.145,
  elbowPoleL,
  elbowPoleR,
  segmentsFn,
  startLabel = 'Posição inicial',
  peakLabel = 'Pico de contração',
  returnLabel = 'Retorno controlado',
  startCue = '',
  peakCue = '',
}) {
  const tl = buildTempoTimeline({ eccentricSec, bottomPauseSec, concentricSec, topPauseSec, startsAtTop });
  const pk = peakPose || startPose;
  return {
    defaultPreset,
    cameraDist,
    cameraTargetY,
    durationSec: tl.durationSec,
    groundMode,
    equipment,
    trailBone,
    tempo: tl,
    barTrajectory: {
      gripWidth,
      axis,
      gripMode,
      fingerCurl,
      clearTorso,
      torsoClearRadius,
      elbowPoleL,
      elbowPoleR,
      segments: segmentsFn(tl),
    },
    keyframes: [
      { t: 0.0, ease: startsAtTop ? 'eccentric' : 'concentric', pose: startPose, phaseLabel: startLabel, cue: startCue, activation: 0.25 },
      { t: tl.t1, ease: 'smoother', pose: pk, phaseLabel: peakLabel, cue: peakCue, activation: 1.0 },
      { t: tl.t2, ease: startsAtTop ? 'concentric' : 'eccentric', pose: pk, phaseLabel: peakLabel, cue: peakCue, activation: 0.94 },
      { t: tl.t3, ease: 'smoother', pose: startPose, phaseLabel: returnLabel, cue: startCue || peakCue, activation: 0.28 },
      { t: 1.0, pose: startPose, phaseLabel: startLabel, cue: startCue, activation: 0.25 },
    ],
  };
}

function makeCycleSpec({
  defaultPreset = 'iso',
  cameraDist = null,
  cameraTargetY = null,
  durationSec = 1.6,
  groundMode = 'feet',
  equipment = { kind: 'none', handProp: 'none' },
  trailBone = null,
  closedTrail = true,
  frames,
}) {
  return {
    defaultPreset,
    cameraDist,
    cameraTargetY,
    durationSec,
    groundMode,
    equipment: { ...equipment, closedTrail },
    trailBone,
    keyframes: frames,
  };
}

// =====================================================================
// TODAS AS 77 CHAVES DO CATÁLOGO
// =====================================================================
export const ANIMATION_SPECS = {

  // ---------------- PEITO (CHEST) ----------------
  bench_press_flat: (() => {
    const tl = buildTempoTimeline({ eccentricSec: 2.0, bottomPauseSec: 0.5, concentricSec: 1.5, topPauseSec: 0.4, startsAtTop: true });
    const basePosture = {
      bodyPitch: -90,
      spineFlex: -6,
      gripMode: 'bar_locked',
      fingerCurl: 0.92,
      hipFlex: -8,
      hipAbd: 20,
      kneeFlex: 88,
      ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.25, 0.0, 0.34], pole: [0.28, 0.45, 0.65] },
        R: { pos: [-0.25, 0.0, 0.34], pole: [-0.28, 0.45, 0.65] },
      },
    };
    return {
      defaultPreset: 'iso',
      durationSec: tl.durationSec,
      groundMode: 'bench_flat',
      equipment: { kind: 'bench_flat', handProp: 'barbell', closedTrail: true },
      trailBone: 'barMid',
      tempo: tl,
      barTrajectory: {
        gripWidth: 0.62,
        gripMode: 'bar_locked',
        fingerCurl: 0.92,
        clearTorso: false,
        elbowPoleL: [0.46, 0.46, -0.32],
        elbowPoleR: [-0.46, 0.46, -0.32],
        segments: [
          // 1. Excêntrica controlada (2.0s): linha dos ombros -> linha inferior do peitoral (esterno)
          { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'quad', p0: [0, 1.078, -0.51], ctrl: [0, 0.88, -0.40], p1: [0, 0.70, -0.35] },
          // 2. Pausa isométrica no peito (0.5s)
          { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.70, -0.35] },
          // 3. Concêntrica em curva J biomecânica (1.5s): empurra cima-e-atrás rumo aos ombros
          { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'quad', p0: [0, 0.70, -0.35], ctrl: [0, 0.94, -0.51], p1: [0, 1.078, -0.51] },
          // 4. Bloqueio estável no topo (0.4s)
          { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.078, -0.51] },
        ],
      },
      keyframes: [
        { t: 0.0, ease: 'eccentric', pose: basePosture, phaseLabel: 'Setup e bloqueio nos ombros', cue: 'Escápulas retraídas no banco, punhos alinhados ao antebraço e pés firmes no chão.', activation: 0.28 },
        { t: tl.t1, ease: 'smoother', pose: basePosture, phaseLabel: 'Pausa no peitoral inferior (45°)', cue: 'Cotovelos em ~45° em relação ao tronco e antebraços verticais na linha do esterno.', activation: 0.98 },
        { t: tl.t2, ease: 'concentric', pose: basePosture, phaseLabel: 'Empurro em curva em J', cue: 'Empurre a barra para cima e levemente para trás alinhando sobre os ombros.', activation: 1.0 },
        { t: tl.t3, ease: 'smoother', pose: basePosture, phaseLabel: 'Bloqueio controlado', cue: 'Mantenha cotovelos suaves (~5°) sem perder a retração escapular.', activation: 0.35 },
        { t: 1.0, pose: basePosture, phaseLabel: 'Bloqueio controlado', cue: 'Escápulas retraídas no banco e pés firmes no chão.', activation: 0.28 },
      ],
    };
  })(),

  bench_press_incline: makeBarRepSpec({
    defaultPreset: 'iso',
    startsAtTop: true,
    groundMode: 'bench_incline',
    equipment: { kind: 'bench_incline', handProp: 'barbell', closedTrail: true },
    startPose: {
      bodyPitch: -56, spineFlex: -6, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 32, hipAbd: 18, kneeFlex: 86, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.22, 0.0, 0.42], pole: [0.24, 0.45, 0.72] },
        R: { pos: [-0.22, 0.0, 0.42], pole: [-0.24, 0.45, 0.72] },
      },
    },
    gripWidth: 0.60,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.46, 0.52, -0.35],
    elbowPoleR: [-0.46, 0.52, -0.35],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'quad', p0: [0, 1.27, -0.22], ctrl: [0, 1.12, -0.19], p1: [0, 0.94, -0.24] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.94, -0.24] },
      { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'quad', p0: [0, 0.94, -0.24], ctrl: [0, 1.10, -0.26], p1: [0, 1.27, -0.22] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.27, -0.22] },
    ],
    startLabel: 'Topo acima das clavículas',
    peakLabel: 'Peitoral superior alongado',
    returnLabel: 'Subida controlada',
    startCue: 'Banco a ~35°; escápulas encaixadas e pés firmes no chão.',
    peakCue: 'Desça a barra à porção superior do peito mantendo cotovelos a ~45°.',
  }),

  bench_press_decline: makeBarRepSpec({
    defaultPreset: 'iso',
    startsAtTop: true,
    groundMode: 'bench_decline',
    equipment: { kind: 'bench_decline', handProp: 'barbell', closedTrail: true },
    startPose: {
      bodyPitch: -108, spineFlex: -4, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: -12, hipAbd: 16, kneeFlex: 84, ankleFlex: 6,
    },
    gripWidth: 0.60,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.44, 0.25, -0.44],
    elbowPoleR: [-0.44, 0.25, -0.44],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'linear', p0: [0, 0.92, -0.58], p1: [0, 0.66, -0.50] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.66, -0.50] },
      { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'linear', p0: [0, 0.66, -0.50], p1: [0, 0.92, -0.58] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.92, -0.58] },
    ],
    startLabel: 'Início no topo',
    peakLabel: 'Porção inferior do peito',
    returnLabel: 'Empurre vertical',
    startCue: 'Pernas firmes no apoio; desça controlado até o peitoral inferior.',
    peakCue: 'Antebraços verticais alinhados à porção inferior do peito antes de subir.',
  }),

  chest_press_machine: makeRepSpec({
    defaultPreset: 'iso',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', chestHandles: true },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -6, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: 40, shoulderAbd: 52, shoulderRot: -12, elbowFlex: 95,
      hipFlex: 88, hipAbd: 10, kneeFlex: 88,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    peakPose: {
      bodyPitch: -6, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: 88, shoulderAbd: 14, shoulderRot: 0, elbowFlex: 12,
      hipFlex: 88, hipAbd: 10, kneeFlex: 88,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    startLabel: 'Pré-alongamento',
    peakLabel: 'Contração frontal',
    returnLabel: 'Retorno controlado',
    startCue: 'Costas totalmente apoiadas e ombros baixos.',
    peakCue: 'Empurre à frente fechando levemente sem travar os cotovelos.',
  }),

  chest_fly: makeRepSpec({
    defaultPreset: 'top',
    startsAtTop: true,
    groundMode: 'bench_flat',
    equipment: { kind: 'bench_flat', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -90, spineFlex: -4, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 82, shoulderAbd: 14, shoulderRot: 6, elbowFlex: 20,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.24, 0.0, 0.34], pole: [0.26, 0.45, 0.65] },
        R: { pos: [-0.24, 0.0, 0.34], pole: [-0.26, 0.45, 0.65] },
      },
    },
    peakPose: {
      bodyPitch: -90, spineFlex: -4, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 32, shoulderAbd: 72, shoulderRot: 16, elbowFlex: 26,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.24, 0.0, 0.34], pole: [0.26, 0.45, 0.65] },
        R: { pos: [-0.24, 0.0, 0.34], pole: [-0.26, 0.45, 0.65] },
      },
    },
    startLabel: 'Fechado acima do peito',
    peakLabel: 'Abertura em arco amplo',
    returnLabel: 'Adução do peitoral',
    startCue: 'Palmas voltadas uma para a outra e cotovelos semiflexionados fixos.',
    peakCue: 'Abra em arco na linha do peito médio sentindo o peitoral alongar sem despencar os cotovelos.',
  }),

  cable_crossover: makeRepSpec({
    defaultPreset: 'iso',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_dual', pulleyY: 1.88, towerZ: -0.10 },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 12, spineFlex: 2, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 58, shoulderAbd: 74, elbowFlex: 26,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.22], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
    },
    peakPose: {
      bodyPitch: 14, spineFlex: 4, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 62, shoulderAbd: -6, elbowFlex: 22,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.22], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
    },
    startLabel: 'Abertura com cabos',
    peakLabel: 'Cruzamento à frente',
    returnLabel: 'Controle excêntrico',
    startCue: 'Um pé à frente firme no solo e tronco levemente inclinado.',
    peakCue: 'Feche os punhos à frente do abdômen apertando o peitoral por 1 segundo.',
  }),

  pushup: makeRepSpec({
    defaultPreset: 'iso',
    startsAtTop: true,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.50, -0.16], bodyPitch: 68, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      hipFlex: 2, hipAbd: 6, kneeFlex: 4, ankleFlex: 58,
      ikHands: {
        L: { pos: [0.22, 0.035, 0.42], pole: [0.26, 0.25, 0.12], targetIsWrist: true },
        R: { pos: [-0.22, 0.035, 0.42], pole: [-0.26, 0.25, 0.12], targetIsWrist: true },
      },
    },
    peakPose: {
      rootPos: [0, -0.68, -0.16], bodyPitch: 82, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      hipFlex: 2, hipAbd: 6, kneeFlex: 4, ankleFlex: 58,
      ikHands: {
        L: { pos: [0.22, 0.035, 0.42], pole: [0.28, 0.25, 0.12], targetIsWrist: true },
        R: { pos: [-0.22, 0.035, 0.42], pole: [-0.28, 0.25, 0.12], targetIsWrist: true },
      },
    },
    startLabel: 'Prancha alta',
    peakLabel: 'Peito próximo ao solo',
    returnLabel: 'Empurre firme',
    startCue: 'Corpo alinhado da cabeça aos calcanhares, glúteos e abdômen contraídos.',
    peakCue: 'Cotovelos em ~45° para trás; evite deixar o quadril cair.',
  }),

  // ---------------- COSTAS (BACK) ----------------
  lat_pulldown: makeBarRepSpec({
    defaultPreset: 'iso',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'cable_high', towerZ: 0.78, includeSeat: true, handProp: 'cable_bar', cableTarget: 'both', closedTrail: true },
    startPose: {
      bodyPitch: -2, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    peakPose: {
      bodyPitch: -10, spineFlex: -4, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    gripWidth: 0.68,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.42, 0.92, -0.05],
    elbowPoleR: [-0.42, 0.92, -0.05],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 1.44, 0.08], p1: [0, 1.07, 0.14] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 1.07, 0.14] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 1.07, 0.14], p1: [0, 1.44, 0.08] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.44, 0.08] },
    ],
    startLabel: 'Extensão acima da cabeça',
    peakLabel: 'Barra no alto do peito',
    returnLabel: 'Subida controlada',
    startCue: 'Estenda totalmente os dorsais no topo mantendo os ombros encaixados.',
    peakCue: 'Puxe os cotovelos para baixo levando a barra até a parte superior do peito.',
  }),

  pullup: makeBarRepSpec({
    defaultPreset: 'iso',
    cameraDist: 3.25,
    cameraTargetY: 1.25,
    startsAtTop: false,
    groundMode: 'hanging',
    equipment: { kind: 'pullup_bar', closedTrail: true },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, 0.19, -0.04], bodyPitch: 0, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.94,
      hipFlex: 4, hipAbd: 6, kneeFlex: 18, ankleFlex: -12,
    },
    peakPose: {
      rootPos: [0, 0.49, -0.06], bodyPitch: -8, spineFlex: -4, gripMode: 'bar_locked', fingerCurl: 0.94,
      hipFlex: 8, hipAbd: 6, kneeFlex: 26, ankleFlex: -14,
    },
    gripWidth: 0.66,
    gripMode: 'bar_locked',
    fingerCurl: 0.94,
    elbowPoleL: [0.42, 1.68, -0.10],
    elbowPoleR: [-0.42, 1.68, -0.10],
    segmentsFn: () => [
      { t0: 0.0, t1: 1.0, ease: 'linear', type: 'hold', p0: [0, 2.08, 0.00] },
    ],
    startLabel: 'Suspensão ativa na barra',
    peakLabel: 'Queixo acima da barra',
    returnLabel: 'Descida controlada',
    startCue: 'Ative as escápulas segurando firme a barra fixa sem balanço.',
    peakCue: 'Leve o peito à barra apontando os cotovelos para baixo.',
  }),

  bent_over_row: makeBarRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell', closedTrail: true },
    startPose: {
      bodyPitch: 48, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 54, hipAbd: 8, kneeFlex: 22, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 46, spineFlex: -2, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 54, hipAbd: 8, kneeFlex: 22, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    gripWidth: 0.56,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.28, 1.18, -0.30],
    elbowPoleR: [-0.28, 1.18, -0.30],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 0.62, 0.34], p1: [0, 0.89, 0.23] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.89, 0.23] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 0.89, 0.23], p1: [0, 0.62, 0.34] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.62, 0.34] },
    ],
    startLabel: 'Braços estendidos abaixo',
    peakLabel: 'Barra no abdômen',
    returnLabel: 'Alongamento dos dorsais',
    startCue: 'Coluna neutra inclinada a ~48° com pés fixos e joelhos semiflexionados.',
    peakCue: 'Puxe a barra em direção ao umbigo fechando as escápulas.',
  }),

  one_arm_row: makeRepSpec({
    defaultPreset: 'iso',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'bench_flat', benchOffsetX: 0.26, handProp: 'dumbbell_R' },
    trailBone: 'handR',
    startPose: {
      rootPos: [-0.08, -0.06, -0.10], bodyPitch: 74, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: [72, 16], hipAbd: 8, kneeFlex: [88, 16],
      ikKnees: { L: { pos: [0.20, 0.525, -0.34], anklePos: [0.20, 0.515, -0.74] } },
      ikHands: {
        L: { pos: [0.22, 0.47, 0.24], pole: [0.26, 0.65, 0.02], targetIsWrist: true },
        R: { pos: [-0.24, 0.34, 0.22], pole: [-0.30, 0.58, 0.02] },
      },
      ikFeet: { R: { pos: [-0.24, 0.0, -0.06], pole: [-0.24, 0.45, 0.35] } },
    },
    peakPose: {
      rootPos: [-0.08, -0.06, -0.10], bodyPitch: 74, spineFlex: 0, spineTwist: -4, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: [72, 16], hipAbd: 8, kneeFlex: [88, 16],
      ikKnees: { L: { pos: [0.20, 0.525, -0.34], anklePos: [0.20, 0.515, -0.74] } },
      ikHands: {
        L: { pos: [0.22, 0.47, 0.24], pole: [0.26, 0.65, 0.02], targetIsWrist: true },
        R: { pos: [-0.26, 0.66, 0.02], pole: [-0.32, 0.78, -0.32] },
      },
      ikFeet: { R: { pos: [-0.24, 0.0, -0.06], pole: [-0.24, 0.45, 0.35] } },
    },
    startLabel: 'Braço estendido',
    peakLabel: 'Cotovelo alto no quadril',
    returnLabel: 'Descida controlada',
    startCue: 'Mão e joelho esquerdo apoiados no banco, pé direito firme no chão.',
    peakCue: 'Puxe o haltere em arco para trás (em direção ao quadril) com coluna neutra.',
  }),

  seated_cable_row: makeBarRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'cable_low', towerZ: 1.05, includeSeat: true, handProp: 'cable_vbar', closedTrail: true },
    startPose: {
      bodyPitch: 6, spineFlex: 2, gripMode: 'neutral', fingerCurl: 0.90,
      ikFeet: {
        L: { pos: [0.14, 0.28, 0.68], pole: [0.15, 0.52, 0.36], flat: false, toeForward: [0, 0.55, 0.84] },
        R: { pos: [-0.14, 0.28, 0.68], pole: [-0.15, 0.52, 0.36], flat: false, toeForward: [0, 0.55, 0.84] },
      },
    },
    peakPose: {
      bodyPitch: -4, spineFlex: -2, gripMode: 'neutral', fingerCurl: 0.90,
      ikFeet: {
        L: { pos: [0.14, 0.28, 0.68], pole: [0.15, 0.52, 0.36], flat: false, toeForward: [0, 0.55, 0.84] },
        R: { pos: [-0.14, 0.28, 0.68], pole: [-0.15, 0.52, 0.36], flat: false, toeForward: [0, 0.55, 0.84] },
      },
    },
    gripWidth: 0.18,
    gripMode: 'neutral',
    fingerCurl: 0.90,
    elbowPoleL: [0.28, 0.72, -0.35],
    elbowPoleR: [-0.28, 0.72, -0.35],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 0.82, 0.58], p1: [0, 0.78, 0.20] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.78, 0.20] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 0.78, 0.20], p1: [0, 0.82, 0.58] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.82, 0.58] },
    ],
    startLabel: 'Escápulas à frente',
    peakLabel: 'Remada junto ao abdômen',
    returnLabel: 'Controle excêntrico',
    startCue: 'Peito aberto e pés firmes na plataforma com coluna neutra.',
    peakCue: 'Puxe o triângulo até o abdômen mantendo os ombros baixos.',
  }),

  straight_arm_pulldown: makeBarRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_high', towerZ: 0.85, handProp: 'cable_bar', closedTrail: false },
    startPose: {
      bodyPitch: 18, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 22, hipAbd: 8, kneeFlex: 18, ankleFlex: 8,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    gripWidth: 0.48,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    clearTorso: false,
    elbowPoleL: [0.24, 1.05, 0.05],
    elbowPoleR: [-0.24, 1.05, 0.05],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'arc', pivot: [0, 1.34, 0.16], radius: 0.50, startDeg: 34, endDeg: -68, axisU: [0, 0, 1], axisV: [0, 1, 0] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 1.34 + 0.50 * Math.sin((-68 * Math.PI) / 180), 0.16 + 0.50 * Math.cos((-68 * Math.PI) / 180)] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'arc', pivot: [0, 1.34, 0.16], radius: 0.50, startDeg: -68, endDeg: 34, axisU: [0, 0, 1], axisV: [0, 1, 0] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.34 + 0.50 * Math.sin((34 * Math.PI) / 180), 0.16 + 0.50 * Math.cos((34 * Math.PI) / 180)] },
    ],
    startLabel: 'Braços elevados',
    peakLabel: 'Barra à frente das coxas',
    returnLabel: 'Retorno mantendo arco',
    startCue: 'Mantenha braços quase estendidos e core travado.',
    peakCue: 'Abaixe a barra em arco circular usando apenas os dorsais até as coxas.',
  }),

  face_pull: makeRepSpec({
    defaultPreset: 'iso',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_high', towerZ: 0.85, cableTarget: 'split' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 88, shoulderAbd: 10, elbowFlex: 14,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.22], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
    },
    peakPose: {
      bodyPitch: -6, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 58, shoulderAbd: 64, shoulderRot: 10, elbowFlex: 96,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.22], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
    },
    startLabel: 'Braços estendidos',
    peakLabel: 'Puxada com rotação externa',
    returnLabel: 'Extensão controlada',
    startCue: 'Base alternada firme para evitar inclinar para frente.',
    peakCue: 'Puxe as pontas da corda ao lado das têmporas com punhos atrás dos cotovelos.',
  }),

  deadlift: (() => {
    const tl = buildTempoTimeline({ eccentricSec: 2.0, bottomPauseSec: 0.4, concentricSec: 1.5, topPauseSec: 0.5, startsAtTop: false });
    const feetPinned = {
      L: { pos: [0.145, 0.0, 0.04], pole: [0.155, 0.45, 0.48] },
      R: { pos: [-0.145, 0.0, 0.04], pole: [-0.155, 0.45, 0.48] },
    };
    const poseSetup = { rootPos: [0, -0.345, -0.11], bodyPitch: 52, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92, ikFeet: feetPinned };
    const poseKneePass = { rootPos: [0, -0.175, -0.05], bodyPitch: 30, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92, ikFeet: feetPinned };
    const poseLockout = { rootPos: [0, -0.015, -0.01], bodyPitch: 0, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92, ikFeet: feetPinned };
    const midCon = tl.t1 * 0.5;
    const midEcc = tl.t2 + (tl.t3 - tl.t2) * 0.5;
    return {
      defaultPreset: 'side',
      durationSec: tl.durationSec,
      groundMode: 'feet',
      equipment: { kind: 'none', handProp: 'barbell', closedTrail: true },
      trailBone: 'barMid',
      tempo: tl,
      barTrajectory: {
        gripWidth: 0.46,
        gripMode: 'bar_locked',
        fingerCurl: 0.92,
        elbowPoleL: [0.30, 0.65, -0.45],
        elbowPoleR: [-0.30, 0.65, -0.45],
        segments: [
          // Sincronizado exatamente com a extensão de quadril/joelhos -> braços estendidos rente às canelas e coxas
          { t0: 0.0, t1: midCon, ease: 'smoother', type: 'linear', p0: [0, 0.220, 0.135], p1: [0, 0.522, 0.130] },
          { t0: midCon, t1: tl.t1, ease: 'smoother', type: 'linear', p0: [0, 0.522, 0.130], p1: [0, 0.790, 0.125] },
          { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.790, 0.125] },
          { t0: tl.t2, t1: midEcc, ease: 'smoother', type: 'linear', p0: [0, 0.790, 0.125], p1: [0, 0.522, 0.130] },
          { t0: midEcc, t1: tl.t3, ease: 'smoother', type: 'linear', p0: [0, 0.522, 0.130], p1: [0, 0.220, 0.135] },
          { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.220, 0.135] },
        ],
      },
      keyframes: [
        { t: 0.0, ease: 'smoother', pose: poseSetup, phaseLabel: 'Setup sobre o médio-pé', cue: 'Coluna 100% neutra, barra colada às canelas sobre o médio-pé e braços estendidos.', activation: 0.35 },
        { t: midCon, ease: 'smoother', pose: poseKneePass, phaseLabel: 'Passagem pelos joelhos', cue: 'Empurre o chão mantendo a barra rente às canelas em linha vertical.', activation: 0.85 },
        { t: tl.t1, ease: 'smoother', pose: poseLockout, phaseLabel: 'Bloqueio ereto', cue: 'Estenda quadril e joelhos juntos sem hiperextender a lombar.', activation: 1.0 },
        { t: tl.t2, ease: 'smoother', pose: poseLockout, phaseLabel: 'Início da descida (dobradiça)', cue: 'Empurre o quadril para trás antes de flexionar os joelhos.', activation: 0.88 },
        { t: midEcc, ease: 'smoother', pose: poseKneePass, phaseLabel: 'Descida rente às pernas', cue: 'Desça a barra verticalmente colada às coxas e canelas com coluna neutra.', activation: 0.65 },
        { t: tl.t3, ease: 'smoother', pose: poseSetup, phaseLabel: 'Toque no solo', cue: 'Reestabilize a coluna neutra mantendo tensão nos dorsais.', activation: 0.30 },
        { t: 1.0, pose: poseSetup, phaseLabel: 'Setup sobre o médio-pé', cue: 'Coluna neutra, barra sobre o médio-pé.', activation: 0.30 },
      ],
    };
  })(),

  back_extension: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'bench_roman',
    equipment: { kind: 'bench_roman' },
    trailBone: 'head',
    startPose: {
      bodyPitch: 45, spineFlex: 34, gripMode: 'neutral', fingerCurl: 0.6,
      shoulderFlex: 24, shoulderAbd: 26, elbowFlex: 98,
      hipFlex: 2, hipAbd: 6, kneeFlex: 6,
    },
    peakPose: {
      bodyPitch: 45, spineFlex: -2, gripMode: 'neutral', fingerCurl: 0.6,
      shoulderFlex: 18, shoulderAbd: 28, elbowFlex: 104,
      hipFlex: 2, hipAbd: 6, kneeFlex: 6,
    },
    startLabel: 'Flexão do quadril',
    peakLabel: 'Linha neutra alinhada',
    returnLabel: 'Descida controlada',
    startCue: 'Quadril apoiado na borda superior e pernas estendidas presas atrás.',
    peakCue: 'Suba contraindo glúteos e lombares até alinhar tronco e pernas sem hiperextensão.',
  }),

  // ---------------- OMBROS (SHOULDERS) ----------------
  overhead_press: makeBarRepSpec({
    defaultPreset: 'iso',
    cameraDist: 3.12,
    cameraTargetY: 1.04,
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell', closedTrail: true },
    startPose: {
      bodyPitch: 0, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    gripWidth: 0.56,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.34, 1.15, 0.25],
    elbowPoleR: [-0.34, 1.15, 0.25],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'quad', p0: [0, 1.44, 0.22], ctrl: [0, 1.66, 0.24], p1: [0, 1.88, 0.08] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 1.88, 0.08] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'quad', p0: [0, 1.88, 0.08], ctrl: [0, 1.66, 0.24], p1: [0, 1.44, 0.22] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.44, 0.22] },
    ],
    startLabel: 'Barra na clavícula',
    peakLabel: 'Bloqueio acima da cabeça',
    returnLabel: 'Descida controlada',
    startCue: 'Abdômen e glúteos firmes; antebraços verticais sob a barra.',
    peakCue: 'Empurre verticalmente desviando suavemente do queixo e encaixando acima da cabeça.',
  }),

  lateral_raise: makeRepSpec({
    defaultPreset: 'front',
    durationSec: 2.7,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 4, gripMode: 'pronated', fingerCurl: 0.88,
      shoulderFlex: 8, shoulderAbd: 14, elbowFlex: 16,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 6, gripMode: 'pronated', fingerCurl: 0.88,
      shoulderFlex: 18, shoulderAbd: 84, elbowFlex: 18,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Halteres ao lado',
    peakLabel: 'Altura dos ombros',
    returnLabel: 'Descida controlada',
    startCue: 'Leve inclinação do tronco à frente e cotovelos suavemente flexionados.',
    peakCue: 'Eleve liderando pelos cotovelos no plano escapular (~30° à frente) até a linha dos ombros.',
  }),

  front_raise: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.6,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 2, gripMode: 'pronated', fingerCurl: 0.88,
      shoulderFlex: 6, shoulderAbd: 14, elbowFlex: 14,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 2, gripMode: 'pronated', fingerCurl: 0.88,
      shoulderFlex: 92, shoulderAbd: 14, elbowFlex: 16,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Braços à frente da coxa',
    peakLabel: 'Elevação na linha dos olhos',
    returnLabel: 'Retorno sem balanço',
    startCue: 'Mantenha o tronco firme sem usar impulso lombar.',
    peakCue: 'Suba até a altura dos ombros mantendo os trapézios relaxados.',
  }),

  reverse_fly: makeRepSpec({
    defaultPreset: 'top',
    durationSec: 2.8,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 64, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 66, shoulderAbd: 8, elbowFlex: 22,
      hipFlex: 64, hipAbd: 8, kneeFlex: 24, ankleFlex: 10,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 64, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 38, shoulderAbd: 82, elbowFlex: 24,
      hipFlex: 64, hipAbd: 8, kneeFlex: 24, ankleFlex: 10,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Braços abaixo do peito',
    peakLabel: 'Abertura posterior',
    returnLabel: 'Retorno controlado',
    startCue: 'Tronco inclinado próximo ao paralelo e coluna neutra.',
    peakCue: 'Abra os braços lateralmente focando no deltoide posterior sem encolher os ombros.',
  }),

  shrug: makeRepSpec({
    defaultPreset: 'front',
    durationSec: 2.3,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      shoulderElev: 0, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 0, shoulderAbd: 15, elbowFlex: 6,
      hipFlex: 2, hipAbd: 8, kneeFlex: 4,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      shoulderElev: 0.055, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: -2, shoulderAbd: 17, elbowFlex: 6, spineFlex: -2,
      hipFlex: 2, hipAbd: 8, kneeFlex: 4,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Ombros relaxados',
    peakLabel: 'Elevação de trapézio',
    returnLabel: 'Descida total',
    startCue: 'Braços totalmente estendidos segurando os halteres ou barra.',
    peakCue: 'Eleve os ombros reto em direção às orelhas e segure 1 segundo no topo.',
  }),

  // ---------------- BÍCEPS & ANTEBRAÇO ----------------
  biceps_curl: (() => {
    const tl = buildTempoTimeline({ eccentricSec: 2.0, bottomPauseSec: 0.4, concentricSec: 1.5, topPauseSec: 0.5, startsAtTop: false });
    const basePose = {
      bodyPitch: 0,
      spineFlex: 0,
      gripMode: 'supinated',
      fingerCurl: 0.92,
      ikFeet: {
        L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.45] },
        R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.45] },
      },
    };
    const arcPivot = [0, 1.1265, 0.018];
    const arcRadius = 0.336;
    const topDeg = 126;
    const botDeg = 18;
    const posBottom = [0, arcPivot[1] - arcRadius * Math.cos(botDeg * Math.PI / 180), arcPivot[2] + arcRadius * Math.sin(botDeg * Math.PI / 180)];
    const posPeak = [0, arcPivot[1] - arcRadius * Math.cos(topDeg * Math.PI / 180), arcPivot[2] + arcRadius * Math.sin(topDeg * Math.PI / 180)];
    return {
      defaultPreset: 'iso',
      durationSec: tl.durationSec,
      groundMode: 'feet',
      equipment: { kind: 'none', handProp: 'barbell', closedTrail: false },
      trailBone: 'barMid',
      tempo: tl,
      barTrajectory: {
        gripWidth: 0.38,
        gripMode: 'supinated',
        fingerCurl: 0.92,
        clearTorso: false,
        elbowPoleL: [0.19, 1.12, -0.45],
        elbowPoleR: [-0.19, 1.12, -0.45],
        segments: [
          // Arco circular estrito ao redor dos cotovelos fixos ao lado do tronco
          { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'arc', pivot: arcPivot, radius: arcRadius, startDeg: botDeg, endDeg: topDeg, axisU: [0, -1, 0], axisV: [0, 0, 1] },
          { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: posPeak },
          { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'arc', pivot: arcPivot, radius: arcRadius, startDeg: topDeg, endDeg: botDeg, axisU: [0, -1, 0], axisV: [0, 0, 1] },
          { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: posBottom },
        ],
      },
      keyframes: [
        { t: 0.0, ease: 'concentric', pose: basePose, phaseLabel: 'Extensão inicial controlada', cue: 'Cotovelos travados junto às costelas, punhos neutros e tronco firme.', activation: 0.24 },
        { t: tl.t1, ease: 'smoother', pose: basePose, phaseLabel: 'Contração máxima supinada', cue: 'Suba em arco circular puro sem projetar os ombros ou cotovelos à frente.', activation: 1.0 },
        { t: tl.t2, ease: 'eccentric', pose: basePose, phaseLabel: 'Descida excêntrica (2s)', cue: 'Controle o retorno até extensão quase completa sem hiperextensão.', activation: 0.72 },
        { t: tl.t3, ease: 'smoother', pose: basePose, phaseLabel: 'Pausa na base', cue: 'Mantenha tensão constante sem balanço lombar.', activation: 0.24 },
        { t: 1.0, pose: basePose, phaseLabel: 'Extensão inicial controlada', cue: 'Cotovelos travados junto às costelas.', activation: 0.24 },
      ],
    };
  })(),

  hammer_curl: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.6,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 4, shoulderAbd: 15, elbowFlex: 10,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 10, shoulderAbd: 15, elbowFlex: 128,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Pegada neutra embaixo',
    peakLabel: 'Rosca martelo no topo',
    returnLabel: 'Descida controlada',
    startCue: 'Halteres em pegada neutra (polegares apontando para cima).',
    peakCue: 'Mantenha os punhos neutros e os cotovelos colados ao tronco durante toda a subida.',
  }),

  preacher_curl: makeBarRepSpec({
    defaultPreset: 'iso',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'bench_preacher', handProp: 'ez_bar', closedTrail: false },
    startPose: {
      bodyPitch: 12, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.90,
      hipFlex: 106, hipAbd: 10, kneeFlex: 88, ankleFlex: 0,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    gripWidth: 0.40,
    gripMode: 'supinated',
    fingerCurl: 0.90,
    elbowPoleL: [0.22, 0.72, 0.25],
    elbowPoleR: [-0.22, 0.72, 0.25],
    segmentsFn: (tl) => {
      const piv = [0, 0.79, 0.28];
      const rad = 0.336;
      const d0 = -24;
      const d1 = 68;
      const pAt = (deg) => [0, piv[1] + rad * Math.sin((deg * Math.PI) / 180), piv[2] + rad * Math.cos((deg * Math.PI) / 180)];
      return [
        { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'arc', pivot: piv, radius: rad, startDeg: d0, endDeg: d1, axisU: [0, 0, 1], axisV: [0, 1, 0] },
        { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: pAt(d1) },
        { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'arc', pivot: piv, radius: rad, startDeg: d1, endDeg: d0, axisU: [0, 0, 1], axisV: [0, 1, 0] },
        { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: pAt(d0) },
      ];
    },
    startLabel: 'Braços apoiados no Scott',
    peakLabel: 'Pico supinado no banco Scott',
    returnLabel: 'Extensão segura',
    startCue: 'Tríceps firmemente apoiados na almofada sem desencostar os ombros.',
    peakCue: 'Suba controlando em arco circular puro mantendo tensão no bíceps.',
  }),

  incline_curl: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'bench_incline',
    equipment: { kind: 'bench_incline', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -42, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: -12, shoulderAbd: 14, elbowFlex: 10,
      hipFlex: 44, hipAbd: 16, kneeFlex: 82, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.18, 0.0, 0.42], pole: [0.20, 0.45, 0.72] },
        R: { pos: [-0.18, 0.0, 0.42], pole: [-0.20, 0.45, 0.72] },
      },
    },
    peakPose: {
      bodyPitch: -42, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: -6, shoulderAbd: 14, elbowFlex: 128,
      hipFlex: 44, hipAbd: 16, kneeFlex: 82, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.18, 0.0, 0.42], pole: [0.20, 0.45, 0.72] },
        R: { pos: [-0.18, 0.0, 0.42], pole: [-0.20, 0.45, 0.72] },
      },
    },
    startLabel: 'Ombro em extensão (alongado)',
    peakLabel: 'Flexão completa inclinado',
    returnLabel: 'Descida lenta',
    startCue: 'Braços pendem verticalmente atrás do tronco no banco a 45°.',
    peakCue: 'Flexione apenas o antebraço mantendo o cotovelo apontado para o chão.',
  }),

  wrist_curl: makeRepSpec({
    defaultPreset: 'iso',
    startsAtTop: false,
    eccentricSec: 1.6, bottomPauseSec: 0.4, concentricSec: 1.4, topPauseSec: 0.4,
    groundMode: 'bench_seated',
    equipment: { kind: 'bench_seated', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: 24, spineFlex: 4, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: 38, shoulderAbd: 12, elbowFlex: 75, wristFlex: -16,
      hipFlex: 114, hipAbd: 12, kneeFlex: 84, ankleFlex: 0,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    peakPose: {
      bodyPitch: 24, spineFlex: 4, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: 38, shoulderAbd: 12, elbowFlex: 75, wristFlex: 18,
      hipFlex: 114, hipAbd: 12, kneeFlex: 84, ankleFlex: 0,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    startLabel: 'Punhos estendidos',
    peakLabel: 'Flexão total de punho',
    returnLabel: 'Descida controlada',
    startCue: 'Antebraços apoiados nas coxas com apenas os punhos livres.',
    peakCue: 'Movimente somente a articulação do punho dentro da amplitude segura.',
  }),

  farmers_walk: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 1.8,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'pelvis',
    frames: [
      { t: 0.0, pose: { gripMode: 'neutral', fingerCurl: 0.92, shoulderFlex: -2, shoulderAbd: 18, elbowFlex: 8, hipFlex: [20, -14], kneeFlex: [14, 24], ankleFlex: [6, -12], spineTwist: 3 }, phaseLabel: 'Passo direito', cue: 'Ombros encaixados para baixo e trás, tronco ereto sem balançar lateralmente.', activation: 0.75 },
      { t: 0.5, pose: { gripMode: 'neutral', fingerCurl: 0.92, shoulderFlex: -2, shoulderAbd: 18, elbowFlex: 8, hipFlex: [-14, 20], kneeFlex: [24, 14], ankleFlex: [-12, 6], spineTwist: -3 }, phaseLabel: 'Passo esquerdo', cue: 'Passos curtos e firmes mantendo pegada forte e core ativado.', activation: 0.75 },
      { t: 1.0, pose: { gripMode: 'neutral', fingerCurl: 0.92, shoulderFlex: -2, shoulderAbd: 18, elbowFlex: 8, hipFlex: [20, -14], kneeFlex: [14, 24], ankleFlex: [6, -12], spineTwist: 3 }, phaseLabel: 'Passo direito', cue: 'Ombros encaixados para baixo e trás, tronco ereto sem balançar lateralmente.', activation: 0.75 },
    ],
  }),

  // ---------------- TRÍCEPS ----------------
  triceps_pushdown: makeBarRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_high', towerZ: 0.76, handProp: 'cable_vbar', closedTrail: false },
    startPose: {
      bodyPitch: 10, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 12, hipAbd: 8, kneeFlex: 14,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    gripWidth: 0.22,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.22, 1.11, -0.35],
    elbowPoleR: [-0.22, 1.11, -0.35],
    segmentsFn: (tl) => {
      const piv = [0, 1.11, 0.10];
      const rad = 0.336;
      const d0 = 102;
      const d1 = 12;
      const pAt = (deg) => [0, piv[1] - rad * Math.cos((deg * Math.PI) / 180), piv[2] + rad * Math.sin((deg * Math.PI) / 180)];
      return [
        { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'arc', pivot: piv, radius: rad, startDeg: d0, endDeg: d1, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: pAt(d1) },
        { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'arc', pivot: piv, radius: rad, startDeg: d1, endDeg: d0, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: pAt(d0) },
      ];
    },
    startLabel: 'Cotovelos flexionados',
    peakLabel: 'Extensão completa embaixo',
    returnLabel: 'Subida controlada até 90°+',
    startCue: 'Cotovelos travados ao lado das costelas.',
    peakCue: 'Estenda o antebraço em arco circular sem mover os ombros.',
  }),

  skullcrusher: makeBarRepSpec({
    defaultPreset: 'side',
    startsAtTop: true,
    groundMode: 'bench_flat',
    equipment: { kind: 'bench_flat', handProp: 'ez_bar', closedTrail: false },
    startPose: {
      bodyPitch: -90, spineFlex: -4, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.24, 0.0, 0.34], pole: [0.26, 0.45, 0.65] },
        R: { pos: [-0.24, 0.0, 0.34], pole: [-0.26, 0.45, 0.65] },
      },
    },
    gripWidth: 0.34,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.24, 0.80, -0.35],
    elbowPoleR: [-0.24, 0.80, -0.35],
    segmentsFn: (tl) => {
      const piv = [0, 0.82, -0.58];
      const rad = 0.336;
      const d0 = 18;
      const d1 = 102;
      const pAt = (deg) => [0, piv[1] + rad * Math.cos((deg * Math.PI) / 180), piv[2] - rad * Math.sin((deg * Math.PI) / 180)];
      return [
        { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'arc', pivot: piv, radius: rad, startDeg: d0, endDeg: d1, axisU: [0, 1, 0], axisV: [0, 0, -1] },
        { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: pAt(d1) },
        { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'arc', pivot: piv, radius: rad, startDeg: d1, endDeg: d0, axisU: [0, 1, 0], axisV: [0, 0, -1] },
        { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: pAt(d0) },
      ];
    },
    startLabel: 'Braços inclinados acima',
    peakLabel: 'Barra atrás da cabeça',
    returnLabel: 'Extensão de tríceps',
    startCue: 'Braços levemente inclinados para trás mantendo tensão constante.',
    peakCue: 'Flexione apenas os cotovelos levando a barra em arco atrás da testa.',
  }),

  overhead_triceps: makeRepSpec({
    defaultPreset: 'side',
    cameraDist: 3.12,
    cameraTargetY: 1.04,
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbell_mid' },
    trailBone: 'handR',
    startPose: {
      spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 164, shoulderAbd: 12, elbowFlex: 12,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 162, shoulderAbd: 14, elbowFlex: 118,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Extensão acima da cabeça',
    peakLabel: 'Alongamento atrás da nuca',
    returnLabel: 'Extensão acima da cabeça',
    startCue: 'Cotovelos apontados para cima ao lado das orelhas e core travado.',
    peakCue: 'Desça o haltere atrás da cabeça alongando a cabeça longa do tríceps.',
  }),

  dips: makeBarRepSpec({
    defaultPreset: 'iso',
    startsAtTop: true,
    groundMode: 'dip_bars',
    equipment: { kind: 'dip_bars', closedTrail: true },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, 0.34, 0.00], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 8, hipAbd: 6, kneeFlex: 42, ankleFlex: -10,
    },
    peakPose: {
      rootPos: [0, 0.08, -0.04], bodyPitch: 18, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 14, hipAbd: 6, kneeFlex: 46, ankleFlex: -12,
    },
    gripWidth: 0.58,
    gripMode: 'neutral',
    fingerCurl: 0.92,
    elbowPoleL: [0.34, 1.48, -0.45],
    elbowPoleR: [-0.34, 1.48, -0.45],
    segmentsFn: () => [
      { t0: 0.0, t1: 1.0, ease: 'linear', type: 'hold', p0: [0, 1.19, 0.00] },
    ],
    startLabel: 'Apoio alto nas paralelas',
    peakLabel: 'Descida controlada até 90°',
    returnLabel: 'Empurre firme',
    startCue: 'Mãos travadas nas paralelas com ombros baixos e escápulas deprimidas.',
    peakCue: 'Mantenha tronco estável e empurre estendendo os cotovelos.',
  }),

  triceps_kickback: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbell_R' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 64, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: [36, -16], shoulderAbd: [10, 14], elbowFlex: [20, 96],
      hipFlex: 62, hipAbd: 8, kneeFlex: 26, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 64, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: [36, -24], shoulderAbd: [10, 14], elbowFlex: [20, 8],
      hipFlex: 62, hipAbd: 8, kneeFlex: 26, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Cotovelo elevado em 90°',
    peakLabel: 'Extensão total para trás',
    returnLabel: 'Retorno mantendo braço alto',
    startCue: 'Braço colado e paralelo ao tronco, movendo apenas o antebraço.',
    peakCue: 'Estenda completamente atrás apertando o tríceps por 1 segundo.',
  }),

  // ---------------- PERNAS & GLÚTEOS ----------------
  squat: makeRepSpec({
    defaultPreset: 'iso',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell_back' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: 4, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: -32, shoulderAbd: 68, shoulderRot: 106, elbowFlex: 110,
      hipFlex: 4, hipAbd: 12, kneeFlex: 8,
      ikFeet: {
        L: { pos: [0.19, 0.0, 0.04], pole: [0.24, 0.45, 0.55] },
        R: { pos: [-0.19, 0.0, 0.04], pole: [-0.24, 0.45, 0.55] },
      },
    },
    peakPose: {
      rootPos: [0, -0.44, -0.10],
      bodyPitch: 26, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: -30, shoulderAbd: 68, shoulderRot: 106, elbowFlex: 110,
      ikFeet: {
        L: { pos: [0.19, 0.0, 0.04], pole: [0.24, 0.45, 0.55] },
        R: { pos: [-0.19, 0.0, 0.04], pole: [-0.24, 0.45, 0.55] },
      },
    },
    startLabel: 'Em pé (base firme)',
    peakLabel: 'Agachamento completo',
    returnLabel: 'Subida empurrando o chão',
    startCue: 'Pés na largura dos ombros, coluna neutra e barra apoiada atrás nos trapézios.',
    peakCue: 'Desça abrindo joelhos na linha dos pés até a coxa atingir a paralela.',
  }),

  leg_press: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: true,
    groundMode: 'manual',
    equipment: { kind: 'leg_press' },
    trailBone: 'footR',
    startPose: {
      rootPos: [0, -0.34, -0.18], bodyPitch: -54, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 12, shoulderAbd: 16, elbowFlex: 28,
      hipFlex: 62, hipAbd: 10, kneeFlex: 16, ankleFlex: 8,
    },
    peakPose: {
      rootPos: [0, -0.34, -0.18], bodyPitch: -54, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 12, shoulderAbd: 16, elbowFlex: 28,
      hipFlex: 118, hipAbd: 16, kneeFlex: 108, ankleFlex: 22,
    },
    startLabel: 'Extensão quase completa',
    peakLabel: 'Flexão profunda no Leg 45°',
    returnLabel: 'Empurre pelos calcanhares',
    startCue: 'Lombar e glúteos colados ao estofado; nunca hiperextenda os joelhos no topo.',
    peakCue: 'Desça a plataforma controladamente até ~90°+ nos joelhos sem tirar o quadril do banco.',
  }),

  leg_extension: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', rollerAtAnkles: true },
    trailBone: 'footR',
    startPose: {
      bodyPitch: -6, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 6, shoulderAbd: 18, elbowFlex: 22,
      hipFlex: 90, hipAbd: 8, kneeFlex: 94, ankleFlex: 6,
    },
    peakPose: {
      bodyPitch: -6, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 6, shoulderAbd: 18, elbowFlex: 22,
      hipFlex: 90, hipAbd: 8, kneeFlex: 6, ankleFlex: 12,
    },
    startLabel: 'Joelho flexionado',
    peakLabel: 'Extensão total (pico)',
    returnLabel: 'Descida controlada',
    startCue: 'Alinhe o eixo do joelho ao pivô da máquina e segure nas alças laterais.',
    peakCue: 'Estenda totalmente os joelhos contraindo o quadríceps por 1 segundo no topo.',
  }),

  lunge: makeRepSpec({
    defaultPreset: 'iso',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.05, -0.02], bodyPitch: 4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 2, shoulderAbd: 16, elbowFlex: 8,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.36], pole: [0.18, 0.45, 0.72] },
        R: { pos: [-0.16, 0.02, -0.44], pole: [-0.18, 0.42, -0.10], flat: false, toeForward: [0, -0.5, 0.86] },
      },
    },
    peakPose: {
      rootPos: [0, -0.31, -0.04], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 6, shoulderAbd: 16, elbowFlex: 8,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.36], pole: [0.18, 0.42, 0.65] },
        R: { pos: [-0.16, 0.02, -0.44], pole: [-0.18, 0.14, -0.12], flat: false, toeForward: [0, -0.5, 0.86] },
      },
    },
    startLabel: 'Base em tesoura',
    peakLabel: 'Afundo em 90°/90°',
    returnLabel: 'Subida pela perna da frente',
    startCue: 'Pés afastados na largura do quadril para manter equilíbrio lateral.',
    peakCue: 'Desça verticalmente até formar ~90° em ambos os joelhos sem tocar o chão com força.',
  }),

  bulgarian_squat: makeRepSpec({
    defaultPreset: 'iso',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'bench_flat', benchOffsetZ: -0.58, handProp: 'dumbbells' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.04, 0.02], bodyPitch: 8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 6, shoulderAbd: 16, elbowFlex: 8,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.70] },
        R: { pos: [-0.16, 0.47, -0.58], pole: [-0.18, 0.28, -0.18], flat: false, toeForward: [0, -0.4, 0.92] },
      },
    },
    peakPose: {
      rootPos: [0, -0.34, -0.02], bodyPitch: 16, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 10, shoulderAbd: 16, elbowFlex: 8,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.42, 0.64] },
        R: { pos: [-0.16, 0.47, -0.58], pole: [-0.18, 0.22, -0.22], flat: false, toeForward: [0, -0.4, 0.92] },
      },
    },
    startLabel: 'Pé traseiro elevado no banco',
    peakLabel: 'Descida profunda unilateral',
    returnLabel: 'Força no calcanhar dianteiro',
    startCue: 'Apoie o peito do pé traseiro sobre o banco e firme o pé dianteiro no chão.',
    peakCue: 'Concentre a força na perna dianteira descendo com controle até a paralela.',
  }),

  rdl: makeBarRepSpec({
    defaultPreset: 'side',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell', closedTrail: true },
    startPose: {
      rootPos: [0, -0.015, 0.0], bodyPitch: 4, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikFeet: {
        L: { pos: [0.145, 0.0, 0.04], pole: [0.155, 0.45, 0.46] },
        R: { pos: [-0.145, 0.0, 0.04], pole: [-0.155, 0.45, 0.46] },
      },
    },
    peakPose: {
      rootPos: [0, -0.045, -0.08], bodyPitch: 58, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikFeet: {
        L: { pos: [0.145, 0.0, 0.04], pole: [0.155, 0.45, 0.42] },
        R: { pos: [-0.145, 0.0, 0.04], pole: [-0.155, 0.45, 0.42] },
      },
    },
    gripWidth: 0.54,
    gripMode: 'bar_locked',
    fingerCurl: 0.92,
    elbowPoleL: [0.24, 0.95, -0.35],
    elbowPoleR: [-0.24, 0.95, -0.35],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'quad', p0: [0, 0.80, 0.14], ctrl: [0, 0.74, 0.22], p1: [0, 0.51, 0.25] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.51, 0.25] },
      { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'quad', p0: [0, 0.51, 0.25], ctrl: [0, 0.74, 0.22], p1: [0, 0.80, 0.14] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.80, 0.14] },
    ],
    startLabel: 'Em pé com barra nas coxas',
    peakLabel: 'Dobradiça de quadril (RDL)',
    returnLabel: 'Extensão pelo glúteo',
    startCue: 'Joelhos semiflexionados fixos (~16°) e coluna neutra travada.',
    peakCue: 'Empurre o quadril para trás mantendo a barra colada às coxas e canelas.',
  }),

  leg_curl_lying: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'bench_flat',
    equipment: { kind: 'machine_lying_curl' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 86, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 44, shoulderAbd: 18, elbowFlex: 72,
      hipFlex: -6, hipAbd: 8, kneeFlex: 12, ankleFlex: -15,
    },
    peakPose: {
      bodyPitch: 86, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 44, shoulderAbd: 18, elbowFlex: 72,
      hipFlex: -8, hipAbd: 8, kneeFlex: 118, ankleFlex: 10,
    },
    startLabel: 'Pernas estendidas',
    peakLabel: 'Calcanhares próximos ao glúteo',
    returnLabel: 'Descida lenta',
    startCue: 'Pressione o quadril contra o banco para não arquear a lombar ao puxar.',
    peakCue: 'Flexione os joelhos ao máximo sem levantar a pelve do estofado.',
  }),

  leg_curl_seated: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', rollerAtAnkles: true },
    trailBone: 'footR',
    startPose: {
      bodyPitch: -4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 45, shoulderAbd: 16, elbowFlex: 38,
      hipFlex: 88, hipAbd: 8, kneeFlex: 10, ankleFlex: 6,
    },
    peakPose: {
      bodyPitch: -4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 45, shoulderAbd: 16, elbowFlex: 38,
      hipFlex: 88, hipAbd: 8, kneeFlex: 106, ankleFlex: 10,
    },
    startLabel: 'Pernas à frente',
    peakLabel: 'Flexão completa sentado',
    returnLabel: 'Retorno controlado',
    startCue: 'Trave bem a almofada sobre as coxas e apoie a coluna no encosto.',
    peakCue: 'Puxe os calcanhares para baixo do assento com foco nos posteriores.',
  }),

  hip_thrust: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'bench_flat', crosswise: true, benchOffsetZ: -0.44, handProp: 'barbell_hip' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.58, 0.02], bodyPitch: -32, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: 12, shoulderAbd: 16, elbowFlex: 58,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.44], pole: [0.18, 0.48, 0.62] },
        R: { pos: [-0.16, 0.0, 0.44], pole: [-0.18, 0.48, 0.62] },
      },
    },
    peakPose: {
      rootPos: [0, -0.38, 0.00], bodyPitch: -86, spineFlex: 2, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: 8, shoulderAbd: 16, elbowFlex: 14,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.44], pole: [0.18, 0.50, 0.46] },
        R: { pos: [-0.16, 0.0, 0.44], pole: [-0.18, 0.50, 0.46] },
      },
    },
    startLabel: 'Quadril baixo',
    peakLabel: 'Extensão máxima (ponte)',
    returnLabel: 'Descida controlada',
    startCue: 'Apoie as escápulas na borda do banco com pés firmes no chão e barra no quadril.',
    peakCue: 'Suba até formar uma mesa plana com as canelas verticais em 90° e aperte os glúteos.',
  }),

  glute_kickback: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_low', towerZ: 0.72, cableTarget: 'footR' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 24, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 52, shoulderAbd: 12, elbowFlex: 22,
      hipFlex: [18, 22], hipAbd: 6, kneeFlex: [16, 26], ankleFlex: [6, 8],
      ikFeet: {
        L: { pos: [0.14, 0.0, -0.10], pole: [0.16, 0.45, 0.35] },
      },
    },
    peakPose: {
      bodyPitch: 24, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 52, shoulderAbd: 12, elbowFlex: 22,
      hipFlex: [18, -36], hipAbd: 6, kneeFlex: [16, 12], ankleFlex: [6, -10],
      ikFeet: {
        L: { pos: [0.14, 0.0, -0.10], pole: [0.16, 0.45, 0.35] },
      },
    },
    startLabel: 'Perna à frente',
    peakLabel: 'Coice estendido atrás',
    returnLabel: 'Retorno controlado',
    startCue: 'Segure na torre com pé de apoio firme no chão e pelve estável.',
    peakCue: 'Estenda a perna para trás contraindo exclusivamente o glúteo sem hiperextender a lombar.',
  }),

  abductor_machine: makeRepSpec({
    defaultPreset: 'front',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', abductorPads: true },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: -4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 14, shoulderAbd: 18, elbowFlex: 38,
      hipFlex: 88, hipAbd: 8, kneeFlex: 88,
    },
    peakPose: {
      bodyPitch: 6, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 14, shoulderAbd: 18, elbowFlex: 38,
      hipFlex: 96, hipAbd: 44, hipRot: 10, kneeFlex: 90,
    },
    startLabel: 'Joelhos juntos',
    peakLabel: 'Abdução máxima',
    returnLabel: 'Fechamento controlado',
    startCue: 'Sente firme com apoio na lombar.',
    peakCue: 'Empurre os joelhos para fora com controle e segure 1 segundo aberto.',
  }),

  calf_standing: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    eccentricSec: 1.8, bottomPauseSec: 0.4, concentricSec: 1.4, topPauseSec: 0.4,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'pelvis',
    startPose: {
      spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 0, shoulderAbd: 14, elbowFlex: 6,
      hipFlex: 2, hipAbd: 6, kneeFlex: 4, ankleFlex: 16,
    },
    peakPose: {
      rootPos: [0, 0.075, 0], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 0, shoulderAbd: 14, elbowFlex: 6,
      hipFlex: 2, hipAbd: 6, kneeFlex: 4, ankleFlex: -38,
    },
    startLabel: 'Calcanhar embaixo (alongado)',
    peakLabel: 'Extensão máxima na ponta dos pés',
    returnLabel: 'Descida lenta',
    startCue: 'Amplitude completa descendo o calcanhar antes de subir.',
    peakCue: 'Suba alto na ponta dos pés mantendo o joelho estendido sem dobrar.',
  }),

  calf_seated: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    eccentricSec: 1.8, bottomPauseSec: 0.4, concentricSec: 1.4, topPauseSec: 0.4,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', calfStep: true },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 0, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 36, shoulderAbd: 14, elbowFlex: 65,
      hipFlex: 94, hipAbd: 8, kneeFlex: 88, ankleFlex: 18,
    },
    peakPose: {
      bodyPitch: 0, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 36, shoulderAbd: 14, elbowFlex: 65,
      hipFlex: 94, hipAbd: 8, kneeFlex: 88, ankleFlex: -20,
    },
    startLabel: 'Tornozelo alongado',
    peakLabel: 'Contração do sóleo',
    returnLabel: 'Retorno controlado',
    startCue: 'Apoie a almofada logo acima dos joelhos.',
    peakCue: 'Empurre até o topo sustentando a contração antes de descer devagar.',
  }),

  // ---------------- ABDÔMEN & CORE ----------------
  crunch: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    eccentricSec: 1.8, bottomPauseSec: 0.4, concentricSec: 1.4, topPauseSec: 0.4,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'head',
    startPose: {
      rootPos: [0, -0.76, -0.04], bodyPitch: -90, spineFlex: 0, neckFlex: 4, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: 76, shoulderAbd: 64, shoulderRot: 28, elbowFlex: 110,
      ikFeet: {
        L: { pos: [0.15, 0.018, 0.48], pole: [0.16, 0.52, 0.25] },
        R: { pos: [-0.15, 0.018, 0.48], pole: [-0.16, 0.52, 0.25] },
      },
    },
    peakPose: {
      rootPos: [0, -0.73, -0.04], bodyPitch: -74, spineFlex: 34, neckFlex: 16, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: 76, shoulderAbd: 64, shoulderRot: 28, elbowFlex: 110,
      ikFeet: {
        L: { pos: [0.15, 0.018, 0.48], pole: [0.16, 0.52, 0.25] },
        R: { pos: [-0.15, 0.018, 0.48], pole: [-0.16, 0.52, 0.25] },
      },
    },
    startLabel: 'Deitado no colchonete',
    peakLabel: 'Flexão da coluna (supra)',
    returnLabel: 'Retorno sem soltar o abdômen',
    startCue: 'Pés firmes no solo e pontas dos dedos ao lado das têmporas sem puxar o pescoço.',
    peakCue: 'Enrole as costelas em direção ao quadril soltando o ar na subida.',
  }),

  leg_raise: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: -90, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      shoulderFlex: 0, shoulderAbd: 16, elbowFlex: 6,
      hipFlex: 8, hipAbd: 4, kneeFlex: 10,
    },
    peakPose: {
      bodyPitch: -90, spineFlex: 12, gripMode: 'flat_floor', fingerCurl: 0.0,
      shoulderFlex: 0, shoulderAbd: 16, elbowFlex: 6,
      hipFlex: 86, hipAbd: 4, kneeFlex: 10,
    },
    startLabel: 'Pernas baixas sem tocar o solo',
    peakLabel: 'Elevação vertical (infra)',
    returnLabel: 'Descida controlada',
    startCue: 'Pressione a lombar e as palmas contra o colchonete durante todo o exercício.',
    peakCue: 'Eleve as pernas juntas até 90° mantendo controle sem impulso.',
  }),

  cable_crunch: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    groundMode: 'floor',
    equipment: { kind: 'cable_high', towerZ: 0.78 },
    trailBone: 'head',
    startPose: {
      rootPos: [0, -0.37, -0.10], bodyPitch: 12, spineFlex: 4, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 82, shoulderAbd: 56, shoulderRot: 22, elbowFlex: 108,
      ikKnees: {
        L: { pos: [0.14, 0.075, -0.10], anklePos: [0.14, 0.115, -0.52] },
        R: { pos: [-0.14, 0.075, -0.10], anklePos: [-0.14, 0.115, -0.52] },
      },
    },
    peakPose: {
      rootPos: [0, -0.39, -0.14], bodyPitch: 42, spineFlex: 34, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 70, shoulderAbd: 58, shoulderRot: 22, elbowFlex: 108,
      ikKnees: {
        L: { pos: [0.14, 0.075, -0.10], anklePos: [0.14, 0.115, -0.52] },
        R: { pos: [-0.14, 0.075, -0.10], anklePos: [-0.14, 0.115, -0.52] },
      },
    },
    startLabel: 'Ajoelhado com corda junto à testa',
    peakLabel: 'Flexão abdominal contra carga',
    returnLabel: 'Subida resistindo',
    startCue: 'Ajoelhado com quadril fixo; mãos seguram a corda ao lado dos ombros/cabeça.',
    peakCue: 'Flexione a coluna enrolando os cotovelos em direção às coxas.',
  }),

  hanging_leg_raise: makeBarRepSpec({
    defaultPreset: 'side',
    cameraDist: 3.25,
    cameraTargetY: 1.25,
    startsAtTop: false,
    groundMode: 'hanging',
    equipment: { kind: 'pullup_bar', closedTrail: false },
    trailBone: 'footR',
    startPose: {
      rootPos: [0, 0.18, -0.04], bodyPitch: 0, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.94,
      hipFlex: 4, hipAbd: 4, kneeFlex: 8, ankleFlex: -12,
    },
    peakPose: {
      rootPos: [0, 0.18, -0.04], bodyPitch: -8, spineFlex: 14, gripMode: 'bar_locked', fingerCurl: 0.94,
      hipFlex: 96, hipAbd: 4, kneeFlex: 16, ankleFlex: -14,
    },
    gripWidth: 0.54,
    gripMode: 'bar_locked',
    fingerCurl: 0.94,
    elbowPoleL: [0.28, 1.72, -0.25],
    elbowPoleR: [-0.28, 1.72, -0.25],
    segmentsFn: () => [
      { t0: 0.0, t1: 1.0, ease: 'linear', type: 'hold', p0: [0, 2.08, 0.00] },
    ],
    startLabel: 'Suspenso imóvel na barra',
    peakLabel: 'Pernas elevadas à horizontal+',
    returnLabel: 'Descida sem balanço',
    startCue: 'Mãos travadas na barra fixa, ombros ativos e tronco imóvel.',
    peakCue: 'Enrole a pelve para cima subindo as pernas com controle.',
  }),

  ab_wheel: makeBarRepSpec({
    defaultPreset: 'side',
    startsAtTop: true,
    groundMode: 'floor',
    equipment: { kind: 'mat', handProp: 'ab_wheel', closedTrail: false },
    startPose: {
      rootPos: [0, -0.39, -0.22], bodyPitch: 56, spineFlex: 4, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikKnees: {
        L: { pos: [0.13, 0.068, -0.34], anklePos: [0.13, 0.115, -0.76] },
        R: { pos: [-0.13, 0.068, -0.34], anklePos: [-0.13, 0.115, -0.76] },
      },
    },
    peakPose: {
      rootPos: [0, -0.50, -0.02], bodyPitch: 80, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikKnees: {
        L: { pos: [0.13, 0.068, -0.34], anklePos: [0.13, 0.115, -0.76] },
        R: { pos: [-0.13, 0.068, -0.34], anklePos: [-0.13, 0.115, -0.76] },
      },
    },
    gripWidth: 0.26,
    gripMode: 'bar_locked',
    fingerCurl: 0.92,
    elbowPoleL: [0.22, 0.45, 0.15],
    elbowPoleR: [-0.22, 0.45, 0.15],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'linear', p0: [0, 0.11, 0.26], p1: [0, 0.11, 0.72] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.11, 0.72] },
      { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'linear', p0: [0, 0.11, 0.72], p1: [0, 0.11, 0.26] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.11, 0.26] },
    ],
    startLabel: 'Posição ajoelhada com rodinha',
    peakLabel: 'Extensão máxima sem quebrar lombar',
    returnLabel: 'Puxada pelo abdômen',
    startCue: 'Joelhos no colchonete com leve retroversão pélvica e core travado.',
    peakCue: 'Role à frente mantendo lombar neutra e braços estendidos.',
  }),

  plank: makeStretchSpec({
    defaultPreset: 'side',
    eccentricSec: 2.0, bottomPauseSec: 0.8, concentricSec: 2.0, topPauseSec: 0.4,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 80, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.3,
      shoulderFlex: 86, shoulderAbd: 10, elbowFlex: 90,
      hipFlex: 4, hipAbd: 6, kneeFlex: 4, ankleFlex: 45,
    },
    deepPose: {
      bodyPitch: 80, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.3,
      shoulderFlex: 88, shoulderAbd: 10, elbowFlex: 90,
      hipFlex: 2, hipAbd: 6, kneeFlex: 3, ankleFlex: 45,
    },
    holdLabel: 'Prancha isométrica firme',
    cue: 'Cotovelos abaixo dos ombros; corpo reto da cabeça aos calcanhares com glúteos contraídos.',
  }),

  side_plank: makeStretchSpec({
    defaultPreset: 'front',
    eccentricSec: 2.0, bottomPauseSec: 0.8, concentricSec: 2.0, topPauseSec: 0.4,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyRoll: 72, spineTilt: 0, gripMode: 'neutral', fingerCurl: 0.3,
      shoulderFlex: [0, 8], shoulderAbd: [12, 82], elbowFlex: [10, 88],
      hipFlex: 4, hipAbd: 2, kneeFlex: 4,
    },
    deepPose: {
      bodyRoll: 70, spineTilt: -4, gripMode: 'neutral', fingerCurl: 0.3,
      shoulderFlex: [0, 8], shoulderAbd: [18, 82], elbowFlex: [10, 88],
      hipFlex: 4, hipAbd: 2, kneeFlex: 4,
    },
    holdLabel: 'Alinhamento lateral (oblíquos)',
    cue: 'Cotovelo alinhado ao ombro de apoio e quadril alto formando uma linha reta lateral.',
  }),

  pallof_press: makeBarRepSpec({
    defaultPreset: 'iso',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_mid', towerZ: 0.78, handProp: 'cable_vbar', closedTrail: false },
    startPose: {
      bodyYaw: 90, spineTwist: 0, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      ikFeet: {
        L: { pos: [0.0, 0.0, -0.16], forward: [1, 0, 0], pole: [0.42, 0.45, -0.18] },
        R: { pos: [0.0, 0.0, 0.16], forward: [1, 0, 0], pole: [0.42, 0.45, 0.18] },
      },
    },
    gripWidth: 0.14,
    axis: 'z',
    gripMode: 'neutral',
    fingerCurl: 0.90,
    elbowPoleL: [0.14, 1.12, -0.32],
    elbowPoleR: [0.14, 1.12, 0.32],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0.28, 1.18, 0], p1: [0.54, 1.18, 0] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0.54, 1.18, 0] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0.54, 1.18, 0], p1: [0.28, 1.18, 0] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0.28, 1.18, 0] },
    ],
    startLabel: 'Mãos junto ao esterno',
    peakLabel: 'Extensão antirrotação',
    returnLabel: 'Retorno controlado',
    startCue: 'Base atlética perpendicular ao cabo; pés travados no chão.',
    peakCue: 'Estenda as mãos à frente resistindo à tração lateral sem girar os ombros.',
  }),

  // ---------------- CARDIO (6) ----------------
  treadmill: makeCycleSpec({
    defaultPreset: 'side',
    cameraDist: 2.95,
    durationSec: 0.95,
    groundMode: 'treadmill',
    equipment: { kind: 'treadmill' },
    trailBone: 'footR',
    frames: [
      { t: 0.0, pose: { bodyPitch: 8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [-28, 42], elbowFlex: 92, hipFlex: [36, -24], kneeFlex: [22, 42], ankleFlex: [10, -18] }, phaseLabel: 'Passada esquerda', cue: 'Postura alta, ombros soltos e braços em ~90° acompanhando o ritmo.', activation: 0.72 },
      { t: 0.25, pose: { bodyPitch: 8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.35, rootPos: [0, 0.02, 0], shoulderFlex: [4, 4], elbowFlex: 90, hipFlex: [8, 12], kneeFlex: [44, 16], ankleFlex: [6, 4] }, phaseLabel: 'Transição ativa', cue: 'Aterrissagem leve no médio-pé abaixo do centro de gravidade.', activation: 0.85 },
      { t: 0.50, pose: { bodyPitch: 8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [42, -28], elbowFlex: 92, hipFlex: [-24, 36], kneeFlex: [42, 22], ankleFlex: [-18, 10] }, phaseLabel: 'Passada direita', cue: 'Mantenha cadência uniforme e olhar à frente.', activation: 0.72 },
      { t: 0.75, pose: { bodyPitch: 8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.35, rootPos: [0, 0.02, 0], shoulderFlex: [4, 4], elbowFlex: 90, hipFlex: [12, 8], kneeFlex: [16, 44], ankleFlex: [4, 6] }, phaseLabel: 'Impulsão', cue: 'Solte o ar ritmado e evite passos excessivamente longos.', activation: 0.85 },
      { t: 1.0, pose: { bodyPitch: 8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [-28, 42], elbowFlex: 92, hipFlex: [36, -24], kneeFlex: [22, 42], ankleFlex: [10, -18] }, phaseLabel: 'Passada esquerda', cue: 'Postura alta, ombros soltos e braços em ~90°.', activation: 0.72 },
    ],
  }),

  stationary_bike: makeCycleSpec({
    defaultPreset: 'side',
    durationSec: 1.1,
    groundMode: 'manual',
    equipment: { kind: 'bike' },
    trailBone: 'footR',
    frames: [
      {
        t: 0.0,
        pose: {
          rootPos: [0, -0.02, -0.26], bodyPitch: 24, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [92, 48], kneeFlex: [98, 28], ankleFlex: [10, -10],
          ikHands: {
            L: { pos: [0.22, 0.92, 0.34], pole: [0.24, 0.96, 0.02] },
            R: { pos: [-0.22, 0.92, 0.34], pole: [-0.24, 0.96, 0.02] },
          },
        },
        phaseLabel: 'Empurro pedal direito',
        cue: 'Ajuste o selim na altura do quadril; joelho nunca trava totalmente embaixo.',
        activation: 0.80,
      },
      {
        t: 0.5,
        pose: {
          rootPos: [0, -0.02, -0.26], bodyPitch: 24, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [48, 92], kneeFlex: [28, 98], ankleFlex: [-10, 10],
          ikHands: {
            L: { pos: [0.22, 0.92, 0.34], pole: [0.24, 0.96, 0.02] },
            R: { pos: [-0.22, 0.92, 0.34], pole: [-0.24, 0.96, 0.02] },
          },
        },
        phaseLabel: 'Empurro pedal esquerdo',
        cue: 'Ombros relaxados no guidão e pedalada circular contínua.',
        activation: 0.80,
      },
      {
        t: 1.0,
        pose: {
          rootPos: [0, -0.02, -0.26], bodyPitch: 24, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [92, 48], kneeFlex: [98, 28], ankleFlex: [10, -10],
          ikHands: {
            L: { pos: [0.22, 0.92, 0.34], pole: [0.24, 0.96, 0.02] },
            R: { pos: [-0.22, 0.92, 0.34], pole: [-0.24, 0.96, 0.02] },
          },
        },
        phaseLabel: 'Empurro pedal direito',
        cue: 'Ajuste o selim na altura do quadril e mantenha cadência constante.',
        activation: 0.80,
      },
    ],
  }),

  elliptical: makeCycleSpec({
    defaultPreset: 'iso',
    cameraDist: 3.15,
    cameraTargetY: 1.00,
    durationSec: 1.2,
    groundMode: 'manual',
    equipment: { kind: 'elliptical' },
    trailBone: 'footR',
    frames: [
      { t: 0.0, pose: { rootPos: [0, 0.16, -0.05], bodyPitch: 8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88, shoulderFlex: [58, 24], shoulderAbd: 16, elbowFlex: [28, 68], hipFlex: [42, -16], kneeFlex: [36, 18] }, phaseLabel: 'Ciclo elíptico', cue: 'Pés totalmente apoiados nos pedais; empurre e puxe as hastes coordenadamente.', activation: 0.78 },
      { t: 0.5, pose: { rootPos: [0, 0.16, -0.05], bodyPitch: 8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88, shoulderFlex: [24, 58], shoulderAbd: 16, elbowFlex: [68, 28], hipFlex: [-16, 42], kneeFlex: [18, 36] }, phaseLabel: 'Ciclo alternado', cue: 'Tronco estável e core ativo sem jogar o peso todo nos braços.', activation: 0.78 },
      { t: 1.0, pose: { rootPos: [0, 0.16, -0.05], bodyPitch: 8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88, shoulderFlex: [58, 24], shoulderAbd: 16, elbowFlex: [28, 68], hipFlex: [42, -16], kneeFlex: [36, 18] }, phaseLabel: 'Ciclo elíptico', cue: 'Mantenha movimento fluido sem impacto nos joelhos.', activation: 0.78 },
    ],
  }),

  stair_climber: makeCycleSpec({
    defaultPreset: 'iso',
    cameraDist: 3.32,
    cameraTargetY: 1.08,
    durationSec: 1.35,
    groundMode: 'manual',
    equipment: { kind: 'stair_climber' },
    trailBone: 'footR',
    frames: [
      { t: 0.0, pose: { rootPos: [0, 0.48, -0.06], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.75, shoulderFlex: 20, shoulderAbd: 32, elbowFlex: 58, hipFlex: [72, 10], kneeFlex: [78, 12], ankleFlex: [10, -4] }, phaseLabel: 'Subida degrau esquerdo', cue: 'Pise com o pé inteiro no degrau; toque apenas de leve nos corrimãos laterais.', activation: 0.88 },
      { t: 0.5, pose: { rootPos: [0, 0.48, -0.06], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.75, shoulderFlex: 20, shoulderAbd: 32, elbowFlex: 58, hipFlex: [10, 72], kneeFlex: [12, 78], ankleFlex: [-4, 10] }, phaseLabel: 'Subida degrau direito', cue: 'Empurre pelo calcanhar mantendo postura ereta sem debruçar no painel.', activation: 0.88 },
      { t: 1.0, pose: { rootPos: [0, 0.48, -0.06], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.75, shoulderFlex: 20, shoulderAbd: 32, elbowFlex: 58, hipFlex: [72, 10], kneeFlex: [78, 12], ankleFlex: [10, -4] }, phaseLabel: 'Subida degrau esquerdo', cue: 'Cadência firme e respiração contínua.', activation: 0.88 },
    ],
  }),

  rowing_erg: {
    defaultPreset: 'side',
    durationSec: 2.1,
    groundMode: 'manual',
    equipment: { kind: 'rower', handProp: 'cable_vbar', closedTrail: false },
    trailBone: 'barMid',
    barTrajectory: {
      gripWidth: 0.26,
      gripMode: 'bar_locked',
      fingerCurl: 0.92,
      elbowPoleL: [0.24, 0.60, -0.25],
      elbowPoleR: [-0.24, 0.60, -0.25],
      segments: [
        { t0: 0.0, t1: 0.44, ease: 'smoother', type: 'linear', p0: [0, 0.50, 0.52], p1: [0, 0.62, 0.02] },
        { t0: 0.44, t1: 1.0, ease: 'smoother', type: 'linear', p0: [0, 0.62, 0.02], p1: [0, 0.50, 0.52] },
      ],
    },
    keyframes: [
      {
        t: 0.0,
        ease: 'smoother',
        pose: {
          rootPos: [0, -0.56, 0.01], bodyPitch: 12, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
          ikFeet: {
            L: { pos: [0.11, 0.24, 0.50], pole: [0.22, 0.54, 0.30], flat: false, toeForward: [0, 0.65, 0.76] },
            R: { pos: [-0.11, 0.24, 0.50], pole: [-0.22, 0.54, 0.30], flat: false, toeForward: [0, 0.65, 0.76] },
          },
        },
        phaseLabel: 'Ataque (catch)',
        cue: 'Pés firmes nos apoios, canelas verticais e tronco ~12° à frente.',
        activation: 0.45,
      },
      {
        t: 0.44,
        ease: 'smoother',
        pose: {
          rootPos: [0, -0.58, -0.32], bodyPitch: -18, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
          ikFeet: {
            L: { pos: [0.11, 0.24, 0.50], pole: [0.16, 0.50, 0.26], flat: false, toeForward: [0, 0.65, 0.76] },
            R: { pos: [-0.11, 0.24, 0.50], pole: [-0.16, 0.50, 0.26], flat: false, toeForward: [0, 0.65, 0.76] },
          },
        },
        phaseLabel: 'Finalização (puxada)',
        cue: 'Ordem da remada: Pernas → Tronco → Braços trazendo ao esterno.',
        activation: 1.0,
      },
      {
        t: 1.0,
        pose: {
          rootPos: [0, -0.56, 0.01], bodyPitch: 12, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
          ikFeet: {
            L: { pos: [0.11, 0.24, 0.50], pole: [0.22, 0.54, 0.30], flat: false, toeForward: [0, 0.65, 0.76] },
            R: { pos: [-0.11, 0.24, 0.50], pole: [-0.22, 0.54, 0.30], flat: false, toeForward: [0, 0.65, 0.76] },
          },
        },
        phaseLabel: 'Retorno (Braços → Tronco → Pernas)',
        cue: 'Estenda os braços, incline o tronco e flexione os joelhos suavemente.',
        activation: 0.35,
      },
    ],
  },

  jump_rope: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 0.72,
    groundMode: 'manual',
    equipment: { kind: 'none', handProp: 'jump_rope' },
    trailBone: 'pelvis',
    frames: [
      { t: 0.0, pose: { rootPos: [0, 0.02, 0], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90, shoulderFlex: 8, shoulderAbd: 24, elbowFlex: 74, hipFlex: 6, hipAbd: 5, kneeFlex: 16, ankleFlex: 4 }, phaseLabel: 'Aterrissagem elástica', cue: 'Saltos baixos na ponta dos pés, joelhos macios e cotovelos junto ao corpo.', activation: 0.75 },
      { t: 0.5, pose: { rootPos: [0, 0.11, 0], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90, shoulderFlex: 10, shoulderAbd: 24, elbowFlex: 74, hipFlex: 4, hipAbd: 5, kneeFlex: 6, ankleFlex: -28 }, phaseLabel: 'Salto', cue: 'Gire a corda apenas pelos punhos sem abrir os braços.', activation: 0.90 },
      { t: 1.0, pose: { rootPos: [0, 0.02, 0], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90, shoulderFlex: 8, shoulderAbd: 24, elbowFlex: 74, hipFlex: 6, hipAbd: 5, kneeFlex: 16, ankleFlex: 4 }, phaseLabel: 'Aterrissagem elástica', cue: 'Ritmo leve e contínuo.', activation: 0.75 },
    ],
  }),

  // ---------------- ALONGAMENTO & MOBILIDADE (18) ----------------
  cat_cow: makeStretchSpec({
    defaultPreset: 'side',
    eccentricSec: 1.9, bottomPauseSec: 0.6, concentricSec: 1.9, topPauseSec: 0.5,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'pelvis',
    basePose: {
      floorRef: 'quadruped', rootPos: [0, 0, -0.26], bodyPitch: 92, spineFlex: -16, neckFlex: -20,
      gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.13, 0.068, -0.28], anklePos: [0.13, 0.115, -0.70], toeBack: false },
        R: { pos: [-0.13, 0.068, -0.28], anklePos: [-0.13, 0.115, -0.70], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.16], pole: [0.20, 0.24, -0.08], targetIsWrist: true },
        R: { pos: [-0.18, 0.035, 0.16], pole: [-0.20, 0.24, -0.08], targetIsWrist: true },
      },
    },
    deepPose: {
      floorRef: 'quadruped', rootPos: [0, 0, -0.26], bodyPitch: 56, spineFlex: 36, neckFlex: 26,
      gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.13, 0.068, -0.28], anklePos: [0.13, 0.115, -0.70], toeBack: false },
        R: { pos: [-0.13, 0.068, -0.28], anklePos: [-0.13, 0.115, -0.70], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.16], pole: [0.20, 0.24, -0.08], targetIsWrist: true },
        R: { pos: [-0.18, 0.035, 0.16], pole: [-0.20, 0.24, -0.08], targetIsWrist: true },
      },
    },
    holdLabel: 'Gato (flexão global)',
    cue: 'Em 4 apoios: alterne entre estender o peito e arredondar a coluna empurrando o chão.',
  }),

  thoracic_rotation: (() => {
    const tl = buildTempoTimeline({ eccentricSec: 2.0, bottomPauseSec: 0.7, concentricSec: 2.0, topPauseSec: 0.5, startsAtTop: false });
    const sharedPins = {
      floorRef: 'quadruped',
      rootPos: [0, 0, -0.26],
      gripMode: { L: 'flat_floor', R: 'natural' },
      fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.14, 0.068, -0.28], anklePos: [0.14, 0.115, -0.70] },
        R: { pos: [-0.14, 0.068, -0.28], anklePos: [-0.14, 0.115, -0.70] },
      },
      ikHands: {
        L: { pos: [0.16, 0.035, 0.16], pole: [0.18, 0.24, -0.08], targetIsWrist: true },
      },
    };
    const poseThread = { ...sharedPins, bodyPitch: 88, spineTwist: 18, neckYaw: 16, shoulderFlex: [0, 54], shoulderAbd: [0, -14], shoulderRot: [0, -48], elbowFlex: [0, 56] };
    const poseMid    = { ...sharedPins, bodyPitch: 80, spineTwist: -10, neckYaw: -8, shoulderFlex: [0, 34], shoulderAbd: [0, 52], shoulderRot: [0, -8], elbowFlex: [0, 22] };
    const poseOpen   = { ...sharedPins, bodyPitch: 70, spineTwist: -40, neckYaw: -32, shoulderFlex: [0, -4], shoulderAbd: [0, 126], shoulderRot: [0, 12], elbowFlex: [0, 10] };
    const midCon = tl.t1 * 0.5;
    const midEcc = tl.t2 + (tl.t3 - tl.t2) * 0.5;
    return {
      defaultPreset: 'iso',
      durationSec: tl.durationSec,
      groundMode: 'floor',
      equipment: { kind: 'mat', closedTrail: false },
      trailBone: 'handR',
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'smoother', pose: poseThread, phaseLabel: 'Passagem por baixo (Thread)', cue: 'Empurre o chão com a mão de apoio mantendo os quadris nivelados sobre os joelhos.', activation: 0.45 },
        { t: midCon, ease: 'smoother', pose: poseMid, phaseLabel: 'Varredura lateral controlada', cue: 'Inicie a rotação torácica varrendo o braço sem desabar o ombro de apoio.', activation: 0.72 },
        { t: tl.t1, ease: 'smoother', pose: poseOpen, phaseLabel: 'Abertura torácica máxima', cue: 'Gire o tórax abrindo o braço para o teto acompanhando a mão com o olhar.', activation: 1.0 },
        { t: tl.t2, ease: 'smoother', pose: poseOpen, phaseLabel: 'Pausa respiratória aberta', cue: 'Inspire expandindo o peitoral mantendo o braço de apoio estendido.', activation: 0.95 },
        { t: midEcc, ease: 'smoother', pose: poseMid, phaseLabel: 'Retorno controlado', cue: 'Retorne a rotação torácica pela trajetória lateral suave.', activation: 0.65 },
        { t: tl.t3, ease: 'smoother', pose: poseThread, phaseLabel: 'Encaixe inferior', cue: 'Passe suavemente o braço por baixo alcançando longe sem mover o quadril.', activation: 0.45 },
        { t: 1.0, pose: poseThread, phaseLabel: 'Passagem por baixo (Thread)', cue: 'Quadril estável sobre os joelhos; mão de apoio firme no colchonete.', activation: 0.45 },
      ],
    };
  })(),

  shoulder_dislocate: makeBarRepSpec({
    defaultPreset: 'iso',
    startsAtTop: false,
    eccentricSec: 2.2, bottomPauseSec: 0.6, concentricSec: 2.0, topPauseSec: 0.5,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'stick', closedTrail: false },
    startPose: {
      bodyPitch: 0, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    gripWidth: 0.80,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.68, 1.25, -0.06],
    elbowPoleR: [-0.68, 1.25, -0.06],
    segmentsFn: (tl) => {
      const piv = [0, 1.37, 0.02];
      const rad = 0.46;
      const d0 = 22;
      const d1 = 278;
      const pAt = (deg) => [0, piv[1] - rad * Math.cos((deg * Math.PI) / 180), piv[2] + rad * Math.sin((deg * Math.PI) / 180)];
      return [
        { t0: 0.0, t1: tl.t1, ease: 'smoother', type: 'arc', pivot: piv, radius: rad, startDeg: d0, endDeg: d1, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: pAt(d1) },
        { t0: tl.t2, t1: tl.t3, ease: 'smoother', type: 'arc', pivot: piv, radius: rad, startDeg: d1, endDeg: d0, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: pAt(d0) },
      ];
    },
    startLabel: 'Bastão à frente das coxas',
    peakLabel: 'Passagem ampla acima e atrás',
    returnLabel: 'Retorno mantendo braços retos',
    startCue: 'Pegada aberta no bastão com pés firmes e core estável.',
    peakCue: 'Passe o bastão em arco amplo sobre a cabeça sem dobrar os cotovelos.',
  }),

  chest_wall_stretch: makeStretchSpec({
    defaultPreset: 'top',
    groundMode: 'feet',
    equipment: { kind: 'wall', wallSide: 'right' },
    basePose: {
      rootPos: [0, -0.03, 0.0], bodyYaw: -10, spineTwist: 4, spineFlex: 0, gripMode: { L: 'natural', R: 'flat_wall_right' }, fingerCurl: 0.0,
      shoulderFlex: [0, 4], shoulderAbd: [14, 88], elbowFlex: [8, 88],
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.20], pole: [0.18, 0.45, 0.60] },
        R: { pos: [-0.14, 0.0, -0.14], pole: [-0.16, 0.45, 0.22] },
      },
      ikHands: {
        R: { pos: [-0.41, 1.32, 0.16], pole: [-0.41, 1.24, -0.16], targetIsWrist: true },
      },
    },
    deepPose: {
      rootPos: [0, -0.03, 0.0], bodyYaw: -30, spineTwist: 18, spineFlex: 0, gripMode: { L: 'natural', R: 'flat_wall_right' }, fingerCurl: 0.0,
      shoulderFlex: [0, -12], shoulderAbd: [14, 92], elbowFlex: [8, 90],
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.20], pole: [0.18, 0.45, 0.60] },
        R: { pos: [-0.14, 0.0, -0.14], pole: [-0.16, 0.45, 0.22] },
      },
      ikHands: {
        R: { pos: [-0.41, 1.32, 0.16], pole: [-0.41, 1.24, -0.16], targetIsWrist: true },
      },
    },
    holdLabel: 'Alongamento de peitoral na parede',
    cue: 'Apoie a palma e antebraço a 90° na parede e gire suavemente o tronco para o lado oposto.',
  }),

  lat_bench_stretch: (() => {
    const tl = buildTempoTimeline({ eccentricSec: 2.4, bottomPauseSec: 1.2, concentricSec: 1.9, topPauseSec: 0.5, startsAtTop: true });
    const kZ = -0.34;
    const knees = {
      L: { pos: [0.14, 0.068, kZ], anklePos: [0.14, 0.115, kZ - 0.42] },
      R: { pos: [-0.14, 0.068, kZ], anklePos: [-0.14, 0.115, kZ - 0.42] },
    };
    const common = { gripMode: 'supinated', fingerCurl: 0.90, ikKnees: knees };
    // Exact 4-bar linkage stations (knees fixed at kZ=-0.34, elbows resting on bench top at [±0.19, 0.486, 0.24])
    const p0 = { ...common, rootPos: [0, -0.4043, -0.2228], bodyPitch: 50.08, spineFlex:   6, neckFlex:  6 };
    const p1 = { ...common, rootPos: [0, -0.3892, -0.2755], bodyPitch: 57.88, spineFlex:   1, neckFlex:  3 };
    const p2 = { ...common, rootPos: [0, -0.3830, -0.3288], bodyPitch: 65.25, spineFlex:  -3, neckFlex:  0 };
    const p3 = { ...common, rootPos: [0, -0.3849, -0.3800], bodyPitch: 74.32, spineFlex:  -8, neckFlex: -3 };
    const p4 = { ...common, rootPos: [0, -0.3948, -0.4255], bodyPitch: 87.93, spineFlex: -13, neckFlex: -6 };

    const elbowPivot = [0, 0.486, 0.24];
    const arcRadius = 0.336;
    const degs = [38, 60, 82, 102, 120];
    const pAt = (deg) => [
      0,
      elbowPivot[1] + arcRadius * Math.sin((deg * Math.PI) / 180),
      elbowPivot[2] + arcRadius * Math.cos((deg * Math.PI) / 180),
    ];
    const frac = [0.0, 0.30, 0.50, 0.70, 1.0];
    const qEcc = frac.map((u) => tl.t1 * u);
    const qCon = frac.map((u) => tl.t2 + (tl.t3 - tl.t2) * u);

    return {
      defaultPreset: 'side',
      durationSec: tl.durationSec,
      groundMode: 'floor',
      equipment: { kind: 'bench_flat', crosswise: true, benchOffsetZ: 0.35, handProp: 'stick', closedTrail: false },
      trailBone: 'barMid',
      tempo: tl,
      barTrajectory: {
        gripWidth: 0.38,
        gripMode: 'supinated',
        fingerCurl: 0.90,
        elbowPoleL: [0.19, 0.08, 0.24],
        elbowPoleR: [-0.19, 0.08, 0.24],
        segments: [
          { t0: qEcc[0], t1: qEcc[1], ease: 'linear', type: 'arc', pivot: elbowPivot, radius: arcRadius, startDeg: degs[0], endDeg: degs[1], axisU: [0, 0, 1], axisV: [0, 1, 0] },
          { t0: qEcc[1], t1: qEcc[2], ease: 'linear', type: 'arc', pivot: elbowPivot, radius: arcRadius, startDeg: degs[1], endDeg: degs[2], axisU: [0, 0, 1], axisV: [0, 1, 0] },
          { t0: qEcc[2], t1: qEcc[3], ease: 'linear', type: 'arc', pivot: elbowPivot, radius: arcRadius, startDeg: degs[2], endDeg: degs[3], axisU: [0, 0, 1], axisV: [0, 1, 0] },
          { t0: qEcc[3], t1: qEcc[4], ease: 'linear', type: 'arc', pivot: elbowPivot, radius: arcRadius, startDeg: degs[3], endDeg: degs[4], axisU: [0, 0, 1], axisV: [0, 1, 0] },
          { t0: tl.t1,   t1: tl.t2,   ease: 'smoother', type: 'hold', p0: pAt(degs[4]) },
          { t0: qCon[0], t1: qCon[1], ease: 'linear', type: 'arc', pivot: elbowPivot, radius: arcRadius, startDeg: degs[4], endDeg: degs[3], axisU: [0, 0, 1], axisV: [0, 1, 0] },
          { t0: qCon[1], t1: qCon[2], ease: 'linear', type: 'arc', pivot: elbowPivot, radius: arcRadius, startDeg: degs[3], endDeg: degs[2], axisU: [0, 0, 1], axisV: [0, 1, 0] },
          { t0: qCon[2], t1: qCon[3], ease: 'linear', type: 'arc', pivot: elbowPivot, radius: arcRadius, startDeg: degs[2], endDeg: degs[1], axisU: [0, 0, 1], axisV: [0, 1, 0] },
          { t0: qCon[3], t1: qCon[4], ease: 'linear', type: 'arc', pivot: elbowPivot, radius: arcRadius, startDeg: degs[1], endDeg: degs[0], axisU: [0, 0, 1], axisV: [0, 1, 0] },
          { t0: tl.t3,   t1: 1.0,     ease: 'smoother', type: 'hold', p0: pAt(degs[0]) },
        ],
      },
      keyframes: [
        { t: qEcc[0], ease: 'linear', pose: p0, phaseLabel: 'Apoio inicial no banco', cue: 'Ajoelhe atrás e apoie os cotovelos firmes sobre o estofado segurando o bastão.', activation: 0.35 },
        { t: qEcc[1], ease: 'linear', pose: p1, phaseLabel: 'Início do afundamento', cue: 'Empurre o quadril para trás mantendo os cotovelos fixos no banco.', activation: 0.55 },
        { t: qEcc[2], ease: 'linear', pose: p2, phaseLabel: 'Afundamento expiratório', cue: 'Expire descendo o peito entre os braços e flexionando os antebraços.', activation: 0.72 },
        { t: qEcc[3], ease: 'linear', pose: p3, phaseLabel: 'Extensão torácica progressiva', cue: 'Leve o bastão em direção à nuca sem tirar os cotovelos do banco.', activation: 0.88 },
        { t: qEcc[4], ease: 'smoother', pose: p4, phaseLabel: 'Descompressão máxima de dorsal', cue: 'Cotovelos fixos no banco; quadril recuado e peito aberto em extensão torácica.', activation: 1.0 },
        { t: qCon[0], ease: 'linear', pose: p4, phaseLabel: 'Sustentação profunda (1,2s)', cue: 'Respire fundo mantendo o esterno direcionado para o solo.', activation: 0.95 },
        { t: qCon[1], ease: 'linear', pose: p3, phaseLabel: 'Retorno controlado', cue: 'Comece a subir o tronco trazendo o quadril de volta com controle.', activation: 0.80 },
        { t: qCon[2], ease: 'linear', pose: p2, phaseLabel: 'Retorno suave', cue: 'Suba o tronco suavemente aliviando a tensão nos dorsais e ombros.', activation: 0.62 },
        { t: qCon[3], ease: 'linear', pose: p1, phaseLabel: 'Reposicionamento', cue: 'Volte o bastão à frente mantendo os cotovelos estáveis no estofado.', activation: 0.45 },
        { t: qCon[4], ease: 'smoother', pose: p0, phaseLabel: 'Posição inicial', cue: 'Cotovelos apoiados sobre o estofado do banco.', activation: 0.35 },
        { t: 1.0,     pose: p0, phaseLabel: 'Posição inicial', cue: 'Ajoelhe atrás e apoie os cotovelos firmes sobre o estofado segurando o bastão.', activation: 0.35 },
      ],
    };
  })(),

  hip_90_90: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 4.8,
    groundMode: 'seated_floor',
    equipment: { kind: 'mat' },
    trailBone: 'pelvis',
    closedTrail: false,
    frames: [
      { t: 0.0, ease: 'smoother', pose: { bodyPitch: 8, spineFlex: 0, spineTwist: -18, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikKnees: { L: { pos: [0.22, 0.095, 0.36], anklePos: [-0.14, 0.105, 0.46] }, R: { pos: [-0.46, 0.095, -0.14], anklePos: [-0.48, 0.105, -0.52] } } }, phaseLabel: 'Rotação 90/90 esquerda', cue: 'Ambos os joelhos a 90° apoiados no chão; coluna ereta sem desabar para trás.', activation: 0.7 },
      { t: 0.25, ease: 'smoother', pose: { bodyPitch: 6, spineFlex: 0, spineTwist: 0, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikFeet: { L: { pos: [0.18, 0.018, 0.48], pole: [0.18, 0.45, 0.35] }, R: { pos: [-0.18, 0.018, 0.48], pole: [-0.18, 0.45, 0.35] } } }, phaseLabel: 'Transição (limpador de para-brisa)', cue: 'Passe pelos calcanhares apoiados elevando os joelhos sem tirar o quadril do chão.', activation: 0.45 },
      { t: 0.50, ease: 'smoother', pose: { bodyPitch: 8, spineFlex: 0, spineTwist: 18, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikKnees: { L: { pos: [0.46, 0.095, -0.14], anklePos: [0.48, 0.105, -0.52] }, R: { pos: [-0.22, 0.095, 0.36], anklePos: [0.14, 0.105, 0.46] } } }, phaseLabel: 'Troca 90/90 direita', cue: 'Alterne a rotação interna/externa dos quadris mantendo os calcanhares no solo.', activation: 0.75 },
      { t: 0.75, ease: 'smoother', pose: { bodyPitch: 6, spineFlex: 0, spineTwist: 0, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikFeet: { L: { pos: [0.18, 0.018, 0.48], pole: [0.18, 0.45, 0.35] }, R: { pos: [-0.18, 0.018, 0.48], pole: [-0.18, 0.45, 0.35] } } }, phaseLabel: 'Retorno controlado', cue: 'Passe pelos calcanhares apoiados elevando os joelhos com controle.', activation: 0.45 },
      { t: 1.0, pose: { bodyPitch: 8, spineFlex: 0, spineTwist: -18, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikKnees: { L: { pos: [0.22, 0.095, 0.36], anklePos: [-0.14, 0.105, 0.46] }, R: { pos: [-0.46, 0.095, -0.14], anklePos: [-0.48, 0.105, -0.52] } } }, phaseLabel: 'Rotação 90/90 esquerda', cue: 'Ambos os joelhos a 90° apoiados no chão; coluna ereta sem desabar para trás.', activation: 0.7 },
    ],
  }),

  hip_flexor_stretch: makeStretchSpec({
    defaultPreset: 'side',
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      rootPos: [0, -0.45, -0.12], bodyPitch: 4, spineFlex: 0, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: 16, shoulderAbd: 16, elbowFlex: 38,
      ikFeet: { L: { pos: [0.16, 0.018, 0.36], pole: [0.18, 0.45, 0.62] } },
      ikKnees: { R: { pos: [-0.15, 0.068, -0.34], anklePos: [-0.15, 0.115, -0.76] } },
    },
    deepPose: {
      rootPos: [0, -0.46, -0.02], bodyPitch: -4, spineFlex: 0, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: [16, 152], shoulderAbd: [18, 14], elbowFlex: [40, 14],
      ikFeet: { L: { pos: [0.16, 0.018, 0.36], pole: [0.18, 0.42, 0.68] } },
      ikKnees: { R: { pos: [-0.15, 0.068, -0.34], anklePos: [-0.15, 0.115, -0.76] } },
    },
    holdLabel: 'Alongamento de psoas',
    cue: 'Joelho de trás no colchonete e pé dianteiro fixo; contraia o glúteo avançando o quadril.',
  }),

  frog_stretch: makeStretchSpec({
    defaultPreset: 'top',
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      rootPos: [0, -0.42, -0.16], bodyPitch: 82, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.42, 0.075, -0.24], anklePos: [0.44, 0.105, -0.64] },
        R: { pos: [-0.42, 0.075, -0.24], anklePos: [-0.44, 0.105, -0.64] },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.32], pole: [0.24, 0.24, 0.04], targetIsWrist: true },
        R: { pos: [-0.18, 0.035, 0.32], pole: [-0.24, 0.24, 0.04], targetIsWrist: true },
      },
    },
    deepPose: {
      rootPos: [0, -0.46, -0.24], bodyPitch: 86, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.48, 0.075, -0.26], anklePos: [0.50, 0.105, -0.66] },
        R: { pos: [-0.48, 0.075, -0.26], anklePos: [-0.50, 0.105, -0.66] },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.32], pole: [0.24, 0.22, 0.04], targetIsWrist: true },
        R: { pos: [-0.18, 0.035, 0.32], pole: [-0.24, 0.22, 0.04], targetIsWrist: true },
      },
    },
    holdLabel: 'Abertura de adutores (Sapo)',
    cue: 'Joelhos abertos e alinhados aos tornozelos; empurre o quadril suavemente para trás.',
  }),

  deep_squat_hold: makeStretchSpec({
    defaultPreset: 'iso',
    groundMode: 'feet',
    equipment: { kind: 'none' },
    basePose: {
      rootPos: [0, -0.49, -0.14], bodyPitch: 20, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.2,
      shoulderFlex: 68, shoulderAbd: 16, elbowFlex: 96,
      ikFeet: {
        L: { pos: [0.21, 0.0, 0.04], pole: [0.28, 0.45, 0.56] },
        R: { pos: [-0.21, 0.0, 0.04], pole: [-0.28, 0.45, 0.56] },
      },
    },
    deepPose: {
      rootPos: [0, -0.52, -0.14], bodyPitch: 18, spineFlex: 0, spineTwist: 6, gripMode: 'neutral', fingerCurl: 0.2,
      shoulderFlex: 68, shoulderAbd: 22, elbowFlex: 96,
      ikFeet: {
        L: { pos: [0.21, 0.0, 0.04], pole: [0.30, 0.45, 0.56] },
        R: { pos: [-0.21, 0.0, 0.04], pole: [-0.30, 0.45, 0.56] },
      },
    },
    holdLabel: 'Cócoras profundas (abertura)',
    cue: 'Calcanhares firmes no chão; use os cotovelos por dentro dos joelhos para abrir o quadril.',
  }),

  worlds_greatest: (() => {
    const tl = buildTempoTimeline({ eccentricSec: 2.0, bottomPauseSec: 0.7, concentricSec: 2.0, topPauseSec: 0.5, startsAtTop: false });
    const pins = {
      gripMode: { L: 'natural', R: 'flat_floor' },
      fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.42, 0.018, 0.44], pole: [0.48, 0.48, 0.65] },
        R: { pos: [-0.14, 0.08, -0.56], pole: [-0.14, 0.32, -0.30], targetIsFootBone: true },
      },
      ikHands: {
        R: { pos: [-0.08, 0.035, 0.34], pole: [-0.24, 0.28, 0.06], targetIsWrist: true },
      },
    };
    const pLow  = { ...pins, rootPos: [0, -0.53, -0.06], bodyPitch: 64, spineTwist: 0, neckYaw: 0, shoulderFlex: [56, 0], shoulderAbd: [26, 0], shoulderRot: [0, 0], elbowFlex: [62, 0] };
    const pMid  = { ...pins, rootPos: [0, -0.53, -0.06], bodyPitch: 62, spineTwist: 16, neckYaw: 10, shoulderFlex: [26, 0], shoulderAbd: [76, 0], shoulderRot: [0, 0], elbowFlex: [26, 0] };
    const pOpen = { ...pins, rootPos: [0, -0.53, -0.06], bodyPitch: 58, spineTwist: 32, neckYaw: 20, shoulderFlex: [-6, 0], shoulderAbd: [128, 0], shoulderRot: [0, 0], elbowFlex: [10, 0] };
    const midCon = tl.t1 * 0.5;
    const midEcc = tl.t2 + (tl.t3 - tl.t2) * 0.5;
    return {
      defaultPreset: 'iso',
      durationSec: tl.durationSec,
      groundMode: 'floor',
      equipment: { kind: 'mat', closedTrail: false },
      trailBone: 'handL',
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'smoother', pose: pLow, phaseLabel: 'Avanço baixo', cue: 'Pé da frente ao lado da mão de apoio e perna de trás estendida.', activation: 0.35 },
        { t: midCon, ease: 'smoother', pose: pMid, phaseLabel: 'Varredura aberta', cue: 'Inicie a rotação torácica mantendo a palma direita firme no colchonete.', activation: 0.72 },
        { t: tl.t1, ease: 'smoother', pose: pOpen, phaseLabel: 'Rotação torácica aberta', cue: 'Gire o tronco abrindo o braço interno para o teto acompanhando com o olhar.', activation: 1.0 },
        { t: tl.t2, ease: 'smoother', pose: pOpen, phaseLabel: 'Pausa respiratória', cue: 'Respire fundo abrindo o peitoral.', activation: 0.95 },
        { t: midEcc, ease: 'smoother', pose: pMid, phaseLabel: 'Retorno controlado', cue: 'Desça o braço pela abertura lateral com controle.', activation: 0.65 },
        { t: tl.t3, ease: 'smoother', pose: pLow, phaseLabel: 'Avanço baixo', cue: 'Reestabilize no apoio baixo.', activation: 0.35 },
        { t: 1.0, pose: pLow, phaseLabel: 'Avanço baixo', cue: 'Pé da frente ao lado da mão de apoio e perna de trás estendida.', activation: 0.35 },
      ],
    };
  })(),

  hamstring_stretch: makeStretchSpec({
    defaultPreset: 'side',
    groundMode: 'seated_floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 10, spineFlex: 4, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: 38, shoulderAbd: 16, elbowFlex: 18,
      ikFeet: { L: { pos: [0.12, 0.045, 0.80], pole: [0.12, 0.25, 0.42] } },
      ikKnees: { R: { pos: [-0.42, 0.095, 0.24], anklePos: [-0.08, 0.105, 0.38] } },
    },
    deepPose: {
      bodyPitch: 12, spineFlex: 14, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: 58, shoulderAbd: 16, elbowFlex: 12,
      ikFeet: { L: { pos: [0.12, 0.045, 0.80], pole: [0.12, 0.25, 0.42] } },
      ikKnees: { R: { pos: [-0.42, 0.095, 0.24], anklePos: [-0.08, 0.105, 0.38] } },
    },
    holdLabel: 'Alongamento de posteriores',
    cue: 'Avance o tronco a partir do quadril mantendo a coluna longa sem curvar os ombros.',
  }),

  pigeon_stretch: makeStretchSpec({
    defaultPreset: 'iso',
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      rootPos: [0, -0.66, -0.02], bodyPitch: 42, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.22, 0.095, 0.24], anklePos: [-0.14, 0.105, 0.34], toeBack: false },
        R: { pos: [-0.14, 0.095, -0.36], anklePos: [-0.14, 0.105, -0.78], toeBack: true },
      },
      ikHands: {
        L: { pos: [0.22, 0.035, 0.40], pole: [0.26, 0.24, 0.10], targetIsWrist: true },
        R: { pos: [-0.22, 0.035, 0.40], pole: [-0.26, 0.24, 0.10], targetIsWrist: true },
      },
    },
    deepPose: {
      rootPos: [0, -0.70, 0.04], bodyPitch: 68, spineFlex: 4, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.22, 0.095, 0.24], anklePos: [-0.14, 0.105, 0.34], toeBack: false },
        R: { pos: [-0.14, 0.095, -0.36], anklePos: [-0.14, 0.105, -0.78], toeBack: true },
      },
      ikHands: {
        L: { pos: [0.22, 0.035, 0.44], pole: [0.28, 0.20, 0.12], targetIsWrist: true },
        R: { pos: [-0.22, 0.035, 0.44], pole: [-0.28, 0.20, 0.12], targetIsWrist: true },
      },
    },
    holdLabel: 'Postura do Pombo (glúteo/piriforme)',
    cue: 'Canela da frente cruzada no solo e perna de trás estendida; afunde o tronco devagar.',
  }),

  quad_stretch: makeStretchSpec({
    defaultPreset: 'side',
    groundMode: 'feet',
    equipment: { kind: 'none' },
    basePose: {
      spineFlex: 0, gripMode: 'natural', fingerCurl: 0.2,
      shoulderFlex: [32, -32], shoulderAbd: [16, 12], elbowFlex: [22, 48],
      hipFlex: [4, -12], kneeFlex: [6, 122], ankleFlex: [2, -24],
      ikFeet: { L: { pos: [0.14, 0.0, 0.02], pole: [0.16, 0.45, 0.45] } },
    },
    deepPose: {
      spineFlex: 0, gripMode: 'natural', fingerCurl: 0.2,
      shoulderFlex: [36, -38], shoulderAbd: [18, 12], elbowFlex: [24, 54],
      hipFlex: [4, -22], kneeFlex: [6, 134], ankleFlex: [2, -28],
      ikFeet: { L: { pos: [0.14, 0.0, 0.02], pole: [0.16, 0.45, 0.45] } },
    },
    holdLabel: 'Alongamento de quadríceps',
    cue: 'Mantenha os joelhos próximos, pé de apoio firme e encaixe o quadril para frente.',
  }),

  ankle_wall_mob: makeRepSpec({
    defaultPreset: 'side',
    startsAtTop: false,
    eccentricSec: 1.8, bottomPauseSec: 0.6, concentricSec: 1.5, topPauseSec: 0.4,
    groundMode: 'feet',
    equipment: { kind: 'wall', wallZ: 0.62 },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.04, 0.04], bodyPitch: 8, spineFlex: 0, gripMode: 'flat_wall_front', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.14, 0.0, 0.36], pole: [0.15, 0.46, 0.60] },
        R: { pos: [-0.14, 0.0, 0.04], pole: [-0.15, 0.45, 0.38] },
      },
      ikHands: {
        L: { pos: [0.18, 1.24, 0.56], pole: [0.22, 1.12, 0.28], targetIsWrist: true },
        R: { pos: [-0.18, 1.24, 0.56], pole: [-0.22, 1.12, 0.28], targetIsWrist: true },
      },
    },
    peakPose: {
      rootPos: [0, -0.09, 0.12], bodyPitch: 14, spineFlex: 0, gripMode: 'flat_wall_front', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.14, 0.0, 0.36], pole: [0.15, 0.42, 0.78] },
        R: { pos: [-0.14, 0.0, 0.04], pole: [-0.15, 0.45, 0.44] },
      },
      ikHands: {
        L: { pos: [0.18, 1.24, 0.56], pole: [0.22, 1.08, 0.32], targetIsWrist: true },
        R: { pos: [-0.18, 1.24, 0.56], pole: [-0.22, 1.08, 0.32], targetIsWrist: true },
      },
    },
    startLabel: 'Posição neutra à parede',
    peakLabel: 'Dorsiflexão de tornozelo',
    returnLabel: 'Retorno controlado',
    startCue: 'Ponta do pé a poucos centímetros da parede e calcanhar firme no chão.',
    peakCue: 'Avance o joelho em direção à parede sem levantar o calcanhar.',
  }),

  calf_stretch: makeStretchSpec({
    defaultPreset: 'side',
    groundMode: 'feet',
    equipment: { kind: 'wall', wallZ: 0.68 },
    basePose: {
      rootPos: [0, -0.06, -0.04], bodyPitch: 20, spineFlex: 0, gripMode: 'flat_wall_front', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.14, 0.0, 0.28], pole: [0.16, 0.44, 0.58] },
        R: { pos: [-0.14, 0.0, -0.22], pole: [-0.16, 0.44, 0.06] },
      },
      ikHands: {
        L: { pos: [0.18, 1.18, 0.62], pole: [0.22, 1.06, 0.36], targetIsWrist: true },
        R: { pos: [-0.18, 1.18, 0.62], pole: [-0.22, 1.06, 0.36], targetIsWrist: true },
      },
    },
    deepPose: {
      rootPos: [0, -0.09, 0.04], bodyPitch: 28, spineFlex: 0, gripMode: 'flat_wall_front', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.14, 0.0, 0.28], pole: [0.16, 0.40, 0.66] },
        R: { pos: [-0.14, 0.0, -0.22], pole: [-0.16, 0.44, 0.08] },
      },
      ikHands: {
        L: { pos: [0.18, 1.18, 0.62], pole: [0.24, 1.02, 0.38], targetIsWrist: true },
        R: { pos: [-0.18, 1.18, 0.62], pole: [-0.24, 1.02, 0.38], targetIsWrist: true },
      },
    },
    holdLabel: 'Alongamento na parede',
    cue: 'Mantenha o joelho da perna de trás estendido e ambos os calcanhares firmes no chão.',
  }),

  child_pose: makeStretchSpec({
    defaultPreset: 'side',
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      rootPos: [0, -0.45, -0.24], bodyPitch: 66, spineFlex: 14, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.28, 0.095, -0.02], anklePos: [0.16, 0.115, -0.48], toeBack: false },
        R: { pos: [-0.28, 0.095, -0.02], anklePos: [-0.16, 0.115, -0.48], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.56], pole: [0.24, 0.24, 0.28], targetIsWrist: true },
        R: { pos: [-0.18, 0.035, 0.56], pole: [-0.24, 0.24, 0.28], targetIsWrist: true },
      },
    },
    deepPose: {
      rootPos: [0, -0.48, -0.26], bodyPitch: 82, spineFlex: 18, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.28, 0.095, -0.02], anklePos: [0.16, 0.115, -0.48], toeBack: false },
        R: { pos: [-0.28, 0.095, -0.02], anklePos: [-0.16, 0.115, -0.48], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.62], pole: [0.24, 0.20, 0.30], targetIsWrist: true },
        R: { pos: [-0.18, 0.035, 0.62], pole: [-0.24, 0.20, 0.30], targetIsWrist: true },
      },
    },
    holdLabel: 'Descompressão lombar (Criança)',
    cue: 'Quadril apoiado próximo aos calcanhares; caminhe com as mãos à frente inspirando nas costelas.',
  }),

  sleeper_stretch: makeStretchSpec({
    defaultPreset: 'top',
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyRoll: 86, spineFlex: 0, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: [10, 82], shoulderAbd: [12, 16], shoulderRot: [0, 0], elbowFlex: [22, 90],
      hipFlex: [48, 48], kneeFlex: [72, 72],
    },
    deepPose: {
      bodyRoll: 86, spineFlex: 0, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: [62, 82], shoulderAbd: [12, 16], shoulderRot: [0, -56], elbowFlex: [45, 90],
      hipFlex: [48, 48], kneeFlex: [72, 72],
    },
    holdLabel: 'Rotação interna controlada',
    cue: 'Deitado de lado sobre o ombro, use a mão livre para descer o antebraço devagar.',
  }),

  forearm_stretch: makeStretchSpec({
    defaultPreset: 'iso',
    groundMode: 'feet',
    equipment: { kind: 'none' },
    basePose: {
      spineFlex: 0, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: [68, 72], shoulderAbd: [-14, 10], elbowFlex: [36, 8], wristFlex: [0, -18],
      ikFeet: {
        L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.45] },
        R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.45] },
      },
    },
    deepPose: {
      spineFlex: 0, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: [70, 74], shoulderAbd: [-18, 10], elbowFlex: [32, 6], wristFlex: [0, -32],
      ikFeet: {
        L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.45] },
        R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.45] },
      },
    },
    holdLabel: 'Alongamento de flexores do punho',
    cue: 'Cotovelo estendido à frente; puxe os dedos suavemente para trás dentro da amplitude confortável.',
  }),
};

// ---------------- FALLBACK POR GRUPO MUSCULAR (CUSTOMIZADOS) ----------------
export const FALLBACK_BY_MUSCLE = {
  chest: 'bench_press_flat',
  back: 'bent_over_row',
  shoulders: 'overhead_press',
  biceps: 'biceps_curl',
  forearms: 'wrist_curl',
  triceps: 'triceps_pushdown',
  quads: 'squat',
  posterior_glutes: 'rdl',
  calves: 'calf_standing',
  core: 'plank',
  cardio: 'treadmill',
  mobility: 'cat_cow',
};

// ---------------- OVERRIDES INTELIGENTES PARA VARIANTES (121 EXERCÍCIOS) ----------------
export function resolveExerciseAnimationSpec(payload = {}) {
  const rawKey = String(payload.illustrationKey || '').trim().toLowerCase();
  const primary = String(payload.primaryMuscle || 'chest').trim().toLowerCase();
  const name = String(payload.exerciseName || '').toLowerCase();
  const equipTxt = String(payload.equipmentText || '').toLowerCase();

  const resolvedKey = ANIMATION_SPECS[rawKey]
    ? rawKey
    : (FALLBACK_BY_MUSCLE[primary] || 'squat');

  const base = ANIMATION_SPECS[resolvedKey];
  const cloned = JSON.parse(JSON.stringify(base));

  // Adapta barra vs halteres vs polia para variações que compartilham a chave
  if (equipTxt.includes('halter') || name.includes('halter')) {
    if (cloned.equipment.handProp === 'barbell' || cloned.equipment.handProp === 'ez_bar') {
      cloned.equipment.handProp = 'dumbbells';
    }
    if (name.includes('goblet') || name.includes('taça')) {
      cloned.equipment.handProp = 'dumbbells';
      cloned.keyframes.forEach((kf) => {
        kf.pose.shoulderFlex = 42;
        kf.pose.shoulderAbd = 10;
        kf.pose.shoulderRot = -18;
        kf.pose.elbowFlex = 112;
        kf.pose.forearmTwist = 0;
      });
    }
  } else if (equipTxt.includes('barra') && cloned.equipment.handProp === 'dumbbells' && !name.includes('alternada')) {
    cloned.equipment.handProp = 'barbell';
  }

  // Adapta pegada supinada (chin-up / puxada supinada) ou neutra (triângulo)
  if (name.includes('supinada') || name.includes('chin-up')) {
    if (cloned.barTrajectory) cloned.barTrajectory.gripMode = 'supinated';
    cloned.keyframes.forEach((kf) => {
      kf.pose.gripMode = 'supinated';
      kf.pose.shoulderAbd = 24;
    });
  } else if (name.includes('triângulo') || name.includes('neutra')) {
    if (cloned.barTrajectory) {
      cloned.barTrajectory.gripMode = 'neutral';
      if (cloned.barTrajectory.gripWidth > 0.30) cloned.barTrajectory.gripWidth = 0.22;
    }
    cloned.keyframes.forEach((kf) => {
      kf.pose.gripMode = 'neutral';
      kf.pose.shoulderAbd = 16;
    });
  } else if (name.includes('inversa')) {
    if (cloned.barTrajectory) cloned.barTrajectory.gripMode = 'bar_locked';
    cloned.keyframes.forEach((kf) => {
      kf.pose.gripMode = 'bar_locked';
    });
  }

  // Adapta flexora em pé vs deitado
  if (resolvedKey === 'leg_curl_lying' && name.includes('em pé')) {
    delete cloned.barTrajectory;
    cloned.groundMode = 'feet';
    cloned.equipment = { kind: 'machine_seat', rollerAtAnkles: false };
    const tl = cloned.tempo || buildTempoTimeline({ eccentricSec: 2.0, bottomPauseSec: 0.4, concentricSec: 1.5, topPauseSec: 0.4, startsAtTop: false });
    const standFeet = { L: { pos: [0.14, 0.0, 0.02], pole: [0.16, 0.45, 0.45] } };
    const pStart = { bodyPitch: 8, gripMode: 'neutral', fingerCurl: 0.88, shoulderFlex: 52, shoulderAbd: 14, elbowFlex: 24, hipFlex: [8, 0], kneeFlex: [10, 12], ikFeet: standFeet };
    const pPeak  = { bodyPitch: 8, gripMode: 'neutral', fingerCurl: 0.88, shoulderFlex: 52, shoulderAbd: 14, elbowFlex: 24, hipFlex: [8, -4], kneeFlex: [10, 114], ikFeet: standFeet };
    cloned.keyframes = [
      { t: 0.0, ease: 'concentric', pose: pStart, phaseLabel: 'Posição inicial', cue: 'Apoie na máquina com perna de apoio firme.', activation: 0.25 },
      { t: tl.t1, ease: 'smoother', pose: pPeak, phaseLabel: 'Pico de contração', cue: 'Flexione o joelho levando o calcanhar ao glúteo.', activation: 1.0 },
      { t: tl.t2, ease: 'eccentric', pose: pPeak, phaseLabel: 'Pico de contração', cue: 'Mantenha o quadril estabilizado.', activation: 0.94 },
      { t: tl.t3, ease: 'smoother', pose: pStart, phaseLabel: 'Retorno controlado', cue: 'Desça com controle.', activation: 0.28 },
      { t: 1.0, pose: pStart, phaseLabel: 'Posição inicial', cue: 'Perna estendida sem travar.', activation: 0.25 },
    ];
  }

  // Adapta tríceps no banco vs paralelas
  if (resolvedKey === 'dips' && name.includes('banco')) {
    delete cloned.barTrajectory;
    cloned.groundMode = 'floor';
    cloned.equipment = { kind: 'bench_flat' };
    const tl = cloned.tempo || buildTempoTimeline({ eccentricSec: 2.0, bottomPauseSec: 0.4, concentricSec: 1.5, topPauseSec: 0.4, startsAtTop: true });
    const benchFeet = {
      L: { pos: [0.15, 0.0, 0.62], pole: [0.16, 0.42, 0.42] },
      R: { pos: [-0.15, 0.0, 0.62], pole: [-0.16, 0.42, 0.42] },
    };
    const pTop = {
      rootPos: [0, -0.35, 0.22], bodyPitch: -8, gripMode: 'bar_locked', fingerCurl: 0.88,
      hipFlex: 68, kneeFlex: 72, ikFeet: benchFeet,
      ikHands: { L: { pos: [0.22, 0.455, -0.02], pole: [0.24, 0.65, -0.35], targetIsWrist: true }, R: { pos: [-0.22, 0.455, -0.02], pole: [-0.24, 0.65, -0.35], targetIsWrist: true } },
    };
    const pBot = {
      rootPos: [0, -0.52, 0.24], bodyPitch: -12, gripMode: 'bar_locked', fingerCurl: 0.88,
      hipFlex: 84, kneeFlex: 88, ikFeet: benchFeet,
      ikHands: { L: { pos: [0.22, 0.455, -0.02], pole: [0.26, 0.65, -0.42], targetIsWrist: true }, R: { pos: [-0.22, 0.455, -0.02], pole: [-0.26, 0.65, -0.42], targetIsWrist: true } },
    };
    cloned.keyframes = [
      { t: 0.0, ease: 'eccentric', pose: pTop, phaseLabel: 'Apoio no banco', cue: 'Mãos firmes na borda do banco e ombros encaixados.', activation: 0.25 },
      { t: tl.t1, ease: 'smoother', pose: pBot, phaseLabel: 'Descida a 90°', cue: 'Desça próximo ao banco apontando os cotovelos para trás.', activation: 1.0 },
      { t: tl.t2, ease: 'concentric', pose: pBot, phaseLabel: 'Subida firme', cue: 'Empurre o banco estendendo os cotovelos.', activation: 0.94 },
      { t: tl.t3, ease: 'smoother', pose: pTop, phaseLabel: 'Topo controlado', cue: 'Braços estendidos sem travar.', activation: 0.28 },
      { t: 1.0, pose: pTop, phaseLabel: 'Apoio no banco', cue: 'Mãos na borda do banco.', activation: 0.25 },
    ];
  }

  return { resolvedKey, spec: cloned };
}

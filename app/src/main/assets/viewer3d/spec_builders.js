import {
  smootherStep,
  evalEasing,
  buildTempoTimeline,
  parseTempoString,
  slerpEulerQuat,
} from './biomech_interpolator.js';
import { clampPoseSpec } from './joint_constraints.js';

export function lerpVal(a, b, t) {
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

function lerpIkEndpoint(ea, eb, t, rawT) {
  if (!ea && !eb) return null;
  if (!ea) return rawT < 0.5 ? null : eb;
  if (!eb) return rawT < 0.5 ? ea : null;
  const out = rawT < 0.5 ? { ...ea } : { ...eb };
  if (ea.pos && eb.pos) out.pos = lerpVec3(ea.pos, eb.pos, t);
  if (ea.pole && eb.pole) out.pole = lerpVec3(ea.pole, eb.pole, t);
  if (ea.anklePos && eb.anklePos) out.anklePos = lerpVec3(ea.anklePos, eb.anklePos, t);
  if (ea.handAxis && eb.handAxis) out.handAxis = lerpVec3(ea.handAxis, eb.handAxis, t);
  if (ea.forward && eb.forward) out.forward = lerpVec3(ea.forward, eb.forward, t);
  if (ea.toeForward && eb.toeForward) out.toeForward = lerpVec3(ea.toeForward, eb.toeForward, t);
  return out;
}

function lerpIkMap(ma, mb, t, rawT) {
  if (!ma && !mb) return null;
  if (!ma || !mb) return rawT < 0.5 ? (ma || null) : (mb || null);
  return {
    L: lerpIkEndpoint(ma.L, mb.L, t, rawT),
    R: lerpIkEndpoint(ma.R, mb.R, t, rawT),
  };
}

export function smoothEase(t) {
  return smootherStep(t);
}

const STRING_OR_BOOL_POSE_KEYS = new Set([
  'mocapId', 'gripMode', 'floorRef', 'forceGripMode', 'footFlat', 'disableBarTrajectory',
  'hipAbdWorldY', 'skipGroundSnap', 'pinHandsToBackBar', 'quadrupedStraightArms',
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
      out[k] = lerpIkMap(va, vb, t, rawT);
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
      const def =
        k === 'shoulderAbd' ? 10
        : (k === 'elbowFlex' ? 10
          : (k === 'hipAbd' ? 4
            : (k === 'kneeFlex' ? 4
              : (k === 'scapularRhythmScale' ? 1 : 0))));
      out[k] = lerpPairOrNum(va ?? def, vb ?? def, t);
    }
  }
  if (poseA.bodyPitch !== undefined && poseB.bodyPitch !== undefined &&
      poseA.bodyRoll !== undefined && poseB.bodyRoll !== undefined) {
    slerpEulerQuat(
      [poseA.bodyPitch, 0, poseA.bodyRoll],
      [poseB.bodyPitch, 0, poseB.bodyRoll],
      t,
    );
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
    if (kfs[i + 1].t - kfs[i].t < 1e-5) continue;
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
  const useNext = a.isHold
    ? false
    : (a.travelLabel
      ? false
      : (localT > 0.86 && b.phaseLabel && (b.t < 0.99 || a.phaseLabel !== b.phaseLabel)));
  let label = a.phaseLabel || 'Execução';
  let cue = a.cue || '';
  if (!a.isHold && a.travelLabel) {
    const holdEdge = a.t > 0.01 ? 0.03 : 0.14;
    if (localT < holdEdge) {
      label = a.phaseLabel || a.travelLabel;
      cue = a.cue || '';
    } else if (localT > 0.88 && b.phaseLabel) {
      label = b.phaseLabel;
      cue = b.cue || a.cue || '';
    } else {
      label = a.travelLabel;
      cue = b.cue || a.cue || '';
    }
  } else if (useNext) {
    label = b.phaseLabel || label;
    cue = b.cue || cue;
  }
  return {
    phase: p,
    pose,
    label,
    cue,
    activation: act,
  };
}

function buildRepKeyframes(tl, startsAtTop, { startPose, peakPose, startLabel, eccentricLabel, peakLabel, returnLabel, startCue, peakCue }) {
  const goLabel = startsAtTop
    ? (eccentricLabel && eccentricLabel !== 'Fase excêntrica' ? eccentricLabel : peakLabel)
    : peakLabel;
  const frames = [
    {
      t: 0.0,
      ease: startsAtTop ? 'eccentric' : 'concentric',
      pose: startPose,
      phaseLabel: startLabel,
      travelLabel: goLabel,
      cue: startCue,
      activation: 0.25,
    },
    {
      t: tl.t1,
      ease: 'smoother',
      pose: peakPose,
      phaseLabel: peakLabel,
      cue: peakCue,
      activation: 1.0,
    },
  ];
  if (tl.t2 - tl.t1 > 1e-4) {
    frames[frames.length - 1].isHold = true;
    frames.push({
      t: tl.t2,
      ease: startsAtTop ? 'concentric' : 'eccentric',
      pose: peakPose,
      phaseLabel: returnLabel || peakLabel,
      travelLabel: returnLabel || startLabel,
      cue: peakCue,
      activation: 0.94,
    });
  } else {
    frames[frames.length - 1].ease = startsAtTop ? 'concentric' : 'eccentric';
    frames[frames.length - 1].travelLabel = returnLabel || startLabel;
  }
  frames.push({
    t: tl.t3,
    ease: 'smoother',
    pose: startPose,
    phaseLabel: startLabel,
    cue: startCue || peakCue,
    activation: 0.28,
  });
  if (1.0 - tl.t3 > 1e-4) {
    frames[frames.length - 1].isHold = true;
    frames.push({ t: 1.0, pose: startPose, phaseLabel: startLabel, cue: startCue, activation: 0.25 });
  } else {
    frames[frames.length - 1].t = 1.0;
    frames[frames.length - 1].phaseLabel = startLabel;
    frames[frames.length - 1].cue = startCue;
  }
  return frames;
}

export function makeRepSpec({
  defaultPreset = 'iso',
  cameraDist = null,
  cameraTargetY = null,
  durationSec = null,
  tempo = null,
  eccentricSec = 3.0,
  bottomPauseSec = 1.0,
  concentricSec = 1.0,
  topPauseSec = 0.0,
  startsAtTop = false,
  groundMode = 'feet',
  equipment = { kind: 'none', handProp: 'none' },
  trailBone = null,
  trailBones = null,
  trailPhaseRange = null,
  trailLine = null,
  trailOffset = null,
  activeMuscleSide = null,
  highlightMuscles = null,
  primaryHighlightMuscles = null,
  cameraPresetOverrides = null,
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
  const tl = tempo
    ? parseTempoString(tempo, startsAtTop)
    : buildTempoTimeline({ eccentricSec, bottomPauseSec, concentricSec, topPauseSec, startsAtTop });
  const out = {
    defaultPreset,
    cameraDist,
    cameraTargetY,
    durationSec: durationSec ?? tl.durationSec,
    groundMode,
    equipment,
    trailBone,
    tempo: tl,
    keyframes: buildRepKeyframes(tl, startsAtTop, {
      startPose,
      peakPose,
      startLabel,
      eccentricLabel,
      peakLabel,
      returnLabel,
      startCue,
      peakCue,
    }),
  };
  if (trailOffset) out.trailOffset = trailOffset;
  if (trailBones) out.trailBones = trailBones;
  if (trailPhaseRange) out.trailPhaseRange = trailPhaseRange;
  if (trailLine) out.trailLine = trailLine;
  if (activeMuscleSide) out.activeMuscleSide = activeMuscleSide;
  if (highlightMuscles) out.highlightMuscles = highlightMuscles;
  if (primaryHighlightMuscles) out.primaryHighlightMuscles = primaryHighlightMuscles;
  if (cameraPresetOverrides) out.cameraPresetOverrides = cameraPresetOverrides;
  if (barTrajectory) out.barTrajectory = barTrajectory;
  return out;
}

export function makeStretchSpec({
  defaultPreset = 'iso',
  cameraDist = null,
  cameraTargetY = null,
  durationSec = null,
  tempo = null,
  eccentricSec = 3.0,
  bottomPauseSec = 2.0,
  concentricSec = 3.0,
  topPauseSec = 0.0,
  startsAtTop = true,
  groundMode = 'floor',
  equipment = { kind: 'mat', handProp: 'none' },
  trailBone = null,
  trailBones = null,
  trailPhaseRange = null,
  trailLine = null,
  trailOffset = null,
  activeMuscleSide = null,
  highlightMuscles = null,
  primaryHighlightMuscles = null,
  cameraPresetOverrides = null,
  basePose,
  deepPose,
  startLabel = 'Preparação',
  holdLabel = 'Alongamento controlado',
  returnLabel = 'Respiração e soltura',
  cue = '',
}) {
  return makeRepSpec({
    defaultPreset,
    cameraDist,
    cameraTargetY,
    durationSec,
    tempo,
    eccentricSec,
    bottomPauseSec,
    concentricSec,
    topPauseSec,
    startsAtTop,
    groundMode,
    equipment,
    trailBone,
    trailOffset,
    activeMuscleSide,
    highlightMuscles,
    cameraPresetOverrides,
    startPose: basePose,
    peakPose: deepPose,
    startLabel,
    peakLabel: holdLabel,
    returnLabel,
    startCue: cue,
    peakCue: cue,
  });
}

export function makeStaticBreathSpec({
  defaultPreset = 'iso',
  cameraDist = null,
  cameraTargetY = null,
  durationSec = 6.0,
  groundMode = 'floor',
  equipment = { kind: 'mat', handProp: 'none' },
  trailBone = null,
  trailBones = null,
  trailPhaseRange = null,
  trailLine = null,
  trailOffset = null,
  activeMuscleSide = null,
  highlightMuscles = null,
  primaryHighlightMuscles = null,
  cameraPresetOverrides = null,
  basePose,
  breathPose,
  holdLabel = 'Isometria e respiração',
  cue = '',
}) {
  const out = {
    defaultPreset,
    cameraDist,
    cameraTargetY,
    durationSec,
    groundMode,
    equipment,
    trailBone,
    tempo: {
      durationSec,
      isStaticLoop: true,
      tempoStr: `static-${durationSec}s`,
    },
    keyframes: [
      { t: 0.0, ease: 'smoother', pose: basePose, phaseLabel: holdLabel, cue, activation: 0.72 },
      { t: 0.5, ease: 'smoother', pose: breathPose, phaseLabel: holdLabel, cue, activation: 0.92 },
      { t: 1.0, pose: basePose, phaseLabel: holdLabel, cue, activation: 0.72 },
    ],
  };
  if (trailOffset) out.trailOffset = trailOffset;
  if (trailBones) out.trailBones = trailBones;
  if (trailPhaseRange) out.trailPhaseRange = trailPhaseRange;
  if (trailLine) out.trailLine = trailLine;
  if (activeMuscleSide) out.activeMuscleSide = activeMuscleSide;
  if (highlightMuscles) out.highlightMuscles = highlightMuscles;
  if (primaryHighlightMuscles) out.primaryHighlightMuscles = primaryHighlightMuscles;
  if (cameraPresetOverrides) out.cameraPresetOverrides = cameraPresetOverrides;
  return out;
}

export function makeBarRepSpec({
  defaultPreset = 'iso',
  cameraDist = null,
  cameraTargetY = null,
  tempo = null,
  eccentricSec = 3.0,
  bottomPauseSec = 1.0,
  concentricSec = 1.0,
  topPauseSec = 0.0,
  startsAtTop = true,
  groundMode = 'feet',
  equipment,
  trailBone = 'barMid',
  trailOffset = null,
  activeMuscleSide = null,
  cameraPresetOverrides = null,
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
  const tl = tempo
    ? parseTempoString(tempo, startsAtTop)
    : buildTempoTimeline({ eccentricSec, bottomPauseSec, concentricSec, topPauseSec, startsAtTop });
  const pk = peakPose || startPose;
  const out = {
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
      segments: segmentsFn(tl).filter((s) => s.t1 - s.t0 > 1e-4),
    },
    keyframes: buildRepKeyframes(tl, startsAtTop, {
      startPose,
      peakPose: pk,
      startLabel,
      peakLabel,
      returnLabel,
      startCue,
      peakCue,
    }),
  };
  if (trailOffset) out.trailOffset = trailOffset;
  if (activeMuscleSide) out.activeMuscleSide = activeMuscleSide;
  if (cameraPresetOverrides) out.cameraPresetOverrides = cameraPresetOverrides;
  return out;
}

export function makeCycleSpec({
  defaultPreset = 'iso',
  cameraDist = null,
  cameraTargetY = null,
  durationSec = 1.6,
  groundMode = 'feet',
  equipment = { kind: 'none', handProp: 'none' },
  trailBone = null,
  trailBones = null,
  trailPhaseRange = null,
  trailLine = null,
  trailOffset = null,
  activeMuscleSide = null,
  highlightMuscles = null,
  primaryHighlightMuscles = null,
  cameraPresetOverrides = null,
  closedTrail = true,
  tempoStr = null,
  frames,
}) {
  const out = {
    defaultPreset,
    cameraDist,
    cameraTargetY,
    durationSec,
    groundMode,
    equipment: { ...equipment, closedTrail },
    trailBone,
    tempo: {
      durationSec,
      isCycle: true,
      tempoStr: tempoStr || `cycle-${durationSec}s`,
    },
    keyframes: frames,
  };
  if (trailOffset) out.trailOffset = trailOffset;
  if (trailBones) out.trailBones = trailBones;
  if (trailPhaseRange) out.trailPhaseRange = trailPhaseRange;
  if (trailLine) out.trailLine = trailLine;
  if (activeMuscleSide) out.activeMuscleSide = activeMuscleSide;
  if (highlightMuscles) out.highlightMuscles = highlightMuscles;
  if (primaryHighlightMuscles) out.primaryHighlightMuscles = primaryHighlightMuscles;
  if (cameraPresetOverrides) out.cameraPresetOverrides = cameraPresetOverrides;
  return out;
}

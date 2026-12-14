// Biblioteca completa de especificações 3D para todas as 77 chaves únicas (121 exercícios)
// + fallback automático por grupo muscular para exercícios customizados.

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
  const x = Math.max(0, Math.min(1, t));
  return x * x * (3 - 2 * x);
}

const STRING_OR_BOOL_POSE_KEYS = new Set([
  'mocapId', 'gripMode', 'floorRef', 'forceGripMode', 'footFlat',
]);

export function interpolatePose(poseA = {}, poseB = {}, rawT) {
  const t = smoothEase(rawT);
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
      out[k] = lerpVal(va ?? 0, vb ?? 0, t);
    } else {
      const def = k === 'shoulderAbd' ? 10 : (k === 'elbowFlex' ? 10 : (k === 'hipAbd' ? 4 : (k === 'kneeFlex' ? 4 : 0)));
      out[k] = lerpPairOrNum(va ?? def, vb ?? def, t);
    }
  }
  return out;
}

export function sampleSpecAtPhase(spec, phase) {
  const p = ((phase % 1) + 1) % 1;
  const kfs = spec.keyframes;
  if (!kfs || kfs.length === 0) {
    return { pose: {}, label: 'Execução', cue: '', activation: 0.4 };
  }
  if (kfs.length === 1) {
    return {
      pose: kfs[0].pose,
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
  const pose = interpolatePose(a.pose, b.pose, localT);
  const act = lerpVal(a.activation ?? 0.3, b.activation ?? 0.3, smoothEase(localT));
  const useNext = localT > 0.35 && b.t < 0.99;
  const activeKf = useNext ? b : a;
  return {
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
  durationSec = 2.8,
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
}) {
  return {
    defaultPreset,
    cameraDist,
    cameraTargetY,
    durationSec,
    groundMode,
    equipment,
    trailBone,
    keyframes: [
      { t: 0.0, pose: startPose, phaseLabel: startLabel, cue: startCue, activation: 0.22 },
      { t: 0.44, pose: peakPose, phaseLabel: peakLabel, cue: peakCue, activation: 1.0 },
      { t: 0.58, pose: peakPose, phaseLabel: peakLabel, cue: peakCue, activation: 0.95 },
      { t: 1.0, pose: startPose, phaseLabel: returnLabel, cue: startCue || peakCue, activation: 0.25 },
    ],
  };
}

function makeStretchSpec({
  defaultPreset = 'iso',
  durationSec = 3.8,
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
  bench_press_flat: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.8,
    groundMode: 'bench_flat',
    equipment: { kind: 'bench_flat', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: -90, spineFlex: -4, gripMode: 'bar_locked', fingerCurl: 0.92,
      shoulderFlex: 86, shoulderAbd: 18, shoulderRot: 4, elbowFlex: 6,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.25, 0.0, 0.34], pole: [0.28, 0.45, 0.65] },
        R: { pos: [-0.25, 0.0, 0.34], pole: [-0.28, 0.45, 0.65] },
      },
    },
    peakPose: {
      bodyPitch: -90, spineFlex: -8, gripMode: 'bar_locked', fingerCurl: 0.92,
      shoulderFlex: 4, shoulderAbd: 60, shoulderRot: 2, elbowFlex: 98,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.25, 0.0, 0.34], pole: [0.28, 0.45, 0.65] },
        R: { pos: [-0.25, 0.0, 0.34], pole: [-0.28, 0.45, 0.65] },
      },
    },
    startLabel: 'Braços estendidos',
    peakLabel: 'Barra na linha do peitoral (45°)',
    returnLabel: 'Empurrando em J-curve',
    startCue: 'Escápulas retraídas no banco e pés firmes no chão.',
    peakCue: 'Cotovelos em ~45° com antebraços verticais; toque suave na linha média do peitoral.',
  }),

  bench_press_incline: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.8,
    groundMode: 'bench_incline',
    equipment: { kind: 'bench_incline', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: -56, spineFlex: -4,
      shoulderFlex: 90, shoulderAbd: 16, elbowFlex: 8, forearmTwist: -90,
      hipFlex: 32, hipAbd: 18, kneeFlex: 86, ankleFlex: -4,
    },
    peakPose: {
      bodyPitch: -56, spineFlex: -6,
      shoulderFlex: 22, shoulderAbd: 48, shoulderRot: 16, elbowFlex: 90, forearmTwist: -90,
      hipFlex: 32, hipAbd: 18, kneeFlex: 86, ankleFlex: -4,
    },
    startLabel: 'Topo do movimento',
    peakLabel: 'Peitoral superior alongado',
    returnLabel: 'Subida vertical controlada',
    startCue: 'Banco a 30°–45°; mantenha ombros encaixados no encosto.',
    peakCue: 'Desça a barra na porção superior do peito (abaixo das clavículas) com antebraços verticais.',
  }),

  bench_press_decline: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.8,
    groundMode: 'bench_decline',
    equipment: { kind: 'bench_decline', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: -108, spineFlex: -4,
      shoulderFlex: 82, shoulderAbd: 16, elbowFlex: 6, forearmTwist: -90,
      hipFlex: -12, hipAbd: 16, kneeFlex: 84, ankleFlex: 6,
    },
    peakPose: {
      bodyPitch: -108, spineFlex: -6,
      shoulderFlex: 4, shoulderAbd: 48, shoulderRot: 16, elbowFlex: 92, forearmTwist: -90,
      hipFlex: -12, hipAbd: 16, kneeFlex: 84, ankleFlex: 6,
    },
    startLabel: 'Início no topo',
    peakLabel: 'Porção inferior do peito',
    returnLabel: 'Empurre vertical',
    startCue: 'Pernas firmes no apoio; desça controlado até o peitoral inferior.',
    peakCue: 'Antebraços verticais alinhados à porção inferior do peito antes de subir.',
  }),

  chest_press_machine: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.6,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', chestHandles: true },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -6, gripMode: 'pronated', fingerCurl: 0.88,
      shoulderFlex: 40, shoulderAbd: 52, shoulderRot: -12, elbowFlex: 95,
      hipFlex: 88, hipAbd: 10, kneeFlex: 88,
    },
    peakPose: {
      bodyPitch: -6, gripMode: 'pronated', fingerCurl: 0.88,
      shoulderFlex: 88, shoulderAbd: 14, shoulderRot: 0, elbowFlex: 12,
      hipFlex: 88, hipAbd: 10, kneeFlex: 88,
    },
    startLabel: 'Pré-alongamento',
    peakLabel: 'Contração frontal',
    returnLabel: 'Retorno controlado',
    startCue: 'Costas totalmente apoiadas e ombros baixos.',
    peakCue: 'Empurre à frente fechando levemente sem travar os cotovelos.',
  }),

  chest_fly: makeRepSpec({
    defaultPreset: 'top',
    durationSec: 3.0,
    groundMode: 'bench_flat',
    equipment: { kind: 'bench_flat', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -90,
      shoulderFlex: 82, shoulderAbd: 14, shoulderRot: 6, elbowFlex: 18, forearmTwist: 0,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
    },
    peakPose: {
      bodyPitch: -90,
      shoulderFlex: 32, shoulderAbd: 72, shoulderRot: 16, elbowFlex: 28, forearmTwist: 0,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
    },
    startLabel: 'Fechado acima do peito',
    peakLabel: 'Abertura em arco amplo',
    returnLabel: 'Adução do peitoral',
    startCue: 'Palmas voltadas uma para a outra e cotovelos semiflexionados fixos.',
    peakCue: 'Abra em arco na linha do peito médio sentindo o peitoral alongar sem despencar os cotovelos.',
  }),

  cable_crossover: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.8,
    groundMode: 'feet',
    equipment: { kind: 'cable_dual', pulleyY: 1.88, towerZ: -0.10 },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 12, spineFlex: 4,
      shoulderFlex: 58, shoulderAbd: 74, elbowFlex: 28, forearmTwist: 0,
      hipFlex: [14, -12], hipAbd: 7, kneeFlex: [16, 16], ankleFlex: [4, -10],
    },
    peakPose: {
      bodyPitch: 14, spineFlex: 8,
      shoulderFlex: 62, shoulderAbd: -8, elbowFlex: 22, forearmTwist: 0,
      hipFlex: [14, -12], hipAbd: 7, kneeFlex: [16, 16], ankleFlex: [4, -10],
    },
    startLabel: 'Abertura com cabos',
    peakLabel: 'Cruzamento à frente',
    returnLabel: 'Controle excêntrico',
    startCue: 'Um pé à frente para estabilidade e tronco levemente inclinado.',
    peakCue: 'Feche os punhos à frente do abdômen apertando o peitoral por 1 segundo.',
  }),

  pushup: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.6,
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
  lat_pulldown: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.8,
    groundMode: 'bench_seated',
    equipment: { kind: 'cable_high', towerZ: 0.78, includeSeat: true, handProp: 'cable_bar', cableTarget: 'both' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: -2, spineFlex: 0,
      shoulderFlex: 148, shoulderAbd: 42, elbowFlex: 14, forearmTwist: -90,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
    },
    peakPose: {
      bodyPitch: -10, spineFlex: -4,
      shoulderFlex: 26, shoulderAbd: 50, elbowFlex: 105, forearmTwist: -90,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
    },
    startLabel: 'Extensão acima da cabeça',
    peakLabel: 'Barra no alto do peito',
    returnLabel: 'Subida controlada',
    startCue: 'Estenda totalmente os dorsais no topo mantendo os ombros encaixados.',
    peakCue: 'Puxe os cotovelos para baixo e para trás levando a barra até a clavícula.',
  }),

  pullup: makeRepSpec({
    defaultPreset: 'iso',
    cameraDist: 3.25,
    cameraTargetY: 1.15,
    durationSec: 3.0,
    groundMode: 'hanging',
    equipment: { kind: 'pullup_bar' },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: 0,
      shoulderFlex: 152, shoulderAbd: 32, elbowFlex: 10, forearmTwist: -90,
      hipFlex: 4, hipAbd: 6, kneeFlex: 14,
    },
    peakPose: {
      bodyPitch: -8, spineFlex: -6,
      shoulderFlex: 25, shoulderAbd: 45, elbowFlex: 112, forearmTwist: -90,
      hipFlex: 8, hipAbd: 6, kneeFlex: 24,
    },
    startLabel: 'Suspensão ativa',
    peakLabel: 'Queixo acima da barra',
    returnLabel: 'Descida controlada',
    startCue: 'Ative as escápulas antes de flexionar os braços; sem balanço.',
    peakCue: 'Leve o peito em direção à barra apontando os cotovelos para o chão.',
  }),

  bent_over_row: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.8,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: 48, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.88,
      shoulderFlex: 48, shoulderAbd: 14, elbowFlex: 10,
      hipFlex: 54, hipAbd: 8, kneeFlex: 22, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 46, spineFlex: -4, gripMode: 'bar_locked', fingerCurl: 0.88,
      shoulderFlex: -22, shoulderAbd: 26, elbowFlex: 104,
      hipFlex: 54, hipAbd: 8, kneeFlex: 22, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Braços estendidos abaixo',
    peakLabel: 'Barra no abdômen',
    returnLabel: 'Alongamento dos dorsais',
    startCue: 'Coluna neutra inclinada a ~45° com joelhos levemente flexionados.',
    peakCue: 'Puxe a barra na direção do umbigo fechando as escápulas no topo.',
  }),

  one_arm_row: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.7,
    groundMode: 'feet',
    equipment: { kind: 'bench_flat', benchOffsetX: 0.26, handProp: 'dumbbell_R' },
    trailBone: 'handR',
    startPose: {
      rootPos: [-0.08, -0.06, -0.10], bodyPitch: 74, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: [76, 74], shoulderAbd: [10, 10], elbowFlex: [8, 8],
      hipFlex: [72, 16], hipAbd: 8, kneeFlex: [88, 16],
      ikKnees: { L: { pos: [0.20, 0.525, -0.34], anklePos: [0.20, 0.515, -0.74] } },
      ikHands: {
        L: { pos: [0.22, 0.47, 0.24], pole: [0.26, 0.65, 0.02], targetIsWrist: true },
        R: { pos: [-0.24, 0.34, 0.22], pole: [-0.30, 0.58, 0.02] },
      },
      ikFeet: { R: { pos: [-0.24, 0.0, -0.06], pole: [-0.24, 0.45, 0.35] } },
    },
    peakPose: {
      rootPos: [-0.08, -0.06, -0.10], bodyPitch: 74, spineFlex: 0, spineTwist: -6, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: [76, -18], shoulderAbd: [10, 18], elbowFlex: [8, 96],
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
    peakCue: 'Puxe o haltere em arco para trás (em direção ao bolso) sem girar o tronco.',
  }),

  seated_cable_row: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.7,
    groundMode: 'bench_seated',
    equipment: { kind: 'cable_low', towerZ: 1.05, includeSeat: true, handProp: 'cable_vbar' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 8, spineFlex: 6,
      shoulderFlex: 78, shoulderAbd: 14, elbowFlex: 12, forearmTwist: 0,
      hipFlex: 92, hipAbd: 8, kneeFlex: 24, ankleFlex: 6,
    },
    peakPose: {
      bodyPitch: -4, spineFlex: -4,
      shoulderFlex: -16, shoulderAbd: 24, elbowFlex: 102, forearmTwist: 0,
      hipFlex: 82, hipAbd: 8, kneeFlex: 24, ankleFlex: 6,
    },
    startLabel: 'Escápulas à frente',
    peakLabel: 'Remada junto ao abdômen',
    returnLabel: 'Controle excêntrico',
    startCue: 'Peito aberto e joelhos semiflexionados apoiados na plataforma.',
    peakCue: 'Puxe os cotovelos para trás mantendo ombros longe das orelhas.',
  }),

  straight_arm_pulldown: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.8,
    groundMode: 'feet',
    equipment: { kind: 'cable_high', towerZ: 0.85, handProp: 'cable_bar' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 18,
      shoulderFlex: 132, shoulderAbd: 14, elbowFlex: 16, forearmTwist: -90,
      hipFlex: 22, hipAbd: 8, kneeFlex: 18, ankleFlex: 8,
    },
    peakPose: {
      bodyPitch: 18,
      shoulderFlex: 10, shoulderAbd: 16, elbowFlex: 18, forearmTwist: -90,
      hipFlex: 22, hipAbd: 8, kneeFlex: 18, ankleFlex: 8,
    },
    startLabel: 'Braços elevados',
    peakLabel: 'Mãos à frente das coxas',
    returnLabel: 'Retorno mantendo arco',
    startCue: 'Mantenha o ângulo fixo nos cotovelos e o core travado.',
    peakCue: 'Abaixe a barra/corda em arco usando os dorsais sem dobrar os braços.',
  }),

  face_pull: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.6,
    groundMode: 'feet',
    equipment: { kind: 'cable_high', towerZ: 0.85, cableTarget: 'split' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -4, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 88, shoulderAbd: 10, elbowFlex: 14, forearmTwist: 0,
      hipFlex: [16, -12], hipAbd: 8, kneeFlex: [18, 12], ankleFlex: [6, -10],
    },
    peakPose: {
      bodyPitch: -6, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 58, shoulderAbd: 64, shoulderRot: 10, elbowFlex: 96, forearmTwist: 0,
      hipFlex: [16, -12], hipAbd: 8, kneeFlex: [18, 12], ankleFlex: [6, -10],
    },
    startLabel: 'Braços estendidos',
    peakLabel: 'Puxada com rotação externa',
    returnLabel: 'Extensão controlada',
    startCue: 'Base alternada firme para evitar inclinar para frente.',
    peakCue: 'Puxe as pontas da corda ao lado das têmporas com punhos atrás dos cotovelos.',
  }),

  deadlift: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 3.1,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      rootPos: [0, -0.36, 0.0], bodyPitch: 46, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.88,
      shoulderFlex: 32, shoulderAbd: 12, elbowFlex: 4,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.48] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.48] },
      },
    },
    peakPose: {
      rootPos: [0, -0.02, 0], bodyPitch: 0, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.88,
      shoulderFlex: 2, shoulderAbd: 12, elbowFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.48] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.48] },
      },
    },
    startLabel: 'Posição de saída (barra baixa)',
    peakLabel: 'Bloqueio ereto',
    returnLabel: 'Descida rente às pernas',
    startCue: 'Coluna neutra, barra sobre o médio-pé rente às canelas antes de puxar.',
    peakCue: 'Estenda quadril e joelhos juntos subindo a barra colada às pernas.',
  }),

  back_extension: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.8,
    groundMode: 'bench_roman',
    equipment: { kind: 'bench_roman' },
    trailBone: 'chest',
    startPose: {
      bodyPitch: 45, spineFlex: 38,
      shoulderFlex: 38, shoulderAbd: 16, elbowFlex: 98, forearmTwist: 0,
      hipFlex: 2, hipAbd: 6, kneeFlex: 6,
    },
    peakPose: {
      bodyPitch: 45, spineFlex: -4,
      shoulderFlex: 20, shoulderAbd: 24, elbowFlex: 105, forearmTwist: 0,
      hipFlex: 2, hipAbd: 6, kneeFlex: 6,
    },
    startLabel: 'Flexão do quadril',
    peakLabel: 'Linha neutra alinhada',
    returnLabel: 'Descida controlada',
    startCue: 'Quadril apoiado na borda superior e pernas estendidas presas atrás.',
    peakCue: 'Suba contraindo glúteos e lombares até alinhar tronco e pernas sem hiperextensão.',
  }),

  // ---------------- OMBROS (SHOULDERS) ----------------
  overhead_press: makeRepSpec({
    defaultPreset: 'iso',
    cameraDist: 3.12,
    cameraTargetY: 1.04,
    durationSec: 2.7,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: 0, spineFlex: 0,
      shoulderFlex: 26, shoulderAbd: 36, shoulderRot: 28, elbowFlex: 118, forearmTwist: -90,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
    },
    peakPose: {
      bodyPitch: 0, spineFlex: 0,
      shoulderFlex: 168, shoulderAbd: 16, elbowFlex: 6, forearmTwist: -90,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
    },
    startLabel: 'Barra na clavícula',
    peakLabel: 'Braços acima da cabeça',
    returnLabel: 'Descida controlada',
    startCue: 'Abdômen e glúteos firmes; antebraços verticais abaixo da barra.',
    peakCue: 'Empurre verticalmente passando rente ao rosto e encaixando acima da cabeça.',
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
  biceps_curl: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.6,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      gripMode: 'supinated', fingerCurl: 0.88,
      shoulderFlex: 4, shoulderAbd: 14, elbowFlex: 10,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      gripMode: 'supinated', fingerCurl: 0.88,
      shoulderFlex: 12, shoulderAbd: 14, elbowFlex: 132,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Extensão inferior',
    peakLabel: 'Flexão completa supinada',
    returnLabel: 'Descida controlada',
    startCue: 'Cotovelos fixos próximos ao corpo; palmas voltadas para frente.',
    peakCue: 'Suba flexionando apenas os cotovelos sem jogar os ombros para trás.',
  }),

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

  preacher_curl: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.8,
    groundMode: 'bench_seated',
    equipment: { kind: 'bench_preacher', handProp: 'ez_bar' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: 12, gripMode: 'supinated', fingerCurl: 0.88,
      shoulderFlex: 52, shoulderAbd: 12, elbowFlex: 22,
      hipFlex: 106, hipAbd: 10, kneeFlex: 88, ankleFlex: 0,
    },
    peakPose: {
      bodyPitch: 12, gripMode: 'supinated', fingerCurl: 0.88,
      shoulderFlex: 52, shoulderAbd: 12, elbowFlex: 126,
      hipFlex: 106, hipAbd: 10, kneeFlex: 88, ankleFlex: 0,
    },
    startLabel: 'Braço apoiado no Scott',
    peakLabel: 'Pico no banco Scott',
    returnLabel: 'Extensão segura',
    startCue: 'Tríceps firmemente apoiados na almofada sem desencostar os ombros.',
    peakCue: 'Suba controlando até antes do ponto morto superior para manter tensão no bíceps.',
  }),

  incline_curl: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.8,
    groundMode: 'bench_incline',
    equipment: { kind: 'bench_incline', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -42,
      shoulderFlex: -12, shoulderAbd: 14, elbowFlex: 10, forearmTwist: 88,
      hipFlex: 44, hipAbd: 16, kneeFlex: 82, ankleFlex: -4,
    },
    peakPose: {
      bodyPitch: -42,
      shoulderFlex: -6, shoulderAbd: 14, elbowFlex: 130, forearmTwist: 88,
      hipFlex: 44, hipAbd: 16, kneeFlex: 82, ankleFlex: -4,
    },
    startLabel: 'Ombro em extensão (alongado)',
    peakLabel: 'Flexão completa inclinado',
    returnLabel: 'Descida lenta',
    startCue: 'Braços pendem verticalmente para trás do tronco no banco a 45°.',
    peakCue: 'Flexione apenas o antebraço mantendo o cotovelo apontado para o chão.',
  }),

  wrist_curl: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.2,
    groundMode: 'bench_seated',
    equipment: { kind: 'bench_seated', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: 24,
      shoulderFlex: 38, shoulderAbd: 12, elbowFlex: 75, forearmTwist: 85, wristFlex: -38,
      hipFlex: 114, hipAbd: 12, kneeFlex: 84, ankleFlex: 0,
    },
    peakPose: {
      bodyPitch: 24,
      shoulderFlex: 38, shoulderAbd: 12, elbowFlex: 75, forearmTwist: 85, wristFlex: 46,
      hipFlex: 114, hipAbd: 12, kneeFlex: 84, ankleFlex: 0,
    },
    startLabel: 'Punhos estendidos',
    peakLabel: 'Flexão total de punho',
    returnLabel: 'Descida na ponta dos dedos',
    startCue: 'Antebraços apoiados nas coxas com apenas os punhos livres.',
    peakCue: 'Movimente somente a articulação do punho em amplitude completa.',
  }),

  farmers_walk: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 1.8,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'pelvis',
    frames: [
      { t: 0.0, pose: { shoulderFlex: -2, shoulderAbd: 18, elbowFlex: 8, forearmTwist: 0, hipFlex: [20, -14], kneeFlex: [14, 24], ankleFlex: [6, -12], spineTwist: 3 }, phaseLabel: 'Passo direito', cue: 'Ombros encaixados para baixo e trás, tronco ereto sem balançar lateralmente.', activation: 0.75 },
      { t: 0.5, pose: { shoulderFlex: -2, shoulderAbd: 18, elbowFlex: 8, forearmTwist: 0, hipFlex: [-14, 20], kneeFlex: [24, 14], ankleFlex: [-12, 6], spineTwist: -3 }, phaseLabel: 'Passo esquerdo', cue: 'Passos curtos e firmes mantendo pegada forte e core ativado.', activation: 0.75 },
      { t: 1.0, pose: { shoulderFlex: -2, shoulderAbd: 18, elbowFlex: 8, forearmTwist: 0, hipFlex: [20, -14], kneeFlex: [14, 24], ankleFlex: [6, -12], spineTwist: 3 }, phaseLabel: 'Passo direito', cue: 'Ombros encaixados para baixo e trás, tronco ereto sem balançar lateralmente.', activation: 0.75 },
    ],
  }),

  // ---------------- TRÍCEPS ----------------
  triceps_pushdown: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.5,
    groundMode: 'feet',
    equipment: { kind: 'cable_high', towerZ: 0.76, handProp: 'cable_vbar' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 10,
      shoulderFlex: 10, shoulderAbd: 12, elbowFlex: 112, forearmTwist: -80,
      hipFlex: 12, hipAbd: 8, kneeFlex: 14,
    },
    peakPose: {
      bodyPitch: 10,
      shoulderFlex: 8, shoulderAbd: 14, elbowFlex: 8, forearmTwist: -80,
      hipFlex: 12, hipAbd: 8, kneeFlex: 14,
    },
    startLabel: 'Cotovelos flexionados',
    peakLabel: 'Extensão completa embaixo',
    returnLabel: 'Subida controlada até 90°+',
    startCue: 'Cotovelos travados ao lado das costelas.',
    peakCue: 'Estenda totalmente o cotovelo empurrando para baixo sem mover os ombros.',
  }),

  skullcrusher: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.8,
    groundMode: 'bench_flat',
    equipment: { kind: 'bench_flat', handProp: 'ez_bar' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: -90,
      shoulderFlex: 98, shoulderAbd: 10, elbowFlex: 8, forearmTwist: -90,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
    },
    peakPose: {
      bodyPitch: -90,
      shoulderFlex: 112, shoulderAbd: 12, elbowFlex: 96, forearmTwist: -90,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
    },
    startLabel: 'Braços estendidos acima',
    peakLabel: 'Barra atrás da testa',
    returnLabel: 'Extensão de tríceps',
    startCue: 'Braços levemente inclinados para trás mantendo tensão constante no tríceps.',
    peakCue: 'Dobre apenas os cotovelos levando a barra acima ou atrás da testa.',
  }),

  overhead_triceps: makeRepSpec({
    defaultPreset: 'side',
    cameraDist: 3.12,
    cameraTargetY: 1.04,
    durationSec: 2.8,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbell_mid' },
    trailBone: 'handR',
    startPose: {
      shoulderFlex: 162, shoulderAbd: 10, elbowFlex: 118, forearmTwist: 0,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
    },
    peakPose: {
      shoulderFlex: 164, shoulderAbd: 8, elbowFlex: 10, forearmTwist: 0,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
    },
    startLabel: 'Alongamento atrás da nuca',
    peakLabel: 'Extensão acima da cabeça',
    returnLabel: 'Descida controlada',
    startCue: 'Cotovelos apontados para o teto, próximos às orelhas.',
    peakCue: 'Estenda totalmente acima da cabeça sem deixar os cotovelos abrirem.',
  }),

  dips: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.8,
    groundMode: 'dip_bars',
    equipment: { kind: 'dip_bars' },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: 12,
      shoulderFlex: -6, shoulderAbd: 10, elbowFlex: 12, forearmTwist: 0,
      hipFlex: 8, hipAbd: 6, kneeFlex: 42,
    },
    peakPose: {
      bodyPitch: 16,
      shoulderFlex: -38, shoulderAbd: 24, elbowFlex: 96, forearmTwist: 0,
      hipFlex: 14, hipAbd: 6, kneeFlex: 46,
    },
    startLabel: 'Braços estendidos no apoio',
    peakLabel: 'Descida até 90°',
    returnLabel: 'Empurre firme',
    startCue: 'Mãos firmes nas paralelas com ombros baixos; desça controlando até ~90° nos cotovelos.',
    peakCue: 'Mantenha tronco estável e empurre para cima sem jogar os ombros à frente.',
  }),

  triceps_kickback: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.6,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbell_R' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 64,
      shoulderFlex: [36, -16], shoulderAbd: [10, 14], elbowFlex: [20, 96], forearmTwist: [0, 0],
      hipFlex: 62, hipAbd: 8, kneeFlex: 26, ankleFlex: 12,
    },
    peakPose: {
      bodyPitch: 64,
      shoulderFlex: [36, -24], shoulderAbd: [10, 14], elbowFlex: [20, 6], forearmTwist: [0, 0],
      hipFlex: 62, hipAbd: 8, kneeFlex: 26, ankleFlex: 12,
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
    durationSec: 3.1,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell_back' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: 4, gripMode: 'bar_locked', fingerCurl: 0.88,
      shoulderFlex: -32, shoulderAbd: 68, shoulderRot: 106, elbowFlex: 110,
      hipFlex: 4, hipAbd: 12, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.19, 0.0, 0.04], pole: [0.24, 0.45, 0.55] },
        R: { pos: [-0.19, 0.0, 0.04], pole: [-0.24, 0.45, 0.55] },
      },
    },
    peakPose: {
      rootPos: [0, -0.44, -0.10],
      bodyPitch: 26, gripMode: 'bar_locked', fingerCurl: 0.88,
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
    peakCue: 'Desça abrindo joelhos na linha dos pés até a coxa passar ou igualar a paralela.',
  }),

  leg_press: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.9,
    groundMode: 'manual',
    equipment: { kind: 'leg_press' },
    trailBone: 'footR',
    startPose: {
      rootPos: [0, -0.34, -0.18],
      bodyPitch: -54,
      shoulderFlex: 12, shoulderAbd: 16, elbowFlex: 28,
      hipFlex: 62, hipAbd: 10, kneeFlex: 18, ankleFlex: 8,
    },
    peakPose: {
      rootPos: [0, -0.34, -0.18],
      bodyPitch: -54,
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
    durationSec: 2.6,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', rollerAtAnkles: true },
    trailBone: 'footR',
    startPose: {
      bodyPitch: -6,
      shoulderFlex: 6, shoulderAbd: 18, elbowFlex: 22,
      hipFlex: 90, hipAbd: 8, kneeFlex: 94, ankleFlex: 6,
    },
    peakPose: {
      bodyPitch: -6,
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
    durationSec: 2.9,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: 4,
      shoulderFlex: 2, shoulderAbd: 16, elbowFlex: 8, forearmTwist: 0,
      hipFlex: [36, -16], hipAbd: 8, kneeFlex: [14, 18], ankleFlex: [4, -18],
    },
    peakPose: {
      bodyPitch: 10,
      shoulderFlex: 6, shoulderAbd: 16, elbowFlex: 8, forearmTwist: 0,
      hipFlex: [88, -14], hipAbd: 8, kneeFlex: [92, 92], ankleFlex: [14, -46],
    },
    startLabel: 'Base em tesoura',
    peakLabel: 'Afundo em 90°/90°',
    returnLabel: 'Subida pela perna da frente',
    startCue: 'Pés afastados na largura do quadril para manter equilíbrio lateral.',
    peakCue: 'Desça verticalmente até formar ~90° em ambos os joelhos sem o joelho passar muito à frente.',
  }),

  bulgarian_squat: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 3.0,
    groundMode: 'feet',
    equipment: { kind: 'bench_flat', benchOffsetZ: -0.58, handProp: 'dumbbells' },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: 10,
      shoulderFlex: 6, shoulderAbd: 16, elbowFlex: 8,
      hipFlex: [28, -22], hipAbd: 8, kneeFlex: [10, 58], ankleFlex: [4, -36],
    },
    peakPose: {
      bodyPitch: 16,
      shoulderFlex: 10, shoulderAbd: 16, elbowFlex: 8,
      hipFlex: [96, -14], hipAbd: 8, kneeFlex: [98, 96], ankleFlex: [18, -44],
    },
    startLabel: 'Pé traseiro elevado',
    peakLabel: 'Descida profunda unilateral',
    returnLabel: 'Força no calcanhar dianteiro',
    startCue: 'Apoie o peito do pé traseiro no banco atrás; tronco levemente inclinado à frente.',
    peakCue: 'Concentre o peso na perna da frente descendo até a coxa atingir a paralela.',
  }),

  rdl: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 3.0,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell' },
    trailBone: 'barMid',
    startPose: {
      bodyPitch: 4,
      shoulderFlex: 4, shoulderAbd: 14, elbowFlex: 6, forearmTwist: -90,
      hipFlex: 6, hipAbd: 8, kneeFlex: 12,
    },
    peakPose: {
      bodyPitch: 62, spineFlex: 0,
      shoulderFlex: 36, shoulderAbd: 14, elbowFlex: 4, forearmTwist: -90,
      hipFlex: 72, hipAbd: 8, kneeFlex: 20, ankleFlex: 10,
    },
    startLabel: 'Em pé',
    peakLabel: 'Dobradiça de quadril (RDL)',
    returnLabel: 'Extensão pelo glúteo',
    startCue: 'Joelhos semiflexionados fixos e coluna neutra travada.',
    peakCue: 'Empurre o quadril para trás mantendo a barra colada às coxas e canelas.',
  }),

  leg_curl_lying: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.7,
    groundMode: 'bench_flat',
    equipment: { kind: 'machine_lying_curl' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 86,
      shoulderFlex: 44, shoulderAbd: 18, elbowFlex: 72,
      hipFlex: -6, hipAbd: 8, kneeFlex: 12, ankleFlex: -15,
    },
    peakPose: {
      bodyPitch: 86,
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
    durationSec: 2.7,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', rollerAtAnkles: true },
    trailBone: 'footR',
    startPose: {
      bodyPitch: -4,
      shoulderFlex: 45, shoulderAbd: 16, elbowFlex: 38,
      hipFlex: 88, hipAbd: 8, kneeFlex: 10, ankleFlex: 6,
    },
    peakPose: {
      bodyPitch: -4,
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
    durationSec: 2.8,
    groundMode: 'feet',
    equipment: { kind: 'bench_flat', crosswise: true, benchOffsetZ: -0.44, handProp: 'barbell_hip' },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: -32,
      shoulderFlex: 12, shoulderAbd: 16, elbowFlex: 58, forearmTwist: -90,
      hipFlex: 82, hipAbd: 14, kneeFlex: 110, ankleFlex: -4,
    },
    peakPose: {
      bodyPitch: -86, spineFlex: 4,
      shoulderFlex: 8, shoulderAbd: 16, elbowFlex: 14, forearmTwist: -90,
      hipFlex: 4, hipAbd: 14, kneeFlex: 88, ankleFlex: 0,
    },
    startLabel: 'Quadril baixo',
    peakLabel: 'Extensão máxima (ponte)',
    returnLabel: 'Descida controlada',
    startCue: 'Apoie as escápulas na borda do banco com a barra firme na dobra do quadril.',
    peakCue: 'Suba até formar uma mesa plana com as canelas verticais em 90° e aperte os glúteos.',
  }),

  glute_kickback: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.6,
    groundMode: 'feet',
    equipment: { kind: 'cable_low', towerZ: 0.72, cableTarget: 'footR' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 24,
      shoulderFlex: 52, shoulderAbd: 12, elbowFlex: 22,
      hipFlex: [18, 22], hipAbd: 6, kneeFlex: [16, 26], ankleFlex: [6, 8],
    },
    peakPose: {
      bodyPitch: 24,
      shoulderFlex: 52, shoulderAbd: 12, elbowFlex: 22,
      hipFlex: [18, -36], hipAbd: 6, kneeFlex: [16, 12], ankleFlex: [6, -10],
    },
    startLabel: 'Perna à frente',
    peakLabel: 'Coice estendido atrás',
    returnLabel: 'Retorno controlado',
    startCue: 'Segure na torre, core travado e pelve estável sem girar o quadril.',
    peakCue: 'Estenda a perna para trás contraindo exclusivamente o glúteo.',
  }),

  abductor_machine: makeRepSpec({
    defaultPreset: 'front',
    durationSec: 2.6,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', abductorPads: true },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: -4,
      shoulderFlex: 14, shoulderAbd: 18, elbowFlex: 38,
      hipFlex: 88, hipAbd: 8, kneeFlex: 88,
    },
    peakPose: {
      bodyPitch: 6,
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
    durationSec: 2.4,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'pelvis',
    startPose: {
      shoulderFlex: 0, shoulderAbd: 14, elbowFlex: 6,
      hipFlex: 2, hipAbd: 6, kneeFlex: 4, ankleFlex: 18,
    },
    peakPose: {
      rootPos: [0, 0.08, 0],
      shoulderFlex: 0, shoulderAbd: 14, elbowFlex: 6,
      hipFlex: 2, hipAbd: 6, kneeFlex: 4, ankleFlex: -42,
    },
    startLabel: 'Calcanhar embaixo (alongado)',
    peakLabel: 'Extensão máxima na ponta dos pés',
    returnLabel: 'Descida lenta',
    startCue: 'Amplitude completa descendo o calcanhar antes de subir.',
    peakCue: 'Suba alto na ponta dos pés mantendo o joelho estendido sem dobrar.',
  }),

  calf_seated: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.3,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', calfStep: true },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 0,
      shoulderFlex: 36, shoulderAbd: 14, elbowFlex: 65,
      hipFlex: 94, hipAbd: 8, kneeFlex: 88, ankleFlex: 18,
    },
    peakPose: {
      bodyPitch: 0,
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
    durationSec: 2.5,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -90, spineFlex: -2, neckFlex: 4,
      shoulderFlex: 120, shoulderAbd: 36, elbowFlex: 112,
      hipFlex: 42, hipAbd: 10, kneeFlex: 108, ankleFlex: -16,
    },
    peakPose: {
      bodyPitch: -74, spineFlex: 36, neckFlex: 18,
      shoulderFlex: 112, shoulderAbd: 32, elbowFlex: 108,
      hipFlex: 58, hipAbd: 10, kneeFlex: 108, ankleFlex: -16,
    },
    startLabel: 'Deitado no colchonete',
    peakLabel: 'Flexão da coluna (supra)',
    returnLabel: 'Retorno sem soltar o abdômen',
    startCue: 'Pés apoiados no chão e mãos leves atrás das orelhas (sem puxar o pescoço).',
    peakCue: 'Enrole as costelas em direção ao quadril soltando o ar na subida.',
  }),

  leg_raise: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.7,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: -90, spineFlex: 0,
      shoulderFlex: 0, shoulderAbd: 16, elbowFlex: 6, forearmTwist: -90,
      hipFlex: 8, hipAbd: 4, kneeFlex: 10,
    },
    peakPose: {
      bodyPitch: -90, spineFlex: 16,
      shoulderFlex: 0, shoulderAbd: 16, elbowFlex: 6, forearmTwist: -90,
      hipFlex: 86, hipAbd: 4, kneeFlex: 10,
    },
    startLabel: 'Pernas baixas sem tocar o solo',
    peakLabel: 'Elevação vertical (infra)',
    returnLabel: 'Descida controlada',
    startCue: 'Pressione a lombar contra o colchonete durante todo o exercício.',
    peakCue: 'Eleve as pernas juntas até 90° tirando levemente o quadril do chão.',
  }),

  cable_crunch: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.7,
    groundMode: 'floor',
    equipment: { kind: 'cable_high', towerZ: 0.78 },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 12, spineFlex: 0,
      shoulderFlex: 118, shoulderAbd: 14, elbowFlex: 108,
      hipFlex: 6, hipAbd: 8, kneeFlex: 92, ankleFlex: -35,
    },
    peakPose: {
      bodyPitch: 52, spineFlex: 42,
      shoulderFlex: 108, shoulderAbd: 14, elbowFlex: 112,
      hipFlex: 58, hipAbd: 8, kneeFlex: 92, ankleFlex: -35,
    },
    startLabel: 'Ajoelhado com corda à testa',
    peakLabel: 'Flexão abdominal contra carga',
    returnLabel: 'Subida resistindo',
    startCue: 'Ajoelhado com quadril travado; mãos seguram a corda junto à cabeça.',
    peakCue: 'Flexione a coluna levando os cotovelos em direção às coxas (não sente nos calcanhares).',
  }),

  hanging_leg_raise: makeRepSpec({
    defaultPreset: 'side',
    cameraDist: 3.25,
    cameraTargetY: 1.15,
    durationSec: 2.8,
    groundMode: 'hanging',
    equipment: { kind: 'pullup_bar' },
    trailBone: 'footR',
    startPose: {
      shoulderFlex: 170, shoulderAbd: 16, elbowFlex: 8, forearmTwist: -90,
      hipFlex: 4, hipAbd: 4, kneeFlex: 8,
    },
    peakPose: {
      bodyPitch: -12, spineFlex: 26,
      shoulderFlex: 162, shoulderAbd: 16, elbowFlex: 10, forearmTwist: -90,
      hipFlex: 104, hipAbd: 4, kneeFlex: 22,
    },
    startLabel: 'Suspenso imóvel',
    peakLabel: 'Pés acima da linha do quadril',
    returnLabel: 'Descida sem balanço',
    startCue: 'Mantenha ombros firmes na barra e evite oscilar para trás.',
    peakCue: 'Enrole a pelve para cima ao subir as pernas para ativar todo o abdômen.',
  }),

  ab_wheel: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 3.1,
    groundMode: 'floor',
    equipment: { kind: 'mat', handProp: 'ab_wheel' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 64, spineFlex: 10,
      shoulderFlex: 68, shoulderAbd: 10, elbowFlex: 6, forearmTwist: -90,
      hipFlex: 76, hipAbd: 6, kneeFlex: 98, ankleFlex: -30,
    },
    peakPose: {
      bodyPitch: 80, spineFlex: 4,
      shoulderFlex: 132, shoulderAbd: 10, elbowFlex: 6, forearmTwist: -90,
      hipFlex: 16, hipAbd: 6, kneeFlex: 92, ankleFlex: -30,
    },
    startLabel: 'Posição ajoelhada',
    peakLabel: 'Extensão máxima sem quebrar lombar',
    returnLabel: 'Puxada pelo abdômen',
    startCue: 'Comece com leve retroversão pélvica (glúteos e core bem travados).',
    peakCue: 'Estenda à frente até onde a lombar permanecer neutra e retorne puxando pelo core.',
  }),

  plank: makeStretchSpec({
    defaultPreset: 'side',
    durationSec: 3.6,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 80, spineFlex: 0,
      shoulderFlex: 86, shoulderAbd: 10, elbowFlex: 90, forearmTwist: 0,
      hipFlex: 4, hipAbd: 6, kneeFlex: 4, ankleFlex: 45,
    },
    deepPose: {
      bodyPitch: 80, spineFlex: 2,
      shoulderFlex: 88, shoulderAbd: 10, elbowFlex: 90, forearmTwist: 0,
      hipFlex: 2, hipAbd: 6, kneeFlex: 3, ankleFlex: 45,
    },
    holdLabel: 'Prancha isométrica firme',
    cue: 'Cotovelos abaixo dos ombros; corpo reto da cabeça aos calcanhares com glúteos contraídos.',
  }),

  side_plank: makeStretchSpec({
    defaultPreset: 'front',
    durationSec: 3.6,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyRoll: 72, spineTilt: 0,
      shoulderFlex: [0, 8], shoulderAbd: [12, 82], elbowFlex: [10, 88], forearmTwist: [0, -90],
      hipFlex: 4, hipAbd: 2, kneeFlex: 4,
    },
    deepPose: {
      bodyRoll: 70, spineTilt: -4,
      shoulderFlex: [0, 8], shoulderAbd: [18, 82], elbowFlex: [10, 88], forearmTwist: [0, -90],
      hipFlex: 4, hipAbd: 2, kneeFlex: 4,
    },
    holdLabel: 'Alinhamento lateral (oblíquos)',
    cue: 'Cotovelo alinhado ao ombro de apoio e quadril alto formando uma linha reta lateral.',
  }),

  pallof_press: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 2.6,
    groundMode: 'feet',
    equipment: { kind: 'cable_mid', towerZ: 0.78, handProp: 'cable_vbar' },
    trailBone: 'handR',
    startPose: {
      bodyYaw: 90, spineTwist: 0,
      shoulderFlex: 22, shoulderAbd: 10, elbowFlex: 98, forearmTwist: 0,
      hipFlex: 14, hipAbd: 12, kneeFlex: 18,
    },
    peakPose: {
      bodyYaw: 90, spineTwist: 0,
      shoulderFlex: 88, shoulderAbd: 0, elbowFlex: 6, forearmTwist: 0,
      hipFlex: 14, hipAbd: 12, kneeFlex: 18,
    },
    startLabel: 'Mãos junto ao esterno',
    peakLabel: 'Extensão antirrotação',
    returnLabel: 'Retorno controlado',
    startCue: 'Posicione-se lateralmente à polia na altura do peito.',
    peakCue: 'Estenda os braços à frente resistindo à força lateral do cabo sem girar os ombros.',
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
      { t: 0.0, pose: { bodyPitch: 8, shoulderFlex: [-28, 42], elbowFlex: 92, hipFlex: [36, -24], kneeFlex: [22, 42], ankleFlex: [10, -18] }, phaseLabel: 'Passada esquerda', cue: 'Postura alta, ombros soltos e braços em ~90° acompanhando o ritmo.', activation: 0.72 },
      { t: 0.25, pose: { bodyPitch: 8, rootPos: [0, 0.02, 0], shoulderFlex: [4, 4], elbowFlex: 90, hipFlex: [8, 12], kneeFlex: [44, 16], ankleFlex: [6, 4] }, phaseLabel: 'Transição ativa', cue: 'Aterrissagem leve no médio-pé abaixo do centro de gravidade.', activation: 0.85 },
      { t: 0.50, pose: { bodyPitch: 8, shoulderFlex: [42, -28], elbowFlex: 92, hipFlex: [-24, 36], kneeFlex: [42, 22], ankleFlex: [-18, 10] }, phaseLabel: 'Passada direita', cue: 'Mantenha cadência uniforme e olhar à frente.', activation: 0.72 },
      { t: 0.75, pose: { bodyPitch: 8, rootPos: [0, 0.02, 0], shoulderFlex: [4, 4], elbowFlex: 90, hipFlex: [12, 8], kneeFlex: [16, 44], ankleFlex: [4, 6] }, phaseLabel: 'Impulsão', cue: 'Solte o ar ritmado e evite passos excessivamente longos.', activation: 0.85 },
      { t: 1.0, pose: { bodyPitch: 8, shoulderFlex: [-28, 42], elbowFlex: 92, hipFlex: [36, -24], kneeFlex: [22, 42], ankleFlex: [10, -18] }, phaseLabel: 'Passada esquerda', cue: 'Postura alta, ombros soltos e braços em ~90°.', activation: 0.72 },
    ],
  }),

  stationary_bike: makeCycleSpec({
    defaultPreset: 'side',
    durationSec: 1.1,
    groundMode: 'manual',
    equipment: { kind: 'bike' },
    trailBone: 'footR',
    frames: [
      { t: 0.0, pose: { rootPos: [0, -0.02, -0.26], bodyPitch: 24, shoulderFlex: 58, shoulderAbd: 16, elbowFlex: 22, hipFlex: [92, 48], kneeFlex: [98, 28], ankleFlex: [10, -10] }, phaseLabel: 'Empurro pedal direito', cue: 'Ajuste o selim na altura do quadril; joelho nunca trava totalmente embaixo.', activation: 0.80 },
      { t: 0.5, pose: { rootPos: [0, -0.02, -0.26], bodyPitch: 24, shoulderFlex: 58, shoulderAbd: 16, elbowFlex: 22, hipFlex: [48, 92], kneeFlex: [28, 98], ankleFlex: [-10, 10] }, phaseLabel: 'Empurro pedal esquerdo', cue: 'Ombros relaxados no guidão e pedalada circular contínua.', activation: 0.80 },
      { t: 1.0, pose: { rootPos: [0, -0.02, -0.26], bodyPitch: 24, shoulderFlex: 58, shoulderAbd: 16, elbowFlex: 22, hipFlex: [92, 48], kneeFlex: [98, 28], ankleFlex: [10, -10] }, phaseLabel: 'Empurro pedal direito', cue: 'Ajuste o selim na altura do quadril e mantenha cadência constante.', activation: 0.80 },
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
      { t: 0.0, pose: { rootPos: [0, 0.16, -0.05], bodyPitch: 8, shoulderFlex: [58, 24], shoulderAbd: 16, elbowFlex: [28, 68], hipFlex: [42, -16], kneeFlex: [36, 18] }, phaseLabel: 'Ciclo elíptico', cue: 'Pés totalmente apoiados nos pedais; empurre e puxe as hastes coordenadamente.', activation: 0.78 },
      { t: 0.5, pose: { rootPos: [0, 0.16, -0.05], bodyPitch: 8, shoulderFlex: [24, 58], shoulderAbd: 16, elbowFlex: [68, 28], hipFlex: [-16, 42], kneeFlex: [18, 36] }, phaseLabel: 'Ciclo alternado', cue: 'Tronco estável e core ativo sem jogar o peso todo nos braços.', activation: 0.78 },
      { t: 1.0, pose: { rootPos: [0, 0.16, -0.05], bodyPitch: 8, shoulderFlex: [58, 24], shoulderAbd: 16, elbowFlex: [28, 68], hipFlex: [42, -16], kneeFlex: [36, 18] }, phaseLabel: 'Ciclo elíptico', cue: 'Mantenha movimento fluido sem impacto nos joelhos.', activation: 0.78 },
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
      { t: 0.0, pose: { rootPos: [0, 0.48, -0.06], bodyPitch: 10, shoulderFlex: 20, shoulderAbd: 32, elbowFlex: 58, hipFlex: [72, 10], kneeFlex: [78, 12], ankleFlex: [10, -4] }, phaseLabel: 'Subida degrau esquerdo', cue: 'Pise com o pé inteiro no degrau; toque apenas de leve nos corrimãos laterais.', activation: 0.88 },
      { t: 0.5, pose: { rootPos: [0, 0.48, -0.06], bodyPitch: 10, shoulderFlex: 20, shoulderAbd: 32, elbowFlex: 58, hipFlex: [10, 72], kneeFlex: [12, 78], ankleFlex: [-4, 10] }, phaseLabel: 'Subida degrau direito', cue: 'Empurre pelo calcanhar mantendo postura ereta sem debruçar no painel.', activation: 0.88 },
      { t: 1.0, pose: { rootPos: [0, 0.48, -0.06], bodyPitch: 10, shoulderFlex: 20, shoulderAbd: 32, elbowFlex: 58, hipFlex: [72, 10], kneeFlex: [78, 12], ankleFlex: [10, -4] }, phaseLabel: 'Subida degrau esquerdo', cue: 'Cadência firme e respiração contínua.', activation: 0.88 },
    ],
  }),

  rowing_erg: makeCycleSpec({
    defaultPreset: 'side',
    durationSec: 1.9,
    groundMode: 'manual',
    equipment: { kind: 'rower', handProp: 'cable_vbar' },
    trailBone: 'handR',
    closedTrail: false,
    frames: [
      { t: 0.0, pose: { rootPos: [0, -0.58, 0.04], bodyPitch: 20, shoulderFlex: 82, shoulderAbd: 12, elbowFlex: 8, forearmTwist: -90, hipFlex: 128, hipAbd: 8, kneeFlex: 96, ankleFlex: 20 }, phaseLabel: 'Ataque (catch)', cue: 'Canelas verticais, braços estendidos e tronco inclinado ~20° à frente.', activation: 0.45 },
      { t: 0.42, pose: { rootPos: [0, -0.58, -0.32], bodyPitch: -18, shoulderFlex: -12, shoulderAbd: 24, elbowFlex: 98, forearmTwist: -90, hipFlex: 82, hipAbd: 8, kneeFlex: 14, ankleFlex: -4 }, phaseLabel: 'Finalização (puxada)', cue: 'Ordem da remada: Pernas → Tronco → Braços trazendo ao esterno.', activation: 1.0 },
      { t: 1.0, pose: { rootPos: [0, -0.58, 0.04], bodyPitch: 20, shoulderFlex: 82, shoulderAbd: 12, elbowFlex: 8, forearmTwist: -90, hipFlex: 128, hipAbd: 8, kneeFlex: 96, ankleFlex: 20 }, phaseLabel: 'Retorno (Braços → Tronco → Pernas)', cue: 'Estenda os braços primeiro, incline o tronco e só então dobre os joelhos.', activation: 0.35 },
    ],
  }),

  jump_rope: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 0.72,
    groundMode: 'manual',
    equipment: { kind: 'none', handProp: 'jump_rope' },
    trailBone: 'pelvis',
    frames: [
      { t: 0.0, pose: { rootPos: [0, 0.02, 0], shoulderFlex: 8, shoulderAbd: 24, elbowFlex: 74, forearmTwist: 0, hipFlex: 6, hipAbd: 5, kneeFlex: 16, ankleFlex: 4 }, phaseLabel: 'Aterrissagem elástica', cue: 'Saltos baixos na ponta dos pés, joelhos macios e cotovelos junto ao corpo.', activation: 0.75 },
      { t: 0.5, pose: { rootPos: [0, 0.11, 0], shoulderFlex: 10, shoulderAbd: 24, elbowFlex: 74, forearmTwist: 0, hipFlex: 4, hipAbd: 5, kneeFlex: 6, ankleFlex: -28 }, phaseLabel: 'Salto', cue: 'Gire a corda apenas pelos punhos sem abrir os braços.', activation: 0.90 },
      { t: 1.0, pose: { rootPos: [0, 0.02, 0], shoulderFlex: 8, shoulderAbd: 24, elbowFlex: 74, forearmTwist: 0, hipFlex: 6, hipAbd: 5, kneeFlex: 16, ankleFlex: 4 }, phaseLabel: 'Aterrissagem elástica', cue: 'Ritmo leve e contínuo.', activation: 0.75 },
    ],
  }),

  // ---------------- ALONGAMENTO & MOBILIDADE (18) ----------------
  cat_cow: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 3.4,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'pelvis',
    startPose: {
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
    peakPose: {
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
    startLabel: 'Vaca (extensão torácica)',
    peakLabel: 'Gato (flexão global)',
    returnLabel: 'Transição respiratória',
    startCue: 'Em 4 apoios: inspire abrindo o peito e olhando suavemente à frente.',
    peakCue: 'Expire empurrando o chão com as mãos e arredondando toda a coluna para o teto.',
  }),

  thoracic_rotation: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 3.4,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'handR',
    startPose: {
      floorRef: 'quadruped', rootPos: [0, 0, -0.26], bodyPitch: 92, spineTwist: -10,
      shoulderFlex: [86, 62], shoulderAbd: [12, 18], elbowFlex: [4, 72],
      gripMode: 'natural', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.14, 0.068, -0.28], anklePos: [0.14, 0.115, -0.70] },
        R: { pos: [-0.14, 0.068, -0.28], anklePos: [-0.14, 0.115, -0.70] },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.16], pole: [0.20, 0.24, -0.08], targetIsWrist: true },
        R: { pos: [0.06, 0.24, 0.12], pole: [-0.18, 0.22, 0.05] },
      },
    },
    peakPose: {
      floorRef: 'quadruped', rootPos: [0, 0, -0.26], bodyPitch: 92, spineTwist: 48, neckYaw: 28,
      shoulderFlex: [86, 14], shoulderAbd: [12, 86], elbowFlex: [4, 16],
      gripMode: 'natural', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.14, 0.068, -0.28], anklePos: [0.14, 0.115, -0.70] },
        R: { pos: [-0.14, 0.068, -0.28], anklePos: [-0.14, 0.115, -0.70] },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.16], pole: [0.20, 0.24, -0.08], targetIsWrist: true },
        R: { pos: [-0.36, 0.92, 0.12], pole: [-0.28, 0.72, 0.05] },
      },
    },
    startLabel: 'Posição 4 apoios',
    peakLabel: 'Abertura torácica',
    returnLabel: 'Retorno controlado',
    startCue: 'Quadril estável sobre os joelhos; mão de apoio empurra o colchonete.',
    peakCue: 'Abra o peito e o braço para o teto acompanhando a mão com o olhar.',
  }),

  shoulder_dislocate: makeRepSpec({
    defaultPreset: 'iso',
    durationSec: 3.6,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'stick' },
    trailBone: 'barMid',
    startPose: {
      shoulderFlex: 12, shoulderAbd: 26, elbowFlex: 4, forearmTwist: -90,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
    },
    peakPose: {
      shoulderFlex: 175, shoulderAbd: 32, elbowFlex: 4, forearmTwist: -90,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
    },
    startLabel: 'Bastão à frente das coxas',
    peakLabel: 'Passagem acima e atrás',
    returnLabel: 'Retorno sem dobrar cotovelos',
    startCue: 'Pegada bem aberta no bastão ou elástico.',
    peakCue: 'Passe o bastão acima da cabeça até atrás mantendo os braços totalmente estendidos.',
  }),

  chest_wall_stretch: makeStretchSpec({
    defaultPreset: 'top',
    durationSec: 3.8,
    groundMode: 'feet',
    equipment: { kind: 'wall', wallSide: 'right' },
    basePose: {
      bodyYaw: -10, spineTwist: 4,
      shoulderFlex: [0, 4], shoulderAbd: [14, 88], elbowFlex: [8, 88],
      hipFlex: [16, -12], kneeFlex: [18, 10],
    },
    deepPose: {
      bodyYaw: -34, spineTwist: 20,
      shoulderFlex: [0, -12], shoulderAbd: [14, 92], elbowFlex: [8, 90],
      hipFlex: [20, -14], kneeFlex: [22, 10],
    },
    holdLabel: 'Alongamento de peitoral na parede',
    cue: 'Apoie o antebraço a 90° na parede e gire suavemente o tronco para o lado oposto.',
  }),

  lat_bench_stretch: makeStretchSpec({
    defaultPreset: 'side',
    durationSec: 3.8,
    groundMode: 'floor',
    equipment: { kind: 'bench_flat', benchOffsetZ: 0.72, handProp: 'stick' },
    basePose: {
      floorRef: 'quadruped', rootPos: [0, 0, -0.22], bodyPitch: 52, spineFlex: 0, gripMode: 'pronated', fingerCurl: 0.85,
      shoulderFlex: 128, shoulderAbd: 12, elbowFlex: 48,
      ikKnees: {
        L: { pos: [0.14, 0.068, -0.22], anklePos: [0.14, 0.11, -0.64] },
        R: { pos: [-0.14, 0.068, -0.22], anklePos: [-0.14, 0.11, -0.64] },
      },
    },
    deepPose: {
      floorRef: 'quadruped', rootPos: [0, 0, -0.22], bodyPitch: 76, spineFlex: -8, gripMode: 'pronated', fingerCurl: 0.85,
      shoulderFlex: 158, shoulderAbd: 12, elbowFlex: 72,
      ikKnees: {
        L: { pos: [0.14, 0.068, -0.22], anklePos: [0.14, 0.11, -0.64] },
        R: { pos: [-0.14, 0.068, -0.22], anklePos: [-0.14, 0.11, -0.64] },
      },
    },
    holdLabel: 'Descompressão de dorsal e ombros',
    cue: 'Cotovelos apoiados no banco; afunde o peito em direção ao chão respirando fundo.',
  }),

  hip_90_90: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 3.8,
    groundMode: 'seated_floor',
    equipment: { kind: 'mat' },
    trailBone: 'pelvis',
    closedTrail: false,
    frames: [
      { t: 0.0, pose: { bodyPitch: 8, spineTwist: -18, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikKnees: { L: { pos: [0.22, 0.095, 0.36], anklePos: [-0.14, 0.105, 0.46] }, R: { pos: [-0.46, 0.095, -0.14], anklePos: [-0.48, 0.105, -0.52] } } }, phaseLabel: 'Rotação 90/90 esquerda', cue: 'Ambos os joelhos a 90° apoiados no chão; coluna ereta sem desabar para trás.', activation: 0.7 },
      { t: 0.25, pose: { bodyPitch: 6, spineTwist: 0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikFeet: { L: { pos: [0.18, 0.018, 0.48], pole: [0.18, 0.45, 0.35] }, R: { pos: [-0.18, 0.018, 0.48], pole: [-0.18, 0.45, 0.35] } } }, phaseLabel: 'Transição (limpador de para-brisa)', cue: 'Passe pelos calcanhares apoiados elevando os joelhos sem tirar o quadril do chão.', activation: 0.45 },
      { t: 0.50, pose: { bodyPitch: 8, spineTwist: 18, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikKnees: { L: { pos: [0.46, 0.095, -0.14], anklePos: [0.48, 0.105, -0.52] }, R: { pos: [-0.22, 0.095, 0.36], anklePos: [0.14, 0.105, 0.46] } } }, phaseLabel: 'Troca 90/90 direita', cue: 'Alterne a rotação interna/externa dos quadris mantendo os calcanhares no solo.', activation: 0.75 },
      { t: 0.75, pose: { bodyPitch: 6, spineTwist: 0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikFeet: { L: { pos: [0.18, 0.018, 0.48], pole: [0.18, 0.45, 0.35] }, R: { pos: [-0.18, 0.018, 0.48], pole: [-0.18, 0.45, 0.35] } } }, phaseLabel: 'Retorno controlado', cue: 'Passe pelos calcanhares apoiados elevando os joelhos com controle.', activation: 0.45 },
      { t: 1.0, pose: { bodyPitch: 8, spineTwist: -18, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikKnees: { L: { pos: [0.22, 0.095, 0.36], anklePos: [-0.14, 0.105, 0.46] }, R: { pos: [-0.46, 0.095, -0.14], anklePos: [-0.48, 0.105, -0.52] } } }, phaseLabel: 'Rotação 90/90 esquerda', cue: 'Ambos os joelhos a 90° apoiados no chão; coluna ereta sem desabar para trás.', activation: 0.7 },
    ],
  }),

  hip_flexor_stretch: makeStretchSpec({
    defaultPreset: 'side',
    durationSec: 3.6,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 4,
      shoulderFlex: 16, shoulderAbd: 16, elbowFlex: 38,
      hipFlex: [88, -10], hipAbd: 8, kneeFlex: [90, 92], ankleFlex: [6, -32],
    },
    deepPose: {
      bodyPitch: -6,
      shoulderFlex: [16, 152], shoulderAbd: [18, 12], elbowFlex: [40, 14],
      hipFlex: [104, -34], hipAbd: 8, kneeFlex: [100, 96], ankleFlex: [12, -36],
    },
    holdLabel: 'Alongamento de psoas',
    cue: 'Contraia o glúteo da perna de trás e avance suavemente o quadril sem arquear a lombar.',
  }),

  frog_stretch: makeStretchSpec({
    defaultPreset: 'top',
    durationSec: 3.8,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 84,
      shoulderFlex: 84, shoulderAbd: 18, elbowFlex: 88,
      hipFlex: 84, hipAbd: 48, hipRot: 28, kneeFlex: 94, ankleFlex: 15,
    },
    deepPose: {
      bodyPitch: 88,
      shoulderFlex: 92, shoulderAbd: 20, elbowFlex: 92,
      hipFlex: 92, hipAbd: 66, hipRot: 40, kneeFlex: 96, ankleFlex: 18,
    },
    holdLabel: 'Abertura de adutores (Sapo)',
    cue: 'Joelhos abertos e alinhados aos tornozelos; empurre o quadril suavemente para trás.',
  }),

  deep_squat_hold: makeStretchSpec({
    defaultPreset: 'iso',
    durationSec: 3.6,
    groundMode: 'feet',
    equipment: { kind: 'none' },
    basePose: {
      bodyPitch: 20,
      shoulderFlex: 68, shoulderAbd: 10, elbowFlex: 96,
      hipFlex: 112, hipAbd: 28, hipRot: 18, kneeFlex: 122, ankleFlex: 30,
    },
    deepPose: {
      bodyPitch: 18, spineTwist: 6,
      shoulderFlex: 68, shoulderAbd: 18, elbowFlex: 96,
      hipFlex: 116, hipAbd: 36, hipRot: 24, kneeFlex: 126, ankleFlex: 32,
    },
    holdLabel: 'Cócoras profundas (abertura)',
    cue: 'Calcanhares firmes no chão; use os cotovelos por dentro dos joelhos para abrir o quadril.',
  }),

  worlds_greatest: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 3.8,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'handL',
    closedTrail: false,
    frames: [
      {
        t: 0.0,
        pose: {
          rootPos: [0, -0.58, -0.06], bodyPitch: 64, spineTwist: 0, neckYaw: 0,
          gripMode: 'natural', fingerCurl: 0.0,
          shoulderFlex: [28, 0], shoulderAbd: [12, 0], shoulderRot: [0, 0], elbowFlex: [76, 0],
          ikFeet: {
            L: { pos: [0.20, 0.018, 0.38], pole: [0.20, 0.45, 0.65] },
            R: { pos: [-0.14, 0.08, -0.56], pole: [-0.14, 0.32, -0.30], targetIsFootBone: true },
          },
          ikHands: {
            R: { pos: [-0.08, 0.035, 0.34], pole: [-0.24, 0.28, 0.06], targetIsWrist: true },
          },
        },
        phaseLabel: 'Avanço baixo',
        cue: 'Pé da frente ao lado da mão de apoio e perna de trás estendida.',
        activation: 0.35,
      },
      {
        t: 0.48,
        pose: {
          rootPos: [0, -0.58, -0.06], bodyPitch: 62, spineTwist: 32, neckYaw: 20,
          gripMode: 'natural', fingerCurl: 0.0,
          shoulderFlex: [-124, 0], shoulderAbd: [22, 0], shoulderRot: [0, 0], elbowFlex: [8, 0],
          ikFeet: {
            L: { pos: [0.20, 0.018, 0.38], pole: [0.20, 0.45, 0.65] },
            R: { pos: [-0.14, 0.08, -0.56], pole: [-0.14, 0.32, -0.30], targetIsFootBone: true },
          },
          ikHands: {
            R: { pos: [-0.08, 0.035, 0.34], pole: [-0.24, 0.28, 0.06], targetIsWrist: true },
          },
        },
        phaseLabel: 'Rotação torácica aberta',
        cue: 'Gire o tronco abrindo o braço interno para o teto acompanhando com o olhar.',
        activation: 0.95,
      },
      {
        t: 0.52,
        pose: {
          rootPos: [0, -0.58, -0.06], bodyPitch: 62, spineTwist: 32, neckYaw: 20,
          gripMode: 'natural', fingerCurl: 0.0,
          shoulderFlex: [-124, 0], shoulderAbd: [22, 0], shoulderRot: [0, 0], elbowFlex: [8, 0],
          ikFeet: {
            L: { pos: [0.20, 0.018, 0.38], pole: [0.20, 0.45, 0.65] },
            R: { pos: [-0.14, 0.08, -0.56], pole: [-0.14, 0.32, -0.30], targetIsFootBone: true },
          },
          ikHands: {
            R: { pos: [-0.08, 0.035, 0.34], pole: [-0.24, 0.28, 0.06], targetIsWrist: true },
          },
        },
        phaseLabel: 'Rotação torácica aberta',
        cue: 'Gire o tronco abrindo o braço interno para o teto acompanhando com o olhar.',
        activation: 0.95,
      },
      {
        t: 1.0,
        pose: {
          rootPos: [0, -0.58, -0.06], bodyPitch: 64, spineTwist: 0, neckYaw: 0,
          gripMode: 'natural', fingerCurl: 0.0,
          shoulderFlex: [28, 0], shoulderAbd: [12, 0], shoulderRot: [0, 0], elbowFlex: [76, 0],
          ikFeet: {
            L: { pos: [0.20, 0.018, 0.38], pole: [0.20, 0.45, 0.65] },
            R: { pos: [-0.14, 0.08, -0.56], pole: [-0.14, 0.32, -0.30], targetIsFootBone: true },
          },
          ikHands: {
            R: { pos: [-0.08, 0.035, 0.34], pole: [-0.24, 0.28, 0.06], targetIsWrist: true },
          },
        },
        phaseLabel: 'Avanço baixo',
        cue: 'Pé da frente ao lado da mão de apoio e perna de trás estendida.',
        activation: 0.35,
      },
    ],
  }),

  hamstring_stretch: makeStretchSpec({
    defaultPreset: 'side',
    durationSec: 3.6,
    groundMode: 'seated_floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 12, spineFlex: 6,
      shoulderFlex: 42, shoulderAbd: 12, elbowFlex: 20,
      ikFeet: { L: { pos: [0.12, 0.045, 0.80], pole: [0.12, 0.25, 0.42] } },
      ikKnees: { R: { pos: [-0.42, 0.095, 0.24], anklePos: [-0.08, 0.105, 0.38] } },
    },
    deepPose: {
      bodyPitch: 16, spineFlex: 28,
      shoulderFlex: 74, shoulderAbd: 10, elbowFlex: 12,
      ikFeet: { L: { pos: [0.12, 0.045, 0.80], pole: [0.12, 0.25, 0.42] } },
      ikKnees: { R: { pos: [-0.42, 0.095, 0.24], anklePos: [-0.08, 0.105, 0.38] } },
    },
    holdLabel: 'Alongamento de posteriores',
    cue: 'Avance o tronco a partir do quadril mantendo a coluna longa sem curvar os ombros.',
  }),

  pigeon_stretch: makeStretchSpec({
    defaultPreset: 'iso',
    durationSec: 3.8,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 24,
      shoulderFlex: 54, shoulderAbd: 18, elbowFlex: 12,
      hipFlex: [78, 12], hipAbd: [26, 4], hipRot: [68, 0], kneeFlex: [112, 8], ankleFlex: [0, -32],
    },
    deepPose: {
      bodyPitch: 64,
      shoulderFlex: 96, shoulderAbd: 18, elbowFlex: 52,
      hipFlex: [84, 16], hipAbd: [26, 4], hipRot: [72, 0], kneeFlex: [112, 10], ankleFlex: [0, -32],
    },
    holdLabel: 'Postura do Pombo (glúteo/piriforme)',
    cue: 'Canela da frente cruzada no solo e perna de trás estendida; afunde o tronco devagar.',
  }),

  quad_stretch: makeStretchSpec({
    defaultPreset: 'side',
    durationSec: 3.6,
    groundMode: 'feet',
    equipment: { kind: 'none' },
    basePose: {
      shoulderFlex: [32, -32], shoulderAbd: [16, 12], elbowFlex: [22, 48],
      hipFlex: [4, -12], kneeFlex: [6, 122], ankleFlex: [2, -24],
    },
    deepPose: {
      shoulderFlex: [36, -38], shoulderAbd: [18, 12], elbowFlex: [24, 54],
      hipFlex: [4, -22], kneeFlex: [6, 134], ankleFlex: [2, -28],
    },
    holdLabel: 'Alongamento de quadríceps',
    cue: 'Mantenha os joelhos próximos e encaixe levemente o quadril para frente.',
  }),

  ankle_wall_mob: makeRepSpec({
    defaultPreset: 'side',
    durationSec: 2.8,
    groundMode: 'feet',
    equipment: { kind: 'wall', wallZ: 0.62 },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: 8,
      shoulderFlex: 68, shoulderAbd: 16, elbowFlex: 38,
      hipFlex: [22, -12], kneeFlex: [18, 12], ankleFlex: [10, 6],
    },
    peakPose: {
      bodyPitch: 14,
      shoulderFlex: 62, shoulderAbd: 16, elbowFlex: 66,
      hipFlex: [48, -14], kneeFlex: [68, 14], ankleFlex: [38, 12],
    },
    startLabel: 'Posição neutra à parede',
    peakLabel: 'Dorsiflexão de tornozelo',
    returnLabel: 'Retorno controlado',
    startCue: 'Ponta do pé a poucos centímetros da parede.',
    peakCue: 'Avance o joelho em direção à parede sem levantar o calcanhar do chão.',
  }),

  calf_stretch: makeStretchSpec({
    defaultPreset: 'side',
    durationSec: 3.6,
    groundMode: 'feet',
    equipment: { kind: 'wall', wallZ: 0.68 },
    basePose: {
      bodyPitch: 22,
      shoulderFlex: 64, shoulderAbd: 16, elbowFlex: 36,
      hipFlex: [44, -16], kneeFlex: [44, 8], ankleFlex: [14, 18],
    },
    deepPose: {
      bodyPitch: 30,
      shoulderFlex: 62, shoulderAbd: 16, elbowFlex: 58,
      hipFlex: [56, -24], kneeFlex: [56, 6], ankleFlex: [18, 30],
    },
    holdLabel: 'Alongamento na parede',
    cue: 'Mantenha o joelho da perna de trás estendido e o calcanhar firme no chão.',
  }),

  child_pose: makeStretchSpec({
    defaultPreset: 'side',
    durationSec: 4.0,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 62, spineFlex: 18,
      shoulderFlex: 138, shoulderAbd: 16, elbowFlex: 14,
      hipFlex: 112, hipAbd: 18, kneeFlex: 128, ankleFlex: -38,
    },
    deepPose: {
      bodyPitch: 84, spineFlex: 26,
      shoulderFlex: 162, shoulderAbd: 18, elbowFlex: 8,
      hipFlex: 122, hipAbd: 22, kneeFlex: 134, ankleFlex: -42,
    },
    holdLabel: 'Descompressão lombar (Criança)',
    cue: 'Quadril apoiado nos calcanhares; caminhe com os dedos à frente inspirando nas costelas.',
  }),

  sleeper_stretch: makeStretchSpec({
    defaultPreset: 'top',
    durationSec: 3.6,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyRoll: 86,
      shoulderFlex: [10, 82], shoulderAbd: [12, 16], shoulderRot: [0, 0], elbowFlex: [22, 90],
      hipFlex: [48, 48], kneeFlex: [72, 72],
    },
    deepPose: {
      bodyRoll: 86,
      shoulderFlex: [62, 82], shoulderAbd: [12, 16], shoulderRot: [0, -56], elbowFlex: [45, 90],
      hipFlex: [48, 48], kneeFlex: [72, 72],
    },
    holdLabel: 'Rotação interna controlada',
    cue: 'Deitado de lado sobre o ombro, use a mão livre para descer o antebraço devagar.',
  }),

  forearm_stretch: makeStretchSpec({
    defaultPreset: 'iso',
    durationSec: 3.6,
    groundMode: 'feet',
    equipment: { kind: 'none' },
    basePose: {
      shoulderFlex: [68, 72], shoulderAbd: [-14, 10], elbowFlex: [36, 8], wristFlex: [0, -28],
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
    },
    deepPose: {
      shoulderFlex: [70, 74], shoulderAbd: [-18, 10], elbowFlex: [32, 6], wristFlex: [0, -56],
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
    },
    holdLabel: 'Alongamento de flexores do punho',
    cue: 'Cotovelo estendido à frente; puxe os dedos suavemente para trás por 20–30 segundos.',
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
    cloned.keyframes.forEach((kf) => {
      kf.pose.forearmTwist = 82;
      kf.pose.shoulderAbd = 24;
    });
  } else if (name.includes('triângulo') || name.includes('neutra')) {
    cloned.keyframes.forEach((kf) => {
      kf.pose.forearmTwist = 0;
      kf.pose.shoulderAbd = 16;
    });
  } else if (name.includes('inversa')) {
    cloned.keyframes.forEach((kf) => {
      kf.pose.forearmTwist = -90;
    });
  }

  // Adapta flexora em pé vs deitado
  if (resolvedKey === 'leg_curl_lying' && name.includes('em pé')) {
    cloned.groundMode = 'feet';
    cloned.equipment = { kind: 'machine_seat', rollerAtAnkles: false };
    cloned.keyframes[0].pose = { bodyPitch: 8, shoulderFlex: 52, elbowFlex: 24, hipFlex: [8, 0], kneeFlex: [10, 12] };
    cloned.keyframes[1].pose = { bodyPitch: 8, shoulderFlex: 52, elbowFlex: 24, hipFlex: [8, -4], kneeFlex: [10, 114] };
    cloned.keyframes[2].pose = cloned.keyframes[1].pose;
    cloned.keyframes[3].pose = cloned.keyframes[0].pose;
  }

  // Adapta tríceps no banco vs paralelas
  if (resolvedKey === 'dips' && name.includes('banco')) {
    cloned.groundMode = 'floor';
    cloned.equipment = { kind: 'bench_flat' };
    cloned.keyframes[0].pose = { bodyPitch: -8, shoulderFlex: -24, shoulderAbd: 16, elbowFlex: 12, forearmTwist: -90, hipFlex: 68, kneeFlex: 72 };
    cloned.keyframes[1].pose = { bodyPitch: -12, shoulderFlex: -56, shoulderAbd: 22, elbowFlex: 96, forearmTwist: -90, hipFlex: 84, kneeFlex: 88 };
    cloned.keyframes[2].pose = cloned.keyframes[1].pose;
    cloned.keyframes[3].pose = cloned.keyframes[0].pose;
  }

  return { resolvedKey, spec: cloned };
}

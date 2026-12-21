// Biblioteca completa de especificações 3D para todas as 77 chaves base + 44 variantes dedicadas (121 exercícios)
// + fallback automático por grupo muscular para exercícios customizados.
import {
  smoothEase,
  interpolatePose,
  sampleSpecAtPhase,
  makeRepSpec,
  makeStretchSpec,
  makeStaticBreathSpec,
  makeBarRepSpec,
  makeCycleSpec,
} from './spec_builders.js';
import { buildTempoTimeline, parseTempoString } from './biomech_interpolator.js';
import { resolveDedicatedSlugSpec, NAME_TO_SLUG } from './exercise_specs_121.js';

export { smoothEase, interpolatePose, sampleSpecAtPhase };

// =====================================================================
// TODAS AS 77 CHAVES DO CATÁLOGO
// =====================================================================
export const ANIMATION_SPECS = {

  // ---------------- PEITO (CHEST) ----------------
  bench_press_flat: (() => {
    const tl = parseTempoString('3-1-1-0', true);
    const basePosture = {
      bodyPitch: -90,
      spineFlex: -4,
      scapulaRetract: 10,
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
      equipment: { kind: 'bench_flat', handProp: 'barbell', closedTrail: true, extendHead: true },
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
          // 1. Excêntrica controlada (3.0s): linha dos ombros -> linha mamilar do peitoral (z≈-0.46)
          { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'quad', p0: [0, 1.078, -0.50], ctrl: [0, 0.89, -0.47], p1: [0, 0.72, -0.46] },
          // 2. Pausa isométrica no peito (1.0s)
          { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.72, -0.46] },
          // 3. Concêntrica em curva J biomecânica (1.0s): empurra cima-e-atrás rumo aos ombros
          { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'quad', p0: [0, 0.72, -0.46], ctrl: [0, 0.94, -0.50], p1: [0, 1.078, -0.50] },
        ],
      },
      keyframes: [
        { t: 0.0, ease: 'eccentric', pose: basePosture, phaseLabel: 'Setup e bloqueio nos ombros', cue: 'Escápulas retraídas no banco, punhos neutros alinhados ao antebraço e pés firmes.', activation: 0.28 },
        { t: tl.t1, ease: 'smoother', pose: basePosture, phaseLabel: 'Pausa na linha mamilar (1s)', cue: 'Cotovelos em ~45° do tronco e antebraços verticais sem tocar a barra no tórax.', activation: 0.98 },
        { t: tl.t2, ease: 'concentric', pose: basePosture, phaseLabel: 'Empurro em curva em J', cue: 'Empurre a barra para cima e levemente para trás alinhando sobre os ombros.', activation: 1.0 },
        { t: 1.0, pose: basePosture, phaseLabel: 'Bloqueio controlado', cue: 'Mantenha cotovelos suaves (~5°) e escápulas retraídas no banco.', activation: 0.28 },
      ],
    };
  })(),

  bench_press_incline: makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'bench_incline',
    equipment: { kind: 'bench_incline', handProp: 'barbell', closedTrail: true },
    startPose: {
      bodyPitch: -56, spineFlex: -4, scapulaRetract: 10, gripMode: 'bar_locked', fingerCurl: 0.90,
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
      { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'quad', p0: [0, 1.345, -0.21], ctrl: [0, 1.19, -0.19], p1: [0, 1.045, -0.22] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 1.045, -0.22] },
      { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'quad', p0: [0, 1.045, -0.22], ctrl: [0, 1.18, -0.24], p1: [0, 1.345, -0.21] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.345, -0.21] },
    ],
    startLabel: 'Topo acima das clavículas',
    peakLabel: 'Peitoral superior alongado',
    returnLabel: 'Subida controlada',
    startCue: 'Banco a ~35°; escápulas encaixadas e pés firmes no chão.',
    peakCue: 'Desça a barra verticalmente (arco Z de ~5cm) à porção superior do peito.',
  }),

  bench_press_decline: makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'bench_decline',
    equipment: { kind: 'bench_decline', handProp: 'barbell', closedTrail: true },
    startPose: {
      rootPos: [0, 0, -0.05], bodyPitch: -106, spineFlex: -4, scapulaRetract: 10, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: -10, hipAbd: 14, kneeFlex: 76, ankleFlex: 4,
      ikFeet: {
        L: { pos: [0.15, 0.50, 0.44], pole: [0.18, 0.72, 0.20], flat: false, toeForward: [0, -0.45, 0.89] },
        R: { pos: [-0.15, 0.50, 0.44], pole: [-0.18, 0.72, 0.20], flat: false, toeForward: [0, -0.45, 0.89] },
      },
    },
    gripWidth: 0.60,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.44, 0.28, -0.46],
    elbowPoleR: [-0.44, 0.28, -0.46],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'linear', p0: [0, 1.02, -0.58], p1: [0, 0.68, -0.52] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.68, -0.52] },
      { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'linear', p0: [0, 0.68, -0.52], p1: [0, 1.02, -0.58] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.02, -0.58] },
    ],
    startLabel: 'Início no topo',
    peakLabel: 'Porção inferior do esterno',
    returnLabel: 'Empurre vertical',
    startCue: 'Pés travados no rolete; coluna neutra sem hiperextensão cervical.',
    peakCue: 'Desça até a porção inferior do esterno com antebraços verticais.',
  }),

  chest_press_machine: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-0',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'machine_seat', chestHandles: true },
    trailBone: 'handR',
    startPose: {
      rootPos: [0, 0, -0.05], bodyPitch: -3, spineFlex: 0, neckFlex: 0, scapularRhythmScale: 0, gripMode: 'pronated_v', fingerCurl: 0.92,
      hipFlex: 88, hipAbd: 10, kneeFlex: 88,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
      ikHands: {
        L: { pos: [0.38, 0.97, 0.14], pole: [0.48, 0.92, -0.18] },
        R: { pos: [-0.38, 0.97, 0.14], pole: [-0.48, 0.92, -0.18] },
      },
    },
    peakPose: {
      rootPos: [0, 0, -0.05], bodyPitch: -3, spineFlex: 0, neckFlex: 0, scapularRhythmScale: 0, gripMode: 'pronated_v', fingerCurl: 0.92,
      hipFlex: 88, hipAbd: 10, kneeFlex: 88,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
      ikHands: {
        L: { pos: [0.18, 0.97, 0.48], pole: [0.36, 0.92, 0.16] },
        R: { pos: [-0.18, 0.97, 0.48], pole: [-0.36, 0.92, 0.16] },
      },
    },
    startLabel: 'Pré-alongamento (braços recuados)',
    peakLabel: 'Contração frontal convergente',
    returnLabel: 'Retorno controlado (3s)',
    startCue: 'Cabeça apoiada olhando para +Z, pés planos no solo e pegas à altura do esterno.',
    peakCue: 'Empurre na linha média do peitoral (ΔY=0) convergindo sem travar os cotovelos.',
  }),

  chest_fly: (() => {
    const tl = parseTempoString('3-1-2-0', true);
    const shX = 0.186;
    const shY = 0.575;
    const chestZ = -0.33;
    const radXY = 0.542; // total reach sqrt(0.542^2 + 0.22^2)=0.585 locks elbow ~14-18 deg over sternum
    const feet = {
      L: { pos: [0.24, 0.0, 0.34], pole: [0.26, 0.45, 0.65] },
      R: { pos: [-0.24, 0.0, 0.34], pole: [-0.26, 0.45, 0.65] },
    };
    const poseAtDeg = (deg) => {
      const th = (deg * Math.PI) / 180;
      const hx = shX + radXY * Math.cos(th);
      const hy = shY + radXY * Math.sin(th);
      const px = shX + 0.36 * Math.cos(th - 0.52);
      const py = shY + 0.36 * Math.sin(th - 0.52);
      return {
        bodyPitch: -90, spineFlex: -4, scapulaRetract: 10, scapularRhythmScale: 0.45, gripMode: 'neutral_z_fly', fingerCurl: 0.90,
        hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
        ikFeet: feet,
        ikHands: {
          L: { pos: [hx, hy, chestZ], pole: [px, py, chestZ] },
          R: { pos: [-hx, hy, chestZ], pole: [-px, py, chestZ] },
        },
      };
    };
    const pTop = poseAtDeg(95);
    const pMid1 = poseAtDeg(64);
    const pMid2 = poseAtDeg(30);
    const pBot = poseAtDeg(-4);
    return {
      defaultPreset: 'top',
      durationSec: tl.durationSec,
      groundMode: 'bench_flat',
      equipment: { kind: 'bench_flat', handProp: 'dumbbells', extendHead: true, closedTrail: false },
      trailBone: 'handR',
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'linear', pose: pTop, phaseLabel: 'Fechado acima do peito', cue: 'Trajetória reta sobre o esterno (ΔZ=0) sem subir acima do rosto.', activation: 0.28 },
        { t: tl.t1 * 0.33, ease: 'linear', pose: pMid1, phaseLabel: 'Abertura em arco (3s)', cue: 'Cotovelos rigorosamente travados em 15° abrindo pelo plano peitoral.', activation: 0.55 },
        { t: tl.t1 * 0.67, ease: 'linear', pose: pMid2, phaseLabel: 'Abertura em arco (3s)', cue: 'Mantenha o alinhamento reto sobre o peito médio.', activation: 0.80 },
        { t: tl.t1, ease: 'smoother', pose: pBot, phaseLabel: 'Abertura profunda (1s)', cue: 'Pausa 1s na altura do banco com cotovelos em 15° e ombros a ~72°.', activation: 1.0 },
        { t: tl.t2, ease: 'linear', pose: pBot, phaseLabel: 'Abertura profunda (1s)', cue: 'Mantenha o peito expandido antes de abraçar de volta.', activation: 0.94 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.33, ease: 'linear', pose: pMid2, phaseLabel: 'Adução mantendo o plano peitoral', cue: 'Retorne em arco circular amplo mantendo cotovelos fixos em 15°.', activation: 0.78 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.67, ease: 'linear', pose: pMid1, phaseLabel: 'Adução mantendo o plano peitoral', cue: 'Braços quase retos fechando sobre a linha do esterno.', activation: 0.52 },
        { t: 1.0, pose: pTop, phaseLabel: 'Fechado acima do peito', cue: 'Palmas frente a frente em X=±0,13 m acima do peitoral.', activation: 0.28 },
      ],
    };
  })(),

  cable_crossover: (() => {
    const tl = parseTempoString('2-1-1-1', false);
    const feet = {
      L: { pos: [0.16, 0.0, 0.42], pole: [0.18, 0.45, 0.80] },
      R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.42] },
    };
    const sh = [0.19, 1.35, 0.40];
    const R = 0.582;
    const mk = (hx, hy, hz, px, py, pz) => ({
      rootPos: [0, 0, 0.20], bodyPitch: 22, spineFlex: 0, gripMode: 'neutral_smooth', fingerCurl: 0.92,
      ikFeet: feet,
      ikHands: {
        L: { pos: [hx, hy, hz], pole: [px, py, pz] },
        R: { pos: [-hx, hy, hz], pole: [-px, py, pz] },
      },
    });
    const arcPt = (azDeg, elDeg) => {
      const az = (azDeg * Math.PI) / 180;
      const el = (elDeg * Math.PI) / 180;
      const azP = ((azDeg - 22) * Math.PI) / 180;
      return mk(
        sh[0] + R * Math.cos(el) * Math.cos(az),
        sh[1] + R * Math.sin(el),
        sh[2] + R * Math.cos(el) * Math.sin(az),
        sh[0] + 0.38 * Math.cos(el) * Math.cos(azP),
        sh[1] + 0.38 * Math.sin(el),
        sh[2] + 0.38 * Math.cos(el) * Math.sin(azP),
      );
    };
    const pOpen = arcPt(-14, 14);
    const pMid0 = arcPt(6, 5);
    const pMid1 = arcPt(26, -4);
    const pMid2 = arcPt(62, -24);
    const pPeak = mk(0.07, 0.94, 0.79, 0.34, 1.06, 0.42);
    return {
      defaultPreset: 'iso',
      durationSec: tl.durationSec,
      groundMode: 'feet',
      equipment: { kind: 'cable_dual', pulleyY: 2.08, towerZ: -0.22, closedTrail: false },
      trailBone: 'handR',
      trailOffset: [0, 0, 0.04],
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'linear', pose: pOpen, phaseLabel: 'Abertura simétrica na polia alta', cue: 'Ambos os braços abertos simetricamente (cotovelos 15–20°), tronco +22°.', activation: 0.28 },
        { t: tl.t1 * 0.25, ease: 'linear', pose: pMid0, phaseLabel: 'Fechamento simultâneo em arco', cue: 'Mantenha arco esférico simétrico sem dobrar os cotovelos.', activation: 0.44 },
        { t: tl.t1 * 0.50, ease: 'linear', pose: pMid1, phaseLabel: 'Fechamento simultâneo em arco', cue: 'Mantenha arco esférico simétrico sem dobrar os cotovelos.', activation: 0.62 },
        { t: tl.t1 * 0.75, ease: 'linear', pose: pMid2, phaseLabel: 'Fechamento simultâneo em arco', cue: 'Conduza os cabos em simetria bilateral até a frente do quadril.', activation: 0.82 },
        { t: tl.t1, ease: 'smoother', pose: pPeak, phaseLabel: 'Contração simétrica à frente do quadril', cue: 'Mãos quase juntas (X=±0,07 m) sem cruzar nem colidir cabos no peito.', activation: 1.0 },
        { t: tl.t2, ease: 'linear', pose: pPeak, phaseLabel: 'Contração simétrica à frente do quadril', cue: 'Pausa isométrica de 1s mantendo ombros encaixados.', activation: 0.94 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.25, ease: 'linear', pose: pMid2, phaseLabel: 'Abertura controlada (2s)', cue: 'Retorne abrindo ambos os braços juntos em arco simétrico.', activation: 0.72 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.50, ease: 'linear', pose: pMid1, phaseLabel: 'Abertura controlada (2s)', cue: 'Mantenha cotovelos travados em ~18° durante toda a abertura.', activation: 0.54 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.75, ease: 'linear', pose: pMid0, phaseLabel: 'Abertura controlada (2s)', cue: 'Mantenha cotovelos travados em ~18° durante toda a abertura.', activation: 0.40 },
        { t: tl.t3, ease: 'smoother', pose: pOpen, phaseLabel: 'Abertura simétrica na polia alta', cue: 'Simetria bilateral exata sem flexionar junto à barriga.', activation: 0.28 },
        { t: 1.0, pose: pOpen, phaseLabel: 'Abertura simétrica na polia alta', cue: 'Base alternada firme fora das torres.', activation: 0.28 },
      ],
    };
  })(),

  pushup: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '2-1-1-0',
    startsAtTop: true,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'pelvis',
    trailOffset: [0.36, 0, 0],
    startPose: {
      rootPos: [0, -0.48, -0.16], bodyPitch: 68, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      hipFlex: 2, hipAbd: 2, kneeFlex: 4, ankleFlex: 45,
      ikHands: {
        L: { pos: [0.27, 0.035, 0.24], pole: [0.38, 0.26, -0.02], targetIsWrist: true },
        R: { pos: [-0.27, 0.035, 0.24], pole: [-0.38, 0.26, -0.02], targetIsWrist: true },
      },
    },
    peakPose: {
      rootPos: [0, -0.66, -0.16], bodyPitch: 82, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      hipFlex: 2, hipAbd: 2, kneeFlex: 4, ankleFlex: 45,
      ikHands: {
        L: { pos: [0.27, 0.035, 0.24], pole: [0.40, 0.22, -0.06], targetIsWrist: true },
        R: { pos: [-0.27, 0.035, 0.24], pole: [-0.40, 0.22, -0.06], targetIsWrist: true },
      },
    },
    startLabel: 'Prancha alta',
    peakLabel: 'Peito próximo ao solo (1s)',
    returnLabel: 'Empurre firme',
    startCue: 'Mãos e pontas dos pés fixas; corpo rígido em linha reta.',
    peakCue: 'Cotovelos em ~45° para trás sem queda lombar.',
  }),

  // ---------------- COSTAS (BACK) ----------------
  lat_pulldown: makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '2-1-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'cable_high', towerZ: 0.78, includeSeat: true, handProp: 'cable_bar', cableTarget: 'both', closedTrail: true },
    trailBone: 'handR',
    trailOffset: [0, 0, 0],
    startPose: {
      bodyPitch: -6, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    peakPose: {
      bodyPitch: -10, spineFlex: -2, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    gripWidth: 0.86,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.46, 0.92, -0.05],
    elbowPoleR: [-0.46, 0.92, -0.05],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 1.48, 0.10], p1: [0, 1.07, 0.14] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 1.07, 0.14] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 1.07, 0.14], p1: [0, 1.48, 0.10] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.48, 0.10] },
    ],
    startLabel: 'Extensão acima da cabeça',
    peakLabel: 'Barra na clavícula',
    returnLabel: 'Subida controlada',
    startCue: 'Pegada pronada aberta, joelhos presos sob o rolete e leve inclinação (-10°).',
    peakCue: 'Deprima as escápulas puxando a barra até a clavícula sem balanço lombar.',
  }),

  pullup: makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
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
      rootPos: [0, 0.62, -0.07], bodyPitch: -8, spineFlex: -2, gripMode: 'bar_locked', fingerCurl: 0.94,
      hipFlex: 8, hipAbd: 6, kneeFlex: 28, ankleFlex: -14,
    },
    gripWidth: 0.76,
    gripMode: 'bar_locked',
    fingerCurl: 0.94,
    elbowPoleL: [0.46, 1.68, -0.10],
    elbowPoleR: [-0.46, 1.68, -0.10],
    segmentsFn: () => [
      { t0: 0.0, t1: 1.0, ease: 'linear', type: 'hold', p0: [0, 2.08, 0.00] },
    ],
    startLabel: 'Suspensão ativa na barra',
    peakLabel: 'Queixo acima da barra',
    returnLabel: 'Descida controlada',
    startCue: 'Pegada pronada aberta (X=±0.38m) e core firme.',
    peakCue: 'Suba levando o queixo acima da barra sem hiperextensão cervical.',
  }),

  bent_over_row: makeBarRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell', closedTrail: true },
    startPose: {
      bodyPitch: 45, spineFlex: 0, scapulaRetract: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 54, hipAbd: 8, kneeFlex: 20, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 45, spineFlex: 0, scapulaRetract: 12, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 54, hipAbd: 8, kneeFlex: 20, ankleFlex: 12,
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
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 0.64, 0.32], p1: [0, 0.89, 0.23] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.89, 0.23] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 0.89, 0.23], p1: [0, 0.64, 0.32] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.64, 0.32] },
    ],
    startLabel: 'Braços estendidos abaixo',
    peakLabel: 'Barra no umbigo',
    returnLabel: 'Alongamento dos dorsais',
    startCue: 'Quadril a 45°, joelhos em 20° e coluna rigorosamente neutra.',
    peakCue: 'Puxe a barra rente às coxas até o umbigo retraindo as escápulas.',
  }),

  one_arm_row: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    activeMuscleSide: 'R',
    cameraPresetOverrides: { iso: { theta: -0.95 }, side: { theta: -Math.PI / 2 } },
    equipment: { kind: 'bench_flat', benchOffsetX: 0.26, handProp: 'dumbbell_R' },
    trailBone: 'handR',
    startPose: {
      rootPos: [-0.08, -0.04, -0.10], bodyPitch: 84, spineFlex: -4, spineTwist: 0, neckFlex: -8, scapulaRetract: 0, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: [72, 16], hipAbd: 8, kneeFlex: [88, 16],
      ikKnees: { L: { pos: [0.20, 0.525, -0.34], anklePos: [0.20, 0.515, -0.74] } },
      ikHands: {
        L: { pos: [0.22, 0.47, 0.24], pole: [0.26, 0.65, 0.02], targetIsWrist: true },
        R: { pos: [-0.30, 0.32, 0.22], pole: [-0.36, 0.60, 0.04] },
      },
      ikFeet: { R: { pos: [-0.42, 0.0, -0.34], pole: [-0.44, 0.44, -0.02] } },
    },
    peakPose: {
      rootPos: [-0.08, -0.04, -0.10], bodyPitch: 84, spineFlex: -4, spineTwist: 0, neckFlex: -8, scapulaRetract: 10, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: [72, 16], hipAbd: 8, kneeFlex: [88, 16],
      ikKnees: { L: { pos: [0.20, 0.525, -0.34], anklePos: [0.20, 0.515, -0.74] } },
      ikHands: {
        L: { pos: [0.22, 0.47, 0.24], pole: [0.26, 0.65, 0.02], targetIsWrist: true },
        R: { pos: [-0.30, 0.66, -0.04], pole: [-0.36, 0.84, -0.34] },
      },
      ikFeet: { R: { pos: [-0.42, 0.0, -0.34], pole: [-0.44, 0.44, -0.02] } },
    },
    startLabel: 'Braço direito estendido',
    peakLabel: 'Puxada em arco ao quadril',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Pé direito afastado fora do banco (-X/-Z), coluna plana paralela ao solo e corredor livre.',
    peakCue: 'Puxe o haltere em arco para trás rumo ao quadril sem girar o tronco.',
  }),

  seated_cable_row: makeBarRepSpec({
    defaultPreset: 'side',
    cameraPresetOverrides: { front: { theta: 0.46, phi: 1.24 } },
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'cable_low', towerZ: 1.08, anchorY: 0.74, includeSeat: true, handProp: 'v_bar_triangle', closedTrail: false },
    startPose: {
      rootPos: [0, 0, -0.18], bodyPitch: 4, spineFlex: 0, scapulaRetract: 0, gripMode: 'neutral', fingerCurl: 0.90,
      ikFeet: {
        L: { pos: [0.14, 0.25, 0.72], pole: [0.15, 0.42, 0.32], flat: false, toeForward: [0, 0.85, 0.52] },
        R: { pos: [-0.14, 0.25, 0.72], pole: [-0.15, 0.42, 0.32], flat: false, toeForward: [0, 0.85, 0.52] },
      },
    },
    peakPose: {
      rootPos: [0, 0, -0.18], bodyPitch: -2, spineFlex: 0, scapulaRetract: 14, gripMode: 'neutral', fingerCurl: 0.90,
      ikFeet: {
        L: { pos: [0.14, 0.25, 0.72], pole: [0.15, 0.42, 0.32], flat: false, toeForward: [0, 0.85, 0.52] },
        R: { pos: [-0.14, 0.25, 0.72], pole: [-0.15, 0.42, 0.32], flat: false, toeForward: [0, 0.85, 0.52] },
      },
    },
    gripWidth: 0.16,
    gripMode: 'neutral',
    fingerCurl: 0.90,
    elbowPoleL: [0.24, 0.72, -0.60],
    elbowPoleR: [-0.24, 0.72, -0.60],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 0.74, 0.40], p1: [0, 0.74, -0.04] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.74, -0.04] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 0.74, -0.04], p1: [0, 0.74, 0.40] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.74, 0.40] },
    ],
    startLabel: 'Escápulas à frente (cabo horizontal)',
    peakLabel: 'Remada junto ao abdômen',
    returnLabel: 'Controle excêntrico (3s)',
    startCue: 'Solas apoiadas à frente nas plataformas (joelhos ~18°), cabo na altura do umbigo.',
    peakCue: 'Puxe em linha reta horizontal até próximo ao umbigo recuando os cotovelos atrás do tronco.',
  }),

  straight_arm_pulldown: makeBarRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_high', towerZ: 1.12, handProp: 'cable_rope', cableTarget: 'split', closedTrail: false },
    startPose: {
      rootPos: [0, 0, -0.08], bodyPitch: 25, spineFlex: 0, gripMode: 'natural', fingerCurl: 0.90,
      hipFlex: 24, hipAbd: 8, kneeFlex: 18, ankleFlex: 8,
      ikFeet: {
        L: { pos: [0.16, 0.0, -0.02], pole: [0.18, 0.45, 0.40] },
        R: { pos: [-0.16, 0.0, -0.02], pole: [-0.18, 0.45, 0.40] },
      },
    },
    gripWidth: 0.24,
    gripMode: 'natural',
    fingerCurl: 0.90,
    clearTorso: false,
    elbowPoleL: [0.24, 1.10, 0.14],
    elbowPoleR: [-0.24, 1.10, 0.14],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'arc', pivot: [0, 1.32, 0.22], radius: 0.50, startDeg: 44, endDeg: -68, axisU: [0, 0, 1], axisV: [0, 1, 0] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 1.32 + 0.50 * Math.sin((-68 * Math.PI) / 180), 0.22 + 0.50 * Math.cos((-68 * Math.PI) / 180)] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'arc', pivot: [0, 1.32, 0.22], radius: 0.50, startDeg: -68, endDeg: 44, axisU: [0, 0, 1], axisV: [0, 1, 0] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.32 + 0.50 * Math.sin((44 * Math.PI) / 180), 0.22 + 0.50 * Math.cos((44 * Math.PI) / 180)] },
    ],
    startLabel: 'Braços elevados a 140°',
    peakLabel: 'Corda junto às coxas',
    returnLabel: 'Retorno mantendo arco',
    startCue: 'Tronco inclinado a +25°, coluna neutra e cotovelos travados em ~15°.',
    peakCue: 'Extensão pura do ombro até tocar as coxas sem flexionar os cotovelos.',
  }),

  face_pull: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '2-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_mid', anchorY: 1.55, towerZ: 0.85, handProp: 'cable_rope', cableTarget: 'split' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 0, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.22], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
      ikHands: {
        L: { pos: [0.10, 1.48, 0.48], pole: [0.26, 1.38, 0.16] },
        R: { pos: [-0.10, 1.48, 0.48], pole: [-0.26, 1.38, 0.16] },
      },
    },
    peakPose: {
      bodyPitch: -2, spineFlex: 0, scapulaRetract: 10, gripMode: 'neutral', fingerCurl: 0.90,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.22], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
      ikHands: {
        L: { pos: [0.34, 1.56, 0.02], pole: [0.48, 1.44, -0.02] },
        R: { pos: [-0.34, 1.56, 0.02], pole: [-0.48, 1.44, -0.02] },
      },
    },
    startLabel: 'Braços estendidos',
    peakLabel: 'Pose "double biceps" ao lado da cabeça',
    returnLabel: 'Extensão controlada',
    startCue: 'Polia na altura do rosto (Y=1.55m), tronco vertical e core firme.',
    peakCue: 'Puxe abrindo cotovelos e punhos para trás finalizando em "double biceps".',
  }),

  deadlift: (() => {
    const tl = parseTempoString('3-1-1-0', false);
    const feetPinned = {
      L: { pos: [0.145, 0.0, 0.04], pole: [0.155, 0.45, 0.28] },
      R: { pos: [-0.145, 0.0, 0.04], pole: [-0.155, 0.45, 0.28] },
    };
    const poseSetup = { rootPos: [0, -0.32, -0.17], bodyPitch: 56, spineFlex: -5, neckFlex: -15, scapulaRetract: 14, gripMode: 'bar_locked', fingerCurl: 0.92, ikFeet: feetPinned };
    const poseKneePass = { rootPos: [0, -0.18, -0.08], bodyPitch: 32, spineFlex: -3, neckFlex: -8, scapulaRetract: 12, gripMode: 'bar_locked', fingerCurl: 0.92, ikFeet: feetPinned };
    const poseLockout = { rootPos: [0, -0.02, 0.00], bodyPitch: 0, spineFlex: 0, neckFlex: 0, scapulaRetract: 10, gripMode: 'bar_locked', fingerCurl: 0.92, ikFeet: feetPinned };
    const midCon = tl.t1 * 0.5;
    const eccEnd = tl.t3;
    const midEcc = tl.t2 + (eccEnd - tl.t2) * 0.5;
    const barZ = 0.205; // fixed vertical plane (deltaZ=0), clear ~3.5-4cm ahead of shins, knees & thighs
    return {
      defaultPreset: 'side',
      durationSec: tl.durationSec,
      groundMode: 'feet',
      equipment: { kind: 'none', handProp: 'barbell', closedTrail: false },
      trailBone: 'barMid',
      tempo: tl,
      barTrajectory: {
        gripWidth: 0.50,
        gripMode: 'bar_locked',
        fingerCurl: 0.92,
        elbowPoleL: [0.27, 0.65, -0.45],
        elbowPoleR: [-0.27, 0.65, -0.45],
        segments: [
          { t0: 0.0, t1: midCon, ease: 'smoother', type: 'linear', p0: [0, 0.245, barZ], p1: [0, 0.555, barZ] },
          { t0: midCon, t1: tl.t1, ease: 'smoother', type: 'linear', p0: [0, 0.555, barZ], p1: [0, 0.820, barZ] },
          { t0: tl.t1, t1: midEcc, ease: 'smoother', type: 'linear', p0: [0, 0.820, barZ], p1: [0, 0.555, barZ] },
          { t0: midEcc, t1: eccEnd, ease: 'smoother', type: 'linear', p0: [0, 0.555, barZ], p1: [0, 0.245, barZ] },
          { t0: eccEnd, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.245, barZ] },
        ],
      },
      keyframes: [
        { t: 0.0, ease: 'smoother', pose: poseSetup, phaseLabel: 'Setup em hip hinge sobre o médio-pé', cue: 'Quadril acima dos joelhos, canelas quase verticais (≤12°) e coluna plana.', activation: 0.35 },
        { t: midCon, ease: 'smoother', pose: poseKneePass, phaseLabel: 'Passagem vertical pelos joelhos', cue: 'Barra em plano vertical reto com folga limpa à frente dos joelhos.', activation: 0.85 },
        { t: tl.t1, ease: 'smoother', pose: poseLockout, phaseLabel: 'Bloqueio ereto', travelLabel: 'Descida controlada (3s)', cue: 'Estenda quadril e joelhos em linha neutra sem hiperextender a lombar.', activation: 1.0 },
        { t: midEcc, ease: 'smoother', pose: poseKneePass, phaseLabel: 'Descida controlada (3s)', cue: 'Recue o quadril descendo a barra verticalmente à frente das coxas.', activation: 0.65 },
        { t: eccEnd, ease: 'smoother', pose: poseSetup, phaseLabel: 'Pausa no solo (1s)', cue: 'Coluna neutra e olhar ~1,8 m à frente antes da próxima repetição.', activation: 0.30 },
        { t: 1.0, pose: poseSetup, phaseLabel: 'Setup em hip hinge sobre o médio-pé', cue: 'Canelas atrás da barra (folga 3–4 cm) e braços estendidos por fora.', activation: 0.30 },
      ],
    };
  })(),

  back_extension: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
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
      bodyPitch: 45, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.6,
      shoulderFlex: 18, shoulderAbd: 28, elbowFlex: 104,
      hipFlex: 2, hipAbd: 6, kneeFlex: 6,
    },
    startLabel: 'Flexão do quadril (80°)',
    peakLabel: 'Linha neutra alinhada (0°)',
    returnLabel: 'Descida controlada',
    startCue: 'Crista ilíaca acima da almofada e coluna neutra em bloco único.',
    peakCue: 'Pare exatamente na linha neutra (0°) sem hiperextensão lombar negativa.',
  }),

  // ---------------- OMBROS (SHOULDERS) ----------------
  overhead_press: (() => {
    const tl = parseTempoString('3-0-1-0', false);
    const feet = {
      L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
      R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
    };
    const poseBase = { bodyPitch: 0, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90, hipFlex: 4, hipAbd: 8, kneeFlex: 6, headRetractZ: 0, ikFeet: feet };
    const poseChinClear = { ...poseBase, headRetractZ: -0.05 };
    const poseTop = { ...poseBase, headRetractZ: 0.01 };
    const conMid = tl.t1 * 0.42;
    const eccMid = tl.t2 + (tl.t3 - tl.t2) * 0.58;
    return {
      defaultPreset: 'iso',
      cameraDist: 3.12,
      cameraTargetY: 1.04,
      durationSec: tl.durationSec,
      groundMode: 'feet',
      equipment: { kind: 'none', handProp: 'barbell', closedTrail: true },
      trailBone: 'barMid',
      trailOffset: [0, 0, 0.12],
      tempo: tl,
      barTrajectory: {
        gripWidth: 0.56,
        gripMode: 'bar_locked',
        fingerCurl: 0.90,
        elbowPoleL: [0.56, 1.12, 0.18],
        elbowPoleR: [-0.56, 1.12, 0.18],
        segments: [
          { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'quad', p0: [0, 1.44, 0.22], ctrl: [0, 1.66, 0.22], p1: [0, 1.88, 0.08] },
          { t0: tl.t1, t1: 1.0, ease: 'eccentric', type: 'quad', p0: [0, 1.88, 0.08], ctrl: [0, 1.66, 0.22], p1: [0, 1.44, 0.22] },
        ],
      },
      keyframes: [
        { t: 0.0, ease: 'smoother', pose: poseBase, phaseLabel: 'Barra na clavícula', cue: 'Abdômen e glúteos firmes; pegada pronada (X=±0,28m).', activation: 0.28 },
        { t: conMid, ease: 'smoother', pose: poseChinClear, phaseLabel: 'Recuo cervical (-0,05m)', cue: 'Recue o queixo suavemente (-5cm) para a barra subir em linha reta.', activation: 0.80 },
        { t: tl.t1, ease: 'smoother', pose: poseTop, phaseLabel: 'Bloqueio acima da cabeça', cue: 'Cabeça avança sob a barra no lockout sem hiperextensão lombar.', activation: 1.0 },
        { t: eccMid, ease: 'smoother', pose: poseChinClear, phaseLabel: 'Descida controlada (3s)', cue: 'Desvie o queixo suavemente enquanto controla a barra até a clavícula.', activation: 0.65 },
        { t: 1.0, pose: poseBase, phaseLabel: 'Barra na clavícula', cue: 'Antebraços verticais prontos para a próxima repetição.', activation: 0.28 },
      ],
    };
  })(),

  lateral_raise: makeRepSpec({
    defaultPreset: 'front',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 2, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 8, shoulderAbd: 12, shoulderRot: 0, elbowFlex: 18,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 2, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 26, shoulderAbd: 86, shoulderRot: -14, elbowFlex: 18,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Halteres ao lado',
    eccentricLabel: 'Descida controlada (3s)',
    peakLabel: 'Linha dos ombros (90°)',
    returnLabel: 'Descida controlada',
    startCue: 'Tronco vertical sem balanço e cotovelos fixos em ~15°.',
    peakCue: 'Abdução no plano escapular (30° à frente) até 90° com punhos neutros.',
  }),

  front_raise: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-0',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 0, gripMode: 'pronated', fingerCurl: 0.88,
      shoulderFlex: 4, shoulderAbd: 14, elbowFlex: 10,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 0, gripMode: 'pronated', fingerCurl: 0.88,
      shoulderFlex: 94, shoulderAbd: 14, elbowFlex: 12,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'À frente das coxas',
    peakLabel: 'Flexão sagital (95°)',
    returnLabel: 'Retorno sem balanço',
    startCue: 'Coluna neutra sem inclinar o tronco para trás.',
    peakCue: 'Suba no plano sagital até 95° com cotovelos em ~10°.',
  }),

  reverse_fly: (() => {
    const tl = parseTempoString('3-0-1-1', false);
    const shX = 0.188;
    const shY = 0.942;
    const shZ = 0.460; // strictly constant Z in Top view (deltaZ = 0)!
    const radXY = 0.590; // locks elbows strictly 15-20 deg across whole pendular arc
    const feet = {
      L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
      R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
    };
    const poseAtDeg = (deg) => {
      const th = (deg * Math.PI) / 180;
      const hx = shX + radXY * Math.cos(th);
      const hy = shY + radXY * Math.sin(th);
      const px = shX + 0.36 * Math.cos(th - 0.38);
      const py = shY + 0.36 * Math.sin(th - 0.38);
      return {
        bodyPitch: 78, spineFlex: 0, neckFlex: 4, gripMode: 'neutral_z_fly_rev', fingerCurl: 0.88,
        hipFlex: 76, hipAbd: 8, kneeFlex: 18, ankleFlex: 10,
        ikFeet: feet,
        ikHands: {
          L: { pos: [hx, hy, shZ], pole: [px, py, shZ - 0.16] },
          R: { pos: [-hx, hy, shZ], pole: [-px, py, shZ - 0.16] },
        },
      };
    };
    const p0 = poseAtDeg(-95);
    const p1 = poseAtDeg(-70);
    const p2 = poseAtDeg(-46);
    const p3 = poseAtDeg(-22);
    const p4 = poseAtDeg(2);
    return {
      defaultPreset: 'top',
      durationSec: tl.durationSec,
      groundMode: 'feet',
      equipment: { kind: 'none', handProp: 'dumbbells', closedTrail: false },
      trailBones: ['handL', 'handR'],
      trailPhaseRange: [0, tl.t1],
      primaryHighlightMuscles: ['shoulders', 'back'],
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'linear', pose: p0, phaseLabel: 'Braços estendidos abaixo do peito', cue: 'Halteres sob os ombros (plano Z reto), cotovelos travados em 15–20°.', activation: 0.25 },
        { t: tl.t1 * 0.25, ease: 'linear', pose: p1, phaseLabel: 'Abdução pendular lateral', cue: 'Abra em arco simétrico mantendo ΔZ=0 e cotovelos em 15–20°.', activation: 0.48 },
        { t: tl.t1 * 0.50, ease: 'linear', pose: p2, phaseLabel: 'Abdução pendular lateral', cue: 'Abra em linha reta perpendicular à coluna (ΔZ=0) sem dobrar os cotovelos.', activation: 0.70 },
        { t: tl.t1 * 0.75, ease: 'linear', pose: p3, phaseLabel: 'Abdução pendular lateral', cue: 'Mantenha os cabos paralelos à coluna e punhos neutros.', activation: 0.88 },
        { t: tl.t1, ease: 'smoother', pose: p4, phaseLabel: 'Abertura na linha dos ombros (1s)', cue: 'Segure 1s na altura dos ombros com halteres paralelos à coluna.', activation: 1.0 },
        { t: tl.t2, ease: 'linear', pose: p4, phaseLabel: 'Abertura na linha dos ombros (1s)', cue: 'Escápulas firmes antes da descida controlada.', activation: 0.94 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.25, ease: 'linear', pose: p3, phaseLabel: 'Descida controlada (3s)', cue: 'Retorne pelo arco circular pendular abaixo dos ombros sem colidir no rosto.', activation: 0.78 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.50, ease: 'linear', pose: p2, phaseLabel: 'Descida controlada (3s)', cue: 'Cotovelos fixos em 15–20° durante toda a descida.', activation: 0.58 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.75, ease: 'linear', pose: p1, phaseLabel: 'Descida controlada (3s)', cue: 'Mantenha o tronco inclinado a ~78° com coluna neutra.', activation: 0.40 },
        { t: tl.t3, ease: 'smoother', pose: p0, phaseLabel: 'Pausa abaixo do peito (1s)', cue: 'Cotovelos fixos em 15–20° prontos para a próxima repetição.', activation: 0.25 },
        { t: 1.0, pose: p0, phaseLabel: 'Braços estendidos abaixo do peito', cue: 'Tronco estável a ~78° e joelhos em 18°.', activation: 0.25 },
      ],
    };
  })(),

  shrug: makeRepSpec({
    defaultPreset: 'front',
    tempo: '2-0-1-2',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      shoulderElev: 0, scapularRhythmScale: 0, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 0, shoulderAbd: 15, elbowFlex: 4,
      hipFlex: 2, hipAbd: 8, kneeFlex: 4,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      shoulderElev: 0.06, scapularRhythmScale: 0, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 0, shoulderAbd: 16, elbowFlex: 4, spineFlex: 0,
      hipFlex: 2, hipAbd: 8, kneeFlex: 4,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Ombros relaxados',
    peakLabel: 'Elevação vertical pura (+6cm)',
    returnLabel: 'Descida total',
    startCue: 'Braços estendidos (0°); movimento estritamente vertical no eixo Y.',
    peakCue: 'Eleve as clavículas reto para cima por 2s sem girar os ombros em círculo.',
  }),

  // ---------------- BÍCEPS & ANTEBRAÇO ----------------
  biceps_curl: (() => {
    const tl = parseTempoString('3-0-1-1', false);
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
    const botDeg = 8;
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
        gripWidth: 0.48,
        gripMode: 'supinated',
        fingerCurl: 0.92,
        clearTorso: false,
        elbowPoleL: [0.23, 1.12, -0.25],
        elbowPoleR: [-0.23, 1.12, -0.25],
        segments: [
          { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'arc', pivot: arcPivot, radius: arcRadius, startDeg: botDeg, endDeg: topDeg, axisU: [0, -1, 0], axisV: [0, 0, 1] },
          { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: posPeak },
          { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'arc', pivot: arcPivot, radius: arcRadius, startDeg: topDeg, endDeg: botDeg, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        ],
      },
      keyframes: [
        { t: 0.0, ease: 'concentric', pose: basePose, phaseLabel: 'Extensão inicial (5°)', cue: 'Cotovelos fixos ao lado do tronco e punhos neutros.', activation: 0.24 },
        { t: tl.t1, ease: 'smoother', pose: basePose, phaseLabel: 'Contração supinada (135°)', cue: 'Flexione apenas o cotovelo segurando 1s no topo sem avançar os ombros.', activation: 1.0 },
        { t: tl.t2, ease: 'eccentric', pose: basePose, phaseLabel: 'Descida excêntrica (3s)', cue: 'Desça controlando o peso por 3s até quase estender sem travar.', activation: 0.72 },
        { t: 1.0, pose: basePose, phaseLabel: 'Extensão inicial (5°)', cue: 'Cotovelos travados junto às costelas.', activation: 0.24 },
      ],
    };
  })(),

  hammer_curl: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 2, shoulderAbd: 15, elbowFlex: 5,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 6, shoulderAbd: 15, elbowFlex: 130,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Pegada neutra (5°)',
    peakLabel: 'Rosca martelo (130°)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Antebraços neutros com polegares apontados para frente.',
    peakCue: 'Punhos rígidos e cotovelos imóveis ao lado do tronco.',
  }),

  preacher_curl: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'bench_preacher', handProp: 'dumbbells', closedTrail: false },
    trailBone: 'handR',
    startPose: {
      rootPos: [0, 0, -0.07], bodyPitch: 12, spineFlex: 0, scapularRhythmScale: 0, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: 50, shoulderAbd: 4, shoulderRot: 0, elbowFlex: 14,
      hipFlex: 104, hipAbd: 10, kneeFlex: 88, ankleFlex: 0,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    peakPose: {
      rootPos: [0, 0, -0.07], bodyPitch: 12, spineFlex: 0, scapularRhythmScale: 0, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: 50, shoulderAbd: 4, shoulderRot: 0, elbowFlex: 118,
      hipFlex: 104, hipAbd: 10, kneeFlex: 88, ankleFlex: 0,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    startLabel: 'Extensão segura (14° na almofada)',
    peakLabel: 'Pico no Scott (118°, 1s)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Axilas encaixadas no rebordo superior e tríceps/cotovelos fixos SOBRE a almofada.',
    peakCue: 'Suba supinado com antebraços paralelos até ~118° mantendo os cotovelos imóveis.',
  }),

  incline_curl: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_incline',
    equipment: { kind: 'bench_incline', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -45, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: -30, shoulderAbd: 14, elbowFlex: 5,
      hipFlex: 44, hipAbd: 16, kneeFlex: 82, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.18, 0.0, 0.42], pole: [0.20, 0.45, 0.72] },
        R: { pos: [-0.18, 0.0, 0.42], pole: [-0.20, 0.45, 0.72] },
      },
    },
    peakPose: {
      bodyPitch: -45, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: -28, shoulderAbd: 14, elbowFlex: 130,
      hipFlex: 44, hipAbd: 16, kneeFlex: 82, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.18, 0.0, 0.42], pole: [0.20, 0.45, 0.72] },
        R: { pos: [-0.18, 0.0, 0.42], pole: [-0.20, 0.45, 0.72] },
      },
    },
    startLabel: 'Extensão atrás do tronco',
    peakLabel: 'Flexão completa (130°)',
    returnLabel: 'Descida lenta (3s)',
    startCue: 'Ombros em -30° no banco 45°; cotovelos apontam para o chão o tempo todo.',
    peakCue: 'Flexione até 130° sem avançar os cotovelos à frente (+Z).',
  }),

  wrist_curl: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '2-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'bench_seated', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 24, spineFlex: 4, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: 38, shoulderAbd: 12, elbowFlex: 75, wristFlex: -35,
      hipFlex: 114, hipAbd: 12, kneeFlex: 84, ankleFlex: 0,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    peakPose: {
      bodyPitch: 24, spineFlex: 4, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: 38, shoulderAbd: 12, elbowFlex: 75, wristFlex: 65,
      hipFlex: 114, hipAbd: 12, kneeFlex: 84, ankleFlex: 0,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
      },
    },
    startLabel: 'Extensão do punho (-35°)',
    peakLabel: 'Flexão palmar (+65°)',
    returnLabel: 'Descida controlada (2s)',
    startCue: 'Antebraços fixos nas coxas com palmas para cima e punhos livres.',
    peakCue: 'Flexione apenas o punho (+65°) mantendo os antebraços colados ao apoio.',
  }),

  farmers_walk: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 1.8,
    tempoStr: 'continuous',
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'pelvis',
    frames: [
      { t: 0.0, pose: { gripMode: 'neutral', fingerCurl: 0.92, scapularRhythmScale: 0, shoulderElev: -0.015, scapulaRetract: 10, shoulderFlex: 0, shoulderAbd: 18, elbowFlex: 4, hipFlex: [20, -14], kneeFlex: [14, 24], ankleFlex: [6, -12], spineTwist: 2 }, phaseLabel: 'Passo direito', cue: 'Ombros deprimidos/retraídos, braços em 0° e coluna neutra sem inclinar.', activation: 0.75 },
      { t: 0.5, pose: { gripMode: 'neutral', fingerCurl: 0.92, scapularRhythmScale: 0, shoulderElev: -0.015, scapulaRetract: 10, shoulderFlex: 0, shoulderAbd: 18, elbowFlex: 4, hipFlex: [-14, 20], kneeFlex: [24, 14], ankleFlex: [-12, 6], spineTwist: -2 }, phaseLabel: 'Passo esquerdo', cue: 'Passos curtos e cadenciados sem oscilação lateral de quadril.', activation: 0.75 },
      { t: 1.0, pose: { gripMode: 'neutral', fingerCurl: 0.92, scapularRhythmScale: 0, shoulderElev: -0.015, scapulaRetract: 10, shoulderFlex: 0, shoulderAbd: 18, elbowFlex: 4, hipFlex: [20, -14], kneeFlex: [14, 24], ankleFlex: [6, -12], spineTwist: 2 }, phaseLabel: 'Passo direito', cue: 'Halteres estáveis ao lado do corpo sem bater nas coxas.', activation: 0.75 },
    ],
  }),

  // ---------------- TRÍCEPS ----------------
  triceps_pushdown: makeBarRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_high', towerZ: 0.76, handProp: 'cable_bar', closedTrail: false },
    startPose: {
      bodyPitch: 10, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 12, hipAbd: 8, kneeFlex: 14,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    gripWidth: 0.42,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.22, 1.11, -0.35],
    elbowPoleR: [-0.22, 1.11, -0.35],
    segmentsFn: (tl) => {
      const piv = [0, 1.11, 0.10];
      const rad = 0.336;
      const d0 = 108;
      const d1 = 8;
      const pAt = (deg) => [0, piv[1] - rad * Math.cos((deg * Math.PI) / 180), piv[2] + rad * Math.sin((deg * Math.PI) / 180)];
      return [
        { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'arc', pivot: piv, radius: rad, startDeg: d0, endDeg: d1, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: pAt(d1) },
        { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'arc', pivot: piv, radius: rad, startDeg: d1, endDeg: d0, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: pAt(d0) },
      ];
    },
    startLabel: 'Cotovelos a 110°',
    peakLabel: 'Extensão total (5°)',
    returnLabel: 'Subida controlada (3s)',
    startCue: 'Tronco +10° e cotovelos travados em Z junto às costelas.',
    peakCue: 'Estenda totalmente na barra reta segurando 1s embaixo.',
  }),

  skullcrusher: makeBarRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-0',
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
      const d0 = 16;
      const d1 = 112;
      const pAt = (deg) => [0, piv[1] + rad * Math.cos((deg * Math.PI) / 180), piv[2] - rad * Math.sin((deg * Math.PI) / 180)];
      return [
        { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'arc', pivot: piv, radius: rad, startDeg: d0, endDeg: d1, axisU: [0, 1, 0], axisV: [0, 0, -1] },
        { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: pAt(d1) },
        { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'arc', pivot: piv, radius: rad, startDeg: d1, endDeg: d0, axisU: [0, 1, 0], axisV: [0, 0, -1] },
        { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: pAt(d0) },
      ];
    },
    startLabel: 'Braços inclinados a 100°',
    peakLabel: 'Flexão profunda (115°)',
    returnLabel: 'Extensão de tríceps',
    startCue: 'Cotovelos fixos apontando para o teto sem abrir em X.',
    peakCue: 'Flexione até ~115° descendo a barra W próximo ao topo da cabeça.',
  }),

  overhead_triceps: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-0',
    cameraDist: 3.12,
    cameraTargetY: 1.04,
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbell_mid' },
    trailBone: 'handR',
    startPose: {
      spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 168, shoulderAbd: 12, elbowFlex: 6,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 166, shoulderAbd: 14, elbowFlex: 125,
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Extensão acima da cabeça (5°)',
    peakLabel: 'Flexão atrás da nuca (125°)',
    returnLabel: 'Extensão firme',
    startCue: 'Cotovelos fechados apontando para cima; evite hiperextensão lombar.',
    peakCue: 'Desça o haltere atrás da nuca até ~125° alongando o tríceps.',
  }),

  dips: makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-0',
    startsAtTop: true,
    groundMode: 'dip_bars',
    equipment: { kind: 'dip_bars', closedTrail: true },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, 0.34, 0.00], bodyPitch: 10, spineFlex: 0, scapularRhythmScale: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 8, hipAbd: 6, kneeFlex: 42, ankleFlex: -10,
    },
    peakPose: {
      rootPos: [0, 0.08, -0.04], bodyPitch: 14, spineFlex: 0, scapularRhythmScale: 0, gripMode: 'neutral', fingerCurl: 0.92,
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
    peakLabel: 'Descida controlada (95°)',
    returnLabel: 'Empurre firme',
    startCue: 'Escápulas deprimidas longe das orelhas; cotovelos apontam para trás.',
    peakCue: 'Desça -0,30m mantendo ombros encaixados sem encolher.',
  }),

  triceps_kickback: makeRepSpec({
    defaultPreset: 'side',
    tempo: '2-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    activeMuscleSide: 'R',
    equipment: { kind: 'none', handProp: 'dumbbell_R' },
    trailBone: 'handR',
    trailOffset: [-0.08, 0, 0],
    startPose: {
      bodyPitch: 76, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: [36, -24], shoulderAbd: [10, 10], elbowFlex: [20, 90],
      hipFlex: 70, hipAbd: 8, kneeFlex: 26, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    peakPose: {
      bodyPitch: 76, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: [36, -24], shoulderAbd: [10, 12], elbowFlex: [20, 6],
      hipFlex: 70, hipAbd: 8, kneeFlex: 26, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    startLabel: 'Cotovelo fixo em 90°',
    peakLabel: 'Extensão total (0°)',
    returnLabel: 'Retorno controlado (2s)',
    startCue: 'Braço travado em extensão (-15°) paralelo ao solo.',
    peakCue: 'Estenda somente o antebraço para trás sem balançar o braço.',
  }),

  // ---------------- PERNAS & GLÚTEOS ----------------
  squat: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell_back' },
    trailBone: 'barMid',
    trailOffset: [0.40, 0, 0],
    startPose: {
      bodyPitch: 4, spineFlex: 0, pinHandsToBackBar: true, backBarGripHalfW: 0.37, gripMode: 'bar_locked', fingerCurl: 0.94,
      hipFlex: 4, hipAbd: 12, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.19, 0.0, 0.04], pole: [0.24, 0.45, 0.55] },
        R: { pos: [-0.19, 0.0, 0.04], pole: [-0.24, 0.45, 0.55] },
      },
    },
    peakPose: {
      rootPos: [0, -0.45, -0.10],
      bodyPitch: 24, spineFlex: 0, pinHandsToBackBar: true, backBarGripHalfW: 0.37, gripMode: 'bar_locked', fingerCurl: 0.94,
      ikFeet: {
        L: { pos: [0.19, 0.0, 0.04], pole: [0.24, 0.45, 0.55] },
        R: { pos: [-0.19, 0.0, 0.04], pole: [-0.24, 0.45, 0.55] },
      },
    },
    startLabel: 'Em pé (base firme)',
    peakLabel: 'Agachamento completo (120°)',
    returnLabel: 'Subida empurrando o chão',
    startCue: 'Pés largura dos ombros (pontas +15°), barra sobre trapézio e coluna neutra.',
    peakCue: 'Desça até 115–120° nos joelhos na direção das pontas dos pés mantendo barra sobre o médio-pé.',
  }),

  leg_press: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'manual',
    equipment: { kind: 'leg_press', closedTrail: false },
    trailBone: 'footR',
    trailOffset: [-0.28, 0, 0],
    startPose: {
      rootPos: [0, -0.42, -0.22], bodyPitch: -54, spineFlex: 0, neckFlex: 18, gripMode: 'neutral', fingerCurl: 0.96,
      ikHands: {
        L: { pos: [0.28, 0.44, -0.12], pole: [0.34, 0.24, -0.26] },
        R: { pos: [-0.28, 0.44, -0.12], pole: [-0.34, 0.24, -0.26] },
      },
      ikFeet: {
        L: { pos: [0.16, 1.045, 0.425], pole: [0.18, 0.92, -0.10], flat: false, toeForward: [0, 0.707, -0.707] },
        R: { pos: [-0.16, 1.045, 0.425], pole: [-0.18, 0.92, -0.10], flat: false, toeForward: [0, 0.707, -0.707] },
      },
    },
    peakPose: {
      rootPos: [0, -0.42, -0.22], bodyPitch: -54, spineFlex: 0, neckFlex: 18, gripMode: 'neutral', fingerCurl: 0.96,
      ikHands: {
        L: { pos: [0.28, 0.44, -0.12], pole: [0.34, 0.24, -0.26] },
        R: { pos: [-0.28, 0.44, -0.12], pole: [-0.34, 0.24, -0.26] },
      },
      ikFeet: {
        L: { pos: [0.16, 0.74, 0.12], pole: [0.18, 0.94, -0.18], flat: false, toeForward: [0, 0.707, -0.707] },
        R: { pos: [-0.16, 0.74, 0.12], pole: [-0.18, 0.94, -0.18], flat: false, toeForward: [0, 0.707, -0.707] },
      },
    },
    startLabel: 'Extensão segura no topo (12°)',
    eccentricLabel: 'Descida controlada nos trilhos (3s)',
    peakLabel: 'Flexão profunda no Leg 45° (112°, 1s)',
    returnLabel: 'Empurre pelos calcanhares',
    startCue: 'Costas e cabeça apoiadas no encosto, mãos fechadas nas alças e joelhos em 12°.',
    peakCue: 'Trenó acoplado aos trilhos desliza ~43 cm a 45° até ~112° sem descolar a pelve.',
  }),

  leg_extension: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'leg_extension' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: -8, spineFlex: 0, footFlat: false, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: 90, hipAbd: 8, kneeFlex: 98, ankleFlex: 4,
      ikHands: {
        L: { pos: [0.28, 0.59, 0.04], pole: [0.32, 0.52, -0.24] },
        R: { pos: [-0.28, 0.59, 0.04], pole: [-0.32, 0.52, -0.24] },
      },
    },
    peakPose: {
      bodyPitch: -8, spineFlex: 0, footFlat: false, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: 90, hipAbd: 8, kneeFlex: 5, ankleFlex: 4,
      ikHands: {
        L: { pos: [0.28, 0.59, 0.04], pole: [0.32, 0.52, -0.24] },
        R: { pos: [-0.28, 0.59, 0.04], pole: [-0.32, 0.52, -0.24] },
      },
    },
    startLabel: 'Joelho em 98°',
    peakLabel: 'Extensão pura (5°)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Costas no encosto, mãos nas alças laterais e rolete na face anterior das canelas.',
    peakCue: 'Estenda sem levantar o quadril segurando 1s no topo com tornozelos neutros.',
  }),

  lunge: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.04, -0.02], bodyPitch: 2, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 2, shoulderAbd: 16, elbowFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.42], pole: [0.18, 0.45, 0.74] },
        R: { pos: [-0.16, 0.0, -0.42], pole: [-0.18, 0.42, -0.10], flat: false, toeForward: [0, -0.36, 0.93] },
      },
    },
    peakPose: {
      rootPos: [0, -0.32, -0.03], bodyPitch: 4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 4, shoulderAbd: 16, elbowFlex: 6,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.42], pole: [0.18, 0.42, 0.66] },
        R: { pos: [-0.16, 0.0, -0.42], pole: [-0.18, 0.14, -0.10], flat: false, toeForward: [0, -0.36, 0.93] },
      },
    },
    startLabel: 'Base anteroposterior',
    peakLabel: 'Afundo em 95°/95°',
    returnLabel: 'Subida vertical',
    startCue: 'Pés firmes e ancorados no chão durante todo o ciclo sem saltar.',
    peakCue: 'Desça verticalmente até o joelho traseiro quase tocar o chão.',
  }),

  bulgarian_squat: makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    activeMuscleSide: 'L',
    equipment: { kind: 'bench_flat', crosswise: true, benchOffsetZ: -0.62, handProp: 'dumbbells' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.04, 0.0], bodyPitch: 14, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 6, shoulderAbd: 16, elbowFlex: 8,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.28], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.45, -0.46], pole: [-0.18, 0.24, -0.18], flat: false, toeForward: [0, -0.28, 0.96] },
      },
    },
    peakPose: {
      rootPos: [0, -0.33, -0.07], bodyPitch: 18, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 10, shoulderAbd: 16, elbowFlex: 8,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.28], pole: [0.18, 0.42, 0.56] },
        R: { pos: [-0.16, 0.45, -0.46], pole: [-0.17, 0.12, -0.28], flat: false, toeForward: [0, -0.28, 0.96] },
      },
    },
    startLabel: 'Dorso do pé apoiado na borda do banco',
    peakLabel: 'Descida profunda unilateral (105°)',
    returnLabel: 'Empurre pelo pé dianteiro',
    startCue: 'Banco transversal atrás; apoie apenas o peito do pé na borda frontal e incline +16°.',
    peakCue: 'Desça para baixo/trás sem valgo na perna dianteira e sem bater halteres no banco.',
  }),

  rdl: makeBarRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell', closedTrail: true },
    startPose: {
      rootPos: [0, -0.015, 0.0], bodyPitch: 2, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikFeet: {
        L: { pos: [0.125, 0.0, 0.04], pole: [0.135, 0.45, 0.46] },
        R: { pos: [-0.125, 0.0, 0.04], pole: [-0.135, 0.45, 0.46] },
      },
    },
    peakPose: {
      rootPos: [0, -0.04, -0.14], bodyPitch: 74, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikFeet: {
        L: { pos: [0.125, 0.0, 0.04], pole: [0.135, 0.45, 0.40] },
        R: { pos: [-0.125, 0.0, 0.04], pole: [-0.135, 0.45, 0.40] },
      },
    },
    gripWidth: 0.52,
    gripMode: 'bar_locked',
    fingerCurl: 0.92,
    elbowPoleL: [0.24, 0.95, -0.35],
    elbowPoleR: [-0.24, 0.95, -0.35],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'quad', p0: [0, 0.80, 0.14], ctrl: [0, 0.68, 0.22], p1: [0, 0.44, 0.25] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.44, 0.25] },
      { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'quad', p0: [0, 0.44, 0.25], ctrl: [0, 0.68, 0.22], p1: [0, 0.80, 0.14] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.80, 0.14] },
    ],
    startLabel: 'Base estreita (joelhos a ~10°)',
    peakLabel: 'Tronco paralelo ao solo (~80°)',
    returnLabel: 'Extensão pelo posterior e glúteo',
    startCue: 'Pés próximos (X=±0,125m), joelhos semifixos e coluna neutra.',
    peakCue: 'Recue bem o quadril em -Z até o tronco ficar quase paralelo ao solo.',
  }),

  leg_curl_lying: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_flat',
    equipment: { kind: 'machine_lying_curl' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 86, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: -6, hipAbd: 8, kneeFlex: 10, ankleFlex: -15,
      ikHands: {
        L: { pos: [0.24, 0.36, 0.68], pole: [0.30, 0.54, 0.52] },
        R: { pos: [-0.24, 0.36, 0.68], pole: [-0.30, 0.54, 0.52] },
      },
    },
    peakPose: {
      bodyPitch: 86, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: -6, hipAbd: 8, kneeFlex: 124, ankleFlex: 10,
      ikHands: {
        L: { pos: [0.24, 0.36, 0.68], pole: [0.30, 0.54, 0.52] },
        R: { pos: [-0.24, 0.36, 0.68], pole: [-0.30, 0.54, 0.52] },
      },
    },
    startLabel: 'Extensão segura (10°)',
    peakLabel: 'Flexão máxima (125°)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Joelhos alinhados ao pivô; pelve pressionada contra a mesa.',
    peakCue: 'Flexione até 125° sem levantar a pelve da mesa.',
  }),

  leg_curl_seated: makeRepSpec({
    defaultPreset: 'side',
    tempo: '2-1-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'seated_leg_curl' },
    trailBone: 'footR',
    startPose: {
      rootPos: [0, 0, -0.05], bodyPitch: -10, spineFlex: 0, footFlat: false, gripMode: 'neutral', fingerCurl: 0.94,
      hipFlex: 88, hipAbd: 8, kneeFlex: 8, ankleFlex: 6,
      ikHands: {
        L: { pos: [0.22, 0.82, 0.23], pole: [0.30, 0.94, 0.00] },
        R: { pos: [-0.22, 0.82, 0.23], pole: [-0.30, 0.94, 0.00] },
      },
    },
    peakPose: {
      rootPos: [0, 0, -0.05], bodyPitch: -10, spineFlex: 0, footFlat: false, gripMode: 'neutral', fingerCurl: 0.94,
      hipFlex: 88, hipAbd: 8, kneeFlex: 118, ankleFlex: 8,
      ikHands: {
        L: { pos: [0.22, 0.82, 0.23], pole: [0.30, 0.94, 0.00] },
        R: { pos: [-0.22, 0.82, 0.23], pole: [-0.30, 0.94, 0.00] },
      },
    },
    startLabel: 'Pernas estendidas (8°)',
    peakLabel: 'Flexão máxima sob o banco (118°)',
    returnLabel: 'Retorno controlado (3s)',
    startCue: 'Rolo superior travado nas coxas, mãos nas alças frontais e pés neutros.',
    peakCue: 'Puxe os calcanhares para trás sob o assento até 118° mantendo coxas fixas.',
  }),

  hip_thrust: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-2',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'bench_flat', crosswise: true, benchOffsetZ: -0.44, handProp: 'barbell_hip' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.58, 0.02], bodyPitch: -32, spineFlex: 0, neckFlex: 14, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikHands: {
        L: { pos: [0.35, 0.45, 0.10], pole: [0.38, 0.34, -0.14] },
        R: { pos: [-0.35, 0.45, 0.10], pole: [-0.38, 0.34, -0.14] },
      },
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.44], pole: [0.18, 0.48, 0.62] },
        R: { pos: [-0.16, 0.0, 0.44], pole: [-0.18, 0.48, 0.62] },
      },
    },
    peakPose: {
      rootPos: [0, -0.38, 0.00], bodyPitch: -88, spineFlex: 0, neckFlex: 24, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikHands: {
        L: { pos: [0.35, 0.65, 0.08], pole: [0.38, 0.56, -0.18] },
        R: { pos: [-0.35, 0.65, 0.08], pole: [-0.38, 0.56, -0.18] },
      },
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.44], pole: [0.18, 0.50, 0.46] },
        R: { pos: [-0.16, 0.0, 0.44], pole: [-0.18, 0.50, 0.46] },
      },
    },
    startLabel: 'Quadril flexionado (55°)',
    peakLabel: 'Contração máxima no topo (2s)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Escápulas no banco, barra com protetor sobre o quadril e queixo retraído.',
    peakCue: 'Canelas a 90° no topo com retroversão pélvica suave e 2s de contração.',
  }),

  glute_kickback: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    activeMuscleSide: 'R',
    cameraPresetOverrides: { front: { theta: 0.38 } },
    equipment: { kind: 'cable_low', towerZ: 0.72, handProp: 'ankle_strap_R', cableTarget: 'footR' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 36, spineFlex: 0, footFlat: false, gripMode: 'neutral', fingerCurl: 0.88,
      hipFlex: [14, 24], hipAbd: [6, 3], kneeFlex: [12, 14], ankleFlex: [4, 4],
      ikFeet: {
        L: { pos: [0.14, 0.0, -0.06], pole: [0.16, 0.45, 0.35] },
      },
      ikHands: {
        L: { pos: [0.15, 1.08, 0.62], pole: [0.22, 0.94, 0.24] },
        R: { pos: [-0.15, 1.08, 0.62], pole: [-0.22, 0.94, 0.24] },
      },
    },
    peakPose: {
      bodyPitch: 36, spineFlex: 0, footFlat: false, gripMode: 'neutral', fingerCurl: 0.88,
      hipFlex: [14, -36], hipAbd: [6, 3], kneeFlex: [12, 14], ankleFlex: [4, -10],
      ikFeet: {
        L: { pos: [0.14, 0.0, -0.06], pole: [0.16, 0.45, 0.35] },
      },
      ikHands: {
        L: { pos: [0.15, 1.08, 0.62], pole: [0.22, 0.94, 0.24] },
        R: { pos: [-0.15, 1.08, 0.62], pole: [-0.22, 0.94, 0.24] },
      },
    },
    startLabel: 'Perna ativa suspensa à frente',
    peakLabel: 'Coice posterior estendido (~38°)',
    returnLabel: 'Retorno controlado (3s)',
    startCue: 'Tronco fixo a ~38° com mãos na torre e pé direito suspenso fora do chão.',
    peakCue: 'Estenda o quadril para trás e para cima com pausa de 1s sem arquear a lombar.',
  }),

  abductor_machine: makeRepSpec({
    defaultPreset: 'front',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'hip_abduction' },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: -4, spineFlex: 0, hipAbdWorldY: true, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: 90, hipAbd: 10, hipRot: 0, kneeFlex: 90,
      ikHands: {
        L: { pos: [0.28, 0.59, 0.02], pole: [0.32, 0.62, -0.24] },
        R: { pos: [-0.28, 0.59, 0.02], pole: [-0.32, 0.62, -0.24] },
      },
    },
    peakPose: {
      bodyPitch: -4, spineFlex: 0, hipAbdWorldY: true, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: 90, hipAbd: 48, hipRot: 0, kneeFlex: 90,
      ikHands: {
        L: { pos: [0.28, 0.59, 0.02], pole: [0.32, 0.62, -0.24] },
        R: { pos: [-0.28, 0.59, 0.02], pole: [-0.32, 0.62, -0.24] },
      },
    },
    startLabel: 'Joelhos e canelas paralelos (10°)',
    peakLabel: 'Abdução horizontal pura (48°)',
    returnLabel: 'Fechamento controlado (3s)',
    startCue: 'Coxas apoiadas nas almofadas laterais, canelas verticais e mãos nas alças.',
    peakCue: 'Abra coxas e joelhos juntos no plano horizontal (+Y) mantendo canelas verticais.',
  }),

  calf_standing: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-1',
    startsAtTop: false,
    groundMode: 'manual',
    equipment: { kind: 'calf_standing_machine' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, 0.125, -0.05], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88,
      hipFlex: 2, hipAbd: 6, kneeFlex: 4, ankleFlex: 20, footFlat: false,
      ikHands: {
        L: { pos: [0.22, 1.465, 0.17], pole: [0.30, 1.32, -0.14] },
        R: { pos: [-0.22, 1.465, 0.17], pole: [-0.30, 1.32, -0.14] },
      },
    },
    peakPose: {
      rootPos: [0, 0.215, -0.05], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88,
      hipFlex: 2, hipAbd: 6, kneeFlex: 4, ankleFlex: -35, footFlat: false,
      ikHands: {
        L: { pos: [0.22, 1.555, 0.17], pole: [0.30, 1.41, -0.14] },
        R: { pos: [-0.22, 1.555, 0.17], pole: [-0.30, 1.41, -0.14] },
      },
    },
    startLabel: 'Antepés na borda verde (-20° DF)',
    peakLabel: 'Flexão plantar máxima (+35° PF)',
    returnLabel: 'Descida lenta (3s)',
    startCue: 'De frente para a máquina, apoie os antepés na borda verde com calcanhares livres.',
    peakCue: 'Suba verticalmente em flexão plantar (+35°) sem dobrar os joelhos.',
  }),

  calf_seated: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'seated_calf_raise' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 0, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.9,
      hipFlex: 90, hipAbd: 8, kneeFlex: 90, ankleFlex: 20, footFlat: false,
      ikHands: {
        L: { pos: [0.22, 0.655, 0.27], pole: [0.28, 0.78, 0.04] },
        R: { pos: [-0.22, 0.655, 0.27], pole: [-0.28, 0.78, 0.04] },
      },
    },
    peakPose: {
      bodyPitch: 0, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.9,
      hipFlex: 100, hipAbd: 8, kneeFlex: 96, ankleFlex: -35, footFlat: false,
      ikHands: {
        L: { pos: [0.22, 0.72, 0.245], pole: [0.28, 0.82, 0.04] },
        R: { pos: [-0.22, 0.72, 0.245], pole: [-0.28, 0.82, 0.04] },
      },
    },
    startLabel: 'Antepés no degrau (-20° DF)',
    peakLabel: 'Flexão plantar máxima (+35° PF)',
    returnLabel: 'Retorno controlado (3s)',
    startCue: 'Antepés no bloco elevado com calcanhares livres; mãos nas pegas frontais.',
    peakCue: 'Eleve os joelhos e o apoio (~10 cm) sem mover a pelve ou o tronco.',
  }),

  // ---------------- ABDÔMEN & CORE ----------------
  crunch: makeRepSpec({
    defaultPreset: 'side',
    tempo: '2-0-1-1',
    startsAtTop: false,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'head',
    startPose: {
      rootPos: [0, -0.825, -0.04], bodyPitch: -90, spineFlex: 0, neckFlex: 4, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: 76, shoulderAbd: 64, shoulderRot: 28, elbowFlex: 110,
      ikFeet: {
        L: { pos: [0.15, 0.018, 0.48], pole: [0.16, 0.52, 0.25] },
        R: { pos: [-0.15, 0.018, 0.48], pole: [-0.16, 0.52, 0.25] },
      },
    },
    peakPose: {
      rootPos: [0, -0.805, -0.04], bodyPitch: -74, spineFlex: 35, neckFlex: 16, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: 76, shoulderAbd: 64, shoulderRot: 28, elbowFlex: 110,
      ikFeet: {
        L: { pos: [0.15, 0.018, 0.48], pole: [0.16, 0.52, 0.25] },
        R: { pos: [-0.15, 0.018, 0.48], pole: [-0.16, 0.52, 0.25] },
      },
    },
    startLabel: 'Lombar apoiada no colchonete',
    peakLabel: 'Flexão torácica (35°)',
    returnLabel: 'Descida controlada (2s)',
    startCue: 'Pés firmes, joelhos a 90° e lombar 100% encostada no colchonete.',
    peakCue: 'Eleve as escápulas flexionando a coluna em 35° sem desencostar a lombar.',
  }),

  leg_raise: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-0',
    startsAtTop: false,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: -90, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      shoulderFlex: 0, shoulderAbd: 16, elbowFlex: 6,
      hipFlex: 15, hipAbd: 4, kneeFlex: 15,
    },
    peakPose: {
      bodyPitch: -90, spineFlex: 14, gripMode: 'flat_floor', fingerCurl: 0.0,
      shoulderFlex: 0, shoulderAbd: 16, elbowFlex: 6,
      hipFlex: 95, hipAbd: 4, kneeFlex: 15,
    },
    startLabel: 'Pernas a Y=0,10m (15°)',
    peakLabel: 'Elevação + retroversão (95°)',
    returnLabel: 'Descida sem arquear (3s)',
    startCue: 'Lombar e mãos pressionadas no colchonete; joelhos em 15°.',
    peakCue: 'Eleve até 95° com leve retroversão pélvica (+15°).',
  }),

  cable_crunch: makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'floor',
    equipment: { kind: 'cable_high', towerZ: 0.78, handProp: 'cable_rope', cableTarget: 'split' },
    trailBone: 'head',
    startPose: {
      rootPos: [0, -0.37, -0.10], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 82, shoulderAbd: 56, shoulderRot: 22, elbowFlex: 108,
      ikKnees: {
        L: { pos: [0.14, 0.075, -0.10], anklePos: [0.14, 0.115, -0.52] },
        R: { pos: [-0.14, 0.075, -0.10], anklePos: [-0.14, 0.115, -0.52] },
      },
    },
    peakPose: {
      rootPos: [0, -0.39, -0.12], bodyPitch: 18, spineFlex: 52, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 70, shoulderAbd: 58, shoulderRot: 22, elbowFlex: 108,
      ikKnees: {
        L: { pos: [0.14, 0.075, -0.10], anklePos: [0.14, 0.115, -0.52] },
        R: { pos: [-0.14, 0.075, -0.10], anklePos: [-0.14, 0.115, -0.52] },
      },
    },
    startLabel: 'Ajoelhado (quadril fixo a 90°)',
    peakLabel: 'Flexão da coluna (55°)',
    returnLabel: 'Retorno resistindo (3s)',
    startCue: 'Quadril fixo em 90° sem sentar nos calcanhares; corda ao lado das orelhas.',
    peakCue: 'Flexione apenas a coluna (55°) levando cotovelos em direção às coxas.',
  }),

  hanging_leg_raise: makeBarRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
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
      rootPos: [0, 0.18, -0.04], bodyPitch: -6, spineFlex: 16, gripMode: 'bar_locked', fingerCurl: 0.94,
      hipFlex: 104, hipAbd: 4, kneeFlex: 14, ankleFlex: -14,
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
    peakLabel: 'Elevação + retroversão (105°)',
    returnLabel: 'Descida sem balanço (3s)',
    startCue: 'Braços estendidos na barra e tronco imóvel sem balanço pendular.',
    peakCue: 'Suba as pernas a 105° com retroversão pélvica no topo.',
  }),

  ab_wheel: makeBarRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-2-0',
    startsAtTop: true,
    groundMode: 'floor',
    equipment: { kind: 'mat', handProp: 'ab_wheel', closedTrail: false },
    startPose: {
      rootPos: [0, -0.36, -0.24], bodyPitch: 52, spineFlex: 4, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikKnees: {
        L: { pos: [0.13, 0.068, -0.34], anklePos: [0.13, 0.115, -0.76] },
        R: { pos: [-0.13, 0.068, -0.34], anklePos: [-0.13, 0.115, -0.76] },
      },
    },
    peakPose: {
      rootPos: [0, -0.46, -0.02], bodyPitch: 76, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikKnees: {
        L: { pos: [0.13, 0.068, -0.34], anklePos: [0.13, 0.115, -0.76] },
        R: { pos: [-0.13, 0.068, -0.34], anklePos: [-0.13, 0.115, -0.76] },
      },
    },
    gripWidth: 0.26,
    gripMode: 'bar_locked',
    fingerCurl: 0.92,
    elbowPoleL: [0.20, 0.62, 0.28],
    elbowPoleR: [-0.20, 0.62, 0.28],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'linear', p0: [0, 0.11, 0.36], p1: [0, 0.11, 0.78] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.11, 0.78] },
      { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'linear', p0: [0, 0.11, 0.78], p1: [0, 0.11, 0.36] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.11, 0.36] },
    ],
    startLabel: 'Ajoelhado na rodinha',
    peakLabel: 'Extensão máxima (1s)',
    returnLabel: 'Puxada firme (2s)',
    startCue: 'Joelhos no colchonete, braços estendidos e retroversão pélvica.',
    peakCue: 'Role à frente sem hiperextensão lombar no ponto mais distante.',
  }),

  plank: makeStaticBreathSpec({
    defaultPreset: 'side',
    durationSec: 4.0,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 80, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.2,
      shoulderFlex: 86, shoulderAbd: 10, elbowFlex: 90,
      hipFlex: 4, hipAbd: 6, kneeFlex: 4, ankleFlex: 45,
    },
    breathPose: {
      bodyPitch: 77.5, spineFlex: 5, gripMode: 'neutral', fingerCurl: 0.2,
      shoulderFlex: 89, shoulderAbd: 10, elbowFlex: 93,
      hipFlex: 7, hipAbd: 6, kneeFlex: 4, ankleFlex: 45,
    },
    holdLabel: 'Prancha isométrica (4s respiração)',
    cue: 'Antebraços a 90° e pontas dos pés fixos; micro-respiração torácica sem queda lombar.',
  }),

  side_plank: makeStaticBreathSpec({
    defaultPreset: 'front',
    durationSec: 4.0,
    groundMode: 'floor',
    activeMuscleSide: 'R',
    equipment: { kind: 'mat' },
    basePose: {
      bodyRoll: 79, spineTilt: 0, gripMode: 'neutral', fingerCurl: 0.2,
      shoulderFlex: [0, 8], shoulderAbd: [10, 82], elbowFlex: [10, 90],
      hipFlex: 2, hipAbd: 2, kneeFlex: 4,
    },
    breathPose: {
      bodyRoll: 77, spineTilt: -1.5, gripMode: 'neutral', fingerCurl: 0.2,
      shoulderFlex: [0, 8], shoulderAbd: [14, 82], elbowFlex: [10, 90],
      hipFlex: 2, hipAbd: 2, kneeFlex: 4,
    },
    holdLabel: 'Prancha lateral (4s respiração)',
    cue: 'Antebraço de apoio a 90° e borda do pé firmes no colchonete; corpo em linha reta.',
  }),

  pallof_press: makeBarRepSpec({
    defaultPreset: 'iso',
    cameraPresetOverrides: { iso: { phi: 1.44 }, side: { phi: 1.44 } },
    tempo: '2-2-2-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_mid', towerX: -0.84, towerZ: 0.54, anchorY: 1.20, handProp: 'cable_d_handle', closedTrail: false },
    startPose: {
      rootPos: [0, -0.025, 0.0], bodyPitch: 4, spineTwist: 0, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: 10, hipAbd: 10, kneeFlex: 15,
      ikFeet: {
        L: { pos: [0.22, 0.0, 0.02], pole: [0.23, 0.45, 0.48] },
        R: { pos: [-0.22, 0.0, 0.02], pole: [-0.23, 0.45, 0.48] },
      },
    },
    gripWidth: 0.08,
    axis: 'x',
    gripMode: 'neutral',
    fingerCurl: 0.90,
    elbowPoleL: [0.32, 1.19, -0.10],
    elbowPoleR: [-0.32, 1.19, -0.10],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 1.20, 0.30], p1: [0, 1.20, 0.68] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 1.20, 0.68] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 1.20, 0.68], p1: [0, 1.20, 0.30] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.20, 0.30] },
    ],
    startLabel: 'Pega D no centro do esterno (ΔY=0)',
    peakLabel: 'Extensão horizontal pura (2s isometria)',
    returnLabel: 'Retorno controlado (2s)',
    startCue: 'Base atlética (X=±0,22m, joelhos 15°) e coluna imóvel sem rotação.',
    peakCue: 'Empurre reto à frente no mesmo plano do esterno (ΔY=0) resistindo à tração lateral.',
  }),

  // ---------------- CARDIO (6) ----------------
  treadmill: makeCycleSpec({
    defaultPreset: 'side',
    cameraDist: 2.95,
    durationSec: 1.4,
    tempoStr: 'cycle-0.7s/step',
    groundMode: 'treadmill',
    equipment: { kind: 'treadmill' },
    trailBone: 'footR',
    frames: [
      { t: 0.0, pose: { rootPos: [0, 0.01, 0], bodyPitch: 5, spineFlex: 0, thoracicTwist: -8, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [-32, 46], elbowFlex: 90, hipFlex: [42, -20], kneeFlex: [18, 46], ankleFlex: [10, -18] }, phaseLabel: 'Passada esquerda', cue: 'Tronco +5°, ombros soltos e braços em contrafase a 90°.', activation: 0.72 },
      { t: 0.25, pose: { rootPos: [0, 0.05, 0], bodyPitch: 5, spineFlex: 0, thoracicTwist: 0, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [6, 6], elbowFlex: 90, hipFlex: [10, 12], kneeFlex: [52, 16], ankleFlex: [6, 4] }, phaseLabel: 'Fase de voo / transição', cue: 'Breve fase aérea com aterrissagem suave abaixo do centro de gravidade.', activation: 0.88 },
      { t: 0.50, pose: { rootPos: [0, 0.01, 0], bodyPitch: 5, spineFlex: 0, thoracicTwist: 8, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [46, -32], elbowFlex: 90, hipFlex: [-20, 42], kneeFlex: [46, 18], ankleFlex: [-18, 10] }, phaseLabel: 'Passada direita', cue: 'Mantenha cadência uniforme (0,7s/passo) e olhar no horizonte.', activation: 0.72 },
      { t: 0.75, pose: { rootPos: [0, 0.05, 0], bodyPitch: 5, spineFlex: 0, thoracicTwist: 0, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [6, 6], elbowFlex: 90, hipFlex: [12, 10], kneeFlex: [16, 52], ankleFlex: [4, 6] }, phaseLabel: 'Impulsão', cue: 'Solte o ar ritmado evitando passadas excessivamente longas.', activation: 0.88 },
      { t: 1.0, pose: { rootPos: [0, 0.01, 0], bodyPitch: 5, spineFlex: 0, thoracicTwist: -8, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [-32, 46], elbowFlex: 90, hipFlex: [42, -20], kneeFlex: [18, 46], ankleFlex: [10, -18] }, phaseLabel: 'Passada esquerda', cue: 'Tronco +5° e braços a 90° em contrafase.', activation: 0.72 },
    ],
  }),

  stationary_bike: makeCycleSpec({
    defaultPreset: 'side',
    durationSec: 0.9,
    tempoStr: 'cycle-67rpm',
    groundMode: 'manual',
    equipment: { kind: 'bike' },
    trailBone: 'footR',
    frames: [
      {
        t: 0.0,
        pose: {
          rootPos: [0, 0.12, -0.26], bodyPitch: 25, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [88, 36], kneeFlex: [94, 22], ankleFlex: [10, -8],
          ikHands: {
            L: { pos: [0.22, 1.04, 0.34], pole: [0.24, 1.04, 0.02] },
            R: { pos: [-0.22, 1.04, 0.34], pole: [-0.24, 1.04, 0.02] },
          },
        },
        phaseLabel: 'Empurro pedal direito',
        cue: 'Selim na altura do quadril; joelho mantém mínimo de ~15°–22° na base.',
        activation: 0.82,
      },
      {
        t: 0.25,
        pose: {
          rootPos: [0, 0.12, -0.26], bodyPitch: 25, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [62, 62], kneeFlex: [60, 56], ankleFlex: [2, 2],
          ikHands: {
            L: { pos: [0.22, 1.04, 0.34], pole: [0.24, 1.04, 0.02] },
            R: { pos: [-0.22, 1.04, 0.34], pole: [-0.24, 1.04, 0.02] },
          },
        },
        phaseLabel: 'Passagem circular',
        cue: 'Pedalada redonda e contínua sem travar o joelho.',
        activation: 0.78,
      },
      {
        t: 0.5,
        pose: {
          rootPos: [0, 0.12, -0.26], bodyPitch: 25, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [36, 88], kneeFlex: [22, 94], ankleFlex: [-8, 10],
          ikHands: {
            L: { pos: [0.22, 1.04, 0.34], pole: [0.24, 1.04, 0.02] },
            R: { pos: [-0.22, 1.04, 0.34], pole: [-0.24, 1.04, 0.02] },
          },
        },
        phaseLabel: 'Empurro pedal esquerdo',
        cue: 'Ombros relaxados no guidão e cadência entre 60–80 RPM.',
        activation: 0.82,
      },
      {
        t: 0.75,
        pose: {
          rootPos: [0, 0.12, -0.26], bodyPitch: 25, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [62, 62], kneeFlex: [56, 60], ankleFlex: [2, 2],
          ikHands: {
            L: { pos: [0.22, 1.04, 0.34], pole: [0.24, 1.04, 0.02] },
            R: { pos: [-0.22, 1.04, 0.34], pole: [-0.24, 1.04, 0.02] },
          },
        },
        phaseLabel: 'Passagem circular',
        cue: 'Mantenha ritmo constante e tronco firme.',
        activation: 0.78,
      },
      {
        t: 1.0,
        pose: {
          rootPos: [0, 0.12, -0.26], bodyPitch: 25, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [88, 36], kneeFlex: [94, 22], ankleFlex: [10, -8],
          ikHands: {
            L: { pos: [0.22, 1.04, 0.34], pole: [0.24, 1.04, 0.02] },
            R: { pos: [-0.22, 1.04, 0.34], pole: [-0.24, 1.04, 0.02] },
          },
        },
        phaseLabel: 'Empurro pedal direito',
        cue: 'Selim ajustado na altura do quadril.',
        activation: 0.82,
      },
    ],
  }),

  elliptical: makeCycleSpec({
    defaultPreset: 'iso',
    cameraDist: 3.15,
    cameraTargetY: 1.00,
    durationSec: 1.2,
    tempoStr: 'cycle-1.2s',
    groundMode: 'manual',
    equipment: { kind: 'elliptical' },
    trailBone: 'footR',
    frames: [
      { t: 0.0, pose: { rootPos: [0, 0.16, -0.05], bodyPitch: 5, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.94, shoulderFlex: [22, 58], shoulderAbd: 16, elbowFlex: [68, 26], hipFlex: [42, -16], kneeFlex: [36, 18], ankleFlex: [4, -14] }, phaseLabel: 'Ciclo elíptico', cue: 'Pés nos pedais; empurre e puxe as hastes em contrafase com tronco ereto (+5°).', activation: 0.78 },
      { t: 0.5, pose: { rootPos: [0, 0.16, -0.05], bodyPitch: 5, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.94, shoulderFlex: [58, 22], shoulderAbd: 16, elbowFlex: [26, 68], hipFlex: [-16, 42], kneeFlex: [18, 36], ankleFlex: [-14, 4] }, phaseLabel: 'Ciclo alternado', cue: 'Leve elevação do calcanhar na fase traseira da elipse; core estável.', activation: 0.78 },
      { t: 1.0, pose: { rootPos: [0, 0.16, -0.05], bodyPitch: 5, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.94, shoulderFlex: [22, 58], shoulderAbd: 16, elbowFlex: [68, 26], hipFlex: [42, -16], kneeFlex: [36, 18], ankleFlex: [4, -14] }, phaseLabel: 'Ciclo elíptico', cue: 'Movimento fluido sem impacto articular.', activation: 0.78 },
    ],
  }),

  stair_climber: makeCycleSpec({
    defaultPreset: 'iso',
    cameraDist: 3.32,
    cameraTargetY: 1.08,
    durationSec: 1.35,
    tempoStr: 'cycle-1.35s',
    groundMode: 'manual',
    equipment: { kind: 'stair_climber' },
    trailBone: 'footR',
    frames: [
      { t: 0.0, pose: { rootPos: [0, 0.40, -0.06], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88, hipFlex: [76, 8], kneeFlex: [92, 12], ankleFlex: [10, -4], ikHands: { L: { pos: [0.33, 1.30, 0.30], pole: [0.38, 1.12, 0.04] }, R: { pos: [-0.33, 1.30, 0.30], pole: [-0.38, 1.12, 0.04] } } }, phaseLabel: 'Subida degrau esquerdo', cue: 'Pise inteiro no degrau; mãos nos corrimãos.', activation: 0.88 },
      { t: 0.25, pose: { rootPos: [0, 0.48, -0.06], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88, hipFlex: [42, 42], kneeFlex: [50, 50], ankleFlex: [4, 4], ikHands: { L: { pos: [0.33, 1.30, 0.30], pole: [0.38, 1.12, 0.04] }, R: { pos: [-0.33, 1.30, 0.30], pole: [-0.38, 1.12, 0.04] } } }, phaseLabel: 'Transição ativa', cue: 'Empurre pelo calcanhar mantendo coluna neutra.', activation: 0.82 },
      { t: 0.5, pose: { rootPos: [0, 0.40, -0.06], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88, hipFlex: [8, 76], kneeFlex: [12, 92], ankleFlex: [-4, 10], ikHands: { L: { pos: [0.33, 1.30, 0.30], pole: [0.38, 1.12, 0.04] }, R: { pos: [-0.33, 1.30, 0.30], pole: [-0.38, 1.12, 0.04] } } }, phaseLabel: 'Subida degrau direito', cue: 'Coluna neutra sem curvar sobre o painel.', activation: 0.88 },
      { t: 0.75, pose: { rootPos: [0, 0.48, -0.06], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88, hipFlex: [42, 42], kneeFlex: [50, 50], ankleFlex: [4, 4], ikHands: { L: { pos: [0.33, 1.30, 0.30], pole: [0.38, 1.12, 0.04] }, R: { pos: [-0.33, 1.30, 0.30], pole: [-0.38, 1.12, 0.04] } } }, phaseLabel: 'Troca rítmica', cue: 'Cadência firme e passos completos.', activation: 0.82 },
      { t: 1.0, pose: { rootPos: [0, 0.40, -0.06], bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.88, hipFlex: [76, 8], kneeFlex: [92, 12], ankleFlex: [10, -4], ikHands: { L: { pos: [0.33, 1.30, 0.30], pole: [0.38, 1.12, 0.04] }, R: { pos: [-0.33, 1.30, 0.30], pole: [-0.38, 1.12, 0.04] } } }, phaseLabel: 'Subida degrau esquerdo', cue: 'Cadência firme e respiração contínua.', activation: 0.88 },
    ],
  }),

  rowing_erg: {
    defaultPreset: 'side',
    durationSec: 2.3,
    groundMode: 'manual',
    equipment: { kind: 'rower', handProp: 'cable_vbar', closedTrail: false },
    trailBone: 'barMid',
    trailOffset: [0, 0.22, 0],
    tempo: { durationSec: 2.3, isCycle: true, tempoStr: 'cycle-26spm' },
    barTrajectory: {
      gripWidth: 0.26,
      gripMode: 'bar_locked',
      fingerCurl: 0.92,
      elbowPoleL: [0.28, 0.62, -0.38],
      elbowPoleR: [-0.28, 0.62, -0.38],
      segments: [
        { t0: 0.0, t1: 0.22, ease: 'smoother', type: 'linear', p0: [0, 0.50, 0.52], p1: [0, 0.56, 0.22] },
        { t0: 0.22, t1: 0.46, ease: 'smoother', type: 'linear', p0: [0, 0.56, 0.22], p1: [0, 0.64, -0.14] },
        { t0: 0.46, t1: 0.64, ease: 'smoother', type: 'linear', p0: [0, 0.64, -0.14], p1: [0, 0.56, 0.22] },
        { t0: 0.64, t1: 1.0, ease: 'smoother', type: 'linear', p0: [0, 0.56, 0.22], p1: [0, 0.50, 0.52] },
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
        phaseLabel: '1. Catch (ataque)',
        cue: 'Canelas verticais, pés presos na plataforma e tronco neutro ~12° à frente.',
        activation: 0.45,
      },
      {
        t: 0.22,
        ease: 'smoother',
        pose: {
          rootPos: [0, -0.57, -0.22], bodyPitch: 6, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
          ikFeet: {
            L: { pos: [0.11, 0.24, 0.50], pole: [0.18, 0.50, 0.28], flat: false, toeForward: [0, 0.65, 0.76] },
            R: { pos: [-0.11, 0.24, 0.50], pole: [-0.18, 0.50, 0.28], flat: false, toeForward: [0, 0.65, 0.76] },
          },
        },
        phaseLabel: '2. Drive (pernas empurram)',
        cue: 'Empurre forte pelas pernas antes de inclinar o tronco e puxar os braços.',
        activation: 0.85,
      },
      {
        t: 0.46,
        ease: 'smoother',
        pose: {
          rootPos: [0, -0.58, -0.32], bodyPitch: -15, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
          ikFeet: {
            L: { pos: [0.11, 0.24, 0.50], pole: [0.16, 0.50, 0.26], flat: false, toeForward: [0, 0.65, 0.76] },
            R: { pos: [-0.11, 0.24, 0.50], pole: [-0.16, 0.50, 0.26], flat: false, toeForward: [0, 0.65, 0.76] },
          },
        },
        phaseLabel: '3. Finish (puxada ao esterno)',
        cue: 'Tronco em -15° e puxador trazido até a linha do esterno (24–28 SPM).',
        activation: 1.0,
      },
      {
        t: 0.64,
        ease: 'smoother',
        pose: {
          rootPos: [0, -0.58, -0.30], bodyPitch: 8, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.92,
          ikFeet: {
            L: { pos: [0.11, 0.24, 0.50], pole: [0.16, 0.50, 0.26], flat: false, toeForward: [0, 0.65, 0.76] },
            R: { pos: [-0.11, 0.24, 0.50], pole: [-0.16, 0.50, 0.26], flat: false, toeForward: [0, 0.65, 0.76] },
          },
        },
        phaseLabel: '4. Recovery (braços e tronco)',
        cue: 'Retorno na ordem inversa: estenda primeiro os braços e incline o tronco.',
        activation: 0.40,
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
        phaseLabel: '1. Catch (ataque)',
        cue: 'Flexione os joelhos suavemente deslizando o carrinho de volta.',
        activation: 0.35,
      },
    ],
  },

  jump_rope: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 0.5,
    tempoStr: 'cycle-0.5s/jump',
    groundMode: 'manual',
    equipment: { kind: 'none', handProp: 'jump_rope' },
    trailBone: 'footR',
    frames: [
      { t: 0.0, pose: { rootPos: [0, 0.00, 0], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.94, shoulderFlex: 8, shoulderAbd: 22, elbowFlex: 82, wristFlex: 20, hipFlex: 10, hipAbd: 5, kneeFlex: 18, ankleFlex: 6 }, phaseLabel: 'Aterrissagem elástica', cue: 'Saltos baixos (+10 cm) na ponta dos pés e joelhos macios (~15°).', activation: 0.75 },
      { t: 0.25, pose: { rootPos: [0, 0.08, 0], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.94, shoulderFlex: 10, shoulderAbd: 22, elbowFlex: 82, wristFlex: -10, hipFlex: 5, hipAbd: 5, kneeFlex: 6, ankleFlex: -20 }, phaseLabel: 'Impulsão da corda', cue: 'Salto elástico enquanto a corda passa sob os pés.', activation: 0.88 },
      { t: 0.5, pose: { rootPos: [0, 0.11, 0], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.94, shoulderFlex: 12, shoulderAbd: 22, elbowFlex: 82, wristFlex: -26, hipFlex: 4, hipAbd: 5, kneeFlex: 4, ankleFlex: -28 }, phaseLabel: 'Salto sincronizado (ápice)', cue: 'Rotação rápida nos punhos com cotovelos junto ao tronco.', activation: 0.92 },
      { t: 0.75, pose: { rootPos: [0, 0.04, 0], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.94, shoulderFlex: 9, shoulderAbd: 22, elbowFlex: 82, wristFlex: 4, hipFlex: 8, hipAbd: 5, kneeFlex: 14, ankleFlex: -6 }, phaseLabel: 'Recepção elástica', cue: 'Amorteça nos antepés mantendo cadência contínua.', activation: 0.80 },
      { t: 1.0, pose: { rootPos: [0, 0.00, 0], spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.94, shoulderFlex: 8, shoulderAbd: 22, elbowFlex: 82, wristFlex: 20, hipFlex: 10, hipAbd: 5, kneeFlex: 18, ankleFlex: 6 }, phaseLabel: 'Aterrissagem elástica', cue: 'Ritmo leve e contínuo (0,5s/salto).', activation: 0.75 },
    ],
  }),

  // ---------------- ALONGAMENTO & MOBILIDADE (18) ----------------
  cat_cow: makeStretchSpec({
    defaultPreset: 'side',
    cameraDist: 1.85,
    cameraTargetY: 0.42,
    tempo: '3-1-3-1',
    startsAtTop: false,
    groundMode: 'floor',
    equipment: { kind: 'mat', closedTrail: false },
    trailBone: 'dorsalSpine',
    trailOffset: [0, 0.0, 0],
    basePose: {
      floorRef: 'quadruped', quadrupedStraightArms: true, scapularRhythmScale: 0.45,
      rootPos: [0, 0.0, -0.26], bodyPitch: 102, spineFlex: -32, dorsalArch: -0.055, neckFlex: -22,
      gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.13, 0.068, -0.28], anklePos: [0.13, 0.065, -0.72], toeBack: false },
        R: { pos: [-0.13, 0.068, -0.28], anklePos: [-0.13, 0.065, -0.72], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.22, 0.035, 0.24], pole: [0.24, 0.30, 0.06], targetIsWrist: true },
        R: { pos: [-0.22, 0.035, 0.24], pole: [-0.24, 0.30, 0.06], targetIsWrist: true },
      },
    },
    deepPose: {
      floorRef: 'quadruped', quadrupedStraightArms: true, scapularRhythmScale: 0.45,
      rootPos: [0, 0.0, -0.26], bodyPitch: 54, spineFlex: 46, dorsalArch: 0.080, scapulaProtract: 12, neckFlex: 22,
      gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.13, 0.068, -0.28], anklePos: [0.13, 0.065, -0.72], toeBack: false },
        R: { pos: [-0.13, 0.068, -0.28], anklePos: [-0.13, 0.065, -0.72], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.22, 0.035, 0.24], pole: [0.24, 0.30, 0.06], targetIsWrist: true },
        R: { pos: [-0.22, 0.035, 0.24], pole: [-0.24, 0.30, 0.06], targetIsWrist: true },
      },
    },
    startLabel: 'Vaca (extensão côncava em U)',
    holdLabel: 'Gato (arco dorsal em C + protraído)',
    returnLabel: 'Transição para Vaca (3s)',
    cue: 'Braços retos travados (3–6°), pelve retrovertida e arco dorsal completo sem dobrar os cotovelos.',
  }),

  thoracic_rotation: (() => {
    const tl = parseTempoString('3-2-3-0', false);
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
    const poseThread = { ...sharedPins, bodyPitch: 88, thoracicTwist: 24, neckYaw: 20, shoulderFlex: [0, 54], shoulderAbd: [0, -14], shoulderRot: [0, -48], elbowFlex: [0, 56] };
    const poseMid    = { ...sharedPins, bodyPitch: 80, thoracicTwist: -18, neckYaw: -10, shoulderFlex: [0, 34], shoulderAbd: [0, 52], shoulderRot: [0, -8], elbowFlex: [0, 22] };
    const poseOpen   = { ...sharedPins, bodyPitch: 70, thoracicTwist: -68, neckYaw: -34, shoulderFlex: [0, -4], shoulderAbd: [0, 126], shoulderRot: [0, 12], elbowFlex: [0, 10] };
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
        { t: 0.0, ease: 'smoother', pose: poseThread, phaseLabel: 'Passagem por baixo (Thread)', cue: 'Mão de apoio e joelhos fixos no colchonete; pelve imóvel.', activation: 0.45 },
        { t: midCon, ease: 'smoother', pose: poseMid, phaseLabel: 'Varredura lateral controlada', cue: 'Gire apenas a torácica varrendo o braço sem desabar o ombro de apoio.', activation: 0.72 },
        { t: tl.t1, ease: 'smoother', pose: poseOpen, phaseLabel: 'Abertura torácica máxima (70°)', cue: 'Abra o braço para o teto acompanhando a mão com o olhar.', activation: 1.0 },
        { t: tl.t2, ease: 'smoother', pose: poseOpen, phaseLabel: 'Pausa respiratória aberta (2s)', cue: 'Inspire expandindo o peitoral mantendo a pelve nivelada.', activation: 0.95 },
        { t: midEcc, ease: 'smoother', pose: poseMid, phaseLabel: 'Retorno controlado', cue: 'Retorne a rotação torácica pela trajetória lateral suave.', activation: 0.65 },
        { t: 1.0, pose: poseThread, phaseLabel: 'Encaixe inferior', cue: 'Passe o braço por baixo sem mover os quadris.', activation: 0.45 },
      ],
    };
  })(),

  shoulder_dislocate: makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-3-0',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'stick', closedTrail: false },
    trailOffset: [0.56, 0, 0],
    startPose: {
      bodyPitch: 0, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
        R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
      },
    },
    gripWidth: 1.04,
    gripMode: 'bar_locked',
    fingerCurl: 0.90,
    elbowPoleL: [0.84, 1.25, -0.06],
    elbowPoleR: [-0.84, 1.25, -0.06],
    segmentsFn: (tl) => {
      const piv = [0, 1.37, 0.02];
      const rad = 0.405;
      const d0 = 15;
      const d1 = 272;
      return [
        { t0: 0.0, t1: tl.t1, ease: 'smoother', type: 'arc', pivot: piv, radius: rad, startDeg: d0, endDeg: d1, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        { t0: tl.t1, t1: 1.0, ease: 'smoother', type: 'arc', pivot: piv, radius: rad, startDeg: d1, endDeg: d0, axisU: [0, -1, 0], axisV: [0, 0, 1] },
      ];
    },
    startLabel: 'Bastão à frente das coxas (pegada aberta)',
    peakLabel: 'Passagem ampla até a lombar/glúteos',
    returnLabel: 'Retorno com cotovelos estendidos',
    startCue: 'Pegada bem aberta no bastão mantendo cotovelos estendidos e coluna neutra.',
    peakCue: 'Passe o bastão em arco amplo sobre a cabeça sem arquear a lombar.',
  }),

  chest_wall_stretch: makeStretchSpec({
    defaultPreset: 'top',
    tempo: '2-2-2-0',
    groundMode: 'feet',
    activeMuscleSide: 'R',
    highlightMuscles: ['chest', 'shoulders'],
    equipment: { kind: 'wall', wallSide: 'right' },
    basePose: {
      rootPos: [0, -0.03, 0.0], bodyYaw: -6, thoracicTwist: 4, spineFlex: 0, gripMode: { L: 'natural', R: 'flat_wall_right' }, fingerCurl: 0.0,
      shoulderFlex: [4, -4], shoulderAbd: [14, 90], elbowFlex: [8, 90],
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.20], pole: [0.18, 0.45, 0.60] },
        R: { pos: [-0.14, 0.0, -0.14], pole: [-0.16, 0.45, 0.22] },
      },
      ikHands: {
        R: { pos: [-0.41, 1.48, 0.16], pole: [-0.415, 1.26, 0.16], targetIsWrist: true },
      },
    },
    deepPose: {
      rootPos: [0, -0.03, 0.0], bodyYaw: -52, thoracicTwist: 54, spineFlex: 0, gripMode: { L: 'natural', R: 'flat_wall_right' }, fingerCurl: 0.0,
      shoulderFlex: [22, -24], shoulderAbd: [18, 90], elbowFlex: [20, 90],
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.20], pole: [0.18, 0.45, 0.60] },
        R: { pos: [-0.14, 0.0, -0.14], pole: [-0.16, 0.45, 0.22] },
      },
      ikHands: {
        R: { pos: [-0.41, 1.48, 0.16], pole: [-0.415, 1.26, 0.16], targetIsWrist: true },
      },
    },
    holdLabel: 'Alongamento de peitoral na parede (+42° rotação)',
    cue: 'Gire o tronco e o ombro direito amplamente para longe da parede mantendo o ombro baixo.',
  }),

  lat_bench_stretch: (() => {
    const tl = parseTempoString('3-3-3-0', true);
    const kZ = -0.34;
    const knees = {
      L: { pos: [0.14, 0.068, kZ], anklePos: [0.14, 0.115, kZ - 0.42] },
      R: { pos: [-0.14, 0.068, kZ], anklePos: [-0.14, 0.115, kZ - 0.42] },
    };
    const common = { gripMode: 'supinated', fingerCurl: 0.90, ikKnees: knees };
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
      trailOffset: [0.36, -0.04, 0],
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
        ],
      },
      keyframes: [
        { t: qEcc[0], ease: 'linear', pose: p0, phaseLabel: 'Apoio inicial no banco', cue: 'Ajoelhe atrás e apoie os cotovelos firmes na borda do banco.', activation: 0.35 },
        { t: qEcc[1], ease: 'linear', pose: p1, phaseLabel: 'Início do afundamento', cue: 'Empurre o quadril em -Z mantendo os cotovelos fixos no banco.', activation: 0.55 },
        { t: qEcc[2], ease: 'linear', pose: p2, phaseLabel: 'Afundamento expiratório', cue: 'Expire descendo o peito em direção ao solo.', activation: 0.72 },
        { t: qEcc[3], ease: 'linear', pose: p3, phaseLabel: 'Extensão torácica progressiva', cue: 'Leve as mãos unidas atrás da cabeça mantendo ombros encaixados.', activation: 0.88 },
        { t: qEcc[4], ease: 'smoother', pose: p4, phaseLabel: 'Descompressão máxima de dorsal', cue: 'Flexão de ombro ~165° e extensão torácica profunda.', activation: 1.0 },
        { t: qCon[0], ease: 'linear', pose: p4, phaseLabel: 'Sustentação profunda (3s)', cue: 'Respiração profunda mantendo o esterno em direção ao solo.', activation: 0.95 },
        { t: qCon[1], ease: 'linear', pose: p3, phaseLabel: 'Retorno controlado', cue: 'Suba o tronco trazendo o quadril de volta com controle.', activation: 0.80 },
        { t: qCon[2], ease: 'linear', pose: p2, phaseLabel: 'Retorno suave', cue: 'Alivie a tensão nos dorsais de forma gradual.', activation: 0.62 },
        { t: qCon[3], ease: 'linear', pose: p1, phaseLabel: 'Reposicionamento', cue: 'Cotovelos permanecem estáveis sobre o estofado.', activation: 0.45 },
        { t: 1.0,     pose: p0, phaseLabel: 'Posição inicial', cue: 'Ajoelhe atrás com cotovelos apoiados na borda do banco.', activation: 0.35 },
      ],
    };
  })(),

  hip_90_90: makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 8.0,
    tempoStr: '3-1-3-1',
    groundMode: 'seated_floor',
    equipment: { kind: 'mat' },
    trailBone: 'pelvis',
    closedTrail: false,
    frames: [
      { t: 0.0, ease: 'smoother', pose: { bodyPitch: 8, spineFlex: 0, thoracicTwist: -16, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikHands: { L: { pos: [0.20, 0.34, 0.04], pole: [0.28, 0.38, -0.18] }, R: { pos: [-0.20, 0.34, 0.04], pole: [-0.28, 0.38, -0.18] } }, ikKnees: { L: { pos: [0.22, 0.095, 0.36], anklePos: [-0.14, 0.105, 0.46] }, R: { pos: [-0.46, 0.095, -0.14], anklePos: [-0.48, 0.105, -0.52] } } }, phaseLabel: 'Rotação 90/90 esquerda', cue: 'Ambos os joelhos a 90° apoiados no colchonete; coluna ereta.', activation: 0.72 },
      { t: 0.125, ease: 'smoother', pose: { bodyPitch: 8, spineFlex: 0, thoracicTwist: -16, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikHands: { L: { pos: [0.20, 0.34, 0.04], pole: [0.28, 0.38, -0.18] }, R: { pos: [-0.20, 0.34, 0.04], pole: [-0.28, 0.38, -0.18] } }, ikKnees: { L: { pos: [0.22, 0.095, 0.36], anklePos: [-0.14, 0.105, 0.46] }, R: { pos: [-0.46, 0.095, -0.14], anklePos: [-0.48, 0.105, -0.52] } } }, phaseLabel: 'Pausa esquerda (1s)', cue: 'Mantenha o tronco o mais vertical possível.', activation: 0.72 },
      { t: 0.31, ease: 'smoother', pose: { bodyPitch: -8, spineFlex: 0, thoracicTwist: 0, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 26, elbowFlex: 32, ikHands: { L: { pos: [0.20, 0.34, -0.02], pole: [0.28, 0.38, -0.22] }, R: { pos: [-0.20, 0.34, -0.02], pole: [-0.28, 0.38, -0.22] } }, ikFeet: { L: { pos: [0.24, 0.018, 0.50], pole: [0.28, 0.34, 0.44] }, R: { pos: [-0.24, 0.018, 0.50], pole: [-0.28, 0.34, 0.44] } } }, phaseLabel: 'Transição pelos calcanhares', cue: 'Gire os dois joelhos usando pés e quadril como pivôs no chão.', activation: 0.48 },
      { t: 0.50, ease: 'smoother', pose: { bodyPitch: 8, spineFlex: 0, thoracicTwist: 16, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikHands: { L: { pos: [0.20, 0.34, 0.04], pole: [0.28, 0.38, -0.18] }, R: { pos: [-0.20, 0.34, 0.04], pole: [-0.28, 0.38, -0.18] } }, ikKnees: { L: { pos: [0.46, 0.095, -0.14], anklePos: [0.48, 0.105, -0.52] }, R: { pos: [-0.22, 0.095, 0.36], anklePos: [0.14, 0.105, 0.46] } } }, phaseLabel: 'Troca 90/90 direita', cue: 'Alterne rotação interna e externa dos quadris mantendo os calcanhares no solo.', activation: 0.75 },
      { t: 0.625, ease: 'smoother', pose: { bodyPitch: 8, spineFlex: 0, thoracicTwist: 16, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikHands: { L: { pos: [0.20, 0.34, 0.04], pole: [0.28, 0.38, -0.18] }, R: { pos: [-0.20, 0.34, 0.04], pole: [-0.28, 0.38, -0.18] } }, ikKnees: { L: { pos: [0.46, 0.095, -0.14], anklePos: [0.48, 0.105, -0.52] }, R: { pos: [-0.22, 0.095, 0.36], anklePos: [0.14, 0.105, 0.46] } } }, phaseLabel: 'Pausa direita (1s)', cue: 'Coluna vertical estável na posição 90/90.', activation: 0.75 },
      { t: 0.81, ease: 'smoother', pose: { bodyPitch: -8, spineFlex: 0, thoracicTwist: 0, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 26, elbowFlex: 32, ikHands: { L: { pos: [0.20, 0.34, -0.02], pole: [0.28, 0.38, -0.22] }, R: { pos: [-0.20, 0.34, -0.02], pole: [-0.28, 0.38, -0.22] } }, ikFeet: { L: { pos: [0.24, 0.018, 0.50], pole: [0.28, 0.34, 0.44] }, R: { pos: [-0.24, 0.018, 0.50], pole: [-0.28, 0.34, 0.44] } } }, phaseLabel: 'Retorno controlado', cue: 'Retorne girando os joelhos sobre os calcanhares ancorados.', activation: 0.48 },
      { t: 1.0, pose: { bodyPitch: 8, spineFlex: 0, thoracicTwist: -16, gripMode: 'natural', fingerCurl: 0.0, shoulderFlex: 24, shoulderAbd: 18, elbowFlex: 22, ikHands: { L: { pos: [0.20, 0.34, 0.04], pole: [0.28, 0.38, -0.18] }, R: { pos: [-0.20, 0.34, 0.04], pole: [-0.28, 0.38, -0.18] } }, ikKnees: { L: { pos: [0.22, 0.095, 0.36], anklePos: [-0.14, 0.105, 0.46] }, R: { pos: [-0.46, 0.095, -0.14], anklePos: [-0.48, 0.105, -0.52] } } }, phaseLabel: 'Rotação 90/90 esquerda', cue: 'Joelhos a 90° e tronco ereto.', activation: 0.72 },
    ],
  }),

  hip_flexor_stretch: makeStretchSpec({
    defaultPreset: 'side',
    tempo: '2-2-2-0',
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      rootPos: [0, -0.45, -0.14], bodyPitch: 2, spineFlex: 0, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: 16, shoulderAbd: 16, elbowFlex: 38,
      ikFeet: { L: { pos: [0.16, 0.018, 0.36], pole: [0.18, 0.45, 0.62] } },
      ikKnees: { R: { pos: [-0.15, 0.068, -0.34], anklePos: [-0.15, 0.115, -0.76] } },
    },
    deepPose: {
      rootPos: [0, -0.46, -0.02], bodyPitch: -2, spineFlex: 0, gripMode: 'natural', fingerCurl: 0.0,
      shoulderFlex: [16, 152], shoulderAbd: [18, 14], elbowFlex: [40, 14],
      ikFeet: { L: { pos: [0.16, 0.018, 0.36], pole: [0.18, 0.42, 0.68] } },
      ikKnees: { R: { pos: [-0.15, 0.068, -0.34], anklePos: [-0.15, 0.115, -0.76] } },
    },
    holdLabel: 'Alongamento de psoas (+0,12m em +Z)',
    cue: 'Retroversão pélvica e avanço suave do quadril em +Z mantendo a coluna vertical sem arquear a lombar.',
  }),

  frog_stretch: makeStretchSpec({
    defaultPreset: 'top',
    tempo: '3-2-3-0',
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      rootPos: [0, -0.54, -0.12], bodyPitch: 86, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.42, 0.075, -0.18], anklePos: [0.44, 0.045, -0.60], toeBack: false },
        R: { pos: [-0.42, 0.075, -0.18], anklePos: [-0.44, 0.045, -0.60], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.16, 0.035, 0.46], pole: [0.18, 0.045, 0.22], targetIsWrist: true },
        R: { pos: [-0.16, 0.035, 0.46], pole: [-0.18, 0.045, 0.22], targetIsWrist: true },
      },
    },
    deepPose: {
      rootPos: [0, -0.58, -0.34], bodyPitch: 88, spineFlex: 0, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.48, 0.075, -0.22], anklePos: [0.50, 0.045, -0.64], toeBack: false },
        R: { pos: [-0.48, 0.075, -0.22], anklePos: [-0.50, 0.045, -0.64], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.16, 0.035, 0.46], pole: [0.18, 0.045, 0.22], targetIsWrist: true },
        R: { pos: [-0.16, 0.035, 0.46], pole: [-0.18, 0.045, 0.22], targetIsWrist: true },
      },
    },
    holdLabel: 'Abertura de adutores (Sapo)',
    cue: 'Joelhos bem afastados a 90°; deslize o quadril para trás mantendo a coluna neutra.',
  }),

  deep_squat_hold: makeStaticBreathSpec({
    defaultPreset: 'iso',
    durationSec: 6.0,
    groundMode: 'feet',
    equipment: { kind: 'none' },
    basePose: {
      rootPos: [0, -0.51, -0.14], bodyPitch: 18, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.2,
      shoulderFlex: 68, shoulderAbd: 16, elbowFlex: 96,
      ikFeet: {
        L: { pos: [0.21, 0.0, 0.04], pole: [0.28, 0.45, 0.56] },
        R: { pos: [-0.21, 0.0, 0.04], pole: [-0.28, 0.45, 0.56] },
      },
    },
    breathPose: {
      rootPos: [0, -0.52, -0.14], bodyPitch: 17, spineFlex: 0, thoracicTwist: 6, gripMode: 'neutral', fingerCurl: 0.2,
      shoulderFlex: 68, shoulderAbd: 22, elbowFlex: 96,
      ikFeet: {
        L: { pos: [0.21, 0.0, 0.04], pole: [0.31, 0.45, 0.56] },
        R: { pos: [-0.21, 0.0, 0.04], pole: [-0.31, 0.45, 0.56] },
      },
    },
    holdLabel: 'Cócoras profundas (loop 6s)',
    cue: 'Calcanhares firmes no chão, mãos à frente do peito e cotovelos abrindo os joelhos.',
  }),

  worlds_greatest: (() => {
    const tl = parseTempoString('3-1-3-1', false);
    const pins = {
      gripMode: { L: 'natural', R: 'flat_floor' },
      fingerCurl: 0.0,
      ikFeet: {
        // Front L foot flat on mat with vertical shin (slightly wide to avoid torso-thigh clip); rear R leg straight -Z on toes
        L: { pos: [0.25, 0.018, 0.44], pole: [0.28, 0.48, 0.46] },
        R: { pos: [-0.14, 0.065, -0.84], pole: [-0.14, 0.05, -0.45], flat: false, toeForward: [0, -0.86, 0.50] },
      },
    };
    const pLow  = {
      ...pins,
      rootPos: [0, -0.45, -0.06], bodyPitch: 54, thoracicTwist: -14, neckYaw: -12, neckFlex: 12,
      ikHands: {
        R: { pos: [-0.10, 0.035, 0.34], pole: [-0.16, 0.28, 0.06], targetIsWrist: true },
        L: { pos: [0.13, 0.16, 0.42], pole: [0.24, 0.18, 0.10], targetIsWrist: true },
      },
    };
    const pMid1 = {
      ...pins,
      rootPos: [0, -0.455, -0.06], bodyPitch: 55, thoracicTwist: 10, neckYaw: 4, neckFlex: -6,
      ikHands: {
        R: { pos: [-0.10, 0.035, 0.34], pole: [-0.16, 0.28, 0.06], targetIsWrist: true },
        L: { pos: [0.56, 0.42, 0.48], pole: [0.46, 0.38, 0.16] },
      },
    };
    const pMid  = {
      ...pins,
      rootPos: [0, -0.46, -0.06], bodyPitch: 56, thoracicTwist: 32, neckYaw: 12, neckFlex: -16,
      ikHands: {
        R: { pos: [-0.10, 0.035, 0.34], pole: [-0.16, 0.28, 0.06], targetIsWrist: true },
        L: { pos: [0.68, 0.78, 0.44], pole: [0.52, 0.68, 0.14] },
      },
    };
    const pMid2 = {
      ...pins,
      rootPos: [0, -0.46, -0.06], bodyPitch: 55, thoracicTwist: 50, neckYaw: 16, neckFlex: -26,
      ikHands: {
        R: { pos: [-0.10, 0.035, 0.34], pole: [-0.16, 0.28, 0.06], targetIsWrist: true },
        L: { pos: [0.50, 1.15, 0.38], pole: [0.42, 0.96, 0.12] },
      },
    };
    const pOpen = {
      ...pins,
      rootPos: [0, -0.46, -0.06], bodyPitch: 54, thoracicTwist: 64, neckYaw: 18, neckFlex: -35,
      ikHands: {
        R: { pos: [-0.10, 0.035, 0.34], pole: [-0.16, 0.28, 0.06], targetIsWrist: true },
        L: { pos: [0.08, 1.31, 0.34], pole: [0.28, 0.96, 0.06] },
      },
    };
    const midCon = tl.t1 * 0.5;
    const midEcc = tl.t2 + (tl.t3 - tl.t2) * 0.5;
    return {
      defaultPreset: 'iso',
      cameraDist: 2.35,
      cameraTargetY: 0.58,
      durationSec: tl.durationSec,
      groundMode: 'floor',
      equipment: { kind: 'mat', closedTrail: false },
      trailBone: 'handL',
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'smoother', pose: pLow, phaseLabel: 'Cotovelo junto ao tornozelo interno', cue: 'Perna traseira reta em -Z na ponta do pé (calcanhar alto) e pelve baixa quadrada.', activation: 0.35 },
        { t: tl.t1 * 0.25, ease: 'smoother', pose: pMid1, phaseLabel: 'Abertura torácica progressiva', cue: 'Mão direita firme sob o ombro; abra em rotação torácica limpa.', activation: 0.55 },
        { t: midCon, ease: 'smoother', pose: pMid, phaseLabel: 'Abertura torácica progressiva', cue: 'Abra em arco limpo fora da perna dianteira.', activation: 0.72 },
        { t: tl.t1 * 0.75, ease: 'smoother', pose: pMid2, phaseLabel: 'Abertura torácica progressiva', cue: 'Continue rodando o peito até verticalizar o braço.', activation: 0.88 },
        { t: tl.t1, ease: 'smoother', pose: pOpen, phaseLabel: 'Rotação torácica vertical (+65°)', cue: 'Braço esquerdo reto ao teto (+Y) em linha em T acompanhado com o olhar.', activation: 1.0 },
        { t: tl.t2, ease: 'smoother', pose: pOpen, phaseLabel: 'Pausa respiratória aberta (1s)', cue: 'Inspire fundo mantendo a perna de trás estendida e tronco aberto.', activation: 0.95 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.25, ease: 'smoother', pose: pMid2, phaseLabel: 'Retorno controlado', cue: 'Retorne o braço em arco limpo rumo ao tornozelo esquerdo.', activation: 0.82 },
        { t: midEcc, ease: 'smoother', pose: pMid, phaseLabel: 'Retorno controlado', cue: 'Retorne o braço em arco limpo rumo ao tornozelo esquerdo.', activation: 0.65 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.75, ease: 'smoother', pose: pMid1, phaseLabel: 'Retorno controlado', cue: 'Aproxime o cotovelo da face interna do tornozelo.', activation: 0.48 },
        { t: tl.t3, ease: 'smoother', pose: pLow, phaseLabel: 'Cotovelo junto ao tornozelo interno', cue: 'Reestabilize no apoio baixo junto ao pé dianteiro (1s).', activation: 0.35 },
        { t: 1.0, pose: pLow, phaseLabel: 'Cotovelo junto ao tornozelo interno', cue: 'Joelho traseiro alinhado fora do colchonete.', activation: 0.35 },
      ],
    };
  })(),

  hamstring_stretch: makeStaticBreathSpec({
    defaultPreset: 'side',
    durationSec: 6.0,
    groundMode: 'seated_floor',
    activeMuscleSide: 'L',
    highlightMuscles: ['posterior_glutes'],
    equipment: { kind: 'mat' },
    basePose: {
      bodyPitch: 36, spineFlex: 2, neckFlex: 8, gripMode: 'natural', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.12, 0.055, 0.848], targetIsFootBone: true, pole: [0.12, 0.14, 0.44], flat: false, toeForward: [0, 0.94, -0.34] },
      },
      ikKnees: {
        R: { pos: [-0.46, 0.085, 0.14], anklePos: [-0.04, 0.09, 0.26] },
      },
      ikHands: {
        L: { pos: [0.20, 0.20, 0.56], pole: [0.26, 0.34, 0.28] },
        R: { pos: [0.03, 0.20, 0.56], pole: [-0.14, 0.34, 0.26] },
      },
    },
    breathPose: {
      bodyPitch: 42, spineFlex: 3, neckFlex: 10, gripMode: 'natural', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.12, 0.055, 0.848], targetIsFootBone: true, pole: [0.12, 0.14, 0.44], flat: false, toeForward: [0, 0.95, -0.31] },
      },
      ikKnees: {
        R: { pos: [-0.46, 0.085, 0.14], anklePos: [-0.04, 0.09, 0.26] },
      },
      ikHands: {
        L: { pos: [0.20, 0.19, 0.61], pole: [0.26, 0.34, 0.30] },
        R: { pos: [0.03, 0.19, 0.61], pole: [-0.14, 0.34, 0.28] },
      },
    },
    holdLabel: 'Alongamento de posteriores (loop 6s)',
    cue: 'Perna esquerda 100% estendida no colchonete com dorsiflexão ativa; ambas as mãos rumo à canela.',
  }),

  pigeon_stretch: makeStaticBreathSpec({
    defaultPreset: 'iso',
    durationSec: 6.0,
    groundMode: 'floor',
    activeMuscleSide: 'L',
    highlightMuscles: ['posterior_glutes'],
    equipment: { kind: 'mat' },
    basePose: {
      rootPos: [0, -0.68, 0.0], bodyPitch: 52, spineFlex: 2, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.22, 0.095, 0.24], anklePos: [-0.14, 0.105, 0.34], toeBack: false },
        R: { pos: [-0.14, 0.095, -0.36], anklePos: [-0.14, 0.105, -0.78], toeBack: true },
      },
      ikHands: {
        L: { pos: [0.22, 0.035, 0.42], pole: [0.26, 0.22, 0.10], targetIsWrist: true },
        R: { pos: [-0.22, 0.035, 0.42], pole: [-0.26, 0.22, 0.10], targetIsWrist: true },
      },
    },
    breathPose: {
      rootPos: [0, -0.70, 0.04], bodyPitch: 66, spineFlex: 4, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.22, 0.095, 0.24], anklePos: [-0.14, 0.105, 0.34], toeBack: false },
        R: { pos: [-0.14, 0.095, -0.36], anklePos: [-0.14, 0.105, -0.78], toeBack: true },
      },
      ikHands: {
        L: { pos: [0.22, 0.035, 0.44], pole: [0.28, 0.20, 0.12], targetIsWrist: true },
        R: { pos: [-0.22, 0.035, 0.44], pole: [-0.28, 0.20, 0.12], targetIsWrist: true },
      },
    },
    holdLabel: 'Postura do Pombo (loop 6s)',
    cue: 'Pelve nivelada sem tombar para o lado; desça suavemente sobre a perna dianteira.',
  }),

  quad_stretch: makeStaticBreathSpec({
    defaultPreset: 'side',
    durationSec: 6.0,
    groundMode: 'feet',
    activeMuscleSide: 'R',
    highlightMuscles: ['quads'],
    equipment: { kind: 'none' },
    basePose: {
      spineFlex: -2, gripMode: { L: 'natural', R: 'natural' }, fingerCurl: 0.5, footFlat: false,
      shoulderFlex: [14, -22], shoulderAbd: [20, 8], elbowFlex: [44, 24],
      hipFlex: [4, -10], hipAbd: [6, 2], kneeFlex: [5, 128], ankleFlex: [2, -26],
      ikFeet: { L: { pos: [0.11, 0.0, 0.02], pole: [0.12, 0.45, 0.45] } },
      ikHands: {
        R: { pos: [-0.11, 0.80, -0.26], pole: [-0.20, 0.72, -0.34] },
      },
    },
    breathPose: {
      spineFlex: -2, gripMode: { L: 'natural', R: 'natural' }, fingerCurl: 0.5, footFlat: false,
      shoulderFlex: [14, -26], shoulderAbd: [20, 8], elbowFlex: [44, 30],
      hipFlex: [4, -14], hipAbd: [6, 2], kneeFlex: [5, 135], ankleFlex: [2, -30],
      ikFeet: { L: { pos: [0.11, 0.0, 0.02], pole: [0.12, 0.45, 0.45] } },
      ikHands: {
        R: { pos: [-0.11, 0.82, -0.25], pole: [-0.20, 0.72, -0.34] },
      },
    },
    holdLabel: 'Alongamento unilateral de quadríceps (static-6s)',
    cue: 'Joelhos juntos e paralelos; mão direita segura o pé atrás com respiração contínua.',
  }),

  ankle_wall_mob: makeRepSpec({
    defaultPreset: 'side',
    tempo: '2-1-2-0',
    startsAtTop: false,
    groundMode: 'feet',
    activeMuscleSide: 'L',
    highlightMuscles: ['calves'],
    cameraPresetOverrides: { front: { theta: 0.45, phi: 1.22 } },
    equipment: { kind: 'wall', wallZ: 0.62 },
    trailBone: 'kneeL',
    startPose: {
      rootPos: [0, -0.04, 0.06], bodyPitch: 8, spineFlex: 0, gripMode: 'flat_wall_front', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.14, 0.0, 0.41], pole: [0.15, 0.46, 0.65] },
        R: { pos: [-0.14, 0.0, 0.04], pole: [-0.15, 0.45, 0.38] },
      },
      ikHands: {
        L: { pos: [0.18, 1.24, 0.60], pole: [0.22, 1.12, 0.32], targetIsWrist: true },
        R: { pos: [-0.18, 1.24, 0.60], pole: [-0.22, 1.12, 0.32], targetIsWrist: true },
      },
    },
    peakPose: {
      rootPos: [0, -0.10, 0.24], bodyPitch: 16, spineFlex: 0, gripMode: 'flat_wall_front', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.14, 0.0, 0.41], pole: [0.15, 0.44, 0.88] },
        R: { pos: [-0.14, 0.0, 0.04], pole: [-0.15, 0.45, 0.46] },
      },
      ikHands: {
        L: { pos: [0.18, 1.24, 0.60], pole: [0.22, 1.08, 0.36], targetIsWrist: true },
        R: { pos: [-0.18, 1.24, 0.60], pole: [-0.22, 1.08, 0.36], targetIsWrist: true },
      },
    },
    startLabel: 'Posição neutra à parede',
    peakLabel: 'Dorsiflexão máxima (35°–40°)',
    returnLabel: 'Retorno controlado',
    startCue: 'Ponta do pé a 10 cm da parede com calcanhar firme no chão.',
    peakCue: 'Avance o joelho alinhado sobre o 2º/3º dedo até tocar a parede sem erguer o calcanhar.',
  }),

  calf_stretch: makeStaticBreathSpec({
    defaultPreset: 'side',
    durationSec: 6.0,
    groundMode: 'feet',
    activeMuscleSide: 'R',
    highlightMuscles: ['calves'],
    cameraPresetOverrides: { front: { theta: 0.45, phi: 1.22 } },
    equipment: { kind: 'wall', wallZ: 0.68 },
    basePose: {
      rootPos: [0, -0.06, -0.02], bodyPitch: 22, spineFlex: 0, gripMode: 'flat_wall_front', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.14, 0.0, 0.28], pole: [0.16, 0.44, 0.58] },
        R: { pos: [-0.14, 0.0, -0.22], pole: [-0.16, 0.44, 0.06] },
      },
      ikHands: {
        L: { pos: [0.18, 1.18, 0.62], pole: [0.22, 1.06, 0.36], targetIsWrist: true },
        R: { pos: [-0.18, 1.18, 0.62], pole: [-0.22, 1.06, 0.36], targetIsWrist: true },
      },
    },
    breathPose: {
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
    holdLabel: 'Alongamento de panturrilha (loop 6s)',
    cue: 'Perna traseira estendida e calcanhar traseiro fixo no chão; avance suavemente o quadril.',
  }),

  child_pose: makeStaticBreathSpec({
    defaultPreset: 'side',
    durationSec: 6.0,
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    basePose: {
      rootPos: [0, -0.455, -0.26], bodyPitch: 82, spineFlex: 18, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.26, 0.095, 0.02], anklePos: [0.14, 0.105, -0.47], toeBack: false },
        R: { pos: [-0.26, 0.095, 0.02], anklePos: [-0.14, 0.105, -0.47], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.62], pole: [0.24, 0.18, 0.32], targetIsWrist: true },
        R: { pos: [-0.18, 0.035, 0.62], pole: [-0.24, 0.18, 0.32], targetIsWrist: true },
      },
    },
    breathPose: {
      rootPos: [0, -0.468, -0.27], bodyPitch: 84, spineFlex: 21, gripMode: 'flat_floor', fingerCurl: 0.0,
      ikKnees: {
        L: { pos: [0.26, 0.095, 0.02], anklePos: [0.14, 0.105, -0.47], toeBack: false },
        R: { pos: [-0.26, 0.095, 0.02], anklePos: [-0.14, 0.105, -0.47], toeBack: false },
      },
      ikHands: {
        L: { pos: [0.18, 0.035, 0.64], pole: [0.24, 0.18, 0.32], targetIsWrist: true },
        R: { pos: [-0.18, 0.035, 0.64], pole: [-0.24, 0.18, 0.32], targetIsWrist: true },
      },
    },
    holdLabel: 'Descompressão lombar (loop 6s)',
    cue: 'Glúteos descansando sobre os calcanhares e expansão costal suave na inspiração.',
  }),

  sleeper_stretch: (() => {
    const tl = parseTempoString('2-2-2-0', false);
    const elX = -0.53;
    const elY = 0.082;
    const elZ = 0.21;
    const arm2 = 0.2667;
    const poseAtDeg = (deg) => {
      const th = (-deg * Math.PI) / 180;
      const wrPos = [elX + arm2 * Math.sin(th), elY + arm2 * Math.cos(th), elZ];
      return {
        rootPos: [0, -0.64, -0.06], bodyRoll: 88, spineFlex: 0, gripMode: 'natural', fingerCurl: 0.0,
        hipFlex: [52, 52], kneeFlex: [66, 66], hipAbd: [6, 2],
        ikHands: {
          R: { pos: wrPos, pole: [-0.58, 0.082, 0.38], targetIsWrist: true },
          L: { pos: [wrPos[0], wrPos[1] + 0.02, wrPos[2] + 0.02], pole: [-0.14, 0.62, 0.16] },
        },
      };
    };
    const p0   = poseAtDeg(0);
    const pMid = poseAtDeg(-32);
    const p65  = poseAtDeg(-65);
    return {
      defaultPreset: 'iso',
      cameraDist: 1.95,
      cameraTargetY: 0.22,
      durationSec: tl.durationSec,
      groundMode: 'floor',
      activeMuscleSide: 'R',
      highlightMuscles: ['shoulders'],
      equipment: { kind: 'mat', rotateMat90: true, closedTrail: false },
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'linear', pose: p0, phaseLabel: 'Antebraço vertical (0° sobre o colchonete)', cue: 'Corpo em decúbito lateral direito sobre o tapete; cotovelo travado a 90°.', activation: 0.30 },
        { t: tl.t1 * 0.5, ease: 'linear', pose: pMid, phaseLabel: 'Rotação interna controlada', cue: 'Mão esquerda pressiona suavemente o punho direito em direção ao colchonete.', activation: 0.70 },
        { t: tl.t1, ease: 'smoother', pose: p65, phaseLabel: 'Rotação interna máxima (-65°, 2s)', cue: 'Mantenha o ombro direito apoiado no tapete sem rolar o tronco para trás.', activation: 1.0 },
        { t: tl.t2, ease: 'linear', pose: p65, phaseLabel: 'Pausa respiratória (-65°, 2s)', cue: 'Respire mantendo pressão suave sobre o punho inferior.', activation: 0.94 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.5, ease: 'linear', pose: pMid, phaseLabel: 'Retorno controlado (2s)', cue: 'Retorne o antebraço direito suavemente até a vertical (0°).', activation: 0.55 },
        { t: 1.0, pose: p0, phaseLabel: 'Antebraço vertical (0° sobre o colchonete)', cue: 'Ciclo completo com cotovelo direito fixo em 90°.', activation: 0.30 },
      ],
    };
  })(),

  forearm_stretch: makeCycleSpec({
    defaultPreset: 'iso',
    cameraDist: 2.15,
    cameraTargetY: 1.24,
    durationSec: 7.2,
    tempoStr: '2-1-2-1',
    groundMode: 'feet',
    activeMuscleSide: 'R',
    highlightMuscles: ['forearms'],
    equipment: { kind: 'none' },
    trailBone: 'handL',
    closedTrail: false,
    frames: [
      {
        t: 0.0, ease: 'smoother',
        pose: {
          spineFlex: 0, gripMode: { L: 'neutral', R: 'twist_fk' }, fingerCurl: { L: 0.55, R: 0.0 },
          shoulderFlex: [64, 82], shoulderAbd: [10, -12], elbowFlex: [68, 3],
          forearmTwist: [0, 82], wristFlex: [0, -64],
          ikFeet: {
            L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.45] },
            R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.45] },
          },
          ikHands: {
            L: { pos: [-0.01, 1.29, 0.62], pole: [0.34, 1.05, 0.28] },
          },
        },
        phaseLabel: 'Fase 1: Flexores do punho (supinado)',
        cue: 'Cotovelo direito estendido (3°); mão esquerda puxa os dedos em extensão (64°).',
        activation: 0.90,
      },
      {
        t: 0.34, ease: 'linear',
        pose: {
          spineFlex: 0, gripMode: { L: 'neutral', R: 'twist_fk' }, fingerCurl: { L: 0.55, R: 0.0 },
          shoulderFlex: [64, 82], shoulderAbd: [10, -12], elbowFlex: [68, 3],
          forearmTwist: [0, 82], wristFlex: [0, -68],
          ikFeet: {
            L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.45] },
            R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.45] },
          },
          ikHands: {
            L: { pos: [-0.01, 1.29, 0.62], pole: [0.34, 1.05, 0.28] },
          },
        },
        phaseLabel: 'Pausa respiratória (Flexores)',
        cue: 'Mantenha o braço direito reto à altura do peito sem tensionar os ombros.',
        activation: 1.0,
      },
      {
        t: 0.48, ease: 'linear',
        pose: {
          spineFlex: 0, gripMode: { L: 'neutral', R: 'twist_fk' }, fingerCurl: { L: 0.35, R: 0.0 },
          shoulderFlex: [64, 82], shoulderAbd: [10, -12], elbowFlex: [68, 3],
          forearmTwist: [0, 0], wristFlex: [0, 0],
          ikFeet: {
            L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.45] },
            R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.45] },
          },
          ikHands: {
            L: { pos: [0.08, 1.28, 0.60], pole: [0.34, 1.05, 0.28] },
          },
        },
        phaseLabel: 'Transição para pronação',
        cue: 'Mão esquerda solta suavemente enquanto o antebraço direito roda para pronação.',
        activation: 0.45,
      },
      {
        t: 0.62, ease: 'smoother',
        pose: {
          spineFlex: 0, gripMode: { L: 'neutral', R: 'twist_fk' }, fingerCurl: { L: 0.45, R: 0.2 },
          shoulderFlex: [64, 82], shoulderAbd: [10, -12], elbowFlex: [68, 3],
          forearmTwist: [0, -82], wristFlex: [0, 66],
          ikFeet: {
            L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.45] },
            R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.45] },
          },
          ikHands: {
            L: { pos: [-0.01, 1.35, 0.59], pole: [0.34, 1.12, 0.28] },
          },
        },
        phaseLabel: 'Fase 2: Extensores do punho (pronado)',
        cue: 'Com palma para baixo, mão esquerda pressiona o dorso da mão direita (66°).',
        activation: 0.90,
      },
      {
        t: 0.86, ease: 'linear',
        pose: {
          spineFlex: 0, gripMode: { L: 'neutral', R: 'twist_fk' }, fingerCurl: { L: 0.45, R: 0.2 },
          shoulderFlex: [64, 82], shoulderAbd: [10, -12], elbowFlex: [68, 3],
          forearmTwist: [0, -82], wristFlex: [0, 70],
          ikFeet: {
            L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.45] },
            R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.45] },
          },
          ikHands: {
            L: { pos: [-0.01, 1.35, 0.59], pole: [0.34, 1.12, 0.28] },
          },
        },
        phaseLabel: 'Pausa respiratória (Extensores)',
        cue: 'Alongamento uniforme dos extensores mantendo cotovelo reto (3°).',
        activation: 1.0,
      },
      {
        t: 1.0,
        pose: {
          spineFlex: 0, gripMode: { L: 'neutral', R: 'twist_fk' }, fingerCurl: { L: 0.55, R: 0.0 },
          shoulderFlex: [64, 82], shoulderAbd: [10, -12], elbowFlex: [68, 3],
          forearmTwist: [0, 82], wristFlex: [0, -64],
          ikFeet: {
            L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.45] },
            R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.45] },
          },
          ikHands: {
            L: { pos: [-0.01, 1.29, 0.62], pole: [0.34, 1.05, 0.28] },
          },
        },
        phaseLabel: 'Fase 1: Flexores do punho (supinado)',
        cue: 'Ciclo completo flexores + extensores.',
        activation: 0.90,
      },
    ],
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
  const rawName = String(payload.exerciseName || '').trim();
  const name = rawName.toLowerCase();
  const equipTxt = String(payload.equipmentText || '').toLowerCase();

  let slug = String(payload.exerciseSlug || '').trim().toLowerCase();
  if (!slug && rawName) {
    const parenIdx = rawName.indexOf('[');
    const cleanName = (parenIdx > 0 ? rawName.slice(0, parenIdx) : rawName).trim().toLowerCase();
    slug = NAME_TO_SLUG[cleanName] || '';
  }

  const resolvedKey = ANIMATION_SPECS[rawKey]
    ? rawKey
    : (FALLBACK_BY_MUSCLE[primary] || 'squat');

  const base = ANIMATION_SPECS[resolvedKey];
  const dedicated = resolveDedicatedSlugSpec(slug, base);
  if (dedicated) {
    return { resolvedKey, slug, spec: dedicated };
  }

  const cloned = JSON.parse(JSON.stringify(base));

  if (equipTxt.includes('halter') || name.includes('halter')) {
    if (cloned.equipment.handProp === 'barbell' || cloned.equipment.handProp === 'ez_bar') {
      cloned.equipment.handProp = 'dumbbells';
    }
  } else if (equipTxt.includes('barra') && cloned.equipment.handProp === 'dumbbells' && !name.includes('alternada')) {
    cloned.equipment.handProp = 'barbell';
  }

  if (name.includes('supinada') || name.includes('chin-up')) {
    if (cloned.barTrajectory) cloned.barTrajectory.gripMode = 'supinated';
    cloned.keyframes.forEach((kf) => {
      kf.pose.gripMode = 'supinated';
    });
  } else if (name.includes('triângulo') || name.includes('neutra')) {
    if (cloned.barTrajectory) {
      cloned.barTrajectory.gripMode = 'neutral';
      if (cloned.barTrajectory.gripWidth > 0.30) cloned.barTrajectory.gripWidth = 0.22;
    }
    cloned.keyframes.forEach((kf) => {
      kf.pose.gripMode = 'neutral';
    });
  } else if (name.includes('inversa')) {
    if (cloned.barTrajectory) cloned.barTrajectory.gripMode = 'bar_locked';
    cloned.keyframes.forEach((kf) => {
      kf.pose.gripMode = 'bar_locked';
    });
  }

  return { resolvedKey, slug, spec: cloned };
}

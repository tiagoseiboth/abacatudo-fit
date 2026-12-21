// Especificações dedicadas para todas as 44 variantes que compartilham illustrationKey
// + mapeamento canônico PT-BR -> slug para todos os 121 exercícios do catálogo Abacatudo Fit.
import {
  makeRepSpec,
  makeBarRepSpec,
  makeCycleSpec,
} from './spec_builders.js';
import { parseTempoString } from './biomech_interpolator.js';

export const DEDICATED_VARIANT_SLUGS = new Set([
  'supino_reto_halteres',
  'supino_inclinado_halteres',
  'crucifixo_inclinado_halteres',
  'peck_deck',
  'crossover_polia_baixa',
  'puxada_triangulo',
  'puxada_supinada',
  'barra_fixa_supinada',
  'remada_cavalinho',
  'remada_maquina',
  'desenvolvimento_halteres',
  'desenvolvimento_arnold',
  'desenvolvimento_maquina',
  'elevacao_lateral_polia',
  'elevacao_lateral_maquina',
  'crucifixo_inverso_maquina',
  'rosca_alternada_halteres',
  'rosca_concentrada',
  'rosca_polia_baixa',
  'rosca_punho_invertida',
  'rosca_inversa',
  'triceps_pulley_corda',
  'triceps_testa_halteres',
  'triceps_frances_polia',
  'triceps_banco',
  'agachamento_smith',
  'agachamento_hack',
  'agachamento_frontal',
  'agachamento_taca',
  'leg_press_horizontal',
  'passada_caminhando',
  'sissy_squat',
  'stiff_halteres',
  'terra_romeno',
  'flexora_em_pe',
  'elevacao_pelvica_maquina',
  'cadeira_adutora',
  'bom_dia_barra',
  'panturrilha_leg_press',
  'panturrilha_unilateral',
  'abdominal_bicicleta',
  'abdominal_maquina',
  'air_bike',
  'corrida_ar_livre',
]);

export const NAME_TO_SLUG = {
  'supino reto com barra': 'supino_reto_barra',
  'supino reto com halteres': 'supino_reto_halteres',
  'supino inclinado com barra': 'supino_inclinado_barra',
  'supino inclinado com halteres': 'supino_inclinado_halteres',
  'supino declinado com barra': 'supino_declinado',
  'supino articulado na máquina': 'supino_maquina',
  'crucifixo reto com halteres': 'crucifixo_reto_halteres',
  'crucifixo inclinado com halteres': 'crucifixo_inclinado_halteres',
  'peck deck (voador)': 'peck_deck',
  'crossover na polia alta': 'crossover_polia_alta',
  'crossover na polia baixa': 'crossover_polia_baixa',
  'flexão de braço': 'flexao_braco',
  'puxada frontal aberta': 'puxada_frontal_aberta',
  'puxada com triângulo (pegada neutra)': 'puxada_triangulo',
  'puxada supinada': 'puxada_supinada',
  'barra fixa (pronada)': 'barra_fixa_pronada',
  'barra fixa supinada (chin-up)': 'barra_fixa_supinada',
  'remada curvada com barra': 'remada_curvada_barra',
  'remada unilateral com halter (serrote)': 'remada_serrote',
  'remada baixa na polia': 'remada_baixa_triangulo',
  'remada cavalinho (barra t)': 'remada_cavalinho',
  'remada articulada na máquina': 'remada_maquina',
  'pulldown com corda (braços estendidos)': 'pulldown_corda',
  'face pull na polia': 'face_pull',
  'levantamento terra convencional': 'levantamento_terra',
  'hiperextensão lombar (banco 45°)': 'hiperextensao_lombar',
  'desenvolvimento militar com barra': 'desenvolvimento_barra',
  'desenvolvimento com halteres sentado': 'desenvolvimento_halteres',
  'desenvolvimento arnold': 'desenvolvimento_arnold',
  'desenvolvimento na máquina': 'desenvolvimento_maquina',
  'elevação lateral com halteres': 'elevacao_lateral_halteres',
  'elevação lateral na polia': 'elevacao_lateral_polia',
  'elevação lateral na máquina': 'elevacao_lateral_maquina',
  'elevação frontal com halteres': 'elevacao_frontal',
  'crucifixo inverso com halteres': 'crucifixo_inverso_halteres',
  'crucifixo inverso na máquina': 'crucifixo_inverso_maquina',
  'encolhimento de ombros (trapézio)': 'encolhimento_trapezio',
  'rosca direta com barra': 'rosca_direta_barra',
  'rosca alternada com halteres': 'rosca_alternada_halteres',
  'rosca martelo': 'rosca_martelo',
  'rosca scott': 'rosca_scott',
  'rosca inclinada no banco 45°': 'rosca_inclinada_halteres',
  'rosca concentrada': 'rosca_concentrada',
  'rosca na polia baixa': 'rosca_polia_baixa',
  'rosca punho (flexão)': 'rosca_punho',
  'rosca punho invertida (extensão)': 'rosca_punho_invertida',
  'rosca inversa com barra': 'rosca_inversa',
  "caminhada do fazendeiro (farmer's walk)": 'caminhada_fazendeiro',
  'tríceps pulley com barra': 'triceps_pulley_barra',
  'tríceps pulley com corda': 'triceps_pulley_corda',
  'tríceps testa com barra w': 'triceps_testa_barra',
  'tríceps testa com halteres': 'triceps_testa_halteres',
  'tríceps francês acima da cabeça': 'triceps_frances_halter',
  'tríceps francês na polia com corda': 'triceps_frances_polia',
  'mergulho nas paralelas (dips)': 'mergulho_paralelas',
  'tríceps no banco': 'triceps_banco',
  'tríceps coice (kickback)': 'triceps_coice',
  'agachamento livre com barra': 'agachamento_livre',
  'agachamento no smith': 'agachamento_smith',
  'agachamento hack': 'agachamento_hack',
  'agachamento frontal (front squat)': 'agachamento_frontal',
  'agachamento taça (goblet squat)': 'agachamento_taca',
  'leg press 45°': 'leg_press_45',
  'leg press horizontal': 'leg_press_horizontal',
  'cadeira extensora': 'cadeira_extensora',
  'afundo fixo com halteres': 'afundo_halteres',
  'passada caminhando (walking lunge)': 'passada_caminhando',
  'agachamento búlgaro': 'agachamento_bulgaro',
  'sissy squat': 'sissy_squat',
  'stiff com barra': 'stiff_barra',
  'stiff com halteres': 'stiff_halteres',
  'levantamento terra romeno (rdl)': 'terra_romeno',
  'mesa flexora': 'mesa_flexora',
  'cadeira flexora': 'cadeira_flexora',
  'flexora unilateral em pé': 'flexora_em_pe',
  'elevação pélvica com barra (hip thrust)': 'elevacao_pelvica_barra',
  'elevação pélvica na máquina': 'elevacao_pelvica_maquina',
  'glúteo coice na polia': 'gluteo_polia_coice',
  'cadeira abdutora': 'cadeira_abdutora',
  'cadeira adutora': 'cadeira_adutora',
  'bom dia (good morning)': 'bom_dia_barra',
  'panturrilha em pé na máquina': 'panturrilha_em_pe',
  'panturrilha sentado (sóleo)': 'panturrilha_sentado',
  'panturrilha no leg press': 'panturrilha_leg_press',
  'panturrilha unilateral com halter': 'panturrilha_unilateral',
  'abdominal supra no colchonete': 'abdominal_supra',
  'abdominal infra (elevação de pernas deitado)': 'abdominal_infra',
  'abdominal bicicleta': 'abdominal_bicicleta',
  'abdominal na polia alta (corda)': 'abdominal_polia_alta',
  'abdominal na máquina': 'abdominal_maquina',
  'elevação de pernas na barra fixa': 'elevacao_pernas_barra',
  'roda abdominal (ab wheel)': 'roda_abdominal',
  'prancha isométrica': 'prancha_isometrica',
  'prancha lateral': 'prancha_lateral',
  'pallof press (antirrotação na polia)': 'pallof_press',
  'esteira (caminhada ou corrida)': 'esteira_caminhada_corrida',
  'bicicleta ergométrica': 'bicicleta_ergometrica',
  'elíptico (transport)': 'eliptico',
  'simulador de escada': 'simulador_escada',
  'remo ergômetro': 'remo_ergometro',
  'pular corda': 'pular_corda',
  'air bike (bicicleta com braços)': 'air_bike',
  'corrida ao ar livre / pista': 'corrida_ar_livre',
  'mobilidade torácica gato-vaca': 'mob_gato_vaca',
  'rotação torácica em 4 apoios (open book)': 'mob_rotacao_toracica',
  'passagem de ombro com bastão': 'mob_ombro_bastao',
  'alongamento de peitoral na parede': 'along_peitoral_parede',
  'alongamento de dorsal e ombros no banco': 'along_dorsal_banco',
  'mobilidade de quadril 90/90': 'mob_quadril_90_90',
  'alongamento de flexores do quadril (psoas)': 'along_flexores_quadril',
  'mobilidade do sapo (frog stretch — adutores)': 'mob_sapo_adutores',
  'cócoras profundas com abertura de joelhos': 'mob_agachamento_profundo',
  "world's greatest stretch (avanço + rotação)": 'mob_maior_alongamento',
  'alongamento de posterior de coxa': 'along_isquiotibiais',
  'alongamento de glúteo e piriforme (pombo)': 'along_gluteo_pombo',
  'alongamento de quadríceps': 'along_quadriceps_pe',
  'mobilidade de tornozelo na parede (dorsiflexão)': 'mob_tornozelo_parede',
  'alongamento de panturrilha na parede': 'along_panturrilha_parede',
  'descompressão lombar (postura da criança)': 'along_postura_crianca',
  'rotação interna de ombro (sleeper stretch)': 'mob_sleeper_stretch',
  'alongamento de antebraço e punhos': 'along_antebraco_punhos',
};

const BENCH_FEET_FLAT = {
  L: { pos: [0.24, 0.0, 0.34], pole: [0.26, 0.45, 0.65] },
  R: { pos: [-0.24, 0.0, 0.34], pole: [-0.26, 0.45, 0.65] },
};

const BENCH_FEET_SEATED = {
  L: { pos: [0.16, 0.0, 0.34], pole: [0.18, 0.45, 0.62] },
  R: { pos: [-0.16, 0.0, 0.34], pole: [-0.18, 0.45, 0.62] },
};

const STAND_FEET = {
  L: { pos: [0.16, 0.0, 0.04], pole: [0.18, 0.45, 0.45] },
  R: { pos: [-0.16, 0.0, 0.04], pole: [-0.18, 0.45, 0.45] },
};

const BUILDERS_121 = {
  // ---------------- PEITO (5 variantes) ----------------
  // 002 - Supino reto com halteres (3-1-1-0)
  supino_reto_halteres: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'bench_flat',
    equipment: { kind: 'bench_flat', handProp: 'dumbbells', extendHead: true, closedTrail: false },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -90, spineFlex: -4, scapulaRetract: 10, gripMode: 'pronated_v', fingerCurl: 0.90,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
      ikFeet: BENCH_FEET_FLAT,
      ikHands: {
        L: { pos: [0.16, 1.14, -0.42], pole: [0.40, 0.44, -0.20] },
        R: { pos: [-0.16, 1.14, -0.42], pole: [-0.40, 0.44, -0.20] },
      },
    },
    peakPose: {
      bodyPitch: -90, spineFlex: -4, scapulaRetract: 10, gripMode: 'pronated_v', fingerCurl: 0.90,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
      ikFeet: BENCH_FEET_FLAT,
      ikHands: {
        L: { pos: [0.35, 0.67, -0.37], pole: [0.35, 0.32, -0.37] },
        R: { pos: [-0.35, 0.67, -0.37], pole: [-0.35, 0.32, -0.37] },
      },
    },
    startLabel: 'Convergência acima do peito',
    eccentricLabel: 'Descida vertical ao peitoral (3s)',
    peakLabel: 'Linha peitoral (antebraços verticais, 1s)',
    returnLabel: 'Empurre vertical convergindo',
    startCue: 'Escápulas retraídas e halteres em pegada pronada leve em V sobre o peitoral.',
    peakCue: 'Antebraços estritamente verticais (punhos sobre cotovelos) com cotovelos a 45° do tronco.',
  }),

  // 004 - Supino inclinado com halteres (3-1-1-0)
  supino_inclinado_halteres: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'bench_incline',
    equipment: { kind: 'bench_incline', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -56, spineFlex: -4, scapulaRetract: 10, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 32, hipAbd: 18, kneeFlex: 86, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.22, 0.0, 0.42], pole: [0.24, 0.45, 0.72] },
        R: { pos: [-0.22, 0.0, 0.42], pole: [-0.24, 0.45, 0.72] },
      },
      ikHands: {
        L: { pos: [0.16, 1.26, -0.22], pole: [0.46, 0.54, -0.34] },
        R: { pos: [-0.16, 1.26, -0.22], pole: [-0.46, 0.54, -0.34] },
      },
    },
    peakPose: {
      bodyPitch: -56, spineFlex: -4, scapulaRetract: 10, gripMode: 'bar_locked', fingerCurl: 0.90,
      hipFlex: 32, hipAbd: 18, kneeFlex: 86, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.22, 0.0, 0.42], pole: [0.24, 0.45, 0.72] },
        R: { pos: [-0.22, 0.0, 0.42], pole: [-0.24, 0.45, 0.72] },
      },
      ikHands: {
        L: { pos: [0.33, 0.94, -0.22], pole: [0.44, 0.52, -0.32] },
        R: { pos: [-0.33, 0.94, -0.22], pole: [-0.44, 0.52, -0.32] },
      },
    },
    startLabel: 'Topo no plano escapular (30°)',
    peakLabel: 'Base com antebraços verticais',
    returnLabel: 'Subida convergente controlada',
    startCue: 'Banco inclinado (35°) com escápulas encaixadas no encosto.',
    peakCue: 'Antebraços verticais ao solo na base do movimento e arco suave no plano escapular.',
  }),

  // 008 - Crucifixo inclinado com halteres (3-1-2-0)
  crucifixo_inclinado_halteres: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-2-0',
    startsAtTop: true,
    groundMode: 'bench_incline',
    equipment: { kind: 'bench_incline', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -56, spineFlex: -4, scapulaRetract: 10, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: 32, hipAbd: 18, kneeFlex: 86, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.22, 0.0, 0.42], pole: [0.24, 0.45, 0.72] },
        R: { pos: [-0.22, 0.0, 0.42], pole: [-0.24, 0.45, 0.72] },
      },
      ikHands: {
        L: { pos: [0.16, 1.28, -0.14], pole: [0.40, 0.96, -0.26] },
        R: { pos: [-0.16, 1.28, -0.14], pole: [-0.40, 0.96, -0.26] },
      },
    },
    peakPose: {
      bodyPitch: -56, spineFlex: -4, scapulaRetract: 10, gripMode: 'neutral', fingerCurl: 0.90,
      hipFlex: 32, hipAbd: 18, kneeFlex: 86, ankleFlex: -4,
      ikFeet: {
        L: { pos: [0.22, 0.0, 0.42], pole: [0.24, 0.45, 0.72] },
        R: { pos: [-0.22, 0.0, 0.42], pole: [-0.24, 0.45, 0.72] },
      },
      ikHands: {
        L: { pos: [0.54, 0.86, -0.14], pole: [0.44, 0.78, -0.28] },
        R: { pos: [-0.54, 0.86, -0.14], pole: [-0.44, 0.78, -0.28] },
      },
    },
    startLabel: 'Fechado alinhado ao peitoral superior',
    peakLabel: 'Abertura reta profunda (22° cotovelo)',
    returnLabel: 'Adução em linha reta',
    startCue: 'Trajetória reta alinhada ao peitoral superior com cotovelos em 22° para fora.',
    peakCue: 'Desça amplamente abrindo o peito sem formar arco sobre a cabeça.',
  }),

  // 009 - Peck deck / voador (3-1-1-1)
  peck_deck: () => {
    const tl = parseTempoString('3-1-1-1', false);
    const shX = 0.188;
    const shY = 1.04;
    const shZ = -0.06;
    const radXZ = 0.568; // locks elbows strictly 15-20 deg at horizontal shoulder height Y=1.04
    const mk = (deg) => {
      const th = (deg * Math.PI) / 180;
      const hx = shX + radXZ * Math.cos(th);
      const hz = shZ + radXZ * Math.sin(th);
      const px = shX + 0.36 * Math.cos(th - 0.38);
      const pz = shZ + 0.36 * Math.sin(th - 0.38);
      return {
        seatPelvisY: 0.575,
        rootPos: [0, 0, -0.06], bodyPitch: -4, spineFlex: 0, neckFlex: 0, scapulaRetract: 6, scapularRhythmScale: 0.45,
        gripMode: 'neutral', fingerCurl: 0.92,
        hipFlex: 88, hipAbd: 10, kneeFlex: 88,
        ikFeet: BENCH_FEET_SEATED,
        ikHands: {
          L: { pos: [hx, shY, hz], pole: [px, shY - 0.01, pz] },
          R: { pos: [-hx, shY, hz], pole: [-px, shY - 0.01, pz] },
        },
      };
    };
    const pOpen = mk(-2);
    const pMid1 = mk(34);
    const pMid2 = mk(68);
    const pClose = mk(101);
    return {
      defaultPreset: 'top',
      durationSec: tl.durationSec,
      groundMode: 'bench_seated',
      equipment: { kind: 'peck_deck', closedTrail: true },
      trailBone: 'handR',
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'linear', pose: pOpen, phaseLabel: 'Abertura ampla horizontal (ΔY=0)', cue: 'Braços retos na altura exata dos ombros (~1,04 m), cotovelos travados em 15–20°.', activation: 0.25 },
        { t: tl.t1 * 0.5, ease: 'linear', pose: pMid1, phaseLabel: 'Adução circular horizontal', cue: 'Feche em arco horizontal mantendo o plano dos ombros sem cair para o abdômen.', activation: 0.65 },
        { t: tl.t1, ease: 'smoother', pose: pClose, phaseLabel: 'Adução frontal horizontal (1s)', cue: 'Mãos quase se tocando à frente do peito (1s), ombros baixos e cabeça encostada.', activation: 1.0 },
        { t: tl.t2, ease: 'linear', pose: pClose, phaseLabel: 'Adução frontal horizontal (1s)', cue: 'Pausa isométrica frontal antes da abertura controlada.', activation: 0.94 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.33, ease: 'linear', pose: pMid2, phaseLabel: 'Abertura controlada (3s)', cue: 'Abra em arco circular horizontal rígido durante 3s.', activation: 0.72 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.67, ease: 'linear', pose: pMid1, phaseLabel: 'Abertura controlada (3s)', cue: 'Mantenha Y constante (ΔY=0) e cotovelos em 15–20°.', activation: 0.48 },
        { t: tl.t3, ease: 'smoother', pose: pOpen, phaseLabel: 'Pausa aberta lateral (1s)', cue: 'Alongamento horizontal na linha dos ombros (1s).', activation: 0.25 },
        { t: 1.0, pose: pOpen, phaseLabel: 'Abertura ampla horizontal (ΔY=0)', cue: 'Cabeça neutra olhando para +Z.', activation: 0.25 },
      ],
    };
  },

  // 011 - Crossover na polia baixa (3-0-1-1)
  crossover_polia_baixa: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_dual', pulleyY: 0.22, towerZ: -0.10 },
    trailBone: 'handR',
    trailOffset: [-0.08, 0, 0.08],
    startPose: {
      bodyPitch: 10, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.92,
      shoulderFlex: -12, shoulderAbd: 36, elbowFlex: 22,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.22], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
    },
    peakPose: {
      bodyPitch: 10, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.90,
      shoulderFlex: 82, shoulderAbd: -8, elbowFlex: 26,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.22], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
    },
    startLabel: 'Polias baixas (Y=0,20m)',
    peakLabel: 'Elevação ao peitoral superior',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Base alternada, tronco inclinado +10° e cotovelos levemente flexionados (26°).',
    peakCue: 'Eleve as mãos em arco ascendente até a altura do peito superior/queixo.',
  }),

  // ---------------- COSTAS (5 variantes) ----------------
  // 014 - Puxada com triângulo neutra (3-0-1-1)
  puxada_triangulo: () => makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '2-1-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'cable_high', towerZ: 0.78, includeSeat: true, handProp: 'v_bar_triangle', cableTarget: 'both', closedTrail: true },
    trailOffset: [0.22, 0, 0],
    startPose: {
      bodyPitch: -8, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
      ikFeet: BENCH_FEET_SEATED,
    },
    peakPose: {
      bodyPitch: -15, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
      ikFeet: BENCH_FEET_SEATED,
    },
    gripWidth: 0.16,
    gripMode: 'neutral',
    fingerCurl: 0.92,
    elbowPoleL: [0.22, 0.88, 0.12],
    elbowPoleR: [-0.22, 0.88, 0.12],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 1.54, 0.14], p1: [0, 1.07, 0.18] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 1.07, 0.18] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 1.07, 0.18], p1: [0, 1.54, 0.14] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.54, 0.14] },
    ],
    startLabel: 'Pegada neutra no triângulo',
    peakLabel: 'Cotovelos rentes às costelas',
    returnLabel: 'Alongamento controlado (3s)',
    startCue: 'Pernas travadas, tronco inclinado -15° e pegada fechada no triângulo.',
    peakCue: 'Puxe o triângulo ao peito mantendo os cotovelos rentes às costelas sem abrir.',
  }),

  // 015 - Puxada supinada (3-0-1-1)
  puxada_supinada: () => makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '2-1-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'cable_high', towerZ: 0.78, includeSeat: true, handProp: 'cable_bar', cableTarget: 'both', closedTrail: true },
    trailOffset: [0.22, 0, 0],
    startPose: {
      bodyPitch: -6, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.90,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
      ikFeet: BENCH_FEET_SEATED,
    },
    peakPose: {
      bodyPitch: -12, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.90,
      hipFlex: 84, hipAbd: 12, kneeFlex: 84,
      ikFeet: BENCH_FEET_SEATED,
    },
    gripWidth: 0.44,
    gripMode: 'supinated',
    fingerCurl: 0.90,
    elbowPoleL: [0.24, 0.88, 0.16],
    elbowPoleR: [-0.24, 0.88, 0.16],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 1.52, 0.12], p1: [0, 1.06, 0.16] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 1.06, 0.16] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 1.06, 0.16], p1: [0, 1.52, 0.12] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 1.52, 0.12] },
    ],
    startLabel: 'Pegada supinada na largura dos ombros',
    peakLabel: 'Barra na parte superior do peito',
    returnLabel: 'Subida controlada (3s)',
    startCue: 'Antebraços supinados (+85°), X=±0,22m e joelhos travados sob o rolete.',
    peakCue: 'Traga a barra ao peito superior trazendo os cotovelos à frente do tronco.',
  }),

  // 017 - Barra fixa supinada / Chin-up (3-0-1-1)
  barra_fixa_supinada: () => makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    cameraDist: 3.25,
    cameraTargetY: 1.25,
    startsAtTop: false,
    groundMode: 'hanging',
    equipment: { kind: 'pullup_bar', closedTrail: true },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, 0.17, -0.04], bodyPitch: 0, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.94,
      hipFlex: 4, hipAbd: 6, kneeFlex: 18, ankleFlex: -12,
    },
    peakPose: {
      rootPos: [0, 0.55, -0.08], bodyPitch: -8, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.94,
      hipFlex: 8, hipAbd: 6, kneeFlex: 28, ankleFlex: -14,
    },
    gripWidth: 0.44,
    gripMode: 'supinated',
    fingerCurl: 0.94,
    elbowPoleL: [0.26, 1.56, 0.28],
    elbowPoleR: [-0.26, 1.56, 0.28],
    segmentsFn: () => [
      { t0: 0.0, t1: 1.0, ease: 'linear', type: 'hold', p0: [0, 2.08, 0.00] },
    ],
    startLabel: 'Suspensão supinada (X=±0,22m)',
    peakLabel: 'Peito próximo à barra (chin-up)',
    returnLabel: 'Descida excêntrica (3s)',
    startCue: 'Core contraído sem balanço (kipping) e pegada supinada.',
    peakCue: 'Suba levando o peito à barra mantendo as escápulas deprimidas no topo.',
  }),

  // 021 - Remada cavalinho / Barra T (3-0-1-1)
  remada_cavalinho: () => makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 't_bar_row', closedTrail: true },
    startPose: {
      rootPos: [0, -0.04, -0.08], bodyPitch: 52, spineFlex: 0, neckFlex: -18, scapulaRetract: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 58, hipAbd: 12, kneeFlex: 22, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.22, 0.06, 0.02], pole: [0.24, 0.48, 0.48] },
        R: { pos: [-0.22, 0.06, 0.02], pole: [-0.24, 0.48, 0.48] },
      },
    },
    peakPose: {
      rootPos: [0, -0.04, -0.08], bodyPitch: 52, spineFlex: 0, neckFlex: -18, scapulaRetract: 14, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 58, hipAbd: 12, kneeFlex: 22, ankleFlex: 12,
      ikFeet: {
        L: { pos: [0.22, 0.06, 0.02], pole: [0.24, 0.48, 0.48] },
        R: { pos: [-0.22, 0.06, 0.02], pole: [-0.24, 0.48, 0.48] },
      },
    },
    gripWidth: 0.22,
    gripMode: 'neutral',
    fingerCurl: 0.92,
    elbowPoleL: [0.38, 1.18, -0.34],
    elbowPoleR: [-0.38, 1.18, -0.34],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'linear', p0: [0, 0.44, 0.30], p1: [0, 0.74, 0.12] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.74, 0.12] },
      { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'linear', p0: [0, 0.74, 0.12], p1: [0, 0.44, 0.30] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.44, 0.30] },
    ],
    startLabel: 'Hip hinge 38° acima da horizontal',
    peakLabel: 'Cotovelos atrás das costas (105°)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Pivô traseiro (-Z), anilha à frente (+Z), joelhos 22° e coluna/pescoço neutros.',
    peakCue: 'Puxe até o esterno inferior recuando os cotovelos atrás da linha das costas.',
  }),

  // 022 - Remada articulada na máquina (3-0-1-1)
  remada_maquina: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'chest_supported_row', closedTrail: false },
    trailBone: 'handR',
    startPose: {
      rootPos: [0, 0, -0.14], bodyPitch: 16, spineFlex: 0, scapulaRetract: 0, scapularRhythmScale: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 82, hipAbd: 12, kneeFlex: 86,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.24], pole: [0.18, 0.45, 0.52] },
        R: { pos: [-0.16, 0.0, 0.24], pole: [-0.18, 0.45, 0.52] },
      },
      ikHands: {
        L: { pos: [0.26, 0.83, 0.50], pole: [0.32, 0.68, 0.14] },
        R: { pos: [-0.26, 0.83, 0.50], pole: [-0.32, 0.68, 0.14] },
      },
    },
    peakPose: {
      rootPos: [0, 0, -0.14], bodyPitch: 16, spineFlex: 0, scapulaRetract: 14, scapularRhythmScale: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 82, hipAbd: 12, kneeFlex: 86,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.24], pole: [0.18, 0.45, 0.52] },
        R: { pos: [-0.16, 0.0, 0.24], pole: [-0.18, 0.45, 0.52] },
      },
      ikHands: {
        L: { pos: [0.26, 0.83, 0.16], pole: [0.32, 0.68, -0.26] },
        R: { pos: [-0.26, 0.83, 0.16], pole: [-0.32, 0.68, -0.26] },
      },
    },
    startLabel: 'Peito apoiado (pegada neutra simétrica)',
    peakLabel: 'Puxada horizontal reta (ΔY=0, 1s)',
    returnLabel: 'Extensão horizontal controlada (3s)',
    startCue: 'Pega neutra simétrica nas manoplas cinzentas e cotovelos baixos.',
    peakCue: 'Puxe em linha reta para trás (-Z, ΔY=0) com simetria bilateral estrita.',
  }),

  // ---------------- OMBROS (6 variantes) ----------------
  // 028 - Desenvolvimento com halteres sentado (3-0-1-0)
  desenvolvimento_halteres: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-0',
    cameraDist: 3.05,
    cameraTargetY: 1.04,
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'bench_seated', handProp: 'dumbbells', closedTrail: false },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -4, spineFlex: 0, gripMode: 'pronated_v', fingerCurl: 0.90,
      hipFlex: 88, hipAbd: 12, kneeFlex: 88,
      ikFeet: BENCH_FEET_SEATED,
      ikHands: {
        L: { pos: [0.33, 1.17, 0.16], pole: [0.33, 0.87, 0.17] },
        R: { pos: [-0.33, 1.17, 0.16], pole: [-0.33, 0.87, 0.17] },
      },
    },
    peakPose: {
      bodyPitch: -4, spineFlex: 0, gripMode: 'pronated_v', fingerCurl: 0.90,
      hipFlex: 88, hipAbd: 12, kneeFlex: 88,
      ikFeet: BENCH_FEET_SEATED,
      ikHands: {
        L: { pos: [0.19, 1.61, 0.11], pole: [0.28, 1.33, 0.16] },
        R: { pos: [-0.19, 1.61, 0.11], pole: [-0.28, 1.33, 0.16] },
      },
    },
    startLabel: 'Halteres na altura das orelhas',
    peakLabel: 'Empurro no plano escapular (15° cotovelo)',
    returnLabel: 'Descida vertical controlada (3s)',
    startCue: 'Antebraços estritamente verticais (punhos sobre cotovelos) na linha das orelhas/maxilar.',
    peakCue: 'Empurre suavemente até ~12–15° de flexão final nos cotovelos sem bater os halteres.',
  }),

  // 029 - Desenvolvimento Arnold (3-0-2-0)
  desenvolvimento_arnold: () => {
    const tl = parseTempoString('3-0-2-0', false);
    const makeStage = (x, y, z, px, py, pz, twist) => ({
      bodyPitch: -4, spineFlex: 0, gripMode: 'twist_fk', fingerCurl: 0.90,
      forearmTwist: twist,
      hipFlex: 88, hipAbd: 12, kneeFlex: 88,
      ikFeet: BENCH_FEET_SEATED,
      ikHands: {
        L: { pos: [x, y, z], pole: [px, py, pz] },
        R: { pos: [-x, y, z], pole: [-px, py, pz] },
      },
    });
    const pStart = makeStage(0.18, 1.16, 0.25, 0.20, 0.88, 0.24, 82);
    const pOpen  = makeStage(0.38, 1.24, 0.15, 0.38, 0.92, 0.17, 0);
    const pTop   = makeStage(0.19, 1.61, 0.10, 0.28, 1.33, 0.16, -82);
    const tOpenUp = tl.t1 * 0.45;
    const tOpenDn = tl.t2 + (tl.t3 - tl.t2) * 0.55;
    return {
      defaultPreset: 'iso',
      cameraDist: 3.05,
      cameraTargetY: 1.04,
      durationSec: tl.durationSec,
      groundMode: 'bench_seated',
      equipment: { kind: 'bench_seated', handProp: 'dumbbells', closedTrail: false },
      trailBone: 'handR',
      trailOffset: [-0.04, 0, 0],
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'smoother', pose: pStart, phaseLabel: 'Supinado à frente do peito superior', cue: 'Palmas voltadas para você abaixo do queixo e cotovelos sob os punhos.', activation: 0.28 },
        { t: tOpenUp, ease: 'smoother', pose: pOpen, phaseLabel: 'Abertura externa + rotação neutra', travelLabel: 'Empurro pronado acima (15° cotovelo)', cue: 'Abra lateralmente até a linha das orelhas rodando sem cruzar a linha média.', activation: 0.72 },
        { t: tl.t1, ease: 'smoother', pose: pTop, phaseLabel: 'Empurro pronado acima (15° cotovelo)', cue: 'Empurre acima dos ombros mantendo cotovelos em 12–15° sem bater.', activation: 1.0 },
        { t: tOpenDn, ease: 'smoother', pose: pOpen, phaseLabel: 'Descida lateral controlada (3s)', cue: 'Desça com antebraços verticais até a linha das orelhas.', activation: 0.65 },
        { t: 1.0, pose: pStart, phaseLabel: 'Fechamento supinado à frente do peito', cue: 'Feche suavemente girando para supinado sem tocar no rosto.', activation: 0.28 },
      ],
    };
  },

  // 030 - Desenvolvimento na máquina (3-0-1-0)
  desenvolvimento_maquina: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-0',
    cameraDist: 3.15,
    cameraTargetY: 1.04,
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'shoulder_press_machine', closedTrail: false },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -4, spineFlex: 0, scapularRhythmScale: 0, gripMode: 'pronated_v', fingerCurl: 0.90,
      hipFlex: 88, hipAbd: 12, kneeFlex: 88,
      ikFeet: BENCH_FEET_SEATED,
      ikHands: {
        L: { pos: [0.34, 1.18, 0.15], pole: [0.34, 0.88, 0.17] },
        R: { pos: [-0.34, 1.18, 0.15], pole: [-0.34, 0.88, 0.17] },
      },
    },
    peakPose: {
      bodyPitch: -4, spineFlex: 0, scapularRhythmScale: 0, gripMode: 'pronated_v', fingerCurl: 0.90,
      hipFlex: 88, hipAbd: 12, kneeFlex: 88,
      ikFeet: BENCH_FEET_SEATED,
      ikHands: {
        L: { pos: [0.22, 1.60, 0.11], pole: [0.34, 1.33, 0.17] },
        R: { pos: [-0.22, 1.60, 0.11], pole: [-0.34, 1.33, 0.17] },
      },
    },
    startLabel: 'Manoplas na altura dos ombros/orelhas',
    peakLabel: 'Empurro guiado convergente (12–15°)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Cabeça apoiada no encosto, antebraços verticais e ombros baixos.',
    peakCue: 'Pare com cotovelos em 12–15° ligeiramente à frente da cabeça sem travar.',
  }),

  // 032 - Elevação lateral na polia (3-0-1-1)
  elevacao_lateral_polia: () => makeRepSpec({
    defaultPreset: 'front',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    activeMuscleSide: 'R',
    cameraPresetOverrides: { side: { theta: -Math.PI * 0.46 } },
    equipment: { kind: 'cable_low', towerX: 0.62, towerZ: 0.14, anchorY: 0.24, cableTarget: 'R', handProp: 'cable_handle_R' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 2, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: [6, 22], shoulderAbd: [22, -10], elbowFlex: [22, 15],
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: STAND_FEET,
      ikHands: { L: { pos: [0.22, 0.88, 0.02], pole: [0.28, 1.06, -0.10] } },
    },
    peakPose: {
      bodyPitch: 2, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: [6, 24], shoulderAbd: [22, 86], elbowFlex: [22, 15],
      hipFlex: 4, hipAbd: 8, kneeFlex: 6,
      ikFeet: STAND_FEET,
      ikHands: { L: { pos: [0.22, 0.88, 0.02], pole: [0.28, 1.06, -0.10] } },
    },
    startLabel: 'Cabo à frente da coxa (-12°)',
    peakLabel: 'Abdução na linha do ombro (90°)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Tronco vertical lateral à polia; cabo passa à frente sem tocar a coxa.',
    peakCue: 'Eleve o braço até 90° no plano escapular com cotovelo em 15°.',
  }),

  // 033 - Elevação lateral na máquina (3-0-1-1)
  elevacao_lateral_maquina: () => makeRepSpec({
    defaultPreset: 'front',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'lateral_raise_machine' },
    trailBone: 'handR',
    trailOffset: [-0.08, 0, 0.08],
    startPose: {
      bodyPitch: -4, spineFlex: 0, scapularRhythmScale: 0.25, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 16, shoulderAbd: 12, elbowFlex: 90,
      hipFlex: 88, hipAbd: 12, kneeFlex: 88,
      ikFeet: BENCH_FEET_SEATED,
    },
    peakPose: {
      bodyPitch: -4, spineFlex: 0, scapularRhythmScale: 0.25, gripMode: 'neutral', fingerCurl: 0.88,
      shoulderFlex: 16, shoulderAbd: 88, elbowFlex: 90,
      hipFlex: 88, hipAbd: 12, kneeFlex: 88,
      ikFeet: BENCH_FEET_SEATED,
    },
    startLabel: 'Antebraços a 90° nas almofadas',
    peakLabel: 'Abdução lateral (90°)',
    returnLabel: 'Controle excêntrico (3s)',
    startCue: 'Tronco fixo no encosto e cotovelos flexionados a 90° nos apoios.',
    peakCue: 'Empurre pelas almofadas até 90° sem encolher os ombros.',
  }),

  // 036 - Crucifixo inverso na máquina (3-0-1-1)
  crucifixo_inverso_maquina: () => {
    const tl = parseTempoString('3-0-1-1', false);
    const shX = 0.188;
    const shY = 1.01;
    const shZ = 0.09;
    const radXZ = 0.595; // locks elbows strictly 12-16 deg at exact shoulder Y=1.01
    const mk = (deg) => {
      const th = (deg * Math.PI) / 180;
      const hx = shX + radXZ * Math.cos(th);
      const hz = shZ + radXZ * Math.sin(th);
      const px = shX + 0.36 * Math.cos(th - 0.32);
      const pz = shZ + 0.36 * Math.sin(th - 0.32);
      return {
        rootPos: [0, 0, -0.02], bodyPitch: 8, spineFlex: 0, scapulaRetract: 6, gripMode: 'neutral_smooth', fingerCurl: 0.92,
        hipFlex: 84, hipAbd: 12, kneeFlex: 88,
        ikFeet: BENCH_FEET_SEATED,
        ikHands: {
          L: { pos: [hx, shY, hz], pole: [px, shY - 0.01, pz] },
          R: { pos: [-hx, shY, hz], pole: [-px, shY - 0.01, pz] },
        },
      };
    };
    const pStart = mk(94);
    const pMid1  = mk(60);
    const pMid2  = mk(26);
    const pOpen  = mk(-6);
    return {
      defaultPreset: 'top',
      durationSec: tl.durationSec,
      groundMode: 'bench_seated',
      equipment: { kind: 'peck_deck', reverseFacing: true, closedTrail: false },
      trailBone: 'handR',
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'linear', pose: pStart, phaseLabel: 'Braços à frente na linha dos ombros', cue: 'Manoplas à frente (cotovelos 12–15°) com peito apoiado e rosto livre.', activation: 0.25 },
        { t: tl.t1 * 0.33, ease: 'linear', pose: pMid1, phaseLabel: 'Abdução horizontal em arco', cue: 'Abra em arco circular horizontal estritamente na altura dos ombros.', activation: 0.55 },
        { t: tl.t1 * 0.67, ease: 'linear', pose: pMid2, phaseLabel: 'Abdução horizontal em arco', cue: 'Mantenha ΔY=0 e cotovelos travados em 12–15°.', activation: 0.80 },
        { t: tl.t1, ease: 'smoother', pose: pOpen, phaseLabel: 'Abdução horizontal pura (1s)', cue: 'Alinhe com os ombros mantendo cotovelos fixos em 12–15°.', activation: 1.0 },
        { t: tl.t2, ease: 'linear', pose: pOpen, phaseLabel: 'Abdução horizontal pura (1s)', cue: 'Pausa isométrica lateral sem deixar os braços caírem.', activation: 0.94 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.33, ease: 'linear', pose: pMid2, phaseLabel: 'Fechamento controlado (3s)', cue: 'Retorne suavemente mantendo ΔY=0.', activation: 0.72 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.67, ease: 'linear', pose: pMid1, phaseLabel: 'Fechamento controlado (3s)', cue: 'Braços estendidos em arco circular limpo até a frente.', activation: 0.45 },
        { t: tl.t3, ease: 'smoother', pose: pStart, phaseLabel: 'Pausa à frente (1s)', cue: 'Ombros baixos e coluna firme contra o apoio.', activation: 0.25 },
        { t: 1.0, pose: pStart, phaseLabel: 'Braços à frente na linha dos ombros', cue: 'Cotovelos fixos em 12–15° o tempo todo.', activation: 0.25 },
      ],
    };
  },

  // ---------------- BÍCEPS & ANTEBRAÇO (5 variantes) ----------------
  // 039 - Rosca alternada com halteres (3-0-1-1 por lado, alternada)
  rosca_alternada_halteres: () => makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 6.8,
    tempoStr: '3-0-1-1',
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    frames: [
      { t: 0.0, ease: 'smoother', pose: { gripMode: 'twist_fk', fingerCurl: 0.88, shoulderFlex: 2, shoulderAbd: 15, elbowFlex: [5, 5], forearmTwist: [0, 0], ikFeet: STAND_FEET }, phaseLabel: 'Base neutra', cue: 'Halteres laterais em pegada neutra; tronco imóvel.', activation: 0.25 },
      { t: 0.22, ease: 'smoother', pose: { gripMode: 'twist_fk', fingerCurl: 0.88, shoulderFlex: [4, 2], shoulderAbd: 15, elbowFlex: [134, 6], forearmTwist: [84, 0], ikFeet: STAND_FEET }, phaseLabel: 'Pico esquerdo supinado', cue: 'Suba supinando o antebraço até +85° enquanto o direito aguarda embaixo.', activation: 1.0 },
      { t: 0.32, ease: 'smoother', pose: { gripMode: 'twist_fk', fingerCurl: 0.88, shoulderFlex: [4, 2], shoulderAbd: 15, elbowFlex: [134, 6], forearmTwist: [84, 0], ikFeet: STAND_FEET }, phaseLabel: 'Pausa esquerda (1s)', cue: 'Segure 1s no topo mantendo o cotovelo junto às costelas.', activation: 0.94 },
      { t: 0.50, ease: 'smoother', pose: { gripMode: 'twist_fk', fingerCurl: 0.88, shoulderFlex: 2, shoulderAbd: 15, elbowFlex: [8, 8], forearmTwist: [4, 4], ikFeet: STAND_FEET }, phaseLabel: 'Transição alternada', cue: 'Quando um braço termina a descida, o oposto inicia a subida.', activation: 0.35 },
      { t: 0.72, ease: 'smoother', pose: { gripMode: 'twist_fk', fingerCurl: 0.88, shoulderFlex: [2, 4], shoulderAbd: 15, elbowFlex: [6, 134], forearmTwist: [0, 84], ikFeet: STAND_FEET }, phaseLabel: 'Pico direito supinado', cue: 'Flexão completa com supinação progressiva 0° → +85°.', activation: 1.0 },
      { t: 0.82, ease: 'smoother', pose: { gripMode: 'twist_fk', fingerCurl: 0.88, shoulderFlex: [2, 4], shoulderAbd: 15, elbowFlex: [6, 134], forearmTwist: [0, 84], ikFeet: STAND_FEET }, phaseLabel: 'Pausa direita (1s)', cue: 'Sem balanço de ombros.', activation: 0.94 },
      { t: 1.0, pose: { gripMode: 'twist_fk', fingerCurl: 0.88, shoulderFlex: 2, shoulderAbd: 15, elbowFlex: [5, 5], forearmTwist: [0, 0], ikFeet: STAND_FEET }, phaseLabel: 'Base neutra', cue: 'Alternância fluida e controlada.', activation: 0.25 },
    ],
  }),

  // 043 - Rosca concentrada (3-0-1-1)
  rosca_concentrada: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    activeMuscleSide: 'R',
    equipment: { kind: 'bench_seated', noBackrest: true, handProp: 'dumbbell_R' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 38, spineFlex: 2, gripMode: { L: 'neutral', R: 'supinated' }, fingerCurl: 0.90,
      shoulderFlex: [0, 42], shoulderAbd: [0, -2], elbowFlex: [0, 8],
      hipFlex: 112, hipAbd: 28, kneeFlex: 86,
      ikFeet: {
        L: { pos: [0.34, 0.0, 0.32], pole: [0.36, 0.45, 0.60] },
        R: { pos: [-0.34, 0.0, 0.32], pole: [-0.36, 0.45, 0.60] },
      },
      ikHands: {
        L: { pos: [0.22, 0.65, 0.16], pole: [0.34, 0.68, -0.06], targetIsWrist: true },
      },
    },
    peakPose: {
      bodyPitch: 38, spineFlex: 2, gripMode: { L: 'neutral', R: 'supinated' }, fingerCurl: 0.90,
      shoulderFlex: [0, 42], shoulderAbd: [0, -2], elbowFlex: [0, 134],
      hipFlex: 112, hipAbd: 28, kneeFlex: 86,
      ikFeet: {
        L: { pos: [0.34, 0.0, 0.32], pole: [0.36, 0.45, 0.60] },
        R: { pos: [-0.34, 0.0, 0.32], pole: [-0.36, 0.45, 0.60] },
      },
      ikHands: {
        L: { pos: [0.22, 0.65, 0.16], pole: [0.34, 0.68, -0.06], targetIsWrist: true },
      },
    },
    startLabel: 'Tríceps direito na face medial da coxa',
    peakLabel: 'Contração unilateral isolada (134°)',
    returnLabel: 'Descida controlada entre as pernas',
    startCue: 'Pernas abertas em V, mão esquerda apoiada na coxa e tríceps direito na parte interna da coxa.',
    peakCue: 'Suba apenas pelo cotovelo entre as pernas sem desencostar o braço ou tocar o joelho.',
  }),

  // 044 - Rosca na polia baixa (3-0-1-1)
  rosca_polia_baixa: () => makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_low', towerZ: 0.85, anchorY: 0.22, handProp: 'cable_bar', closedTrail: false },
    trailOffset: [0.34, 0, 0],
    startPose: {
      bodyPitch: 2, spineFlex: 0, gripMode: 'supinated', fingerCurl: 0.94,
      ikFeet: STAND_FEET,
    },
    gripWidth: 0.44,
    gripMode: 'supinated',
    fingerCurl: 0.94,
    elbowPoleL: [0.24, 1.08, -0.28],
    elbowPoleR: [-0.24, 1.08, -0.28],
    segmentsFn: (tl) => {
      const piv = [0, 1.12, 0.02];
      const rad = 0.31;
      const d0 = 10;
      const d1 = 132;
      const pAt = (deg) => [0, piv[1] - rad * Math.cos((deg * Math.PI) / 180), piv[2] + rad * Math.sin((deg * Math.PI) / 180)];
      return [
        { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'arc', pivot: piv, radius: rad, startDeg: d0, endDeg: d1, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: pAt(d1) },
        { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'arc', pivot: piv, radius: rad, startDeg: d1, endDeg: d0, axisU: [0, -1, 0], axisV: [0, 0, 1] },
      ];
    },
    startLabel: 'Tensão constante no cabo',
    peakLabel: 'Contração na polia (135°)',
    returnLabel: 'Descida resistindo (3s)',
    startCue: 'Cotovelos fixos ao lado das costelas e tensão constante sem encostar os pesos.',
    peakCue: 'Puxe mantendo os punhos neutros e ombros estáveis.',
  }),

  // 046 - Rosca punho invertida / extensão dorsal (2-0-1-1)
  rosca_punho_invertida: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '2-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'bench_seated', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 24, spineFlex: 4, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: 38, shoulderAbd: 12, elbowFlex: 75, wristFlex: -40,
      hipFlex: 114, hipAbd: 12, kneeFlex: 84, ankleFlex: 0,
      ikFeet: BENCH_FEET_SEATED,
    },
    peakPose: {
      bodyPitch: 24, spineFlex: 4, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: 38, shoulderAbd: 12, elbowFlex: 75, wristFlex: 55,
      hipFlex: 114, hipAbd: 12, kneeFlex: 84, ankleFlex: 0,
      ikFeet: BENCH_FEET_SEATED,
    },
    startLabel: 'Punho flexionado (-40°)',
    peakLabel: 'Extensão dorsal (+55°)',
    returnLabel: 'Descida controlada (2s)',
    startCue: 'Antebraços pronados apoiados nas coxas; movimento isolado nos punhos.',
    peakCue: 'Eleve o dorso das mãos (+55°) mantendo os antebraços imóveis.',
  }),

  // 047 - Rosca inversa com barra (3-0-1-1)
  rosca_inversa: () => makeBarRepSpec({
    defaultPreset: 'iso',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'ez_bar', closedTrail: false },
    trailOffset: [0.34, 0, 0],
    startPose: {
      bodyPitch: 0, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.94,
      ikFeet: STAND_FEET,
    },
    gripWidth: 0.48,
    gripMode: 'bar_locked',
    fingerCurl: 0.94,
    elbowPoleL: [0.24, 1.08, -0.28],
    elbowPoleR: [-0.24, 1.08, -0.28],
    segmentsFn: (tl) => {
      const piv = [0, 1.12, 0.02];
      const rad = 0.31;
      const d0 = 8;
      const d1 = 128;
      const pAt = (deg) => [0, piv[1] - rad * Math.cos((deg * Math.PI) / 180), piv[2] + rad * Math.sin((deg * Math.PI) / 180)];
      return [
        { t0: 0.0, t1: tl.t1, ease: 'concentric', type: 'arc', pivot: piv, radius: rad, startDeg: d0, endDeg: d1, axisU: [0, -1, 0], axisV: [0, 0, 1] },
        { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: pAt(d1) },
        { t0: tl.t2, t1: tl.t3, ease: 'eccentric', type: 'arc', pivot: piv, radius: rad, startDeg: d1, endDeg: d0, axisU: [0, -1, 0], axisV: [0, 0, 1] },
      ];
    },
    startLabel: 'Pegada pronada (-85°)',
    peakLabel: 'Flexão pronada (130°)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Mantenha os punhos alinhados ao antebraço sem dobrar para trás.',
    peakCue: 'Braços junto ao tronco subindo em pegada pronada firme.',
  }),

  // ---------------- TRÍCEPS (4 variantes) ----------------
  // 050 - Tríceps pulley com corda (3-0-1-1)
  triceps_pulley_corda: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '2-1-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_high', towerZ: 0.72, handProp: 'cable_rope', cableTarget: 'split' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 12, hipAbd: 8, kneeFlex: 14, ankleFlex: 6,
      ikFeet: STAND_FEET,
      ikHands: {
        L: { pos: [0.11, 1.18, 0.36], pole: [0.22, 1.08, -0.18] },
        R: { pos: [-0.11, 1.18, 0.36], pole: [-0.22, 1.08, -0.18] },
      },
    },
    peakPose: {
      bodyPitch: 10, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      hipFlex: 12, hipAbd: 8, kneeFlex: 14, ankleFlex: 6,
      ikFeet: STAND_FEET,
      ikHands: {
        L: { pos: [0.24, 0.84, 0.14], pole: [0.22, 1.08, -0.18] },
        R: { pos: [-0.24, 0.84, 0.14], pole: [-0.22, 1.08, -0.18] },
      },
    },
    startLabel: 'Corda no alto (110°)',
    peakLabel: 'Abertura lateral das pontas (5°)',
    returnLabel: 'Subida resistida (3s)',
    startCue: 'Cotovelos travados ao lado das costelas e pegada neutra na corda.',
    peakCue: 'Estenda totalmente abrindo as pontas da corda ao lado das coxas.',
  }),

  // 052 - Tríceps testa com halteres (3-0-1-0)
  triceps_testa_halteres: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-0',
    startsAtTop: true,
    groundMode: 'bench_flat',
    equipment: { kind: 'bench_flat', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: -90, spineFlex: -4, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 102, shoulderAbd: 12, shoulderRot: 0, elbowFlex: 6,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
      ikFeet: BENCH_FEET_FLAT,
    },
    peakPose: {
      bodyPitch: -90, spineFlex: -4, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 102, shoulderAbd: 14, shoulderRot: 0, elbowFlex: 114,
      hipFlex: -8, hipAbd: 20, kneeFlex: 88, ankleFlex: -4,
      ikFeet: BENCH_FEET_FLAT,
    },
    startLabel: 'Halteres paralelos no topo',
    peakLabel: 'Halteres ao lado das orelhas (115°)',
    returnLabel: 'Extensão de tríceps',
    startCue: 'Pegada neutra (palmas frente a frente) e braços inclinados a 100°.',
    peakCue: 'Mantenha os halteres paralelos descendo ao lado das orelhas sem tocar os ombros.',
  }),

  // 054 - Tríceps francês na polia com corda (3-0-1-0)
  triceps_frances_polia: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-0',
    cameraDist: 3.12,
    cameraTargetY: 1.04,
    startsAtTop: false,
    groundMode: 'feet',
    equipment: { kind: 'cable_mid', towerZ: -0.78, anchorY: 1.56, handProp: 'cable_rope', cableTarget: 'split' },
    trailBone: 'handR',
    startPose: {
      bodyPitch: 24, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 158, shoulderAbd: 14, elbowFlex: 118,
      hipFlex: 20, hipAbd: 8, kneeFlex: 14,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.24], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
    },
    peakPose: {
      bodyPitch: 24, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 158, shoulderAbd: 14, elbowFlex: 6,
      hipFlex: 20, hipAbd: 8, kneeFlex: 14,
      ikFeet: {
        L: { pos: [0.16, 0.0, 0.24], pole: [0.18, 0.45, 0.62] },
        R: { pos: [-0.16, 0.0, -0.14], pole: [-0.18, 0.45, 0.25] },
      },
    },
    startLabel: 'Corda atrás da cabeça (120°)',
    peakLabel: 'Extensão diagonal à frente (5°)',
    returnLabel: 'Retorno controlado (3s)',
    startCue: 'De costas para a polia, tronco +30° e coluna neutra fixa.',
    peakCue: 'Estenda à frente acima da cabeça mantendo os cotovelos fechados.',
  }),

  // 056 - Tríceps no banco (3-0-1-0)
  triceps_banco: () => makeRepSpec({
    defaultPreset: 'iso',
    cameraDist: 3.15,
    cameraTargetY: 0.52,
    tempo: '3-0-1-0',
    startsAtTop: true,
    groundMode: 'manual',
    equipment: { kind: 'bench_flat', crosswise: true, benchOffsetZ: -0.25, closedTrail: false },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.42, 0.07], bodyPitch: 6, spineFlex: 0, scapularRhythmScale: 0, gripMode: 'flat_bench_forward', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.14, 0.02, 0.93], pole: [0.15, 0.24, 0.50], flat: false, toeForward: [0, 0.78, 0.62] },
        R: { pos: [-0.14, 0.02, 0.93], pole: [-0.15, 0.24, 0.50], flat: false, toeForward: [0, 0.78, 0.62] },
      },
      ikHands: {
        L: { pos: [0.22, 0.455, -0.09], pole: [0.22, 0.58, -0.52], targetIsWrist: true },
        R: { pos: [-0.22, 0.455, -0.09], pole: [-0.22, 0.58, -0.52], targetIsWrist: true },
      },
    },
    peakPose: {
      rootPos: [0, -0.66, 0.07], bodyPitch: 6, spineFlex: 0, scapularRhythmScale: 0, gripMode: 'flat_bench_forward', fingerCurl: 0.0,
      ikFeet: {
        L: { pos: [0.14, 0.02, 0.93], pole: [0.15, 0.22, 0.50], flat: false, toeForward: [0, 0.78, 0.62] },
        R: { pos: [-0.14, 0.02, 0.93], pole: [-0.15, 0.22, 0.50], flat: false, toeForward: [0, 0.78, 0.62] },
      },
      ikHands: {
        L: { pos: [0.22, 0.455, -0.09], pole: [0.22, 0.58, -0.52], targetIsWrist: true },
        R: { pos: [-0.22, 0.455, -0.09], pole: [-0.22, 0.58, -0.52], targetIsWrist: true },
      },
    },
    startLabel: 'Quadril suspenso junto ao banco',
    eccentricLabel: 'Descida vertical a 90° (3s)',
    peakLabel: 'Flexão de 90° (cotovelos em -Z)',
    returnLabel: 'Subida firme estendendo',
    startCue: 'Banco transversal; dedos apontados para +Z envolvendo a borda e calcanhares fixos no solo.',
    peakCue: 'Desça 24–26 cm verticalmente rente ao banco levando os cotovelos para trás (-Z).',
  }),

  // ---------------- QUADRÍCEPS (7 variantes) ----------------
  // 059 - Agachamento no Smith (3-1-1-0)
  agachamento_smith: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'smith_machine', handProp: 'barbell_back' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.01, -0.02], bodyPitch: 2, spineFlex: 0, pinHandsToBackBar: true, backBarGripHalfW: 0.37, gripMode: 'bar_locked', fingerCurl: 0.94,
      hipFlex: 4, hipAbd: 12, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.18, 0.0, 0.14], pole: [0.22, 0.45, 0.58] },
        R: { pos: [-0.18, 0.0, 0.14], pole: [-0.22, 0.45, 0.58] },
      },
    },
    peakPose: {
      rootPos: [0, -0.39, -0.02], bodyPitch: 14, spineFlex: 0, pinHandsToBackBar: true, backBarGripHalfW: 0.37, gripMode: 'bar_locked', fingerCurl: 0.94,
      ikFeet: {
        L: { pos: [0.18, 0.0, 0.14], pole: [0.22, 0.45, 0.60] },
        R: { pos: [-0.18, 0.0, 0.14], pole: [-0.22, 0.45, 0.60] },
      },
    },
    startLabel: 'Pés 15 cm à frente da guia',
    peakLabel: 'Agachamento guiado (115°)',
    returnLabel: 'Subida vertical na guia',
    startCue: 'Pés 0,15m à frente da linha da barra e coluna neutra.',
    peakCue: 'Desça 3s sem retroversão pélvica mantendo a barra na guia vertical.',
  }),

  // 060 - Agachamento Hack (3-1-1-0)
  agachamento_hack: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'manual',
    equipment: { kind: 'hack_squat', closedTrail: false },
    trailBone: 'pelvis',
    trailOffset: [0.42, 0, 0],
    startPose: {
      rootPos: [0, 0.02, -0.12], bodyPitch: -45, spineFlex: 0, neckFlex: 10, gripMode: 'neutral', fingerCurl: 0.96,
      ikHands: {
        L: { pos: [0.27, 1.34, -0.31], pole: [0.34, 1.02, -0.26] },
        R: { pos: [-0.27, 1.34, -0.31], pole: [-0.34, 1.02, -0.26] },
      },
      ikFeet: {
        L: { pos: [0.18, 0.21, 0.43], pole: [0.20, 0.56, 0.68], flat: false, toeForward: [0, 0.707, 0.707] },
        R: { pos: [-0.18, 0.21, 0.43], pole: [-0.20, 0.56, 0.68], flat: false, toeForward: [0, 0.707, 0.707] },
      },
    },
    peakPose: {
      rootPos: [0, -0.32, 0.22], bodyPitch: -45, spineFlex: 0, neckFlex: 10, gripMode: 'neutral', fingerCurl: 0.96,
      ikHands: {
        L: { pos: [0.27, 1.00, 0.03], pole: [0.34, 0.68, 0.08] },
        R: { pos: [-0.27, 1.00, 0.03], pole: [-0.34, 0.68, 0.08] },
      },
      ikFeet: {
        L: { pos: [0.18, 0.21, 0.43], pole: [0.20, 0.52, 0.86], flat: false, toeForward: [0, 0.707, 0.707] },
        R: { pos: [-0.18, 0.21, 0.43], pole: [-0.20, 0.52, 0.86], flat: false, toeForward: [0, 0.707, 0.707] },
      },
    },
    startLabel: 'Extensão segura (8–10°)',
    eccentricLabel: 'Descida paralela aos trilhos 45° (3s)',
    peakLabel: 'Flexão profunda no Hack (118°, 1s)',
    returnLabel: 'Empurre nos trilhos 45°',
    startCue: 'Costas/glúteos colados ao carrinho e mãos travadas nas pegas das almofadas.',
    peakCue: 'Deslize estritamente paralelo aos trilhos 45° mantendo calcanhares planos na placa.',
  }),

  // 061 - Agachamento frontal / Front Squat (3-1-1-0)
  agachamento_frontal: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell_front', closedTrail: false },
    trailBone: 'barMid',
    trailOffset: [0.58, 0, 0.22],
    startPose: {
      bodyPitch: 4, spineFlex: 0, scapularRhythmScale: 0.55,
      gripMode: 'bar_locked', fingerCurl: 0.88,
      hipFlex: 4, hipAbd: 12, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.19, 0.0, 0.04], pole: [0.24, 0.45, 0.55] },
        R: { pos: [-0.19, 0.0, 0.04], pole: [-0.24, 0.45, 0.55] },
      },
      ikHands: {
        L: { pos: [0.26, 1.42, 0.205], pole: [0.26, 1.38, 0.56] },
        R: { pos: [-0.26, 1.42, 0.205], pole: [-0.26, 1.38, 0.56] },
      },
    },
    peakPose: {
      rootPos: [0, -0.45, -0.06],
      bodyPitch: 10, spineFlex: 0, scapularRhythmScale: 0.55,
      gripMode: 'bar_locked', fingerCurl: 0.88,
      ikFeet: {
        L: { pos: [0.19, 0.0, 0.04], pole: [0.26, 0.45, 0.60] },
        R: { pos: [-0.19, 0.0, 0.04], pole: [-0.26, 0.45, 0.60] },
      },
      ikHands: {
        L: { pos: [0.26, 0.96, 0.196], pole: [0.26, 0.92, 0.55] },
        R: { pos: [-0.26, 0.96, 0.196], pole: [-0.26, 0.92, 0.55] },
      },
    },
    startLabel: 'Front rack (cotovelos altos em +Z)',
    eccentricLabel: 'Descida vertical mantendo cotovelos altos (3s)',
    peakLabel: 'Agachamento vertical profundo (125°, 1s)',
    returnLabel: 'Subida mantendo barra nos deltoides',
    startCue: 'Barra apoiada nos deltoides anteriores abaixo do queixo com mãos simétricas sob a barra.',
    peakCue: 'Úmeros quase paralelos ao chão em +Z do início ao fim sem deixar o tronco tombar.',
  }),

  // 062 - Agachamento taça / Goblet (3-1-1-0)
  agachamento_taca: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'kettlebell' },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: 4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 40, shoulderAbd: 10, shoulderRot: -16, elbowFlex: 114,
      hipFlex: 4, hipAbd: 14, kneeFlex: 6,
      ikFeet: {
        L: { pos: [0.22, 0.0, 0.04], pole: [0.28, 0.45, 0.56] },
        R: { pos: [-0.22, 0.0, 0.04], pole: [-0.28, 0.45, 0.56] },
      },
    },
    peakPose: {
      rootPos: [0, -0.45, -0.08],
      bodyPitch: 12, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      shoulderFlex: 42, shoulderAbd: 10, shoulderRot: -16, elbowFlex: 114,
      ikFeet: {
        L: { pos: [0.22, 0.0, 0.04], pole: [0.30, 0.45, 0.58] },
        R: { pos: [-0.22, 0.0, 0.04], pole: [-0.30, 0.45, 0.58] },
      },
    },
    startLabel: 'Carga junto ao esterno',
    peakLabel: 'Agachamento taça profundo',
    returnLabel: 'Subida vertical firme',
    startCue: 'Kettlebell ou halter vertical junto ao esterno.',
    peakCue: 'Cotovelos descem por dentro dos joelhos na base sem colisão.',
  }),

  // 064 - Leg press horizontal (3-1-1-0)
  leg_press_horizontal: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'manual',
    equipment: { kind: 'leg_press_horizontal' },
    trailBone: 'pelvis',
    trailOffset: [0.36, 0, 0],
    startPose: {
      rootPos: [0, -0.38, -0.19], bodyPitch: -12, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      ikHands: {
        L: { pos: [0.28, 0.51, -0.17], pole: [0.32, 0.46, -0.41] },
        R: { pos: [-0.28, 0.51, -0.17], pole: [-0.32, 0.46, -0.41] },
      },
      ikFeet: {
        L: { pos: [0.18, 0.48, 0.68], pole: [0.20, 0.84, 0.28], flat: false, toeForward: [0, 1, 0] },
        R: { pos: [-0.18, 0.48, 0.68], pole: [-0.20, 0.84, 0.28], flat: false, toeForward: [0, 1, 0] },
      },
    },
    peakPose: {
      rootPos: [0, -0.38, 0.18], bodyPitch: -12, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
      ikHands: {
        L: { pos: [0.28, 0.51, 0.20], pole: [0.32, 0.46, -0.04] },
        R: { pos: [-0.28, 0.51, 0.20], pole: [-0.32, 0.46, -0.04] },
      },
      ikFeet: {
        L: { pos: [0.18, 0.48, 0.68], pole: [0.20, 0.94, 0.34], flat: false, toeForward: [0, 1, 0] },
        R: { pos: [-0.18, 0.48, 0.68], pole: [-0.20, 0.94, 0.34], flat: false, toeForward: [0, 1, 0] },
      },
    },
    startLabel: 'Extensão segura (12°)',
    peakLabel: 'Flexão horizontal (108°)',
    returnLabel: 'Empurre horizontal do assento (ΔY=0)',
    startCue: 'Costas coladas ao encosto, mãos nas alças e solas inteiras no centro da placa.',
    peakCue: 'Carro desliza horizontalmente (ΔY=0) até ~108° sem valgo nos joelhos.',
  }),

  // 067 - Passada caminhando (contínuo)
  passada_caminhando: () => makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 2.8,
    tempoStr: 'cycle-walking-lunge',
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'pelvis',
    frames: [
      {
        t: 0.0, ease: 'smoother',
        pose: {
          rootPos: [0, -0.02, 0.0], bodyPitch: 2, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
          shoulderFlex: 2, shoulderAbd: 16, elbowFlex: 6,
          ikFeet: {
            L: { pos: [0.15, 0.0, 0.14], pole: [0.16, 0.45, 0.52] },
            R: { pos: [-0.15, 0.0, -0.08], pole: [-0.16, 0.45, 0.30] },
          },
        },
        phaseLabel: 'Passagem neutra',
        cue: 'Pelve nivelada no plano frontal e coluna neutra vertical.',
        activation: 0.35,
      },
      {
        t: 0.25, ease: 'smoother',
        pose: {
          rootPos: [0, -0.32, -0.02], bodyPitch: 4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
          shoulderFlex: 4, shoulderAbd: 16, elbowFlex: 6,
          ikFeet: {
            L: { pos: [0.15, 0.0, 0.44], pole: [0.16, 0.42, 0.68] },
            R: { pos: [-0.15, 0.02, -0.44], pole: [-0.16, 0.15, -0.12], flat: false, toeForward: [0, -0.5, 0.86] },
          },
        },
        phaseLabel: 'Afundo esquerdo (95°)',
        cue: 'Desça verticalmente sem inclinar o tronco nem deixar o quadril cair de lado.',
        activation: 1.0,
      },
      {
        t: 0.50, ease: 'smoother',
        pose: {
          rootPos: [0, -0.02, 0.0], bodyPitch: 2, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
          shoulderFlex: 2, shoulderAbd: 16, elbowFlex: 6,
          ikFeet: {
            L: { pos: [0.15, 0.0, -0.08], pole: [0.16, 0.45, 0.30] },
            R: { pos: [-0.15, 0.0, 0.14], pole: [-0.16, 0.45, 0.52] },
          },
        },
        phaseLabel: 'Impulso e troca de passada',
        cue: 'Empurre pelo calcanhar dianteiro avançando para a próxima passada.',
        activation: 0.45,
      },
      {
        t: 0.75, ease: 'smoother',
        pose: {
          rootPos: [0, -0.32, -0.02], bodyPitch: 4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
          shoulderFlex: 4, shoulderAbd: 16, elbowFlex: 6,
          ikFeet: {
            L: { pos: [0.15, 0.02, -0.44], pole: [0.16, 0.15, -0.12], flat: false, toeForward: [0, -0.5, 0.86] },
            R: { pos: [-0.15, 0.0, 0.44], pole: [-0.16, 0.42, 0.68] },
          },
        },
        phaseLabel: 'Afundo direito (95°)',
        cue: 'Joelho traseiro próximo ao chão com controle.',
        activation: 1.0,
      },
      {
        t: 1.0,
        pose: {
          rootPos: [0, -0.02, 0.0], bodyPitch: 2, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.90,
          shoulderFlex: 2, shoulderAbd: 16, elbowFlex: 6,
          ikFeet: {
            L: { pos: [0.15, 0.0, 0.14], pole: [0.16, 0.45, 0.52] },
            R: { pos: [-0.15, 0.0, -0.08], pole: [-0.16, 0.45, 0.30] },
          },
        },
        phaseLabel: 'Passagem neutra',
        cue: 'Postura vertical contínua.',
        activation: 0.35,
      },
    ],
  }),

  // 069 - Sissy squat (3-0-1-0)
  sissy_squat: () => {
    const tl = parseTempoString('3-0-1-0', true);
    const sharedArms = {
      spineFlex: 0, gripMode: 'natural', fingerCurl: 0.15,
      shoulderFlex: 20, shoulderAbd: -12, shoulderRot: -64, elbowFlex: 128,
    };
    const pTop = {
      ...sharedArms,
      rootPos: [0, 0.01, 0.00], bodyPitch: 0, neckFlex: 0,
      ikFeet: {
        L: { pos: [0.14, 0.01, 0.08], pole: [0.14, 0.46, 0.48] },
        R: { pos: [-0.14, 0.01, 0.08], pole: [-0.14, 0.46, 0.48] },
      },
    };
    const pMid = {
      ...sharedArms,
      rootPos: [0, -0.15, -0.30], bodyPitch: -42, neckFlex: 8,
      ikFeet: {
        L: { pos: [0.14, 0.01, 0.08], pole: [0.14, 0.45, 0.50] },
        R: { pos: [-0.14, 0.01, 0.08], pole: [-0.14, 0.45, 0.50] },
      },
    };
    const pBot = {
      ...sharedArms,
      rootPos: [0, -0.49, -0.38], bodyPitch: -76, neckFlex: 16,
      ikFeet: {
        L: { pos: [0.14, 0.01, 0.08], pole: [0.14, 0.44, 0.52] },
        R: { pos: [-0.14, 0.01, 0.08], pole: [-0.14, 0.44, 0.52] },
      },
    };
    return {
      defaultPreset: 'side',
      durationSec: tl.durationSec,
      groundMode: 'feet',
      equipment: { kind: 'sissy_squat_bench', closedTrail: false },
      trailBone: 'pelvis',
      trailOffset: [-0.30, 0, -0.10],
      tempo: tl,
      keyframes: [
        { t: 0.0, ease: 'linear', pose: pTop, phaseLabel: 'Postura ereta (canelas travadas no suporte)', travelLabel: 'Descida em prancha reta (3s)', cue: 'Pés planos, rolo frontal no dorso dos pés, braços cruzados no peito e joelhos quase retos.', activation: 0.25 },
        { t: tl.t1 * 0.5, ease: 'linear', pose: pMid, phaseLabel: 'Descida em prancha reta (3s)', cue: 'Pivoteie rigidamente nos joelhos mantendo quadril em 0°.', activation: 0.65 },
        { t: tl.t1, ease: 'smoother', pose: pBot, phaseLabel: 'Flexão Sissy (105°–110°) com quadril estendido', travelLabel: 'Extensão pelos quadríceps', cue: 'Joelhos→quadris→ombros em prancha reta rígida com queixo recolhido.', activation: 1.0 },
        { t: tl.t2 + (tl.t3 - tl.t2) * 0.5, ease: 'linear', pose: pMid, phaseLabel: 'Extensão pelos quadríceps', cue: 'Suba mantendo arco circular limpo nos joelhos.', activation: 0.62 },
        { t: 1.0, pose: pTop, phaseLabel: 'Postura ereta (canelas travadas no suporte)', cue: 'Retorne até extensão segura (5–8°).', activation: 0.25 },
      ],
    };
  },

  // ---------------- POSTERIOR E GLÚTEOS (6 variantes) ----------------
  // 071 - Stiff com halteres (3-1-1-0)
  stiff_halteres: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'dumbbells' },
    trailBone: 'handR',
    startPose: {
      rootPos: [0, -0.01, 0.0], bodyPitch: 2, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: 4, shoulderAbd: 14, elbowFlex: 4,
      ikFeet: {
        L: { pos: [0.125, 0.0, 0.04], pole: [0.135, 0.45, 0.48] },
        R: { pos: [-0.125, 0.0, 0.04], pole: [-0.135, 0.45, 0.48] },
      },
    },
    peakPose: {
      rootPos: [0, -0.06, -0.15], bodyPitch: 76, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
      shoulderFlex: 70, shoulderAbd: 12, elbowFlex: 4,
      ikFeet: {
        L: { pos: [0.125, 0.0, 0.04], pole: [0.135, 0.45, 0.42] },
        R: { pos: [-0.125, 0.0, 0.04], pole: [-0.135, 0.45, 0.42] },
      },
    },
    startLabel: 'Halteres à frente das coxas',
    peakLabel: 'Flexão pura de quadril (85°)',
    returnLabel: 'Extensão pelo glúteo',
    startCue: 'Joelhos quase estendidos (10°), coluna neutra e braços pendentes.',
    peakCue: 'Halteres acompanham linha vertical rente às coxas e canelas.',
  }),

  // 072 - Levantamento terra romeno / RDL (3-1-1-0)
  terra_romeno: () => makeBarRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell', closedTrail: true },
    startPose: {
      rootPos: [0, -0.02, 0.0], bodyPitch: 2, spineFlex: 0, scapulaRetract: 8, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikFeet: {
        L: { pos: [0.145, 0.0, 0.04], pole: [0.155, 0.45, 0.50] },
        R: { pos: [-0.145, 0.0, 0.04], pole: [-0.155, 0.45, 0.50] },
      },
    },
    peakPose: {
      rootPos: [0, -0.05, -0.11], bodyPitch: 58, spineFlex: 0, scapulaRetract: 8, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikFeet: {
        L: { pos: [0.145, 0.0, 0.04], pole: [0.155, 0.45, 0.52] },
        R: { pos: [-0.145, 0.0, 0.04], pole: [-0.155, 0.45, 0.52] },
      },
    },
    gripWidth: 0.54,
    gripMode: 'bar_locked',
    fingerCurl: 0.92,
    elbowPoleL: [0.24, 0.95, -0.35],
    elbowPoleR: [-0.24, 0.95, -0.35],
    segmentsFn: (tl) => [
      { t0: 0.0, t1: tl.t1, ease: 'eccentric', type: 'quad', p0: [0, 0.80, 0.14], ctrl: [0, 0.68, 0.22], p1: [0, 0.50, 0.23] },
      { t0: tl.t1, t1: tl.t2, ease: 'smoother', type: 'hold', p0: [0, 0.50, 0.23] },
      { t0: tl.t2, t1: tl.t3, ease: 'concentric', type: 'quad', p0: [0, 0.50, 0.23], ctrl: [0, 0.68, 0.22], p1: [0, 0.80, 0.14] },
      { t0: tl.t3, t1: 1.0, ease: 'smoother', type: 'hold', p0: [0, 0.80, 0.14] },
    ],
    startLabel: 'Em pé (joelhos a 15°–20°)',
    peakLabel: 'RDL abaixo dos joelhos (80°)',
    returnLabel: 'Avanço do quadril à frente',
    startCue: 'Joelhos em semiflexão fixa (18°) e escápulas retraídas.',
    peakCue: 'Recue fortemente o quadril em -Z parando logo abaixo dos joelhos com lombar neutra.',
  }),

  // 075 - Flexora unilateral em pé (3-0-1-1)
  flexora_em_pe: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'feet',
    activeMuscleSide: 'R',
    equipment: { kind: 'standing_curl_machine' },
    trailBone: 'footR',
    startPose: {
      bodyPitch: 8, spineFlex: 0, footFlat: false, gripMode: 'bar_locked', fingerCurl: 0.92,
      hipFlex: [6, 2], hipAbd: [6, 3], kneeFlex: [8, 6], ankleFlex: [0, 6],
      ikFeet: { L: { pos: [0.14, 0.0, 0.02], pole: [0.16, 0.45, 0.45] } },
      ikHands: {
        L: { pos: [0.20, 1.14, 0.28], pole: [0.26, 0.98, 0.02] },
        R: { pos: [-0.20, 1.14, 0.28], pole: [-0.26, 0.98, 0.02] },
      },
    },
    peakPose: {
      bodyPitch: 8, spineFlex: 0, footFlat: false, gripMode: 'bar_locked', fingerCurl: 0.92,
      hipFlex: [6, -2], hipAbd: [6, 3], kneeFlex: [8, 112], ankleFlex: [0, 8],
      ikFeet: { L: { pos: [0.14, 0.0, 0.02], pole: [0.16, 0.45, 0.45] } },
      ikHands: {
        L: { pos: [0.20, 1.14, 0.28], pole: [0.26, 0.98, 0.02] },
        R: { pos: [-0.20, 1.14, 0.28], pole: [-0.26, 0.98, 0.02] },
      },
    },
    startLabel: 'Perna direita suspensa estendida (6°)',
    peakLabel: 'Flexão unilateral (112°)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Mãos nas pegas frontais e fêmur apoiado contra a almofada anterior.',
    peakCue: 'Flexione apenas o joelho direito até 112° com o rolete atrás do tornozelo.',
  }),

  // 077 - Elevação pélvica na máquina (3-0-1-2)
  elevacao_pelvica_maquina: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '2-1-1-1',
    startsAtTop: false,
    groundMode: 'manual',
    equipment: { kind: 'hip_thrust_machine' },
    trailBone: 'pelvis',
    startPose: {
      rootPos: [0, -0.58, 0.00], bodyPitch: -32, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      ikHands: {
        L: { pos: [0.32, 0.54, 0.02], pole: [0.36, 0.42, -0.18] },
        R: { pos: [-0.32, 0.54, 0.02], pole: [-0.36, 0.42, -0.18] },
      },
      ikFeet: {
        L: { pos: [0.16, 0.14, 0.48], pole: [0.18, 0.50, 0.64], flat: false, toeForward: [0, 0.25, 0.97] },
        R: { pos: [-0.16, 0.14, 0.48], pole: [-0.18, 0.50, 0.64], flat: false, toeForward: [0, 0.25, 0.97] },
      },
    },
    peakPose: {
      rootPos: [0, -0.38, -0.02], bodyPitch: -88, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      ikHands: {
        L: { pos: [0.32, 0.54, 0.02], pole: [0.36, 0.42, -0.20] },
        R: { pos: [-0.32, 0.54, 0.02], pole: [-0.36, 0.42, -0.20] },
      },
      ikFeet: {
        L: { pos: [0.16, 0.14, 0.48], pole: [0.18, 0.52, 0.50], flat: false, toeForward: [0, 0.25, 0.97] },
        R: { pos: [-0.16, 0.14, 0.48], pole: [-0.18, 0.52, 0.50], flat: false, toeForward: [0, 0.25, 0.97] },
      },
    },
    startLabel: 'Cinto sobre a pelve (55°)',
    peakLabel: 'Pausa máxima de glúteos (2s)',
    returnLabel: 'Descida controlada (3s)',
    startCue: 'Pés firmes na plataforma inclinada e escápulas no encosto.',
    peakCue: 'Pausa isométrica de 1–2s com contração máxima de glúteos sem arquear a lombar.',
  }),

  // 080 - Cadeira adutora (3-0-1-1)
  cadeira_adutora: () => makeRepSpec({
    defaultPreset: 'front',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'hip_adduction' },
    trailBone: 'pelvis',
    startPose: {
      bodyPitch: -4, spineFlex: 0, hipAbdWorldY: true, gripMode: 'neutral', fingerCurl: 0.88,
      hipFlex: 90, hipAbd: 44, hipRot: 0, kneeFlex: 90,
      ikHands: {
        L: { pos: [0.28, 0.59, 0.00], pole: [0.32, 0.62, -0.24] },
        R: { pos: [-0.28, 0.59, 0.00], pole: [-0.32, 0.62, -0.24] },
      },
    },
    peakPose: {
      bodyPitch: -4, spineFlex: 0, hipAbdWorldY: true, gripMode: 'neutral', fingerCurl: 0.88,
      hipFlex: 90, hipAbd: 6, hipRot: 0, kneeFlex: 90,
      ikHands: {
        L: { pos: [0.28, 0.59, 0.00], pole: [0.32, 0.62, -0.24] },
        R: { pos: [-0.28, 0.59, 0.00], pole: [-0.32, 0.62, -0.24] },
      },
    },
    startLabel: 'Abertura horizontal (44°)',
    peakLabel: 'Adução controlada (6°)',
    returnLabel: 'Abertura resistindo (3s)',
    startCue: 'Almofadas na face interna das coxas, canelas verticais (90°) e mãos nas alças.',
    peakCue: 'Feche em bloco (coxas e canelas verticais juntas) sem bater as placas.',
  }),

  // 081 - Bom dia / Good Morning (3-1-1-0)
  bom_dia_barra: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-0',
    startsAtTop: true,
    groundMode: 'feet',
    equipment: { kind: 'none', handProp: 'barbell_back' },
    trailBone: 'barMid',
    trailOffset: [0.38, 0, 0],
    startPose: {
      rootPos: [0, -0.02, 0.0], bodyPitch: 4, spineFlex: 0, pinHandsToBackBar: true, backBarGripHalfW: 0.37, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikFeet: {
        L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.48] },
        R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.48] },
      },
    },
    peakPose: {
      rootPos: [0, -0.04, -0.10], bodyPitch: 68, spineFlex: 0, pinHandsToBackBar: true, backBarGripHalfW: 0.37, gripMode: 'bar_locked', fingerCurl: 0.92,
      ikFeet: {
        L: { pos: [0.15, 0.0, 0.04], pole: [0.16, 0.45, 0.44] },
        R: { pos: [-0.15, 0.0, 0.04], pole: [-0.16, 0.45, 0.44] },
      },
    },
    startLabel: 'Barra no trapézio (joelhos 15°)',
    peakLabel: 'Tronco quase paralelo ao solo (75°)',
    returnLabel: 'Extensão pelo posterior',
    startCue: 'Coluna neutra rígida e barra firme sobre os trapézios.',
    peakCue: 'Recue a pelve em -Z mantendo o centro de gravidade sobre o meio do pé.',
  }),

  // ---------------- PANTURRILHA (2 variantes) ----------------
  // 084 - Panturrilha no leg press (3-1-1-1)
  panturrilha_leg_press: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-1-1-1',
    startsAtTop: false,
    groundMode: 'manual',
    equipment: { kind: 'leg_press', calfMode: true, closedTrail: false },
    trailLine: [
      [0.46, 1.30, 0.16],
      [0.46, 1.345, 0.205],
      [0.46, 1.39, 0.25],
    ],
    startPose: {
      rootPos: [0, -0.42, -0.22], bodyPitch: -54, spineFlex: 0, neckFlex: 18, gripMode: 'neutral', fingerCurl: 0.96,
      hipFlex: 82, hipAbd: 10, kneeFlex: 12,
      ikFeet: {
        L: { pos: [0.15, 1.077, 0.393], targetIsFootBone: true, pole: [0.15, 0.92, -0.10], flat: false, toeForward: [0, 0.454, -0.891] },
        R: { pos: [-0.15, 1.077, 0.393], targetIsFootBone: true, pole: [-0.15, 0.92, -0.10], flat: false, toeForward: [0, 0.454, -0.891] },
      },
      ikHands: {
        L: { pos: [0.28, 0.44, -0.12], pole: [0.34, 0.24, -0.26] },
        R: { pos: [-0.28, 0.44, -0.12], pole: [-0.34, 0.24, -0.26] },
      },
    },
    peakPose: {
      rootPos: [0, -0.42, -0.22], bodyPitch: -54, spineFlex: 0, neckFlex: 18, gripMode: 'neutral', fingerCurl: 0.96,
      hipFlex: 82, hipAbd: 10, kneeFlex: 12,
      ikFeet: {
        L: { pos: [0.15, 1.077, 0.393], targetIsFootBone: true, pole: [0.15, 0.92, -0.10], flat: false, toeForward: [0, 0.985, -0.174] },
        R: { pos: [-0.15, 1.077, 0.393], targetIsFootBone: true, pole: [-0.15, 0.92, -0.10], flat: false, toeForward: [0, 0.985, -0.174] },
      },
      ikHands: {
        L: { pos: [0.28, 0.44, -0.12], pole: [0.34, 0.24, -0.26] },
        R: { pos: [-0.28, 0.44, -0.12], pole: [-0.34, 0.24, -0.26] },
      },
    },
    startLabel: 'Antepés na placa (-18° DF, calcanhares livres)',
    peakLabel: 'Flexão plantar máxima (+35° PF)',
    returnLabel: 'Alongamento lento (3s)',
    startCue: 'Antepés firmes na placa (calcanhares abaixo da borda) e joelhos fixos em 12°.',
    peakCue: 'Empurre o trenó para cima pelos antepés (+35° PF) e retorne em 3s.',
  }),

  // 085 - Panturrilha unilateral com halter no step (3-1-1-1)
  panturrilha_unilateral: () => makeRepSpec({
    defaultPreset: 'iso',
    tempo: '3-1-1-1',
    startsAtTop: false,
    groundMode: 'manual',
    activeMuscleSide: 'R',
    equipment: { kind: 'step_box', supportPost: true, handProp: 'dumbbell_R' },
    trailBone: 'footR',
    startPose: {
      rootPos: [0, 0.105, -0.14], bodyPitch: 0, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      shoulderFlex: [32, 2], shoulderAbd: [20, 14], elbowFlex: [46, 8],
      hipFlex: [4, 2], hipAbd: 5, kneeFlex: [86, 4], ankleFlex: [-10, 20],
      ikHands: {
        L: { pos: [0.34, 1.12, 0.12], pole: [0.34, 0.92, -0.08] },
      },
    },
    peakPose: {
      rootPos: [0, 0.195, -0.14], bodyPitch: 0, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      shoulderFlex: [32, 2], shoulderAbd: [20, 14], elbowFlex: [46, 8],
      hipFlex: [4, 2], hipAbd: 5, kneeFlex: [86, 4], ankleFlex: [-10, -42],
      ikHands: {
        L: { pos: [0.34, 1.12, 0.12], pole: [0.34, 0.92, -0.08] },
      },
    },
    startLabel: 'Antepé no step (-20°)',
    peakLabel: 'Elevação unilateral (+45°)',
    returnLabel: 'Descida completa (3s)',
    startCue: 'Perna oposta flexionada atrás, mão esquerda no apoio e haltere na direita.',
    peakCue: 'Mantenha a pelve nivelada sem inclinar para o lado do halter.',
  }),

  // ---------------- ABDÔMEN & CORE (2 variantes) ----------------
  // 088 - Abdominal bicicleta (1-0-1-0 contínuo)
  abdominal_bicicleta: () => makeCycleSpec({
    defaultPreset: 'iso',
    durationSec: 2.0,
    tempoStr: '1-0-1-0',
    groundMode: 'floor',
    equipment: { kind: 'mat' },
    trailBone: 'footR',
    frames: [
      {
        t: 0.0, ease: 'smoother',
        pose: {
          rootPos: [0, -0.76, -0.06], bodyPitch: -88, spineFlex: 28, thoracicTwist: -38, neckFlex: 14,
          gripMode: 'natural', fingerCurl: 0.0,
          shoulderFlex: 46, shoulderAbd: 86, shoulderRot: 28, elbowFlex: 116,
          hipFlex: [92, 28], hipAbd: 6, kneeFlex: [96, 12], ankleFlex: 4,
        },
        phaseLabel: 'Rotação direita → joelho esquerdo',
        cue: 'Sacro apoiado no colchonete; gire o tórax levando o cotovelo ao joelho oposto.',
        activation: 0.95,
      },
      {
        t: 0.25, ease: 'smoother',
        pose: {
          rootPos: [0, -0.76, -0.06], bodyPitch: -88, spineFlex: 20, thoracicTwist: 0, neckFlex: 12,
          gripMode: 'natural', fingerCurl: 0.0,
          shoulderFlex: 46, shoulderAbd: 86, shoulderRot: 28, elbowFlex: 116,
          hipFlex: [58, 58], hipAbd: 6, kneeFlex: [62, 62], ankleFlex: 4,
        },
        phaseLabel: 'Troca controlada',
        cue: 'Mãos leves atrás das orelhas sem puxar o pescoço.',
        activation: 0.65,
      },
      {
        t: 0.50, ease: 'smoother',
        pose: {
          rootPos: [0, -0.76, -0.06], bodyPitch: -88, spineFlex: 28, thoracicTwist: 38, neckFlex: 14,
          gripMode: 'natural', fingerCurl: 0.0,
          shoulderFlex: 46, shoulderAbd: 86, shoulderRot: 28, elbowFlex: 116,
          hipFlex: [28, 92], hipAbd: 6, kneeFlex: [12, 96], ankleFlex: 4,
        },
        phaseLabel: 'Rotação esquerda → joelho direito',
        cue: 'Enquanto um joelho aproxima, estenda a outra perna até ~15°.',
        activation: 0.95,
      },
      {
        t: 0.75, ease: 'smoother',
        pose: {
          rootPos: [0, -0.76, -0.06], bodyPitch: -88, spineFlex: 20, thoracicTwist: 0, neckFlex: 12,
          gripMode: 'natural', fingerCurl: 0.0,
          shoulderFlex: 46, shoulderAbd: 86, shoulderRot: 28, elbowFlex: 116,
          hipFlex: [58, 58], hipAbd: 6, kneeFlex: [62, 62], ankleFlex: 4,
        },
        phaseLabel: 'Troca controlada',
        cue: 'Cadência 1-0-1-0 contínua.',
        activation: 0.65,
      },
      {
        t: 1.0,
        pose: {
          rootPos: [0, -0.76, -0.06], bodyPitch: -88, spineFlex: 28, thoracicTwist: -38, neckFlex: 14,
          gripMode: 'natural', fingerCurl: 0.0,
          shoulderFlex: 46, shoulderAbd: 86, shoulderRot: 28, elbowFlex: 116,
          hipFlex: [92, 28], hipAbd: 6, kneeFlex: [96, 12], ankleFlex: 4,
        },
        phaseLabel: 'Rotação direita → joelho esquerdo',
        cue: 'Sacro apoiado no colchonete.',
        activation: 0.95,
      },
    ],
  }),

  // 090 - Abdominal na máquina (3-0-1-1)
  abdominal_maquina: () => makeRepSpec({
    defaultPreset: 'side',
    tempo: '3-0-1-1',
    startsAtTop: false,
    groundMode: 'bench_seated',
    equipment: { kind: 'ab_machine' },
    trailBone: 'head',
    startPose: {
      bodyPitch: -4, spineFlex: 0, gripMode: 'neutral', fingerCurl: 0.92,
      shoulderFlex: 76, shoulderAbd: 26, elbowFlex: 112,
      hipFlex: 88, hipAbd: 12, kneeFlex: 88,
      ikFeet: BENCH_FEET_SEATED,
    },
    peakPose: {
      bodyPitch: 6, spineFlex: 45, gripMode: 'neutral', fingerCurl: 0.92,
      shoulderFlex: 68, shoulderAbd: 26, elbowFlex: 112,
      hipFlex: 88, hipAbd: 12, kneeFlex: 88,
      ikFeet: BENCH_FEET_SEATED,
    },
    startLabel: 'Alças sobre os ombros (0°)',
    peakLabel: 'Flexão torácica (45°)',
    returnLabel: 'Retorno controlado (3s)',
    startCue: 'Pés presos sob o rolete, quadril fixo no assento e mãos nas alças.',
    peakCue: 'Aproxime as costelas da pelve flexionando apenas a coluna (45°).',
  }),

  // ---------------- CARDIO (2 variantes) ----------------
  // 102 - Air Bike (cíclico intenso)
  air_bike: () => makeCycleSpec({
    defaultPreset: 'iso',
    cameraDist: 3.05,
    cameraTargetY: 0.95,
    durationSec: 0.85,
    tempoStr: 'cycle-70rpm',
    groundMode: 'manual',
    equipment: { kind: 'air_bike' },
    trailBone: 'footR',
    trailOffset: [0.34, 0, 0],
    frames: [
      {
        t: 0.0,
        pose: {
          rootPos: [0, 0.10, -0.24], bodyPitch: 14, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [84, 34], kneeFlex: [92, 22], ankleFlex: [8, -8],
          ikHands: {
            L: { pos: [0.28, 1.24, 0.36], pole: [0.32, 0.96, 0.04] },
            R: { pos: [-0.28, 1.18, 0.14], pole: [-0.32, 0.92, -0.10] },
          },
        },
        phaseLabel: 'Empurro esquerdo / puxo direito',
        cue: 'Core firme; empurre e puxe as alavancas coordenado com os pedais.',
        activation: 0.88,
      },
      {
        t: 0.25,
        pose: {
          rootPos: [0, 0.10, -0.24], bodyPitch: 14, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [58, 58], kneeFlex: [58, 54], ankleFlex: [2, 2],
          ikHands: {
            L: { pos: [0.28, 1.21, 0.25], pole: [0.32, 0.94, -0.02] },
            R: { pos: [-0.28, 1.21, 0.25], pole: [-0.32, 0.94, -0.02] },
          },
        },
        phaseLabel: 'Transição em contrafase',
        cue: 'Evite balanço lateral do tronco.',
        activation: 0.82,
      },
      {
        t: 0.5,
        pose: {
          rootPos: [0, 0.10, -0.24], bodyPitch: 14, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [34, 84], kneeFlex: [22, 92], ankleFlex: [-8, 8],
          ikHands: {
            L: { pos: [0.28, 1.18, 0.14], pole: [0.32, 0.92, -0.10] },
            R: { pos: [-0.28, 1.24, 0.36], pole: [-0.32, 0.96, 0.04] },
          },
        },
        phaseLabel: 'Empurro direito / puxo esquerdo',
        cue: 'Pedalada circular mantendo joelhos >=20° na base.',
        activation: 0.88,
      },
      {
        t: 0.75,
        pose: {
          rootPos: [0, 0.10, -0.24], bodyPitch: 14, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [58, 58], kneeFlex: [54, 58], ankleFlex: [2, 2],
          ikHands: {
            L: { pos: [0.28, 1.21, 0.25], pole: [0.32, 0.94, -0.02] },
            R: { pos: [-0.28, 1.21, 0.25], pole: [-0.32, 0.94, -0.02] },
          },
        },
        phaseLabel: 'Transição em contrafase',
        cue: 'Cadência intensa com respiração constante.',
        activation: 0.82,
      },
      {
        t: 1.0,
        pose: {
          rootPos: [0, 0.10, -0.24], bodyPitch: 14, spineFlex: 0, gripMode: 'bar_locked', fingerCurl: 0.90,
          hipFlex: [84, 34], kneeFlex: [92, 22], ankleFlex: [8, -8],
          ikHands: {
            L: { pos: [0.28, 1.24, 0.36], pole: [0.32, 0.96, 0.04] },
            R: { pos: [-0.28, 1.18, 0.14], pole: [-0.32, 0.92, -0.10] },
          },
        },
        phaseLabel: 'Empurro esquerdo / puxo direito',
        cue: 'Braços e pernas em contrafase na Air Bike.',
        activation: 0.88,
      },
    ],
  }),

  // 103 - Corrida ao ar livre / pista
  corrida_ar_livre: () => makeCycleSpec({
    defaultPreset: 'side',
    cameraDist: 2.95,
    durationSec: 1.3,
    tempoStr: 'cycle-0.65s/step',
    groundMode: 'manual',
    equipment: { kind: 'none' },
    trailBone: 'footR',
    frames: [
      { t: 0.0, pose: { rootPos: [0, 0.01, 0], bodyPitch: 6, spineFlex: 0, thoracicTwist: -8, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [-38, 52], elbowFlex: 90, hipFlex: [46, -24], kneeFlex: [18, 52], ankleFlex: [10, -22] }, phaseLabel: 'Passada esquerda', cue: 'Olhar no horizonte (+Z) e extensão completa do quadril traseiro na impulsão.', activation: 0.78 },
      { t: 0.25, pose: { rootPos: [0, 0.06, 0], bodyPitch: 6, spineFlex: 0, thoracicTwist: 0, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [8, 8], elbowFlex: 90, hipFlex: [12, 14], kneeFlex: [58, 16], ankleFlex: [6, 4] }, phaseLabel: 'Voo atlético', cue: 'Rotação natural e oposta entre cinturas escapular e pélvica (±8°).', activation: 0.92 },
      { t: 0.50, pose: { rootPos: [0, 0.01, 0], bodyPitch: 6, spineFlex: 0, thoracicTwist: 8, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [52, -38], elbowFlex: 90, hipFlex: [-24, 46], kneeFlex: [52, 18], ankleFlex: [-22, 10] }, phaseLabel: 'Passada direita', cue: 'Braços a 90° em contrafase impulsionando a corrida.', activation: 0.78 },
      { t: 0.75, pose: { rootPos: [0, 0.06, 0], bodyPitch: 6, spineFlex: 0, thoracicTwist: 0, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [8, 8], elbowFlex: 90, hipFlex: [14, 12], kneeFlex: [16, 58], ankleFlex: [4, 6] }, phaseLabel: 'Impulsão potente', cue: 'Passada elástica no plano Y=0.', activation: 0.92 },
      { t: 1.0, pose: { rootPos: [0, 0.01, 0], bodyPitch: 6, spineFlex: 0, thoracicTwist: -8, gripMode: 'neutral', fingerCurl: 0.35, shoulderFlex: [-38, 52], elbowFlex: 90, hipFlex: [46, -24], kneeFlex: [18, 52], ankleFlex: [10, -22] }, phaseLabel: 'Passada esquerda', cue: 'Cadência atlética uniforme.', activation: 0.78 },
    ],
  }),
};

export function resolveDedicatedSlugSpec(slug, _baseSpec) {
  const s = String(slug || '').trim().toLowerCase();
  const builder = BUILDERS_121[s];
  return builder ? builder() : null;
}

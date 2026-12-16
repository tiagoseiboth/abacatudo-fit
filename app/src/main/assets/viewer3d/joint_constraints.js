import * as THREE from './vendor/three.module.js';

const DEG2RAD = Math.PI / 180;
const RAD2DEG = 180 / Math.PI;

/**
 * Physiological Human Joint Range-of-Motion (ROM) limits grounded in
 * AAOS / Norkin & White goniometry & NSCA resistance-training biomechanics.
 */
export const HUMAN_ROM_DEGREES = Object.freeze({
  // Strict 1-DOF hinge joints (no negative hyperextension, no inward mesh crush)
  elbowFlex: { min: 2, max: 145 },
  kneeFlex: { min: 2, max: 140 },

  // Radioulnar pronation (-) / supination (+), split 75-90% lowerarm02 + residual wrist
  forearmTwist: { min: -85, max: 85 },

  // Wrist flexion (+ palmar) / extension (- dorsal) & radial/ulnar deviation
  wristFlex: { min: -75, max: 75 },
  wristDev: { min: -25, max: 20 },
  wristLoadedMaxSwingDeg: 18,
  wristFloorMaxSwingDeg: 78,

  // Ball-and-socket glenohumeral & hip limits
  shoulderFlex: { min: -65, max: 178 },
  shoulderAbd: { min: -15, max: 175 },
  shoulderRot: { min: -75, max: 90 },

  hipFlex: { min: -30, max: 128 },
  hipAbd: { min: -15, max: 65 },
  hipRot: { min: -40, max: 50 },

  // Trunk & neck stability limits
  spineFlex: { min: -30, max: 58 },
  spineTwist: { min: -75, max: 75 },
  thoracicTwist: { min: -75, max: 75 },
  spineTilt: { min: -28, max: 28 },

  neckFlex: { min: -35, max: 40 },
  neckYaw: { min: -65, max: 65 },

  ankleFlex: { min: -45, max: 45 },
});

export const SCAPULOHUMERAL_RHYTHM = Object.freeze({
  thresholdDeg: 30,
  ratio: 1 / 3,
  maxClavicleElevDeg: 18,
});

const POSE_ANGLE_LIMITS = {
  elbowFlex: HUMAN_ROM_DEGREES.elbowFlex,
  kneeFlex: HUMAN_ROM_DEGREES.kneeFlex,
  forearmTwist: HUMAN_ROM_DEGREES.forearmTwist,
  wristFlex: HUMAN_ROM_DEGREES.wristFlex,
  shoulderFlex: HUMAN_ROM_DEGREES.shoulderFlex,
  shoulderAbd: HUMAN_ROM_DEGREES.shoulderAbd,
  shoulderRot: HUMAN_ROM_DEGREES.shoulderRot,
  hipFlex: HUMAN_ROM_DEGREES.hipFlex,
  hipAbd: HUMAN_ROM_DEGREES.hipAbd,
  hipRot: HUMAN_ROM_DEGREES.hipRot,
  spineFlex: HUMAN_ROM_DEGREES.spineFlex,
  spineTwist: HUMAN_ROM_DEGREES.spineTwist,
  thoracicTwist: HUMAN_ROM_DEGREES.thoracicTwist,
  spineTilt: HUMAN_ROM_DEGREES.spineTilt,
  neckFlex: HUMAN_ROM_DEGREES.neckFlex,
  neckYaw: HUMAN_ROM_DEGREES.neckYaw,
  ankleFlex: HUMAN_ROM_DEGREES.ankleFlex,
};

export function clampRange(val, min, max) {
  const n = Number(val);
  if (!Number.isFinite(n)) return min;
  return Math.max(min, Math.min(max, n));
}

export function clampPairOrNum(val, limit) {
  if (!limit) return val;
  if (Array.isArray(val)) {
    return [
      clampRange(val[0] ?? 0, limit.min, limit.max),
      clampRange(val[1] ?? 0, limit.min, limit.max),
    ];
  }
  return clampRange(val, limit.min, limit.max);
}

/**
 * Returns a sanitized shallow copy of `pose` clamping every physiological joint angle
 * against `HUMAN_ROM_DEGREES` without mutating the source keyframe object.
 */
export function clampPoseSpec(rawPose = {}) {
  if (!rawPose || typeof rawPose !== 'object') return {};
  const out = { ...rawPose };
  for (const [field, limit] of Object.entries(POSE_ANGLE_LIMITS)) {
    if (out[field] !== undefined && !rawPose.allowMobilityOverdrive) {
      out[field] = clampPairOrNum(out[field], limit);
    }
  }
  return out;
}

/**
 * Computes analytically valid 2-Bone reach bounds `[minReach, maxReach]` implied by
 * the hinge ROM limits `[hingeMinDeg, hingeMaxDeg]` using the law of cosines.
 */
export function getTwoBoneReachBounds(L1, L2, hingeLimits = HUMAN_ROM_DEGREES.elbowFlex) {
  const minFlexRad = clampRange(hingeLimits.min, 0.5, 170) * DEG2RAD;
  const maxFlexRad = clampRange(hingeLimits.max, minFlexRad, 175) * DEG2RAD;
  // Interior angle between u and f is pi - flex: cos(pi - flex) = -cos(flex),
  // law of cosines for distance d^2 = L1^2 + L2^2 + 2*L1*L2*cos(flex)
  const maxReach = Math.sqrt(Math.max(1e-6, L1 * L1 + L2 * L2 + 2 * L1 * L2 * Math.cos(minFlexRad)));
  const minReach = Math.sqrt(Math.max(1e-6, L1 * L1 + L2 * L2 + 2 * L1 * L2 * Math.cos(maxFlexRad)));
  return { minReach, maxReach };
}

/**
 * Exact Swing-Twist decomposition of quaternion `q` around unit `axis`:
 *   q = swing * twist
 * Uses canonical hemisphere (w >= 0 on twist) so twistAngleRad spans [-pi, pi].
 */
export function decomposeSwingTwist(q, axis) {
  const ax = axis.clone().normalize();
  const qNorm = q.clone().normalize();
  const proj = ax.clone().multiplyScalar(qNorm.x * ax.x + qNorm.y * ax.y + qNorm.z * ax.z);
  const twist = new THREE.Quaternion(proj.x, proj.y, proj.z, qNorm.w);
  const lenSq = twist.lengthSq();
  if (lenSq < 1e-10) {
    twist.set(0, 0, 0, 1);
  } else {
    twist.normalize();
  }
  if (twist.w < 0) {
    twist.set(-twist.x, -twist.y, -twist.z, -twist.w);
  }
  const twistDot = Math.max(-1, Math.min(1, twist.x * ax.x + twist.y * ax.y + twist.z * ax.z));
  const halfSin = Math.hypot(twist.x, twist.y, twist.z);
  const sign = twistDot >= 0 ? 1 : -1;
  const twistAngleRad = sign * 2 * Math.atan2(halfSin, twist.w);
  const swing = qNorm.clone().multiply(twist.clone().invert()).normalize();
  if (swing.w < 0) {
    swing.set(-swing.x, -swing.y, -swing.z, -swing.w);
  }
  return { swing, twist, twistAngleRad };
}

/**
 * Clamps quaternion twist around `axis` strictly to `[minRad, maxRad]`.
 */
export function clampQuaternionTwist(q, axis, minRad, maxRad) {
  const ax = axis.clone().normalize();
  const { swing, twistAngleRad } = decomposeSwingTwist(q, ax);
  const clamped = Math.max(minRad, Math.min(maxRad, twistAngleRad));
  const qTwist = new THREE.Quaternion().setFromAxisAngle(ax, clamped);
  return swing.multiply(qTwist).normalize();
}

/**
 * Clamps quaternion cone swing orthogonal to `axis` to `maxSwingRad`,
 * preserving full twist around `axis` (or constraining wrist bend without losing pronation).
 */
export function clampQuaternionSwing(q, axis, maxSwingRad) {
  const ax = axis.clone().normalize();
  const { swing, twist } = decomposeSwingTwist(q, ax);
  const swClamped = Math.max(-1, Math.min(1, swing.w));
  const angle = 2 * Math.acos(swClamped);
  if (angle <= maxSwingRad || angle < 1e-6) {
    return swing.multiply(twist).normalize();
  }
  const scale = maxSwingRad / angle;
  const s = Math.sin(0.5 * angle * scale);
  const invS = 1 / Math.sin(0.5 * angle);
  const clampedSwing = new THREE.Quaternion(
    swing.x * invS * s,
    swing.y * invS * s,
    swing.z * invS * s,
    Math.cos(0.5 * angle * scale),
  ).normalize();
  return clampedSwing.multiply(twist).normalize();
}

/**
 * Pushes a world point (`pointWorld`, mutated in-place) radially outside the torso
 * segment `[torsoA, torsoB]` if its distance is less than `minRadius`, preventing
 * arms/elbows/bar from clipping into the ribcage or pelvis.
 */
export function enforceTorsoClearance(pointWorld, torsoA, torsoB, minRadius = 0.145) {
  const abX = torsoB.x - torsoA.x;
  const abY = torsoB.y - torsoA.y;
  const abZ = torsoB.z - torsoA.z;
  const lenSq = abX * abX + abY * abY + abZ * abZ;
  if (lenSq < 1e-8) return pointWorld;

  const t = Math.max(
    0,
    Math.min(
      1,
      ((pointWorld.x - torsoA.x) * abX +
        (pointWorld.y - torsoA.y) * abY +
        (pointWorld.z - torsoA.z) * abZ) / lenSq,
    ),
  );
  const cx = torsoA.x + abX * t;
  const cy = torsoA.y + abY * t;
  const cz = torsoA.z + abZ * t;

  const dx = pointWorld.x - cx;
  const dy = pointWorld.y - cy;
  const dz = pointWorld.z - cz;
  const dist = Math.hypot(dx, dy, dz);
  if (dist < minRadius) {
    if (dist > 1e-5) {
      const k = minRadius / dist;
      pointWorld.set(cx + dx * k, cy + dy * k, cz + dz * k);
    } else {
      pointWorld.set(cx + minRadius, cy, cz);
    }
  }
  return pointWorld;
}

export function radToDeg(r) {
  return r * RAD2DEG;
}

import * as THREE from './vendor/three.module.js';

const DEG2RAD = Math.PI / 180;
function rad(d) { return (d || 0) * DEG2RAD; }

/**
 * C2 quintic smootherstep (zero velocity and zero acceleration at t=0 and t=1),
 * preventing abrupt mechanical snaps at exercise reversal points.
 */
export function smootherStep(t) {
  const x = Math.max(0, Math.min(1, t));
  return x * x * x * (x * (x * 6 - 15) + 10);
}

/**
 * Solves 1D cubic Bezier y(x) for normalized time t in [0, 1] using 4 Newton steps + 4 bisection steps.
 */
export function cubicBezier1D(t, x1, y1, x2, y2) {
  const u = Math.max(0, Math.min(1, t));
  if (u <= 0) return 0;
  if (u >= 1) return 1;

  const cx = 3 * x1;
  const bx = 3 * (x2 - x1) - cx;
  const ax = 1 - cx - bx;

  const cy = 3 * y1;
  const by = 3 * (y2 - y1) - cy;
  const ay = 1 - cy - by;

  const sampleX = (s) => ((ax * s + bx) * s + cx) * s;
  const sampleDX = (s) => (3 * ax * s + 2 * bx) * s + cx;
  const sampleY = (s) => ((ay * s + by) * s + cy) * s;

  let s = u;
  for (let i = 0; i < 4; i++) {
    const err = sampleX(s) - u;
    if (Math.abs(err) < 1e-5) break;
    const dx = sampleDX(s);
    if (Math.abs(dx) < 1e-5) break;
    s -= err / dx;
  }
  if (s < 0 || s > 1) {
    let lo = 0;
    let hi = 1;
    s = u;
    for (let i = 0; i < 8; i++) {
      const mid = sampleX(s);
      if (Math.abs(mid - u) < 1e-5) break;
      if (u > mid) lo = s;
      else hi = s;
      s = 0.5 * (lo + hi);
    }
  }
  return Math.max(0, Math.min(1, sampleY(s)));
}

/** Controlled lowering curve (gradual start, stable deceleration into chest/bottom pause). */
export function easeEccentric(t) {
  return cubicBezier1D(t, 0.42, 0.0, 0.58, 1.0);
}

/** Explosive-controlled concentric drive (decisive initial drive, smooth lockout finish). */
export function easeConcentric(t) {
  return cubicBezier1D(t, 0.28, 0.0, 0.22, 1.0);
}

/** Piecewise easing lookup by curve name. */
export function evalEasing(name, t) {
  if (name === 'eccentric') return easeEccentric(t);
  if (name === 'concentric') return easeConcentric(t);
  if (name === 'linear') return Math.max(0, Math.min(1, t));
  return smootherStep(t);
}

/**
 * Converts physical tempo seconds (e.g. 2.0s eccentric, 0.5s pause, 1.5s concentric, 0.4s lockout)
 * into normalized phase bounds [0..1] for cycle synchronization.
 */
export function buildTempoTimeline({
  eccentricSec = 2.0,
  bottomPauseSec = 0.5,
  concentricSec = 1.5,
  topPauseSec = 0.4,
  startsAtTop = true,
} = {}) {
  const e = Math.max(0.05, Number(eccentricSec) || 0);
  const bp = Math.max(0, Number(bottomPauseSec) || 0);
  const c = Math.max(0.05, Number(concentricSec) || 0);
  const tp = Math.max(0, Number(topPauseSec) || 0);
  const total = Math.max(0.5, e + bp + c + tp);
  const tempoStr = `${eccentricSec}-${bottomPauseSec}-${concentricSec}-${topPauseSec}`;
  if (startsAtTop) {
    const t1 = e / total;
    const t2 = (e + bp) / total;
    const t3 = (e + bp + c) / total;
    return {
      durationSec: total,
      eccentricSec: e,
      bottomPauseSec: bp,
      concentricSec: c,
      topPauseSec: tp,
      startsAtTop: true,
      tempoStr,
      t1,
      t2,
      t3,
      t4: 1.0,
    };
  }
  const t1 = c / total;
  const t2 = (c + tp) / total;
  const t3 = (c + tp + e) / total;
  return {
    durationSec: total,
    eccentricSec: e,
    bottomPauseSec: bp,
    concentricSec: c,
    topPauseSec: tp,
    startsAtTop: false,
    tempoStr,
    t1,
    t2,
    t3,
    t4: 1.0,
  };
}

/**
 * Parses string tempo notation "E-BP-C-TP" (e.g. "3-1-1-0", "3-0-1-2") into normalized timeline bounds.
 */
export function parseTempoString(tempoStr, startsAtTop = true) {
  const parts = String(tempoStr || '3-0-1-1').split('-').map((n) => Number(n));
  const [eccentricSec = 3, bottomPauseSec = 0, concentricSec = 1, topPauseSec = 1] = parts;
  return buildTempoTimeline({ eccentricSec, bottomPauseSec, concentricSec, topPauseSec, startsAtTop });
}

export function evalQuadBezier3(p0, p1, p2, t) {
  const u = Math.max(0, Math.min(1, t));
  const inv = 1 - u;
  const a = inv * inv;
  const b = 2 * inv * u;
  const c = u * u;
  return [
    a * p0[0] + b * p1[0] + c * p2[0],
    a * p0[1] + b * p1[1] + c * p2[1],
    a * p0[2] + b * p1[2] + c * p2[2],
  ];
}

export function evalCubicBezier3(p0, p1, p2, p3, t) {
  const u = Math.max(0, Math.min(1, t));
  const inv = 1 - u;
  const a = inv * inv * inv;
  const b = 3 * inv * inv * u;
  const c = 3 * inv * u * u;
  const d = u * u * u;
  return [
    a * p0[0] + b * p1[0] + c * p2[0] + d * p3[0],
    a * p0[1] + b * p1[1] + c * p2[1] + d * p3[1],
    a * p0[2] + b * p1[2] + c * p2[2] + d * p3[2],
  ];
}

/**
 * Evaluates a point along a planar circular arc around `pivot` at radius `r`,
 * rotating from `startDeg` to `endDeg` using orthogonal unit directions `axisU` and `axisV`.
 */
export function evalCircularArc3(pivot, radius, startDeg, endDeg, axisU, axisV, t) {
  const u = Math.max(0, Math.min(1, t));
  const ang = rad(startDeg + (endDeg - startDeg) * u);
  const ca = Math.cos(ang);
  const sa = Math.sin(ang);
  return [
    pivot[0] + radius * (ca * axisU[0] + sa * axisV[0]),
    pivot[1] + radius * (ca * axisU[1] + sa * axisV[1]),
    pivot[2] + radius * (ca * axisU[2] + sa * axisV[2]),
  ];
}

function lerpVec3(a, b, t) {
  return [
    a[0] + (b[0] - a[0]) * t,
    a[1] + (b[1] - a[1]) * t,
    a[2] + (b[2] - a[2]) * t,
  ];
}

/**
 * Evaluates piecewise curved 3D barbell/handle rig path at normalized `phase` [0..1].
 * Supports `'hold'`, `'linear'`, `'quad'` (quadratic Bezier), `'cubic'`, and `'arc'`.
 */
export function evalBarRigAtPhase(barTrajectory, phase) {
  if (!barTrajectory || !Array.isArray(barTrajectory.segments) || barTrajectory.segments.length === 0) {
    return null;
  }
  const p = ((phase % 1) + 1) % 1;
  const segs = barTrajectory.segments;
  let seg = segs[segs.length - 1];
  for (let i = 0; i < segs.length; i++) {
    const s = segs[i];
    if (s.t1 - s.t0 < 1e-5) continue;
    if (p >= s.t0 && p <= s.t1) {
      seg = s;
      break;
    }
  }
  const span = Math.max(1e-5, seg.t1 - seg.t0);
  const rawU = Math.max(0, Math.min(1, (p - seg.t0) / span));
  const u = evalEasing(seg.ease || 'smoother', rawU);

  let pos;
  if (seg.type === 'hold') {
    pos = [...seg.p0];
  } else if (seg.type === 'quad') {
    pos = evalQuadBezier3(seg.p0, seg.ctrl, seg.p1, u);
  } else if (seg.type === 'cubic') {
    pos = evalCubicBezier3(seg.p0, seg.c1, seg.c2, seg.p1, u);
  } else if (seg.type === 'arc') {
    pos = evalCircularArc3(
      seg.pivot,
      seg.radius,
      seg.startDeg,
      seg.endDeg,
      seg.axisU || [0, -1, 0],
      seg.axisV || [0, 0, 1],
      u,
    );
  } else {
    pos = lerpVec3(seg.p0, seg.p1 || seg.p0, u);
  }

  return {
    pos,
    gripWidth: seg.gripWidth ?? barTrajectory.gripWidth ?? 0.56,
    axis: seg.axis ?? barTrajectory.axis ?? 'x',
    gripMode: seg.gripMode ?? barTrajectory.gripMode ?? 'bar_locked',
    fingerCurl: seg.fingerCurl ?? barTrajectory.fingerCurl ?? 0.92,
    elbowPoleL: seg.elbowPoleL ?? barTrajectory.elbowPoleL ?? null,
    elbowPoleR: seg.elbowPoleR ?? barTrajectory.elbowPoleR ?? null,
    handAxis: seg.handAxis ?? barTrajectory.handAxis ?? null,
    clearTorso: seg.clearTorso ?? barTrajectory.clearTorso ?? false,
    torsoClearRadius: seg.torsoClearRadius ?? barTrajectory.torsoClearRadius ?? 0.145,
  };
}

const _eA = new THREE.Euler();
const _eB = new THREE.Euler();
const _qA = new THREE.Quaternion();
const _qB = new THREE.Quaternion();

/**
 * Converts Euler orientation tuples `(rx, ry, rz)` in degrees to Quaternions and
 * spherically interpolates via shortest-path `slerp` — immune to Euler Gimbal Lock.
 */
export function slerpEulerQuat(degA, degB, t, order = 'YXZ', outQuat = new THREE.Quaternion()) {
  const u = Math.max(0, Math.min(1, t));
  _eA.set(rad(degA[0] || 0), rad(degA[1] || 0), rad(degA[2] || 0), order);
  _eB.set(rad(degB[0] || 0), rad(degB[1] || 0), rad(degB[2] || 0), order);
  _qA.setFromEuler(_eA);
  _qB.setFromEuler(_eB);
  if (_qA.dot(_qB) < 0) {
    _qB.set(-_qB.x, -_qB.y, -_qB.z, -_qB.w);
  }
  return outQuat.slerpQuaternions(_qA, _qB, u).normalize();
}

/** Captures local quaternions across all named bones in `rig`. */
export function captureSkeletonQuats(rig) {
  const map = {};
  if (!rig?.bones) return map;
  for (const [name, bone] of Object.entries(rig.bones)) {
    if (bone?.quaternion) {
      map[name] = bone.quaternion.clone();
    }
  }
  return map;
}

/** Blends two full-skeleton quaternion snapshots via shortest-path `slerp`. */
export function slerpSkeletonQuats(rig, qMapA, qMapB, t) {
  const u = Math.max(0, Math.min(1, t));
  if (!rig?.bones) return;
  for (const [name, bone] of Object.entries(rig.bones)) {
    const qA = qMapA?.[name];
    const qB = qMapB?.[name];
    if (!qA || !qB) continue;
    _qA.copy(qA);
    _qB.copy(qB);
    if (_qA.dot(_qB) < 0) _qB.set(-_qB.x, -_qB.y, -_qB.z, -_qB.w);
    bone.quaternion.slerpQuaternions(_qA, _qB, u).normalize();
  }
}

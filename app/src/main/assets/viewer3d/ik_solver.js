import * as THREE from './vendor/three.module.js';
import {
  HUMAN_ROM_DEGREES,
  SCAPULOHUMERAL_RHYTHM,
  clampPoseSpec,
  clampRange,
  getTwoBoneReachBounds,
  decomposeSwingTwist,
  clampQuaternionSwing,
  enforceTorsoClearance,
  radToDeg,
} from './joint_constraints.js';
import { evalBarRigAtPhase } from './biomech_interpolator.js';

const DEG2RAD = Math.PI / 180;
function rad(d) { return (d || 0) * DEG2RAD; }

/**
 * Analytical Hinge-Locked 2-Bone IK + Anatomical ROM Constraints +
 * Forearm Radioulnar Twist Distribution + Rigid Barbell Coupling (`barRig`)
 * for the continuous MakeHuman SkinnedMesh skeleton.
 */
export class HybridIKSolver {
  constructor(rig) {
    this.rig = rig;

    // Reusable scratch math objects (zero allocations per hot frame)
    this._pRoot = new THREE.Vector3();
    this._pMid = new THREE.Vector3();
    this._pEnd = new THREE.Vector3();
    this._pChild = new THREE.Vector3();
    this._v1 = new THREE.Vector3();
    this._v2 = new THREE.Vector3();
    this._v3 = new THREE.Vector3();
    this._vTarget = new THREE.Vector3();
    this._vAxis = new THREE.Vector3();
    this._vFwd = new THREE.Vector3();
    this._qParent = new THREE.Quaternion();
    this._qWorld = new THREE.Quaternion();
    this._qDelta = new THREE.Quaternion();
    this._qTarget = new THREE.Quaternion();
    this.lastScapulaElevDeg = { L: 0, R: 0 };

    this._calibrateRestPose();
  }

  _calibrateRestPose() {
    this.rig.resetToRestPose();

    const boneLen = (aName, bName) => {
      const a = this.rig.getBone(aName);
      const b = this.rig.getBone(bName);
      if (!a || !b) return 0.25;
      return a.getWorldPosition(this._v1).distanceTo(b.getWorldPosition(this._v2));
    };

    this.armL1 = boneLen('upperarm01L', 'lowerarm01L');
    this.armL2 = boneLen('lowerarm01L', 'wristL');
    const wristL = this.rig.getBone('wristL');
    const gripL = this.rig.effectors?.handL?.gripPoint;
    this.armHandOffset = (wristL && gripL)
      ? wristL.getWorldPosition(this._v1).distanceTo(gripL.getWorldPosition(this._v2))
      : 0.065;

    this.legL1 = boneLen('upperleg01L', 'lowerleg01L');
    this.legL2 = boneLen('lowerleg01L', 'footL');

    // Measure rest-pose anatomical longitudinal & hinge-flexion axes in each bone's local space
    this.restArmLongUA = {};
    this.restArmLongFA = {};
    this.restElbowHingeUA = {};
    this.restElbowHingeFA = {};
    this.restLowerArm02Axis = {};

    this.restLegLongThigh = {};
    this.restLegLongShin = {};
    this.restKneeHingeThigh = {};
    this.restKneeHingeShin = {};

    for (const side of ['L', 'R']) {
      // --- Arm L / R ---
      const ua = this.rig.getBone(`upperarm01${side}`);
      const fa = this.rig.getBone(`lowerarm01${side}`);
      const fa2 = this.rig.getBone(`lowerarm02${side}`);
      const wr = this.rig.getBone(`wrist${side}`);

      const sPos = ua.getWorldPosition(new THREE.Vector3());
      const ePos = fa.getWorldPosition(new THREE.Vector3());
      const f2Pos = fa2 ? fa2.getWorldPosition(new THREE.Vector3()) : ePos.clone().lerp(wr.getWorldPosition(new THREE.Vector3()), 0.5);
      const wPos = wr.getWorldPosition(new THREE.Vector3());

      const uDir = ePos.clone().sub(sPos).normalize();
      const fDir = wPos.clone().sub(ePos).normalize();
      const elbowHingeWorld = uDir.clone().cross(fDir).normalize();

      const qUAInv = ua.getWorldQuaternion(new THREE.Quaternion()).invert();
      const qFAInv = fa.getWorldQuaternion(new THREE.Quaternion()).invert();
      this.restArmLongUA[side] = uDir.clone().applyQuaternion(qUAInv).normalize();
      this.restArmLongFA[side] = fDir.clone().applyQuaternion(qFAInv).normalize();
      this.restElbowHingeUA[side] = elbowHingeWorld.clone().applyQuaternion(qUAInv).normalize();
      this.restElbowHingeFA[side] = elbowHingeWorld.clone().applyQuaternion(qFAInv).normalize();

      if (fa2) {
        const qF2Inv = fa2.getWorldQuaternion(new THREE.Quaternion()).invert();
        const twistAxisWorld = wPos.clone().sub(f2Pos).normalize();
        this.restLowerArm02Axis[side] = twistAxisWorld.applyQuaternion(qF2Inv).normalize();
      } else {
        this.restLowerArm02Axis[side] = new THREE.Vector3(0, 1, 0);
      }

      // --- Leg L / R ---
      const th = this.rig.getBone(`upperleg01${side}`);
      const sh = this.rig.getBone(`lowerleg01${side}`);
      const ft = this.rig.getBone(`foot${side}`);

      const hPos = th.getWorldPosition(new THREE.Vector3());
      const kPos = sh.getWorldPosition(new THREE.Vector3());
      const aPos = ft.getWorldPosition(new THREE.Vector3());

      const thDir = kPos.clone().sub(hPos).normalize();
      const shDir = aPos.clone().sub(kPos).normalize();
      // Knee hinge flexion axis is world +X (orthogonal to sagittal +Z/+Y flexion plane)
      const worldX = new THREE.Vector3(1, 0, 0);
      const thHingeWorld = worldX.clone().sub(thDir.clone().multiplyScalar(worldX.dot(thDir))).normalize();
      const shHingeWorld = worldX.clone().sub(shDir.clone().multiplyScalar(worldX.dot(shDir))).normalize();

      const qThInv = th.getWorldQuaternion(new THREE.Quaternion()).invert();
      const qShInv = sh.getWorldQuaternion(new THREE.Quaternion()).invert();
      this.restLegLongThigh[side] = thDir.clone().applyQuaternion(qThInv).normalize();
      this.restLegLongShin[side] = shDir.clone().applyQuaternion(qShInv).normalize();
      this.restKneeHingeThigh[side] = thHingeWorld.applyQuaternion(qThInv).normalize();
      this.restKneeHingeShin[side] = shHingeWorld.applyQuaternion(qShInv).normalize();
    }

    // Calibrate anatomical local axes (flex=+X, twist=+Y, tilt=+Z) for spine, neck, head, clavicle
    this.restAnatAxes = {};
    const torsoBones = ['spine05', 'spine04', 'spine03', 'spine02', 'spine01', 'neck01', 'head', 'clavicleL', 'clavicleR'];
    for (const bn of torsoBones) {
      const b = this.rig.getBone(bn);
      if (!b) continue;
      const qInv = b.getWorldQuaternion(new THREE.Quaternion()).invert();
      this.restAnatAxes[bn] = {
        x: new THREE.Vector3(1, 0, 0).applyQuaternion(qInv).normalize(),
        y: new THREE.Vector3(0, 1, 0).applyQuaternion(qInv).normalize(),
        z: new THREE.Vector3(0, 0, 1).applyQuaternion(qInv).normalize(),
      };
    }

    // Measure rest-pose palm & foot anatomical local directions
    this.restHandDir = {};
    this.restHandUp = {};
    this.restHandSide = {};
    for (const side of ['L', 'R']) {
      const w = this.rig.getBone(`wrist${side}`);
      const g = this.rig.effectors[`hand${side}`]?.gripPoint;
      const f2 = this.rig.getBone(`finger2-1${side}`);
      const f5 = this.rig.getBone(`finger5-1${side}`);
      const wPos = w.getWorldPosition(new THREE.Vector3());
      const gPos = g.getWorldPosition(new THREE.Vector3());
      const dLong = gPos.sub(wPos).normalize();
      let dBack = new THREE.Vector3(0, 1, 0);
      if (f2 && f5) {
        const p2 = f2.getWorldPosition(new THREE.Vector3());
        const p5 = f5.getWorldPosition(new THREE.Vector3());
        const across = side === 'L' ? p2.sub(p5) : p5.sub(p2);
        dBack = across.cross(dLong).normalize();
        if (dBack.y < 0) dBack.negate();
      }
      const wQInv = w.getWorldQuaternion(new THREE.Quaternion()).invert();
      this.restHandDir[side] = dLong.clone().applyQuaternion(wQInv).normalize();
      this.restHandUp[side] = dBack.clone().applyQuaternion(wQInv).normalize();
      this.restHandSide[side] = this.restHandDir[side].clone().cross(this.restHandUp[side]).normalize();
    }

    this.restFootDir = {};
    this.restFootUp = {};
    this.restSoleLocalOffset = {};
    for (const side of ['L', 'R']) {
      const foot = this.rig.getBone(`foot${side}`);
      const toe = this.rig.getBone(`toe1-1${side}`);
      const sole = this.rig.effectors[`foot${side}`]?.solePoint;
      const fPos = foot.getWorldPosition(new THREE.Vector3());
      const tPos = toe.getWorldPosition(new THREE.Vector3());
      const sPos = sole ? sole.getWorldPosition(new THREE.Vector3()) : fPos.clone();
      this.restSoleLocalOffset[side] = sPos.clone().sub(fPos);
      const fwdWorld = tPos.sub(fPos).setY(0).normalize();
      const upWorld = new THREE.Vector3(0, 1, 0);
      const fQInv = foot.getWorldQuaternion(new THREE.Quaternion()).invert();
      this.restFootDir[side] = fwdWorld.clone().applyQuaternion(fQInv).normalize();
      this.restFootUp[side] = upWorld.clone().applyQuaternion(fQInv).normalize();
    }
  }

  /**
   * Evaluates either a normalized mocap clip + optional IK overrides/pins,
   * OR anatomical FK/IK torso + Hinge-Locked 2-Bone IK limbs & rigid bar/world pins.
   */
  applyPoseSpec(spec, sample, mocapClips = null, stationAnchors = null) {
    this.rig.resetToRestPose();
    const clampedBase = clampPoseSpec(sample?.pose || {});

    // Evaluate continuous curved barbell/handle trajectory (`spec.barTrajectory`) if active
    let pose = clampedBase;
    if (spec?.barTrajectory && !sample?.pose?.disableBarTrajectory) {
      const barRig = evalBarRigAtPhase(spec.barTrajectory, sample?.phase ?? 0);
      if (barRig) {
        pose = {
          ...clampedBase,
          barRig,
          gripMode: barRig.gripMode || clampedBase.gripMode,
          fingerCurl: barRig.fingerCurl ?? clampedBase.fingerCurl,
        };
      }
    }

    // Layer 1: Optional MIT OpenGym3D mocap base frame interpolated via Quaternion slerp
    if (pose.mocapId && mocapClips && mocapClips[pose.mocapId]) {
      this._applyMocapClip(mocapClips[pose.mocapId], pose.mocapPhase ?? sample.phase ?? 0);
    }

    // Opt-in procedural dorsal spine arch (Cat-Cow 104); resets to 0 on all other exercises
    this.rig.setDorsalArch(pose.dorsalArch || 0);

    // Layer 2: Procedural torso / pelvis / spine / clavicle / head / optional FK limb pose
    this._applyBodyPose(pose);

    // Layer 3: Ground mode / seat anchor positioning BEFORE IK solves final end-effectors
    this._positionRootAndTorso(pose, spec.groundMode, stationAnchors);

    // Optional back-bar hand pin for squat / good-morning variants (`barbell_back`)
    if (pose.pinHandsToBackBar && !pose.barRig) {
      this.rig.root.updateMatrixWorld(true);
      const bp = this.rig.getBackBarAnchorPosition(this._v1);
      const hw = pose.backBarGripHalfW ?? 0.37;
      pose = {
        ...pose,
        barRig: {
          pos: [bp.x, bp.y, bp.z],
          gripWidth: hw * 2,
          gripMode: pose.gripMode || 'bar_locked',
          fingerCurl: pose.fingerCurl ?? 0.94,
          elbowPoleL: [bp.x + hw + 0.08, bp.y - 0.34, bp.z - 0.16],
          elbowPoleR: [bp.x - hw - 0.08, bp.y - 0.34, bp.z - 0.16],
        },
      };
    }

    // Layer 4: Hinge-Locked 2-Bone IK for barRig, pinned hands, and pinned feet
    this._solveLimbIKAndPins(pose, spec.groundMode, stationAnchors);

    // Layer 4b: Scapulohumeral rhythm (1 deg clavicle upward rotation per 3 deg arm elevation > 30 deg) + arm re-lock
    this._applyScapulohumeralRhythm(pose, spec.groundMode, stationAnchors);

    // Layer 4c: Closed-loop quadruped straight-arm height lock (104 Cat-Cow)
    if (pose.quadrupedStraightArms) {
      this._enforceQuadrupedStraightArms(pose, stationAnchors);
    }

    // Layer 5: Forearm twist distribution (75-90% lowerarm02 / residual wrist) + wristFlex + finger curl
    this._orientHands(pose, stationAnchors);

    // Layer 6: Closed-loop rigid barbell contact refinement when `barRig` is active
    if (pose.barRig) {
      this._refineBarRigContact(pose, stationAnchors);
    }

    // Layer 7: Ground contact clamping for non-IK free groundMode or foot alignment
    this._postGrounding(pose, spec.groundMode, stationAnchors);

    this.rig.root.updateMatrixWorld(true);
  }

  _applyMocapClip(clip, phase) {
    const frames = clip.frames;
    if (!frames || frames.length === 0) return;
    const p = ((phase % 1) + 1) % 1;
    let a = frames[0];
    let b = frames[frames.length - 1];
    for (let i = 0; i < frames.length - 1; i++) {
      if (p >= frames[i].t && p <= frames[i + 1].t) {
        a = frames[i];
        b = frames[i + 1];
        break;
      }
    }
    const span = Math.max(0.0001, b.t - a.t);
    const t = Math.max(0, Math.min(1, (p - a.t) / span));

    for (const [bn, trA] of Object.entries(a.bones)) {
      const bone = this.rig.getBone(bn);
      if (!bone) continue;
      const trB = b.bones[bn] || trA;
      this._qTarget.fromArray(trA.q);
      this._qDelta.fromArray(trB.q);
      if (this._qTarget.dot(this._qDelta) < 0) {
        this._qDelta.set(-this._qDelta.x, -this._qDelta.y, -this._qDelta.z, -this._qDelta.w);
      }
      bone.quaternion.slerpQuaternions(this._qTarget, this._qDelta, t);
      if (trA.p && trB.p) {
        this._v1.fromArray(trA.p);
        this._v2.fromArray(trB.p);
        bone.position.lerpVectors(this._v1, this._v2, t);
      }
    }
    this.rig.root.updateMatrixWorld(true);
  }

  _getTorsoDeltaQuat(boneName) {
    const b = this.rig.getBone(boneName);
    const inv = this.rig.restWorldQuatInv[b?.name];
    if (!b || !inv) return new THREE.Quaternion();
    return b.getWorldQuaternion(new THREE.Quaternion()).multiply(inv);
  }

  /**
   * Rotates a torso/neck bone relative to its rest pose around its calibrated anatomical
   * torso-local axes (flex=+X, twist=+Y, tilt=+Z) so twisting/leaning work identically
   * whether upright, hinged 60 deg forward, or supine -90 deg on a bench.
   */
  _rotateBoneRelativeToRest(boneName, rxDeg, ryDeg, rzDeg) {
    const b = this.rig.getBone(boneName);
    const axes = this.restAnatAxes[b?.name];
    if (!b) return;
    if (!rxDeg && !ryDeg && !rzDeg) return;

    if (axes) {
      const qFlex = new THREE.Quaternion().setFromAxisAngle(axes.x, rad(rxDeg || 0));
      const qTwist = new THREE.Quaternion().setFromAxisAngle(axes.y, rad(ryDeg || 0));
      const qTilt = new THREE.Quaternion().setFromAxisAngle(axes.z, rad(rzDeg || 0));
      // Intrinsic anatomical Y (twist) -> X (flex) -> Z (tilt) composition in bone-local frame
      b.quaternion.multiply(qTwist).multiply(qFlex).multiply(qTilt).normalize();
      return;
    }

    const eul = new THREE.Euler(rad(rxDeg), rad(ryDeg), rad(rzDeg), 'YXZ');
    this._qDelta.setFromEuler(eul);
    b.getWorldQuaternion(this._qWorld);
    this._qWorld.premultiply(this._qDelta);
    if (b.parent) {
      b.parent.getWorldQuaternion(this._qParent);
      b.quaternion.copy(this._qParent.invert().multiply(this._qWorld)).normalize();
    }
  }

  _applyBodyPose(p) {
    const pair = (v, def = 0) => (Array.isArray(v) ? [v[0] ?? def, v[1] ?? def] : [v ?? def, v ?? def]);

    if (p.rootPos) {
      this.rig.root.position.set(p.rootPos[0] || 0, p.rootPos[1] || 0, p.rootPos[2] || 0);
    }
    if (p.bodyYaw) {
      this.rig.root.rotation.y = rad(p.bodyYaw);
    }

    if (p.bodyPitch || p.bodyRoll) {
      const rootBone = this.rig.getBone('root');
      if (rootBone) {
        this._qDelta.setFromEuler(new THREE.Euler(rad(p.bodyPitch || 0), 0, rad(p.bodyRoll || 0), 'YXZ'));
        rootBone.quaternion.premultiply(this._qDelta).normalize();
      }
    }

    const sf = p.spineFlex || 0;
    const st = p.spineTwist || 0;
    const sl = p.spineTilt || 0;
    if (sf || st || sl) {
      const weights = [
        ['spine05', 0.22],
        ['spine04', 0.26],
        ['spine03', 0.24],
        ['spine02', 0.16],
        ['spine01', 0.12],
      ];
      for (const [sn, w] of weights) {
        this._rotateBoneRelativeToRest(sn, sf * w, st * w, sl * w);
      }
    }

    // Thoracic-only rotation (keeps lumbar + pelvis locked in Open Book / World's Greatest)
    const tt = p.thoracicTwist || 0;
    if (tt) {
      for (const [sn, w] of [['spine03', 0.22], ['spine02', 0.38], ['spine01', 0.40]]) {
        this._rotateBoneRelativeToRest(sn, 0, tt * w, 0);
      }
    }

    if (p.neckFlex || p.neckYaw) {
      this._rotateBoneRelativeToRest('neck01', (p.neckFlex || 0) * 0.5, (p.neckYaw || 0) * 0.45, 0);
      this._rotateBoneRelativeToRest('head', (p.neckFlex || 0) * 0.5, (p.neckYaw || 0) * 0.55, 0);
    }

    // Subtle chin retraction clearance for vertical bar pass (027 overhead press)
    const headRetract = clampRange(p.headRetractZ || 0, -0.06, 0.04);
    if (Math.abs(headRetract) > 0.001) {
      const neckBone = this.rig.getBone('neck01');
      const neckAxes = this.restAnatAxes?.neck01;
      if (neckBone && neckAxes) {
        neckBone.position.addScaledVector(neckAxes.z, headRetract);
      }
      this._rotateBoneRelativeToRest('neck01', headRetract * 220, 0, 0);
    }

    // Posterior scapular retraction (bench press / rows) or protraction (Cat-Cow push)
    const retract = (p.scapulaRetract || 0) - (p.scapulaProtract || 0);
    if (retract) {
      for (const side of ['L', 'R']) {
        const s = side === 'L' ? 1 : -1;
        this._rotateBoneRelativeToRest(`clavicle${side}`, 0, -s * retract, 0);
      }
    }

    const elev = p.shoulderElev || 0;
    if (elev) {
      for (const side of ['L', 'R']) {
        const s = side === 'L' ? 1 : -1;
        this._rotateBoneRelativeToRest(`clavicle${side}`, 0, 0, s * elev * 280);
      }
    }

    // FK leg hints via single composed Quaternion (zero Gimbal mismatch) + Hinge-Locked IK
    if (!p.mocapId && p.hipFlex !== undefined) {
      const hF = pair(p.hipFlex, 0);
      const hA = pair(p.hipAbd, 4);
      const hR = pair(p.hipRot, 0);
      const kF = pair(p.kneeFlex, 4);
      const aF = pair(p.ankleFlex, 0);
      ['L', 'R'].forEach((side, idx) => {
        if (p.ikFeet?.[side]) return;
        const s = side === 'L' ? 1 : -1;
        const hip = this.rig.getBone(`upperleg01${side}`);
        const knee = this.rig.getBone(`lowerleg01${side}`);
        const foot = this.rig.getBone(`foot${side}`);
        if (hip && knee && foot) {
          this.rig.root.updateMatrixWorld(true);
          const hipPos = hip.getWorldPosition(new THREE.Vector3());
          const torsoQ = this._getTorsoDeltaQuat('root');

          let qHipLocal;
          if (p.hipAbdWorldY) {
            // Seated hip abduction/adduction: rotate horizontal thigh+vertical shin unit around world +Y
            qHipLocal = new THREE.Quaternion()
              .setFromAxisAngle(new THREE.Vector3(0, 1, 0), s * rad(hA[idx]))
              .multiply(new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(1, 0, 0), -rad(hF[idx])))
              .multiply(new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(0, 1, 0), s * rad(hR[idx])));
          } else {
            qHipLocal = new THREE.Quaternion()
              .setFromAxisAngle(new THREE.Vector3(0, 1, 0), s * rad(hR[idx]))
              .multiply(new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(0, 0, 1), s * rad(hA[idx])))
              .multiply(new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(1, 0, 0), -rad(hF[idx])));
          }

          const dirThigh = new THREE.Vector3(0, -1, 0).applyQuaternion(qHipLocal).applyQuaternion(torsoQ).normalize();
          const fwdHip = new THREE.Vector3(0, 0, 1).applyQuaternion(qHipLocal).applyQuaternion(torsoQ).normalize();

          const kneeDeg = clampRange(kF[idx], HUMAN_ROM_DEGREES.kneeFlex.min, HUMAN_ROM_DEGREES.kneeFlex.max);
          const kneeRad = rad(kneeDeg);
          const targetKnee = hipPos.clone().addScaledVector(dirThigh, this.legL1);
          const dirShin = dirThigh.clone().multiplyScalar(Math.cos(kneeRad)).addScaledVector(fwdHip, -Math.sin(kneeRad)).normalize();
          const targetFoot = targetKnee.clone().addScaledVector(dirShin, this.legL2);
          const pole = targetKnee.clone().addScaledVector(fwdHip, 0.35);

          this._solveTwoBoneHingeLocked(
            'leg', side,
            hip, this.rig.getBone(`upperleg02${side}`),
            knee, this.rig.getBone(`lowerleg02${side}`),
            foot, targetFoot, pole, this.legL1, this.legL2,
            HUMAN_ROM_DEGREES.kneeFlex,
          );
          if (p.hipAbdWorldY) {
            const flatFwd = new THREE.Vector3(fwdHip.x, 0, fwdHip.z);
            if (flatFwd.lengthSq() < 1e-4) flatFwd.set(0, 0, 1);
            this._orientFootFlat(side, flatFwd.normalize());
          } else if (p.footFlat !== false && aF[idx] === 0) {
            this._orientFootFlat(side, new THREE.Vector3(0, 0, 1));
          } else if (aF[idx]) {
            const toeFwd = new THREE.Vector3(0, Math.sin(rad(aF[idx])), Math.cos(rad(aF[idx]))).normalize();
            this._orientFootDirection(side, toeFwd);
          }
        }
      });
    }

    // FK arm hints via single composed Quaternion (eliminates perpendicularity drift) + Hinge-Locked IK
    this._solveFkArms(p);

    this.rig.root.updateMatrixWorld(true);
  }

  _solveFkArms(p) {
    if (p.mocapId || p.shoulderFlex === undefined || p.barRig) return;
    const pair = (v, def = 0) => (Array.isArray(v) ? [v[0] ?? def, v[1] ?? def] : [v ?? def, v ?? def]);
    const sF = pair(p.shoulderFlex, 0);
    const sA = pair(p.shoulderAbd, 10);
    const sR = pair(p.shoulderRot, 0);
    const eF = pair(p.elbowFlex, 10);
    ['L', 'R'].forEach((side, idx) => {
      if (p.ikHands?.[side]) return;
      const arm = this.rig.getBone(`upperarm01${side}`);
      const elbow = this.rig.getBone(`lowerarm01${side}`);
      const wrist = this.rig.getBone(`wrist${side}`);
      if (arm && elbow && wrist) {
        this.rig.root.updateMatrixWorld(true);
        const s = side === 'L' ? 1 : -1;
        const torsoQ = this._getTorsoDeltaQuat('spine01');
        const armPos = arm.getWorldPosition(new THREE.Vector3());

        const qShoulderLocal = new THREE.Quaternion()
          .setFromAxisAngle(new THREE.Vector3(0, 0, 1), s * rad(sA[idx]))
          .multiply(new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(1, 0, 0), -rad(sF[idx])))
          .multiply(new THREE.Quaternion().setFromAxisAngle(new THREE.Vector3(0, 1, 0), s * rad(sR[idx])));

        const dirUA = new THREE.Vector3(0, -1, 0).applyQuaternion(qShoulderLocal).applyQuaternion(torsoQ).normalize();
        const bendRef = new THREE.Vector3(0, 0, 1).applyQuaternion(qShoulderLocal).applyQuaternion(torsoQ).normalize();

        const elbowDeg = clampRange(eF[idx], HUMAN_ROM_DEGREES.elbowFlex.min, HUMAN_ROM_DEGREES.elbowFlex.max);
        const flexRad = rad(elbowDeg);
        const dirFA = dirUA.clone().multiplyScalar(Math.cos(flexRad)).addScaledVector(bendRef, Math.sin(flexRad)).normalize();

        const elbowPos = armPos.clone().addScaledVector(dirUA, this.armL1);
        const targetWrist = elbowPos.clone().addScaledVector(dirFA, this.armL2);
        const pole = armPos.clone().addScaledVector(dirUA, 0.5).addScaledVector(bendRef, -0.4);

        this._solveTwoBoneHingeLocked(
          'arm', side,
          arm, this.rig.getBone(`upperarm02${side}`),
          elbow, this.rig.getBone(`lowerarm02${side}`),
          wrist, targetWrist, pole, this.armL1, this.armL2,
          HUMAN_ROM_DEGREES.elbowFlex,
        );
      }
    });
  }

  _positionRootAndTorso(pose, groundMode, anchors) {
    const pelvis = this.rig.getBone('spine05');
    if (!pelvis) return;

    if (anchors?.pelvisTarget) {
      pelvis.getWorldPosition(this._v1);
      this.rig.root.position.addScaledVector(
        this._v2.copy(anchors.pelvisTarget).sub(this._v1),
        1,
      );
      this.rig.root.updateMatrixWorld(true);
      return;
    }

    if (pose.seatPelvisY != null || anchors?.seatPelvisY != null) {
      pelvis.getWorldPosition(this._v1);
      const targetY = pose.seatPelvisY ?? anchors.seatPelvisY;
      this.rig.root.position.y += (targetY - this._v1.y);
      if (anchors?.seatPelvisZ != null && pose.rootPos?.[2] == null) {
        this.rig.root.position.z += (anchors.seatPelvisZ - this._v1.z);
      }
    } else if (groundMode === 'bench_flat') {
      pelvis.getWorldPosition(this._v1);
      this.rig.root.position.y += (0.555 - this._v1.y);
    } else if (groundMode === 'bench_seated') {
      pelvis.getWorldPosition(this._v1);
      this.rig.root.position.y += (0.515 - this._v1.y);
    } else if (groundMode === 'bench_incline') {
      pelvis.getWorldPosition(this._v1);
      this.rig.root.position.y += (0.520 - this._v1.y);
    } else if (groundMode === 'bench_decline') {
      pelvis.getWorldPosition(this._v1);
      this.rig.root.position.y += (0.58 - this._v1.y);
    } else if (groundMode === 'bench_roman') {
      pelvis.getWorldPosition(this._v1);
      this.rig.root.position.y += (0.86 - this._v1.y);
      this.rig.root.position.z += (0.02 - this._v1.z);
    } else if (groundMode === 'seated_floor') {
      pelvis.getWorldPosition(this._v1);
      this.rig.root.position.y += (0.145 - this._v1.y);
    } else if (groundMode === 'floor' && pose.floorRef === 'knees') {
      const kL = this.rig.getBone('lowerleg01L');
      const kR = this.rig.getBone('lowerleg01R');
      if (kL && kR) {
        const yMin = Math.min(kL.getWorldPosition(this._v1).y, kR.getWorldPosition(this._v2).y);
        this.rig.root.position.y += (0.068 - yMin);
      }
    } else if (groundMode === 'floor' && pose.floorRef === 'quadruped') {
      const pL = this.rig.getBone('upperleg01L');
      if (pL) {
        pL.getWorldPosition(this._v1);
        this.rig.root.position.y += (0.486 - this._v1.y);
      }
    } else if (groundMode === 'treadmill') {
      this._snapLowestFootToY(0.135);
    } else if (groundMode === 'feet' && !pose.ikFeet && !pose.skipGroundSnap) {
      this._snapLowestFootToY(0.0);
    }
    this.rig.root.updateMatrixWorld(true);
  }

  _snapLowestFootToY(targetY) {
    this.rig.root.updateMatrixWorld(true);
    let minY = Infinity;
    for (const side of ['L', 'R']) {
      const eff = this.rig.effectors[`foot${side}`];
      if (!eff) continue;
      for (const pt of [eff.heelPoint, eff.solePoint, eff.ballPoint]) {
        pt.getWorldPosition(this._v1);
        if (this._v1.y < minY) minY = this._v1.y;
      }
    }
    if (Number.isFinite(minY)) {
      this.rig.root.position.y += (targetY - minY);
    }
  }

  _solveLimbIKAndPins(pose, groundMode, anchors) {
    const ikFeet = pose.ikFeet || anchors?.ikFeet || null;
    const ikHands = pose.ikHands || anchors?.ikHands || null;

    // 1. Solve leg IK if pinned/targeted
    if (ikFeet) {
      for (const side of ['L', 'R']) {
        const cfg = ikFeet[side];
        if (!cfg) continue;
        const hip = this.rig.getBone(`upperleg01${side}`);
        const hip2 = this.rig.getBone(`upperleg02${side}`);
        const knee = this.rig.getBone(`lowerleg01${side}`);
        const shin2 = this.rig.getBone(`lowerleg02${side}`);
        const foot = this.rig.getBone(`foot${side}`);
        if (!hip || !knee || !foot) continue;

        const soleTarget = this._vTarget.fromArray(cfg.pos);
        const footTarget = soleTarget.clone();
        if (!cfg.targetIsFootBone) {
          const fwd = cfg.forward ? new THREE.Vector3().fromArray(cfg.forward).setY(0).normalize() : new THREE.Vector3(0, 0, 1);
          const sideVec = new THREE.Vector3().crossVectors(new THREE.Vector3(0, 1, 0), fwd).normalize();
          const off = this.restSoleLocalOffset[side];
          footTarget.y -= off.y;
          footTarget.addScaledVector(fwd, -off.z);
          footTarget.addScaledVector(sideVec, -off.x);
        }
        const pole = cfg.pole
          ? new THREE.Vector3().fromArray(cfg.pole)
          : footTarget.clone().add(new THREE.Vector3(side === 'L' ? 0.08 : -0.08, 0.42, 0.55));

        this._solveTwoBoneHingeLocked(
          'leg', side,
          hip, hip2, knee, shin2, foot,
          footTarget, pole, this.legL1, this.legL2,
          HUMAN_ROM_DEGREES.kneeFlex,
        );

        if (cfg.flat !== false) {
          const fwd = cfg.forward ? new THREE.Vector3().fromArray(cfg.forward) : new THREE.Vector3(0, 0, 1);
          this._orientFootFlat(side, fwd);
        } else if (cfg.toeForward) {
          this._orientFootDirection(side, new THREE.Vector3().fromArray(cfg.toeForward));
        }
      }
    }

    // 1b. Solve kneeling pins
    const ikKnees = pose.ikKnees || anchors?.ikKnees || null;
    if (ikKnees) {
      for (const side of ['L', 'R']) {
        const cfg = ikKnees[side];
        if (!cfg) continue;
        const hip = this.rig.getBone(`upperleg01${side}`);
        const hip2 = this.rig.getBone(`upperleg02${side}`);
        const knee = this.rig.getBone(`lowerleg01${side}`);
        const shin2 = this.rig.getBone(`lowerleg02${side}`);
        const foot = this.rig.getBone(`foot${side}`);
        if (!hip || !knee || !foot) continue;

        const kneeTarget = new THREE.Vector3().fromArray(cfg.pos);
        const ankleTarget = cfg.anklePos
          ? new THREE.Vector3().fromArray(cfg.anklePos)
          : kneeTarget.clone().add(new THREE.Vector3(0, -0.015, -0.42));

        this.rig.root.updateMatrixWorld(true);
        const hPos = hip.getWorldPosition(new THREE.Vector3());
        const uDir = kneeTarget.clone().sub(hPos).normalize();
        const fDir = ankleTarget.clone().sub(kneeTarget).normalize();
        const hingeW = uDir.clone().cross(fDir);
        if (hingeW.lengthSq() > 1e-4) {
          hingeW.normalize();
          this._alignBoneTwoAxes(hip, this.restLegLongThigh[side], this.restKneeHingeThigh[side], uDir, hingeW);
          if (hip2) hip2.quaternion.copy(this.rig.restState[hip2.name].quat);
          this.rig.root.updateMatrixWorld(true);
          this._alignBoneTwoAxes(knee, this.restLegLongShin[side], this.restKneeHingeShin[side], fDir, hingeW);
          if (shin2) shin2.quaternion.copy(this.rig.restState[shin2.name].quat);
        } else {
          this._aimBoneToward(hip, knee, kneeTarget);
          this.rig.root.updateMatrixWorld(true);
          this._aimBoneToward(knee, foot, ankleTarget);
        }
        this.rig.root.updateMatrixWorld(true);
        if (cfg.toeBack) {
          this._orientFootDirection(side, new THREE.Vector3(0, -0.8, -0.6));
        }
      }
    }

    // 2. Solve arm IK from rigid `barRig` (coupled barbell path) OR `ikHands`
    if (pose.barRig) {
      this._solveBarRigTargets(pose.barRig);
    } else if (ikHands) {
      this._solveIkHands(pose, ikHands);
    }

    if ((groundMode === 'hanging' || groundMode === 'dip_bars') && !pose.barRig && !pose.ikHands) {
      const targetH = groundMode === 'dip_bars' ? 1.19 : 2.08;
      this.rig.root.updateMatrixWorld(true);
      this.rig.effectors.handL.gripPoint.getWorldPosition(this._v1);
      this.rig.root.position.y += (targetH - this._v1.y);
      this.rig.root.updateMatrixWorld(true);
    }
  }

  _solveIkHands(pose, ikHands) {
    for (const side of ['L', 'R']) {
      const cfg = ikHands[side];
      if (!cfg) continue;
      const arm = this.rig.getBone(`upperarm01${side}`);
      const arm2 = this.rig.getBone(`upperarm02${side}`);
      const elbow = this.rig.getBone(`lowerarm01${side}`);
      const fa2 = this.rig.getBone(`lowerarm02${side}`);
      const wrist = this.rig.getBone(`wrist${side}`);
      if (!arm || !elbow || !wrist) continue;

      const gripTarget = new THREE.Vector3().fromArray(cfg.pos);
      const sPos = arm.getWorldPosition(new THREE.Vector3());
      const wristTarget = gripTarget.clone();
      if (!cfg.targetIsWrist) {
        if (pose.gripMode === 'flat_floor' || cfg.flatFloor) {
          wristTarget.y += 0.015;
        } else {
          const handAxis = gripTarget.clone().sub(sPos).normalize();
          if (cfg.handAxis) handAxis.fromArray(cfg.handAxis).normalize();
          wristTarget.addScaledVector(handAxis, -this.armHandOffset);
        }
      }

      const pole = cfg.pole
        ? new THREE.Vector3().fromArray(cfg.pole)
        : sPos.clone().add(new THREE.Vector3(side === 'L' ? 0.25 : -0.25, -0.35, -0.35));

      this._solveTwoBoneHingeLocked(
        'arm', side,
        arm, arm2, elbow, fa2, wrist,
        wristTarget, pole, this.armL1, this.armL2,
        HUMAN_ROM_DEGREES.elbowFlex,
      );
    }
  }

  /**
   * Automatic Scapulohumeral Rhythm (Spec Sec 1.3):
   * For every 3 deg of humeral elevation above 30 deg, elevate `clavicleL/R` by 1 deg (up to 26 deg),
   * then re-solve the IK/FK arm chains so hands stay anchored on bars/handles/floor.
   */
  _applyScapulohumeralRhythm(pose, groundMode, anchors) {
    if (pose.mocapId || pose.scapularRhythmScale === 0 || (pose.shoulderElev && Math.abs(pose.shoulderElev) > 0.0005)) {
      const explicitDeg = Math.abs(pose.shoulderElev || 0) * 280;
      this.lastScapulaElevDeg = { L: explicitDeg, R: explicitDeg };
      return;
    }

    this.rig.root.updateMatrixWorld(true);
    const torsoQ = this._getTorsoDeltaQuat('spine01');
    const torsoDown = new THREE.Vector3(0, -1, 0).applyQuaternion(torsoQ).normalize();
    const scale = pose.scapularRhythmScale ?? 1.0;

    let anyElevated = false;
    const uaPos = new THREE.Vector3();
    const faPos = new THREE.Vector3();
    const elevOut = { L: 0, R: 0 };

    for (const side of ['L', 'R']) {
      const ua = this.rig.getBone(`upperarm01${side}`);
      const fa = this.rig.getBone(`lowerarm01${side}`);
      if (!ua || !fa) continue;
      ua.getWorldPosition(uaPos);
      fa.getWorldPosition(faPos);
      const uDir = faPos.sub(uaPos);
      if (uDir.lengthSq() < 1e-6) continue;
      uDir.normalize();
      const elevDeg = radToDeg(Math.acos(clampRange(uDir.dot(torsoDown), -1, 1)));
      const clavDeg = clampRange(
        (elevDeg - SCAPULOHUMERAL_RHYTHM.thresholdDeg) * SCAPULOHUMERAL_RHYTHM.ratio,
        0,
        SCAPULOHUMERAL_RHYTHM.maxClavicleElevDeg,
      ) * scale;
      elevOut[side] = clavDeg;
      if (clavDeg > 0.25) {
        const s = side === 'L' ? 1 : -1;
        this._rotateBoneRelativeToRest(`clavicle${side}`, 0, 0, s * clavDeg);
        anyElevated = true;
      }
    }
    this.lastScapulaElevDeg = elevOut;

    if (anyElevated) {
      this.rig.root.updateMatrixWorld(true);
      const ikHands = pose.ikHands || anchors?.ikHands || null;
      if (pose.barRig) {
        this._solveBarRigTargets(pose.barRig);
      } else if (ikHands) {
        this._solveIkHands(pose, ikHands);
      }
      if (!pose.barRig && pose.shoulderFlex !== undefined) {
        this._solveFkArms(pose);
      }
      if ((groundMode === 'hanging' || groundMode === 'dip_bars') && !pose.barRig && !pose.ikHands) {
        const targetH = groundMode === 'dip_bars' ? 1.19 : 2.08;
        this.rig.root.updateMatrixWorld(true);
        this.rig.effectors.handL.gripPoint.getWorldPosition(this._v1);
        this.rig.root.position.y += (targetH - this._v1.y);
      }
      this.rig.root.updateMatrixWorld(true);
    }
  }

  _getBarGripTarget(barRig, side) {
    const s = side === 'L' ? 1 : -1;
    const p = barRig.pos;
    const w = barRig.gripWidth ?? 0.56;
    const grip = barRig.axis === 'z'
      ? new THREE.Vector3(p[0], p[1], p[2] - s * w * 0.5)
      : new THREE.Vector3(p[0] + s * w * 0.5, p[1], p[2]);
    if (barRig.clearTorso) {
      const sp05 = this.rig.getBone('spine05')?.getWorldPosition(new THREE.Vector3()) || new THREE.Vector3(0, 0.9, 0);
      const sp01 = this.rig.getBone('spine01')?.getWorldPosition(new THREE.Vector3()) || new THREE.Vector3(0, 1.3, 0);
      enforceTorsoClearance(grip, sp05, sp01, barRig.torsoClearRadius || 0.145);
    }
    return grip;
  }

  _solveBarRigTargets(barRig) {
    this._barWristTargets = {};
    this._barGripTargets = {};
    for (const side of ['L', 'R']) {
      const arm = this.rig.getBone(`upperarm01${side}`);
      const arm2 = this.rig.getBone(`upperarm02${side}`);
      const elbow = this.rig.getBone(`lowerarm01${side}`);
      const fa2 = this.rig.getBone(`lowerarm02${side}`);
      const wrist = this.rig.getBone(`wrist${side}`);
      if (!arm || !elbow || !wrist) continue;

      const gripTarget = this._getBarGripTarget(barRig, side);
      this._barGripTargets[side] = gripTarget;

      const poleArr = side === 'L' ? barRig.elbowPoleL : barRig.elbowPoleR;
      const sPos = arm.getWorldPosition(new THREE.Vector3());
      const pole = poleArr
        ? new THREE.Vector3().fromArray(poleArr)
        : sPos.clone().add(new THREE.Vector3(side === 'L' ? 0.25 : -0.25, -0.35, -0.35));

      // Estimate wristTarget backing off along forearm-to-grip ray
      const handAxis = gripTarget.clone().sub(pole).normalize();
      if (barRig.handAxis) handAxis.fromArray(barRig.handAxis).normalize();
      const wristTarget = gripTarget.clone().addScaledVector(handAxis, -this.armHandOffset);
      this._barWristTargets[side] = wristTarget;

      this._solveTwoBoneHingeLocked(
        'arm', side,
        arm, arm2, elbow, fa2, wrist,
        wristTarget, pole, this.armL1, this.armL2,
        HUMAN_ROM_DEGREES.elbowFlex,
      );
    }
  }

  /**
   * Closed-loop refinement pass so after forearm twist distribution + wrist alignment,
   * each `gripPoint` lands within < 1 mm of the rigid barbell grip width across all 24 phases.
   */
  _refineBarRigContact(pose, stationAnchors) {
    const barRig = pose.barRig;
    if (!barRig || !this._barWristTargets || !this._barGripTargets) return;

    this.rig.root.updateMatrixWorld(true);
    const actualGrip = new THREE.Vector3();
    for (let pass = 0; pass < 4; pass++) {
      let maxErr = 0;
      for (const side of ['L', 'R']) {
        const eff = this.rig.effectors[`hand${side}`];
        if (!eff || !this._barGripTargets[side]) continue;
        eff.gripPoint.getWorldPosition(actualGrip);
        const err = this._barGripTargets[side].clone().sub(actualGrip);
        maxErr = Math.max(maxErr, err.length());
        if (err.length() > 0.0002) {
          this._barWristTargets[side].add(err);
          const arm = this.rig.getBone(`upperarm01${side}`);
          const arm2 = this.rig.getBone(`upperarm02${side}`);
          const elbow = this.rig.getBone(`lowerarm01${side}`);
          const fa2 = this.rig.getBone(`lowerarm02${side}`);
          const wrist = this.rig.getBone(`wrist${side}`);
          const sPos = arm.getWorldPosition(new THREE.Vector3());
          const poleArr = side === 'L' ? barRig.elbowPoleL : barRig.elbowPoleR;
          const pole = poleArr
            ? new THREE.Vector3().fromArray(poleArr)
            : sPos.clone().add(new THREE.Vector3(side === 'L' ? 0.25 : -0.25, -0.35, -0.35));
          this._solveTwoBoneHingeLocked(
            'arm', side,
            arm, arm2, elbow, fa2, wrist,
            this._barWristTargets[side], pole, this.armL1, this.armL2,
            HUMAN_ROM_DEGREES.elbowFlex,
          );
        }
      }
      this._orientHands(pose, stationAnchors);
      this.rig.root.updateMatrixWorld(true);
      if (maxErr < 0.0002) break;
    }
  }

  /**
   * Hinge-Locked Analytical 2-Bone IK Solver:
   * 1. Clamps target reach strictly inside [minReach(hingeMaxDeg), maxReach(hingeMinDeg)] -> blocks hyperextension & crush.
   * 2. Computes law-of-cosines triangle in the `(dir, pole)` plane.
   * 3. Aligns BOTH `rootBone` AND `midBone` via orthonormal 2-axis frames locked to the bone's rest
   *    longitudinal axis + rest hinge flexion axis (`hingeWorld = poleDir x dir`), preventing sideways
   *    elbow/knee twist, varus/valgus buckling, or shear in `midTwistBone`.
   */
  _solveTwoBoneHingeLocked(
    limbType, side,
    rootBone, midTwistBone, midBone, endTwistBone, endBone,
    targetWorld, poleWorld, L1, L2,
    hingeLimits = HUMAN_ROM_DEGREES.elbowFlex,
  ) {
    const restLongRoot = limbType === 'arm' ? this.restArmLongUA[side] : this.restLegLongThigh[side];
    const restLongMid = limbType === 'arm' ? this.restArmLongFA[side] : this.restLegLongShin[side];
    const restHingeRoot = limbType === 'arm' ? this.restElbowHingeUA[side] : this.restKneeHingeThigh[side];
    const restHingeMid = limbType === 'arm' ? this.restElbowHingeFA[side] : this.restKneeHingeShin[side];

    const { minReach, maxReach } = getTwoBoneReachBounds(L1, L2, hingeLimits);

    for (let iter = 0; iter < 3; iter++) {
      this.rig.root.updateMatrixWorld(true);
      rootBone.getWorldPosition(this._pRoot);
      const toTarget = this._v1.copy(targetWorld).sub(this._pRoot);
      let d = toTarget.length();
      if (d < 1e-6) {
        toTarget.set(0, -1, 0);
        d = minReach;
      }
      const dir = toTarget.clone().normalize();
      d = clampRange(d, minReach, maxReach);

      // Analytical law of cosines in the bend plane
      const cosA = clampRange((L1 * L1 + d * d - L2 * L2) / (2 * L1 * d), -1, 1);
      const sinA = Math.sqrt(Math.max(0, 1 - cosA * cosA));

      const toPole = this._v2.copy(poleWorld).sub(this._pRoot);
      const proj = dir.clone().multiplyScalar(toPole.dot(dir));
      const perp = toPole.sub(proj);
      if (perp.lengthSq() < 1e-6) perp.set(0, 0, 1);
      perp.normalize();

      const midGoal = this._pRoot.clone()
        .addScaledVector(dir, L1 * cosA)
        .addScaledVector(perp, L1 * sinA);

      const upperDir = midGoal.clone().sub(this._pRoot).normalize();
      const clampedTarget = this._pRoot.clone().addScaledVector(dir, d);
      const lowerDir = clampedTarget.clone().sub(midGoal).normalize();
      const hingeWorld = perp.clone().cross(dir);
      if (hingeWorld.lengthSq() < 1e-6) {
        hingeWorld.set(1, 0, 0);
      } else {
        hingeWorld.normalize();
      }

      // 1. Lock upper segment (shoulder/hip) strictly onto (upperDir, hingeWorld)
      this._alignBoneTwoAxes(rootBone, restLongRoot, restHingeRoot, upperDir, hingeWorld);
      if (midTwistBone && this.rig.restState[midTwistBone.name]) {
        midTwistBone.quaternion.copy(this.rig.restState[midTwistBone.name].quat);
      }

      // 2. Lock lower segment (elbow/knee) strictly onto (lowerDir, hingeWorld) -> 0 deg sideways hinge error
      this.rig.root.updateMatrixWorld(true);
      this._alignBoneTwoAxes(midBone, restLongMid, restHingeMid, lowerDir, hingeWorld);
      if (endTwistBone && this.rig.restState[endTwistBone.name]) {
        endTwistBone.quaternion.copy(this.rig.restState[endTwistBone.name].quat);
      }

      this.rig.root.updateMatrixWorld(true);
      endBone.getWorldPosition(this._pEnd);
      if (this._pEnd.distanceTo(clampedTarget) < 0.0004) break;
    }
  }

  _aimBoneToward(bone, targetChildRef, goalWorldPos) {
    bone.getWorldPosition(this._pRoot);
    targetChildRef.getWorldPosition(this._pChild);
    const curDir = this._v3.copy(this._pChild).sub(this._pRoot);
    const desDir = this._vAxis.copy(goalWorldPos).sub(this._pRoot);
    if (curDir.lengthSq() < 1e-8 || desDir.lengthSq() < 1e-8) return;
    curDir.normalize();
    desDir.normalize();

    this._qDelta.setFromUnitVectors(curDir, desDir);
    bone.getWorldQuaternion(this._qWorld);
    this._qWorld.premultiply(this._qDelta);

    if (bone.parent) {
      bone.parent.getWorldQuaternion(this._qParent);
      bone.quaternion.copy(this._qParent.invert().multiply(this._qWorld)).normalize();
    } else {
      bone.quaternion.copy(this._qWorld).normalize();
    }
  }

  /**
   * Closed-loop height adjustment keeping straight quadruped arms (3-6 deg elbow bend)
   * while knees and hands remain pinned to the mat (`104 mob_gato_vaca`).
   */
  _enforceQuadrupedStraightArms(pose, anchors) {
    const ikHands = pose.ikHands || anchors?.ikHands;
    if (!ikHands?.L?.pos || !ikHands?.R?.pos) return;
    const targetReach = (this.armL1 + this.armL2) * 0.999; // ~4-5 deg elbow flexion
    const shPos = new THREE.Vector3();
    for (let iter = 0; iter < 4; iter++) {
      this.rig.root.updateMatrixWorld(true);
      let avgDeltaY = 0;
      let count = 0;
      for (const side of ['L', 'R']) {
        const cfg = ikHands[side];
        const arm = this.rig.getBone(`upperarm01${side}`);
        if (!cfg || !arm) continue;
        arm.getWorldPosition(shPos);
        const tgtY = cfg.targetIsWrist ? cfg.pos[1] : (cfg.pos[1] + 0.015);
        const dx = cfg.pos[0] - shPos.x;
        const dz = cfg.pos[2] - shPos.z;
        const horizSq = dx * dx + dz * dz;
        const reqDy = Math.sqrt(Math.max(0.04, targetReach * targetReach - horizSq));
        const curDy = shPos.y - tgtY;
        avgDeltaY += (reqDy - curDy);
        count++;
      }
      if (!count || Math.abs(avgDeltaY / count) < 0.0005) break;
      this.rig.root.position.y += avgDeltaY / count;
      this.rig.root.updateMatrixWorld(true);
      // Re-solve ikKnees and ikHands so knees & palms stay planted on mat at the corrected torso height
      this._solveLimbIKAndPins(pose, 'floor', anchors);
    }
  }

  /**
   * Computes desired wrist orientation (`gripMode`) and distributes forearm pronation/supination
   * anatomically: 75% radioulnar twist along `lowerarm02` + constrained swing/residual on `wrist`.
   */
  _orientHands(pose, anchors) {
    const defaultGrip = (typeof pose.gripMode === 'string' ? pose.gripMode : null) || anchors?.gripMode || 'natural';
    const defaultCurl = typeof pose.fingerCurl === 'number'
      ? pose.fingerCurl
      : (anchors?.handProp && anchors.handProp !== 'none' ? 0.85 : 0.0);

    for (const side of ['L', 'R']) {
      const gripMode = (pose.gripMode && typeof pose.gripMode === 'object' ? pose.gripMode[side] : null) || defaultGrip;
      const fingerCurl = (pose.fingerCurl && typeof pose.fingerCurl === 'object' ? pose.fingerCurl[side] : null) ?? defaultCurl;

      const wrist = this.rig.getBone(`wrist${side}`);
      const elbow = this.rig.getBone(`lowerarm01${side}`);
      const fa2 = this.rig.getBone(`lowerarm02${side}`);
      const arm = this.rig.getBone(`upperarm01${side}`);
      if (!wrist || !elbow) continue;

      this.rig.setFingerCurl(side, fingerCurl);
      const wristFlexRaw = Array.isArray(pose.wristFlex)
        ? (side === 'L' ? pose.wristFlex[0] : pose.wristFlex[1])
        : (pose.wristFlex || 0);
      const wristFlexDeg = clampRange(wristFlexRaw || 0, HUMAN_ROM_DEGREES.wristFlex.min, HUMAN_ROM_DEGREES.wristFlex.max);

      if (gripMode === 'natural' && !pose.mocapId) {
        if (this.rig.restState[wrist.name]) {
          wrist.quaternion.copy(this.rig.restState[wrist.name].quat);
        }
        if (Math.abs(wristFlexDeg) > 0.2) {
          const qWF = new THREE.Quaternion().setFromAxisAngle(this.restHandSide[side], -rad(wristFlexDeg));
          wrist.quaternion.multiply(qWF).normalize();
        }
        continue;
      }
      if (pose.mocapId && !pose.forceGripMode) continue;

      this.rig.root.updateMatrixWorld(true);
      const wPos = wrist.getWorldPosition(this._pEnd);
      const ePos = elbow.getWorldPosition(this._pMid);
      const faDir = this._vFwd.copy(wPos).sub(ePos).normalize();

      let desiredDir = faDir.clone();
      let desiredBack = new THREE.Vector3(0, 1, 0);
      const s = side === 'L' ? 1 : -1;

      if (gripMode === 'twist_fk') {
        const twistRaw = Array.isArray(pose.forearmTwist)
          ? (side === 'L' ? pose.forearmTwist[0] : pose.forearmTwist[1])
          : (pose.forearmTwist || 0);
        const twistDeg = clampRange(twistRaw || 0, HUMAN_ROM_DEGREES.forearmTwist.min, HUMAN_ROM_DEGREES.forearmTwist.max);
        // Base neutral reference projected orthogonal to forearm axis
        const xAxis = new THREE.Vector3(1, 0, 0);
        const neutralBack = new THREE.Vector3(s, 0, 0).sub(faDir.clone().multiplyScalar(faDir.x * s));
        if (neutralBack.lengthSq() < 0.02) {
          neutralBack.copy(xAxis).cross(faDir);
        }
        neutralBack.normalize();
        const supBack = xAxis.clone().cross(faDir);
        if (supBack.lengthSq() < 0.02) supBack.set(0, -1, 0);
        else supBack.normalize();
        // Rotate neutralBack toward supBack (+90 deg) or away (-90 deg pronated) around faDir
        const alignSign = neutralBack.clone().cross(supBack).dot(faDir) >= 0 ? 1 : -1;
        desiredBack.copy(neutralBack).applyAxisAngle(faDir, alignSign * rad(twistDeg)).normalize();
      } else if (gripMode === 'pronated') {
        const downFrac = Math.max(0, -faDir.y);
        desiredBack.set(s * downFrac * 0.9, 1.0 - downFrac * 0.65, 0).normalize();
      } else if (gripMode === 'supinated') {
        // Symmetric supinated grip across sagittal circle (+X cross faDir):
        // hanging (-Y) -> back faces -Z; horizontal (+Z) -> back faces -Y; peak (+Y) -> back faces +Z
        const xAxis = new THREE.Vector3(1, 0, 0);
        desiredBack.copy(xAxis).cross(faDir);
        if (desiredBack.lengthSq() < 0.02) desiredBack.set(0, -1, 0);
        else desiredBack.normalize();
      } else if (gripMode === 'neutral') {
        if (pose.barRig?.axis === 'z' || Math.abs(pose.bodyYaw || 0) > 45) {
          desiredBack.set(0, 0, -s);
        } else {
          desiredBack.set(s, 0, 0);
        }
      } else if (gripMode === 'neutral_smooth') {
        const axW = Math.min(1, Math.max(0, (Math.abs(faDir.x) - 0.45) / 0.40));
        desiredBack.set(s * (1 - axW), -axW * 0.25, -axW).normalize();
      } else if (gripMode === 'neutral_z_fly') {
        // Supine fly (007): dumbbell axis strictly horizontal & parallel to bench/spine Z (0,0,±1) across 0-100%
        desiredDir.set(faDir.x, faDir.y, faDir.z * 0.15).normalize();
        desiredBack.copy(desiredDir).cross(new THREE.Vector3(0, 0, s)).normalize();
      } else if (gripMode === 'neutral_z_fly_rev') {
        // Bent-over reverse fly (035): palms face inward at bottom & floor at open, dumbbell handles strictly parallel to spine Z
        desiredDir.set(faDir.x, faDir.y, faDir.z * 0.15).normalize();
        desiredBack.set(0, 0, s).cross(desiredDir).normalize();
      } else if (gripMode === 'bar_locked') {
        // Symmetric pronated barbell grip across sagittal circle (faDir cross +X):
        // deadlift (-Y) -> back faces +Z; bench (+Y) -> back faces -Z (head), palms face +Z (feet)
        const xAxis = new THREE.Vector3(1, 0, 0);
        desiredBack.copy(faDir).cross(xAxis);
        if (desiredBack.lengthSq() < 0.02) desiredBack.set(0, 1, 0);
        else desiredBack.normalize();
      } else if (gripMode === 'pronated_v') {
        // Horizontal dumbbell pronated 20-22 deg V-grip (keeps overhead dumbbells level, zero lateral tilt)
        const xAxis = new THREE.Vector3(1, 0, 0);
        if (faDir.y > 0.65) {
          desiredDir.lerp(new THREE.Vector3(0, 1, 0), 0.72).normalize();
          desiredBack.copy(desiredDir).cross(xAxis);
          if (desiredBack.lengthSq() < 0.02) desiredBack.set(0, 1, 0);
          else desiredBack.normalize();
          desiredBack.applyAxisAngle(desiredDir, s * rad(20)).normalize();
        } else {
          desiredBack.copy(faDir).cross(xAxis);
          if (desiredBack.lengthSq() < 0.02) desiredBack.set(0, 1, 0);
          else desiredBack.normalize();
          desiredBack.applyAxisAngle(faDir, s * rad(22)).normalize();
        }
      } else if (gripMode === 'flat_floor') {
        const sPos = arm ? arm.getWorldPosition(new THREE.Vector3()) : ePos;
        const fwdHoriz = new THREE.Vector3(wPos.x - sPos.x, 0, wPos.z - sPos.z);
        // When supporting arm is nearly vertical (quadruped/thoracic rotation), keep fingers pointing +Z
        // instead of letting tiny shoulder-over-wrist X/Z crossings flip the wrist 180 deg.
        if (fwdHoriz.lengthSq() < 0.025) fwdHoriz.set(0, 0, 1);
        desiredDir.copy(fwdHoriz.setY(0).normalize());
        desiredBack.set(0, 1, 0);
      } else if (gripMode === 'flat_bench_forward') {
        // Palms flat downward on bench front edge with fingers wrapping straight forward (+Z)
        desiredDir.set(0, 0, 1);
        desiredBack.set(0, 1, 0);
      } else if (gripMode === 'flat_wall_front') {
        desiredDir.set(0, 1, 0);
        desiredBack.set(0, 0, -1);
      } else if (gripMode === 'flat_wall_right') {
        desiredDir.set(0, 1, 0);
        desiredBack.set(1, 0, 0);
      } else if (gripMode === 'overhead') {
        desiredBack.set(0, 0, -1);
      }

      const qWorldTarget = this._computeTwoAxisWorldQuat(
        this.restHandDir[side],
        this.restHandUp[side],
        desiredDir,
        desiredBack,
      );

      // Anatomically distribute radioulnar pronation/supination twist onto `lowerarm02` (up to +/-85 deg)
      // so `wrist` carries only residual flexion/extension/deviation rather than candy-wrapper forearm twist
      if (fa2 && this.rig.restState[fa2.name] && this.rig.restState[wrist.name]) {
        fa2.quaternion.copy(this.rig.restState[fa2.name].quat);
        wrist.quaternion.copy(this.rig.restState[wrist.name].quat);
        fa2.updateMatrixWorld(true);
        wrist.updateMatrixWorld(true);

        const qRestWristWorld = wrist.getWorldQuaternion(new THREE.Quaternion());
        const qDeltaWorld = qWorldTarget.clone().multiply(qRestWristWorld.invert());
        const qF2World = fa2.getWorldQuaternion(new THREE.Quaternion());
        const qDeltaInF2 = qF2World.clone().invert().multiply(qDeltaWorld).multiply(qF2World);

        const twistAxis = this.restLowerArm02Axis[side];
        const { twistAngleRad } = decomposeSwingTwist(qDeltaInF2, twistAxis);
        const maxTwistRad = rad(HUMAN_ROM_DEGREES.forearmTwist.max);
        const twistShare = pose.barRig ? 0.90 : 0.78;
        const clampedForearmTwist = clampRange(twistAngleRad * twistShare, -maxTwistRad, maxTwistRad);

        const qF2Twist = new THREE.Quaternion().setFromAxisAngle(twistAxis, clampedForearmTwist);
        fa2.quaternion.multiply(qF2Twist).normalize();
        fa2.updateMatrixWorld(true);
      }

      // Solve remaining local wrist quaternion with ROM swing clamp
      wrist.parent.getWorldQuaternion(this._qParent);
      const qWristLocalTarget = this._qParent.invert().multiply(qWorldTarget).normalize();
      if (this.rig.restState[wrist.name]) {
        const qRestWrist = this.rig.restState[wrist.name].quat;
        const qRel = qRestWrist.clone().invert().multiply(qWristLocalTarget).normalize();
        const maxSwingDeg = (gripMode === 'flat_floor' || gripMode === 'flat_bench_forward' || gripMode === 'flat_wall_front' || gripMode === 'flat_wall_right')
          ? HUMAN_ROM_DEGREES.wristFloorMaxSwingDeg
          : (pose.barRig ? HUMAN_ROM_DEGREES.wristLoadedMaxSwingDeg : 52);
        const qClampedRel = clampQuaternionSwing(qRel, this.restHandDir[side], rad(maxSwingDeg));
        wrist.quaternion.copy(qRestWrist).multiply(qClampedRel).normalize();
      } else {
        wrist.quaternion.copy(qWristLocalTarget);
      }

      if (Math.abs(wristFlexDeg) > 0.2) {
        const qWF = new THREE.Quaternion().setFromAxisAngle(this.restHandSide[side], -rad(wristFlexDeg));
        wrist.quaternion.multiply(qWF).normalize();
      }
    }
  }

  _orientFootFlat(side, fwdDir) {
    const eff = this.rig.effectors[`foot${side}`];
    if (!eff) return;
    const fFwd = fwdDir.clone().setY(0);
    if (fFwd.lengthSq() < 1e-5) fFwd.set(0, 0, 1);
    fFwd.normalize();
    this._alignBoneTwoAxes(eff.bone, this.restFootDir[side], this.restFootUp[side], fFwd, new THREE.Vector3(0, 1, 0));
  }

  _orientFootDirection(side, fwdDir) {
    const eff = this.rig.effectors[`foot${side}`];
    if (!eff) return;
    const upGuess = new THREE.Vector3(0, 1, 0);
    this._alignBoneTwoAxes(eff.bone, this.restFootDir[side], this.restFootUp[side], fwdDir.clone().normalize(), upGuess);
  }

  _computeTwoAxisWorldQuat(localFwd, localUp, targetFwdWorld, targetUpWorld) {
    const fW = targetFwdWorld.clone().normalize();
    const sW = fW.clone().cross(targetUpWorld);
    if (sW.lengthSq() < 1e-6) {
      sW.copy(fW).cross(new THREE.Vector3(1, 0, 0));
    }
    sW.normalize();
    const uW = sW.clone().cross(fW).normalize();

    const fL = localFwd.clone().normalize();
    const sL = fL.clone().cross(localUp);
    if (sL.lengthSq() < 1e-6) {
      sL.copy(fL).cross(new THREE.Vector3(1, 0, 0));
    }
    sL.normalize();
    const uL = sL.clone().cross(fL).normalize();

    const mWorld = new THREE.Matrix4().makeBasis(fW, uW, sW);
    const mLocal = new THREE.Matrix4().makeBasis(fL, uL, sL).transpose();
    return new THREE.Quaternion().setFromRotationMatrix(mWorld.multiply(mLocal));
  }

  _alignBoneTwoAxes(bone, localFwd, localUp, targetFwdWorld, targetUpWorld) {
    const qWorldTarget = this._computeTwoAxisWorldQuat(localFwd, localUp, targetFwdWorld, targetUpWorld);
    if (bone.parent) {
      bone.parent.getWorldQuaternion(this._qParent);
      bone.quaternion.copy(this._qParent.invert().multiply(qWorldTarget)).normalize();
    } else {
      bone.quaternion.copy(qWorldTarget).normalize();
    }
  }

  _postGrounding(pose, groundMode) {
    if (groundMode === 'floor' && ((!pose.ikFeet && !pose.ikHands && !pose.ikKnees && !pose.barRig) || pose.floorContactSnap)) {
      this.rig.root.updateMatrixWorld(true);
      let minVertY = Infinity;
      const caps = this.rig.getBodyCapsules();
      for (const c of caps) {
        minVertY = Math.min(minVertY, c.a.y - c.radius, c.b.y - c.radius);
      }
      for (const side of ['L', 'R']) {
        const eff = this.rig.effectors[`foot${side}`];
        if (eff) {
          for (const pt of [eff.heelPoint, eff.solePoint, eff.ballPoint]) {
            pt.getWorldPosition(this._v1);
            if (this._v1.y < minVertY) minVertY = this._v1.y;
          }
        }
        const heff = this.rig.effectors[`hand${side}`];
        if (heff) {
          heff.gripPoint.getWorldPosition(this._v1);
          if (this._v1.y - 0.025 < minVertY) minVertY = this._v1.y - 0.025;
        }
      }
      if (Number.isFinite(minVertY)) {
        this.rig.root.position.y += (0.018 - minVertY);
      }
    } else if (pose.mocapId && groundMode === 'feet') {
      this._snapLowestFootToY(0.0);
    }
  }
}

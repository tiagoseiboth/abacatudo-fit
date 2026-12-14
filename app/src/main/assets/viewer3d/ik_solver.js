import * as THREE from './vendor/three.module.js';

const DEG2RAD = Math.PI / 180;
function rad(d) { return (d || 0) * DEG2RAD; }

/**
 * Analytical 2-Bone IK + World Contact Pinning + Quaternion Grip Orientation Stabilizer
 * for the continuous MakeHuman SkinnedMesh skeleton.
 */
export class HybridIKSolver {
  constructor(rig) {
    this.rig = rig;

    // Reusable scratch math objects (zero allocations per frame)
    this._pRoot = new THREE.Vector3();
    this._pMid = new THREE.Vector3();
    this._pEnd = new THREE.Vector3();
    this._pChild = new THREE.Vector3();
    this._v1 = new THREE.Vector3();
    this._v2 = new THREE.Vector3();
    this._v3 = new THREE.Vector3();
    this._vElbow = new THREE.Vector3();
    this._vTarget = new THREE.Vector3();
    this._vPole = new THREE.Vector3();
    this._vAxis = new THREE.Vector3();
    this._vFwd = new THREE.Vector3();
    this._vUp = new THREE.Vector3();
    this._vSide = new THREE.Vector3();
    this._qParent = new THREE.Quaternion();
    this._qWorld = new THREE.Quaternion();
    this._qDelta = new THREE.Quaternion();
    this._qTarget = new THREE.Quaternion();
    this._mBasis = new THREE.Matrix4();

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
    this.armHandOffset = boneLen('wristL', 'gripPoint_L');

    this.legL1 = boneLen('upperleg01L', 'lowerleg01L');
    this.legL2 = boneLen('lowerleg01L', 'footL');

    // Measure rest-pose palm & foot anatomical local directions so orientGrip / orientFoot
    // align real anatomical axes regardless of MakeHuman local joint orientation.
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
        if (dBack.y < 0) dBack.negate(); // dorsal hand back faces +Y in MakeHuman rest pose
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
      this.restSoleLocalOffset[side] = sPos.clone().sub(fPos); // world vector foot->sole in neutral forward-facing stance
      const fwdWorld = tPos.sub(fPos).setY(0).normalize(); // world +Z forward of foot
      const upWorld = new THREE.Vector3(0, 1, 0);
      const fQInv = foot.getWorldQuaternion(new THREE.Quaternion()).invert();
      this.restFootDir[side] = fwdWorld.clone().applyQuaternion(fQInv).normalize();
      this.restFootUp[side] = upWorld.clone().applyQuaternion(fQInv).normalize();
    }
  }

  /**
   * Evaluates either a normalized mocap clip + optional IK overrides/pins,
   * OR pure kinematic torso + 2-Bone IK limbs & world contact pins.
   */
  applyPoseSpec(spec, sample, mocapClips = null, stationAnchors = null) {
    this.rig.resetToRestPose();
    const pose = sample?.pose || {};

    // Layer 1: Optional MIT OpenGym3D mocap base frame interpolated cleanly
    if (pose.mocapId && mocapClips && mocapClips[pose.mocapId]) {
      this._applyMocapClip(mocapClips[pose.mocapId], pose.mocapPhase ?? sample.phase ?? 0);
    }

    // Layer 2: Procedural torso / pelvis / spine / clavicle / head / optional FK limb pose
    this._applyBodyPose(pose);

    // Layer 3: Ground mode / seat anchor positioning BEFORE IK solves final end-effectors
    this._positionRootAndTorso(pose, spec.groundMode, stationAnchors);

    // Layer 4: Analytical 2-Bone IK for arms and legs using station anchors / world pins
    this._solveLimbIKAndPins(pose, spec.groundMode, stationAnchors);

    // Layer 5: Stabilized Quaternion Grip orientation & finger curl
    this._orientHands(pose, stationAnchors);

    // Layer 6: Ground contact clamping for non-IK free groundMode or foot alignment
    this._postGrounding(pose, spec.groundMode, stationAnchors);

    this.rig.root.updateMatrixWorld(true);
  }

  _applyMocapClip(clip, phase) {
    const frames = clip.frames;
    if (!frames || frames.length === 0) return;
    const p = ((phase % 1) + 1) % 1;
    let a = frames[0], b = frames[frames.length - 1];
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

  _rotateBoneRelativeToRest(boneName, rxDeg, ryDeg, rzDeg) {
    const b = this.rig.getBone(boneName);
    if (!b) return;
    if (!rxDeg && !ryDeg && !rzDeg) return;
    const eul = new THREE.Euler(rad(rxDeg), rad(ryDeg), rad(rzDeg), 'YXZ');
    this._qDelta.setFromEuler(eul);
    // Pre-multiply in parent-compensated world delta frame so Euler X/Y/Z mean pitch/yaw/roll in world!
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

    // Root pelvic tilt/roll (applied on root bone above pelvis)
    if (p.bodyPitch || p.bodyRoll) {
      // Positive bodyPitch leans torso forward (+Z): world X rotation +pitch
      const rootBone = this.rig.getBone('root');
      if (rootBone) {
        this._qDelta.setFromEuler(new THREE.Euler(rad(p.bodyPitch || 0), 0, rad(p.bodyRoll || 0), 'YXZ'));
        rootBone.quaternion.premultiply(this._qDelta);
      }
    }

    // Multi-segment smooth spine flexion/extension (crucial for cat_cow, crunch, row, back_extension!)
    // MakeHuman spine chain goes bottom->top: spine05 -> spine04 -> spine03 -> spine02 -> spine01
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

    // Head & neck
    if (p.neckFlex || p.neckYaw) {
      this._rotateBoneRelativeToRest('neck01', (p.neckFlex || 0) * 0.5, (p.neckYaw || 0) * 0.45, 0);
      this._rotateBoneRelativeToRest('head', (p.neckFlex || 0) * 0.5, (p.neckYaw || 0) * 0.55, 0);
    }

    // Clavicle elevation for shrug / overhead press
    const elev = p.shoulderElev || 0;
    if (elev) {
      for (const side of ['L', 'R']) {
        const s = side === 'L' ? 1 : -1;
        this._rotateBoneRelativeToRest(`clavicle${side}`, 0, 0, s * elev * 280);
      }
    }

    // Optional FK leg/arm hints when NOT using mocap or IK targets
    if (!p.mocapId && p.hipFlex !== undefined && !p.ikFeet) {
      const hF = pair(p.hipFlex, 0);
      const hA = pair(p.hipAbd, 4);
      const hR = pair(p.hipRot, 0);
      const kF = pair(p.kneeFlex, 4);
      const aF = pair(p.ankleFlex, 0);
      ['L', 'R'].forEach((side, idx) => {
        const s = side === 'L' ? 1 : -1;
        // Aim hip + knee analytically using clean world direction rather than MakeHuman Euler guesswork!
        const hip = this.rig.getBone(`upperleg01${side}`);
        const knee = this.rig.getBone(`lowerleg01${side}`);
        const foot = this.rig.getBone(`foot${side}`);
        if (hip && knee && foot) {
          this.rig.root.updateMatrixWorld(true);
          const hipPos = hip.getWorldPosition(new THREE.Vector3());
          const torsoQ = this._getTorsoDeltaQuat('root');
          const dirThigh = new THREE.Vector3(0, -1, 0)
            .applyAxisAngle(new THREE.Vector3(1, 0, 0), -rad(hF[idx]))
            .applyAxisAngle(new THREE.Vector3(0, 0, 1), s * rad(hA[idx]))
            .applyAxisAngle(new THREE.Vector3(0, 1, 0), s * rad(hR[idx]))
            .applyQuaternion(torsoQ)
            .normalize();
          const targetKnee = hipPos.clone().addScaledVector(dirThigh, this.legL1);
          const rightVec = new THREE.Vector3(s, 0, 0).applyQuaternion(torsoQ).normalize();
          const shinAxis = dirThigh.clone().applyAxisAngle(
            new THREE.Vector3(1, 0, 0).applyAxisAngle(new THREE.Vector3(0, 1, 0), s * rad(hR[idx])).applyQuaternion(torsoQ),
            rad(Math.max(0, Math.min(152, kF[idx]))),
          ).normalize();
          const targetFoot = targetKnee.clone().addScaledVector(shinAxis, this.legL2);
          const pole = targetKnee.clone().addScaledVector(new THREE.Vector3(s * 0.25, 0, 1).applyQuaternion(torsoQ), 0.35);
          this._solveTwoBone(hip, this.rig.getBone(`upperleg02${side}`), knee, this.rig.getBone(`lowerleg02${side}`), foot, targetFoot, pole, this.legL1, this.legL2);
          if (p.footFlat !== false && aF[idx] === 0) {
            this._orientFootFlat(side, new THREE.Vector3(0, 0, 1));
          } else if (aF[idx]) {
            const toeFwd = new THREE.Vector3(0, Math.sin(rad(aF[idx])), Math.cos(rad(aF[idx]))).normalize();
            this._orientFootDirection(side, toeFwd);
          }
        }
      });
    }

    if (!p.mocapId && p.shoulderFlex !== undefined) {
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

          // Upper arm direction in torso-local frame
          const dirUA = new THREE.Vector3(0, -1, 0)
            .applyAxisAngle(new THREE.Vector3(0, 0, 1), s * rad(sA[idx]))
            .applyAxisAngle(new THREE.Vector3(1, 0, 0), -rad(sF[idx]))
            .normalize();
          // Elbow bend plane tilted by shoulderRot
          const bendRef = new THREE.Vector3(0, 0, 1)
            .applyAxisAngle(new THREE.Vector3(0, 1, 0), s * rad(sR[idx]))
            .applyAxisAngle(new THREE.Vector3(1, 0, 0), -rad(sF[idx]))
            .applyAxisAngle(new THREE.Vector3(0, 0, 1), s * rad(sA[idx]))
            .normalize();
          const flexRad = rad(Math.max(0, Math.min(155, eF[idx])));
          const dirFA = dirUA.clone().multiplyScalar(Math.cos(flexRad)).addScaledVector(bendRef, Math.sin(flexRad)).normalize();

          dirUA.applyQuaternion(torsoQ).normalize();
          dirFA.applyQuaternion(torsoQ).normalize();

          const elbowPos = armPos.clone().addScaledVector(dirUA, this.armL1);
          const targetWrist = elbowPos.clone().addScaledVector(dirFA, this.armL2);
          const pole = armPos.clone().addScaledVector(dirUA, 0.5).addScaledVector(bendRef.clone().applyQuaternion(torsoQ), -0.4);

          this._solveTwoBone(arm, this.rig.getBone(`upperarm02${side}`), elbow, this.rig.getBone(`lowerarm02${side}`), wrist, targetWrist, pole, this.armL1, this.armL2);
        }
      });
    }

    this.rig.root.updateMatrixWorld(true);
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

    if (groundMode === 'bench_flat') {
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
      // Position hips/pelvis so 0.418m thighs reach knees (y=0.068) AND 0.518m arms reach hands (y=0.022)
      const pL = this.rig.getBone('upperleg01L');
      if (pL) {
        pL.getWorldPosition(this._v1);
        this.rig.root.position.y += (0.486 - this._v1.y);
      }
    } else if (groundMode === 'treadmill') {
      this._snapLowestFootToY(0.135);
    } else if (groundMode === 'feet' && !pose.ikFeet) {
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

        // Target foot bone position sits +0.070m above sole surface (unless targetIsFootBone is true)
        const soleTarget = this._vTarget.fromArray(cfg.pos);
        const footTarget = soleTarget.clone();
        if (!cfg.targetIsFootBone) {
          const fwd = cfg.forward ? new THREE.Vector3().fromArray(cfg.forward).setY(0).normalize() : new THREE.Vector3(0, 0, 1);
          const sideVec = new THREE.Vector3().crossVectors(new THREE.Vector3(0, 1, 0), fwd).normalize(); // world +X when fwd=+Z
          const off = this.restSoleLocalOffset[side]; // {x, y=-0.070, z=+0.070}
          footTarget.y -= off.y;
          footTarget.addScaledVector(fwd, -off.z);
          footTarget.addScaledVector(sideVec, -off.x);
        }
        const pole = cfg.pole
          ? new THREE.Vector3().fromArray(cfg.pole)
          : footTarget.clone().add(new THREE.Vector3(side === 'L' ? 0.08 : -0.08, 0.42, 0.55));

        this._solveTwoBone(hip, hip2, knee, shin2, foot, footTarget, pole, this.legL1, this.legL2);

        if (cfg.flat !== false) {
          const fwd = cfg.forward ? new THREE.Vector3().fromArray(cfg.forward) : new THREE.Vector3(0, 0, 1);
          this._orientFootFlat(side, fwd);
        } else if (cfg.toeForward) {
          this._orientFootDirection(side, new THREE.Vector3().fromArray(cfg.toeForward));
        }
      }
    }

    // 1b. Solve kneeling pins (thigh anchored from hip to knee on mat, shin angled back to ankle on mat)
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
        this.rig.root.updateMatrixWorld(true);
        this._aimBoneToward(hip, knee, kneeTarget);
        if (hip2) this._aimBoneToward(hip2, knee, kneeTarget);
        this.rig.root.updateMatrixWorld(true);

        const ankleTarget = cfg.anklePos
          ? new THREE.Vector3().fromArray(cfg.anklePos)
          : kneeTarget.clone().add(new THREE.Vector3(0, -0.015, -0.42));
        this._aimBoneToward(knee, foot, ankleTarget);
        if (shin2) this._aimBoneToward(shin2, foot, ankleTarget);
        this.rig.root.updateMatrixWorld(true);
        if (cfg.toeBack) {
          this._orientFootDirection(side, new THREE.Vector3(0, -0.8, -0.6));
        }
      }
    }

    // 2. Solve arm IK if pinned or anchored to equipment handles/barbell
    if (ikHands) {
      for (const side of ['L', 'R']) {
        const cfg = ikHands[side];
        if (!cfg) continue;
        const arm = this.rig.getBone(`upperarm01${side}`);
        const arm2 = this.rig.getBone(`upperarm02${side}`);
        const elbow = this.rig.getBone(`lowerarm01${side}`);
        const fa2 = this.rig.getBone(`lowerarm02${side}`);
        const wrist = this.rig.getBone(`wrist${side}`);
        if (!arm || !elbow || !wrist) continue;

        // Account for palm offset (~0.068m along forearm->target) when target is grip center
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

        this._solveTwoBone(arm, arm2, elbow, fa2, wrist, wristTarget, pole, this.armL1, this.armL2);
      }
    }

    // Special grounding modes after IK
    if (groundMode === 'hanging' || groundMode === 'dip_bars') {
      const targetH = groundMode === 'dip_bars' ? 1.19 : 2.08;
      this.rig.root.updateMatrixWorld(true);
      this.rig.effectors.handL.gripPoint.getWorldPosition(this._v1);
      this.rig.root.position.y += (targetH - this._v1.y);
      this.rig.root.updateMatrixWorld(true);
    }
  }

  /**
   * Analytical law-of-cosines 2-Bone IK solver calibrated to MakeHuman split-bone chains,
   * plus 1 micro-correction step so effector lands < 1 mm from target.
   */
  _solveTwoBone(rootBone, midTwistBone, midBone, endTwistBone, endBone, targetWorld, poleWorld, L1, L2) {
    for (let iter = 0; iter < 4; iter++) {
      this.rig.root.updateMatrixWorld(true);
      rootBone.getWorldPosition(this._pRoot);
      const toTarget = this._v1.copy(targetWorld).sub(this._pRoot);
      let d = toTarget.length();
      const maxReach = (L1 + L2) * 0.998;
      const minReach = Math.abs(L1 - L2) + 0.02;
      d = Math.max(minReach, Math.min(maxReach, d));
      const dir = toTarget.clone().normalize();

      // Angle at shoulder/hip between dir and upper limb
      const cosA = Math.max(-1, Math.min(1, (L1 * L1 + d * d - L2 * L2) / (2 * L1 * d)));
      const sinA = Math.sqrt(Math.max(0, 1 - cosA * cosA));

      // Bend plane normal perpendicular to dir toward pole
      const toPole = this._v2.copy(poleWorld).sub(this._pRoot);
      const proj = dir.clone().multiplyScalar(toPole.dot(dir));
      const perp = toPole.sub(proj);
      if (perp.lengthSq() < 1e-6) perp.set(0, 0, 1);
      perp.normalize();

      const midGoal = this._pRoot.clone()
        .addScaledVector(dir, L1 * cosA)
        .addScaledVector(perp, L1 * sinA);

      // Aim rootBone directly toward midGoal
      this._aimBoneToward(rootBone, midBone, midGoal);
      if (midTwistBone) {
        // Align twist bone gently along chain plane
        this._aimBoneToward(midTwistBone, midBone, midGoal);
      }

      this.rig.root.updateMatrixWorld(true);
      // Aim midBone toward targetWorld
      this._aimBoneToward(midBone, endBone, targetWorld);
      if (endTwistBone) {
        this._aimBoneToward(endTwistBone, endBone, targetWorld);
      }

      this.rig.root.updateMatrixWorld(true);
      endBone.getWorldPosition(this._pEnd);
      if (this._pEnd.distanceTo(targetWorld) < 0.0005) break;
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
   * Stabilized Quaternion Grip Orientation (`gripMode`) — prevents gimbal flip on
   * lateral_raise, front_raise, bicep_curl, hammer_curl, bench_press, overhead_press, etc.!
   */
  _orientHands(pose, anchors) {
    const gripMode = pose.gripMode || anchors?.gripMode || 'natural';
    const fingerCurl = pose.fingerCurl ?? (anchors?.handProp && anchors.handProp !== 'none' ? 0.85 : 0.0);

    for (const side of ['L', 'R']) {
      const wrist = this.rig.getBone(`wrist${side}`);
      const elbow = this.rig.getBone(`lowerarm01${side}`);
      const arm = this.rig.getBone(`upperarm01${side}`);
      if (!wrist || !elbow) continue;

      this.rig.setFingerCurl(side, fingerCurl);
      if (gripMode === 'natural' && !pose.mocapId) continue;
      if (pose.mocapId && !pose.forceGripMode) continue;

      this.rig.root.updateMatrixWorld(true);
      const wPos = wrist.getWorldPosition(this._pEnd);
      const ePos = elbow.getWorldPosition(this._pMid);
      const faDir = this._vFwd.copy(wPos).sub(ePos).normalize();

      // Determine stable dorsal-back vector (`upDir`) perpendicular to forearm/bar without Euler flips
      let desiredDir = faDir.clone();
      let desiredBack = new THREE.Vector3(0, 1, 0);
      const s = side === 'L' ? 1 : -1;

      if (gripMode === 'pronated') {
        // Continuous anatomically natural pronated back-of-hand direction:
        // At sides (faDir ~ -Y), dorsal back faces outward (+s, 0.25, 0);
        // Raised laterally or forward, dorsal back faces smoothly upward (+Y) without singularity or flip!
        const downFrac = Math.max(0, -faDir.y);
        desiredBack.set(s * downFrac * 0.9, 1.0 - downFrac * 0.65, 0).normalize();
      } else if (gripMode === 'supinated') {
        // Palms face up/forward, dorsal back faces down/back
        const cross = new THREE.Vector3(s, 0, 0).cross(faDir).normalize();
        desiredBack.copy(cross.lengthSq() > 0.01 ? cross : new THREE.Vector3(0, -1, 0));
        if (desiredBack.y > 0.5) desiredBack.negate();
      } else if (gripMode === 'neutral') {
        // Hammer curl / chest fly / farmer walk: palms face inward toward torso midline (-s, 0, 0)
        desiredBack.set(s, 0, 0);
      } else if (gripMode === 'bar_locked') {
        // Continuous twist-free dorsal reference across horizontal/front/behind-head bar grips
        const xAxis = new THREE.Vector3(s, 0, 0);
        desiredBack.copy(xAxis).cross(faDir);
        if (desiredBack.lengthSq() < 0.02) desiredBack.set(0, 1, 0);
        else desiredBack.normalize();
      } else if (gripMode === 'flat_floor') {
        // Hand planted flat on horizontal floor/mat (+Y normal), fingers pointing toward +Z or away from shoulder
        const sPos = arm ? arm.getWorldPosition(new THREE.Vector3()) : ePos;
        const fwdHoriz = new THREE.Vector3(wPos.x - sPos.x, 0, wPos.z - sPos.z);
        if (fwdHoriz.lengthSq() < 0.002) fwdHoriz.set(0, 0, 1);
        desiredDir.copy(fwdHoriz.setY(0).normalize());
        desiredBack.set(0, 1, 0);
      } else if (gripMode === 'overhead') {
        desiredBack.set(0, 0, -1); // knuckles face back, palms face forward (+Z)
      }

      // Build clean orthonormal world basis matching restHandDir -> desiredDir, restHandUp -> ortho desiredBack
      this._alignBoneTwoAxes(
        wrist,
        this.restHandDir[side],
        this.restHandUp[side],
        desiredDir,
        desiredBack,
      );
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

  _alignBoneTwoAxes(bone, localFwd, localUp, targetFwdWorld, targetUpWorld) {
    // Orthogonalize target basis (Fwd = +X column, Up = +Y column, Side = Fwd x Up)
    const fW = targetFwdWorld.clone().normalize();
    const sW = fW.clone().cross(targetUpWorld);
    if (sW.lengthSq() < 1e-6) {
      sW.copy(fW).cross(new THREE.Vector3(1, 0, 0));
    }
    sW.normalize();
    const uW = sW.clone().cross(fW).normalize();

    const fL = localFwd.clone().normalize();
    const sL = fL.clone().cross(localUp).normalize();
    const uL = sL.clone().cross(fL).normalize();

    const mWorld = new THREE.Matrix4().makeBasis(fW, uW, sW);
    const mLocal = new THREE.Matrix4().makeBasis(fL, uL, sL).transpose(); // orthonormal inverse = transpose
    const qWorldTarget = new THREE.Quaternion().setFromRotationMatrix(mWorld.multiply(mLocal));

    bone.parent.getWorldQuaternion(this._qParent);
    bone.quaternion.copy(this._qParent.invert().multiply(qWorldTarget)).normalize();
  }

  _postGrounding(pose, groundMode) {
    if (groundMode === 'floor' && !pose.ikFeet && !pose.ikHands) {
      // Lower body carefully until lowest contact capsule surface touches floor/mat (y >= 0.014)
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

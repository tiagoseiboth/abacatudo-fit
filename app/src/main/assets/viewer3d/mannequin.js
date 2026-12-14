import * as THREE from './vendor/three.module.js';

const DEG2RAD = Math.PI / 180;
function rad(deg) { return (deg || 0) * DEG2RAD; }

function createLimbLathe(radiiPoints, radialSegs = 18) {
  const pts = radiiPoints.map(([r, y]) => new THREE.Vector2(Math.max(0.0005, r), y));
  const geo = new THREE.LatheGeometry(pts, radialSegs);
  geo.computeVertexNormals();
  return geo;
}

function createMuscleMesh(geometry, material, name, castShadow = true) {
  const mesh = new THREE.Mesh(geometry, material);
  mesh.castShadow = castShadow;
  mesh.receiveShadow = true;
  mesh.name = name;
  return mesh;
}

export class AnatomicalMannequin {
  constructor() {
    this.root = new THREE.Group();
    this.root.name = 'mannequinRoot';

    // Sculptural light matte athletic clay palette (high contrast against dark gym equipment)
    this.skinBaseMat = new THREE.MeshStandardMaterial({
      color: 0x869688,
      roughness: 0.56,
      metalness: 0.06,
    });
    this.jointAccentMat = new THREE.MeshStandardMaterial({
      color: 0x627064,
      roughness: 0.50,
      metalness: 0.10,
    });
    this.shortsMat = new THREE.MeshStandardMaterial({
      color: 0x2d3730,
      roughness: 0.68,
      metalness: 0.08,
    });
    this.headMat = new THREE.MeshStandardMaterial({
      color: 0x99a99b,
      roughness: 0.48,
      metalness: 0.05,
    });
    this.visorMat = new THREE.MeshStandardMaterial({
      color: 0x568f2d,
      roughness: 0.35,
      metalness: 0.22,
      emissive: 0x21440d,
      emissiveIntensity: 0.25,
    });
    this.shoeMat = new THREE.MeshStandardMaterial({
      color: 0x2b332d,
      roughness: 0.55,
      metalness: 0.10,
    });
    this.shoeSoleMat = new THREE.MeshStandardMaterial({
      color: 0xeaf4df,
      roughness: 0.70,
      metalness: 0.04,
    });

    this.muscleGroups = [
      'chest', 'back', 'shoulders', 'biceps', 'triceps',
      'forearms', 'core', 'posterior_glutes', 'quads', 'calves',
    ];
    this.muscleMaterials = {};
    for (const g of this.muscleGroups) {
      this.muscleMaterials[g] = new THREE.MeshStandardMaterial({
        color: 0x869688,
        roughness: 0.46,
        metalness: 0.06,
        emissive: 0x000000,
        emissiveIntensity: 0.0,
      });
    }

    this.primaryMuscle = 'chest';
    this.secondaryMuscles = [];
    this.baseBodyHex = 0x869688;
    this.primaryHighlightHex = 0xe5533d;
    this.secondaryHighlightHex = 0xe5a91a;

    // Hierarchy groups
    this.bodyPivot = new THREE.Group();
    this.root.add(this.bodyPivot);

    this.pelvis = new THREE.Group();
    this.pelvis.position.set(0, 0.94, 0);
    this.bodyPivot.add(this.pelvis);

    this.spineLower = new THREE.Group();
    this.spineLower.position.set(0, 0.09, 0);
    this.pelvis.add(this.spineLower);

    this.spineUpper = new THREE.Group();
    this.spineUpper.position.set(0, 0.18, 0);
    this.spineLower.add(this.spineUpper);

    this.chest = new THREE.Group();
    this.chest.position.set(0, 0.12, 0);
    this.spineUpper.add(this.chest);

    this.neck = new THREE.Group();
    this.neck.position.set(0, 0.135, 0);
    this.chest.add(this.neck);

    this.head = new THREE.Group();
    this.head.position.set(0, 0.085, 0);
    this.neck.add(this.head);

    // Back squat bar anchor (behind rear traps, never colliding with head)
    this.backBarAnchor = new THREE.Object3D();
    this.backBarAnchor.position.set(0, 0.155, -0.095);
    this.chest.add(this.backBarAnchor);

    this.joints = {
      L: this._createArmChain(+1),
      R: this._createArmChain(-1),
    };
    this.legs = {
      L: this._createLegChain(+1),
      R: this._createLegChain(-1),
    };

    this._buildPelvisAndTorso();
    this._buildHead();

    // Contact anchor points used for grounding
    this.contactAnchors = [];
    for (const side of ['L', 'R']) {
      for (const zOff of [-0.045, 0.045, 0.125]) {
        const a = new THREE.Object3D();
        a.position.set(0, -0.055, zOff);
        this.legs[side].foot.add(a);
        this.contactAnchors.push({ obj: a, kind: 'foot' });
      }
      const kneeA = new THREE.Object3D();
      kneeA.position.set(0, -0.02, 0.055);
      this.legs[side].knee.add(kneeA);
      this.contactAnchors.push({ obj: kneeA, kind: 'floor' });

      const handA = new THREE.Object3D();
      handA.position.set(0, -0.068, 0.0);
      this.joints[side].hand.add(handA);
      this.contactAnchors.push({ obj: handA, kind: 'floor' });
    }
    const hipBackA = new THREE.Object3D();
    hipBackA.position.set(0, -0.02, -0.11);
    this.pelvis.add(hipBackA);
    this.contactAnchors.push({ obj: hipBackA, kind: 'supine' });

    this._tmpVec = new THREE.Vector3();
  }

  _createArmChain(sideSign) {
    const clavicle = new THREE.Group();
    clavicle.position.set(sideSign * 0.188, 0.075, 0);
    this.chest.add(clavicle);

    const upperArm = new THREE.Group();
    upperArm.rotation.order = 'XZY';
    clavicle.add(upperArm);

    // Rounded deltoid cap
    const deltGeo = new THREE.SphereGeometry(0.068, 18, 14);
    deltGeo.scale(1.06, 1.04, 0.96);
    const deltoid = createMuscleMesh(deltGeo, this.muscleMaterials.shoulders, `deltoid_${sideSign}`);
    deltoid.position.set(sideSign * 0.005, -0.010, 0);
    upperArm.add(deltoid);

    // Sculpted upper arm
    const uaGeo = createLimbLathe([
      [0.050, 0.0],
      [0.055, -0.08],
      [0.052, -0.17],
      [0.043, -0.26],
      [0.036, -0.28],
    ], 16);
    upperArm.add(createMuscleMesh(uaGeo, this.skinBaseMat, `upperArmCore_${sideSign}`));

    // Biceps belly (+Z front)
    const biGeo = new THREE.SphereGeometry(0.042, 16, 12);
    biGeo.scale(0.84, 1.72, 0.68);
    const biceps = createMuscleMesh(biGeo, this.muscleMaterials.biceps, `biceps_${sideSign}`, false);
    biceps.position.set(0, -0.14, 0.026);
    upperArm.add(biceps);

    // Triceps belly (-Z back)
    const triGeo = new THREE.SphereGeometry(0.044, 16, 12);
    triGeo.scale(0.88, 1.78, 0.68);
    const triceps = createMuscleMesh(triGeo, this.muscleMaterials.triceps, `triceps_${sideSign}`, false);
    triceps.position.set(0, -0.135, -0.026);
    upperArm.add(triceps);

    const elbow = new THREE.Group();
    elbow.position.set(0, -0.28, 0);
    upperArm.add(elbow);

    elbow.add(createMuscleMesh(new THREE.SphereGeometry(0.039, 14, 10), this.jointAccentMat, `elbowCap_${sideSign}`));

    const forearm = new THREE.Group();
    forearm.rotation.order = 'YXZ';
    elbow.add(forearm);

    const faGeo = createLimbLathe([
      [0.039, 0.0],
      [0.046, -0.075],
      [0.040, -0.16],
      [0.030, -0.245],
    ], 16);
    forearm.add(createMuscleMesh(faGeo, this.skinBaseMat, `forearmCore_${sideSign}`));

    const faMuscleGeo = new THREE.SphereGeometry(0.041, 14, 10);
    faMuscleGeo.scale(0.92, 1.82, 0.88);
    const faMuscle = createMuscleMesh(faMuscleGeo, this.muscleMaterials.forearms, `forearmMuscle_${sideSign}`, false);
    faMuscle.position.set(0, -0.095, 0.006);
    forearm.add(faMuscle);

    const wrist = new THREE.Group();
    wrist.position.set(0, -0.245, 0);
    forearm.add(wrist);

    const hand = new THREE.Group();
    wrist.add(hand);

    const palmGeo = new THREE.CapsuleGeometry(0.028, 0.042, 6, 10);
    const palm = createMuscleMesh(palmGeo, this.headMat, `palm_${sideSign}`);
    palm.scale.set(0.85, 1.0, 1.15);
    palm.position.set(0, -0.040, 0.004);
    hand.add(palm);

    const thumbGeo = new THREE.CapsuleGeometry(0.012, 0.032, 4, 8);
    const thumb = createMuscleMesh(thumbGeo, this.headMat, `thumb_${sideSign}`);
    thumb.position.set(-sideSign * 0.016, -0.024, 0.034);
    thumb.rotation.x = 0.45;
    hand.add(thumb);

    const gripPoint = new THREE.Object3D();
    gripPoint.position.set(0, -0.046, 0.008);
    hand.add(gripPoint);

    return { clavicle, upperArm, elbow, forearm, wrist, hand, gripPoint };
  }

  _createLegChain(sideSign) {
    const hip = new THREE.Group();
    hip.position.set(sideSign * 0.105, -0.035, 0);
    hip.rotation.order = 'XZY';
    this.pelvis.add(hip);

    // Glute lobe (-Z)
    const gluteGeo = new THREE.SphereGeometry(0.086, 16, 12);
    gluteGeo.scale(0.95, 1.06, 0.90);
    const glute = createMuscleMesh(gluteGeo, this.muscleMaterials.posterior_glutes, `glute_${sideSign}`, false);
    glute.position.set(sideSign * 0.004, -0.025, -0.048);
    hip.add(glute);

    // Thigh core + shorts sleeve cleanly wrapping thighCore without z-fighting
    const shortsLegGeo = new THREE.CylinderGeometry(0.086, 0.083, 0.145, 16);
    const shortsLeg = createMuscleMesh(shortsLegGeo, this.shortsMat, `shortsLeg_${sideSign}`);
    shortsLeg.position.set(0, -0.072, 0);
    hip.add(shortsLeg);

    const thighGeo = createLimbLathe([
      [0.074, 0.0],
      [0.082, -0.10],
      [0.073, -0.24],
      [0.056, -0.39],
      [0.051, -0.42],
    ], 18);
    hip.add(createMuscleMesh(thighGeo, this.skinBaseMat, `thighCore_${sideSign}`));

    // Quads sweep (+Z)
    const quadGeo = new THREE.SphereGeometry(0.066, 16, 12);
    quadGeo.scale(0.92, 2.20, 0.66);
    const quad = createMuscleMesh(quadGeo, this.muscleMaterials.quads, `quad_${sideSign}`, false);
    quad.position.set(0, -0.21, 0.038);
    hip.add(quad);

    // Hamstring sweep (-Z)
    const hamGeo = new THREE.SphereGeometry(0.060, 16, 12);
    hamGeo.scale(0.88, 2.10, 0.64);
    const ham = createMuscleMesh(hamGeo, this.muscleMaterials.posterior_glutes, `ham_${sideSign}`, false);
    ham.position.set(0, -0.215, -0.034);
    hip.add(ham);

    const knee = new THREE.Group();
    knee.position.set(0, -0.42, 0);
    hip.add(knee);

    knee.add(createMuscleMesh(new THREE.SphereGeometry(0.052, 14, 10), this.jointAccentMat, `kneeCap_${sideSign}`));

    const shin = new THREE.Group();
    knee.add(shin);

    const shinGeo = createLimbLathe([
      [0.051, 0.0],
      [0.055, -0.11],
      [0.044, -0.24],
      [0.036, -0.39],
    ], 16);
    shin.add(createMuscleMesh(shinGeo, this.skinBaseMat, `shinCore_${sideSign}`));

    // Calf (-Z)
    const calfGeo = new THREE.SphereGeometry(0.046, 16, 12);
    calfGeo.scale(0.92, 1.82, 0.72);
    const calf = createMuscleMesh(calfGeo, this.muscleMaterials.calves, `calf_${sideSign}`, false);
    calf.position.set(0, -0.145, -0.024);
    shin.add(calf);

    const ankle = new THREE.Group();
    ankle.position.set(0, -0.395, 0);
    shin.add(ankle);

    ankle.add(createMuscleMesh(new THREE.SphereGeometry(0.037, 12, 10), this.jointAccentMat, `ankleCap_${sideSign}`));

    const foot = new THREE.Group();
    ankle.add(foot);

    // Rounded athletic sneaker (heel + midfoot + rounded toe + midsole)
    const shoeBodyGeo = new THREE.CapsuleGeometry(0.038, 0.115, 6, 12);
    const shoeBody = createMuscleMesh(shoeBodyGeo, this.shoeMat, `shoeBody_${sideSign}`);
    shoeBody.rotation.x = Math.PI / 2;
    shoeBody.scale.set(1.12, 1.0, 0.72);
    shoeBody.position.set(0, -0.024, 0.045);
    foot.add(shoeBody);

    const soleGeo = new THREE.CapsuleGeometry(0.041, 0.118, 4, 12);
    const sole = createMuscleMesh(soleGeo, this.shoeSoleMat, `shoeSole_${sideSign}`);
    sole.rotation.x = Math.PI / 2;
    sole.scale.set(1.14, 1.0, 0.25);
    sole.position.set(0, -0.046, 0.045);
    foot.add(sole);

    const solePoint = new THREE.Object3D();
    solePoint.position.set(0, -0.056, 0.045);
    foot.add(solePoint);

    return { hip, knee, shin, ankle, foot, solePoint };
  }

  _buildPelvisAndTorso() {
    // Pelvis athletic shorts
    const pelvisGeo = createLimbLathe([
      [0.01, -0.08],
      [0.135, -0.06],
      [0.146, 0.02],
      [0.136, 0.09],
      [0.01, 0.10],
    ], 20);
    pelvisGeo.scale(1.12, 1.0, 0.78);
    const pelvisMesh = createMuscleMesh(pelvisGeo, this.shortsMat, 'pelvisMesh');
    this.pelvis.add(pelvisMesh);

    // Lower spine / waist (tucked cleanly inside top rim of pelvisMesh without jagged waist intersection)
    const waistGeo = createLimbLathe([
      [0.01, -0.05],
      [0.116, -0.03],
      [0.122, 0.04],
      [0.126, 0.11],
      [0.138, 0.21],
      [0.01, 0.23],
    ], 20);
    waistGeo.scale(1.10, 1.0, 0.78);
    const waistMesh = createMuscleMesh(waistGeo, this.skinBaseMat, 'waistMesh');
    this.spineLower.add(waistMesh);

    // Spine junction bridge ball
    const spineBall = createMuscleMesh(new THREE.SphereGeometry(0.115, 16, 12), this.skinBaseMat, 'spineBridge');
    spineBall.scale.set(1.12, 0.9, 0.78);
    spineBall.position.set(0, 0.02, 0);
    this.spineUpper.add(spineBall);

    // Ab pads (+Z)
    for (let row = 0; row < 3; row++) {
      for (const s of [-1, 1]) {
        const abGeo = new THREE.SphereGeometry(0.034, 12, 10);
        abGeo.scale(1.02, 0.76, 0.52);
        const ab = createMuscleMesh(abGeo, this.muscleMaterials.core, `abs_${row}_${s}`, false);
        ab.position.set(s * 0.037, 0.025 + row * 0.056, 0.084);
        this.spineLower.add(ab);
      }
    }
    // Obliques
    for (const s of [-1, 1]) {
      const obGeo = new THREE.SphereGeometry(0.046, 12, 10);
      obGeo.scale(0.62, 1.55, 0.80);
      const ob = createMuscleMesh(obGeo, this.muscleMaterials.core, `oblique_${s}`, false);
      ob.position.set(s * 0.114, 0.09, 0.02);
      this.spineLower.add(ob);
    }
    // Lumbar erectors (-Z)
    for (const s of [-1, 1]) {
      const lumGeo = new THREE.SphereGeometry(0.044, 12, 10);
      lumGeo.scale(0.75, 1.65, 0.65);
      const lum = createMuscleMesh(lumGeo, this.muscleMaterials.back, `lumbar_${s}`, false);
      lum.position.set(s * 0.046, 0.095, -0.072);
      this.spineLower.add(lum);
    }

    // Smooth sculpted ribcage/upper torso (tapered smoothly at top & bottom — zero flat barrel edge!)
    const ribGeo = createLimbLathe([
      [0.01, -0.17],
      [0.125, -0.14],
      [0.148, -0.04],
      [0.178, 0.08],
      [0.146, 0.13],
      [0.068, 0.155],
      [0.01, 0.16],
    ], 22);
    ribGeo.scale(1.16, 1.0, 0.76);
    const ribMesh = createMuscleMesh(ribGeo, this.skinBaseMat, 'ribcageMesh');
    this.chest.add(ribMesh);

    // Pectorals (+Z)
    for (const s of [-1, 1]) {
      const pecGeo = new THREE.SphereGeometry(0.080, 16, 12);
      pecGeo.scale(1.04, 0.76, 0.52);
      const pec = createMuscleMesh(pecGeo, this.muscleMaterials.chest, `pec_${s}`, false);
      pec.position.set(s * 0.078, 0.052, 0.092);
      this.chest.add(pec);
    }

    // Lats (-Z wide V-taper)
    for (const s of [-1, 1]) {
      const latGeo = new THREE.SphereGeometry(0.090, 16, 12);
      latGeo.scale(0.92, 1.38, 0.50);
      const lat = createMuscleMesh(latGeo, this.muscleMaterials.back, `lat_${s}`, false);
      lat.position.set(s * 0.105, 0.030, -0.070);
      lat.rotation.z = s * 0.16;
      this.chest.add(lat);
    }

    // Traps (top back + neck base)
    const trapGeo = new THREE.SphereGeometry(0.086, 14, 12);
    trapGeo.scale(1.44, 0.72, 0.68);
    const traps = createMuscleMesh(trapGeo, this.muscleMaterials.back, 'traps', false);
    traps.position.set(0, 0.130, -0.036);
    this.chest.add(traps);
  }

  _buildHead() {
    const neckGeo = createLimbLathe([
      [0.056, -0.015],
      [0.048, 0.04],
      [0.046, 0.09],
    ], 14);
    const neckMesh = createMuscleMesh(neckGeo, this.headMat, 'neckMesh');
    this.neck.add(neckMesh);

    const skullGeo = new THREE.SphereGeometry(0.096, 20, 16);
    skullGeo.scale(0.88, 1.08, 0.96);
    const skull = createMuscleMesh(skullGeo, this.headMat, 'skull');
    skull.position.set(0, 0.086, 0.004);
    this.head.add(skull);

    // Visor strip (+Z)
    const visorGeo = new THREE.CapsuleGeometry(0.014, 0.078, 4, 8);
    const visor = createMuscleMesh(visorGeo, this.visorMat, 'visor');
    visor.rotation.z = Math.PI / 2;
    visor.position.set(0, 0.096, 0.082);
    this.head.add(visor);

    // Headband detail
    const bandGeo = new THREE.TorusGeometry(0.085, 0.011, 8, 24);
    const band = createMuscleMesh(bandGeo, this.visorMat, 'headband');
    band.rotation.x = Math.PI / 2;
    band.scale.set(0.95, 1.02, 1.0);
    band.position.set(0, 0.132, 0.004);
    this.head.add(band);
  }

  setThemeColors({ isDark, accentHex }) {
    this.baseBodyHex = isDark ? 0x91a394 : 0x849486;
    this.skinBaseMat.color.setHex(this.baseBodyHex);
    this.jointAccentMat.color.setHex(isDark ? 0x6b7c6e : 0x627064);
    this.headMat.color.setHex(isDark ? 0xa3b5a5 : 0x97a799);
    if (accentHex) {
      this.visorMat.color.set(accentHex);
    }
    this.updateMuscleIntensity(0.4);
  }

  setActiveMuscles(primaryMuscle, secondaryMuscles = [], intensity = 0.5) {
    this.primaryMuscle = primaryMuscle || 'chest';
    this.secondaryMuscles = Array.isArray(secondaryMuscles) ? secondaryMuscles : [];
    this.updateMuscleIntensity(intensity);
  }

  updateMuscleIntensity(activation = 0.5) {
    const pulse = Math.max(0, Math.min(1, activation));
    const isGlobalCardio = this.primaryMuscle === 'cardio';
    const isGlobalMobility = this.primaryMuscle === 'mobility';

    for (const g of this.muscleGroups) {
      const mat = this.muscleMaterials[g];
      const isPrimary = g === this.primaryMuscle;
      const isSecondary = this.secondaryMuscles.includes(g);

      if (isPrimary) {
        mat.color.setHex(this.primaryHighlightHex);
        mat.emissive.setHex(this.primaryHighlightHex);
        mat.emissiveIntensity = 0.14 + pulse * 0.30;
      } else if (isSecondary) {
        mat.color.setHex(this.secondaryHighlightHex);
        mat.emissive.setHex(this.secondaryHighlightHex);
        mat.emissiveIntensity = 0.06 + pulse * 0.14;
      } else if (isGlobalCardio && ['quads', 'calves', 'posterior_glutes', 'core'].includes(g)) {
        mat.color.setHex(0x64b843);
        mat.emissive.setHex(0x568f2d);
        mat.emissiveIntensity = 0.10 + pulse * 0.18;
      } else if (isGlobalMobility && ['core', 'back', 'shoulders', 'posterior_glutes'].includes(g)) {
        mat.color.setHex(0x3ba8d8);
        mat.emissive.setHex(0x1e88b8);
        mat.emissiveIntensity = 0.08 + pulse * 0.16;
      } else {
        mat.color.setHex(this.baseBodyHex);
        mat.emissive.setHex(0x000000);
        mat.emissiveIntensity = 0.0;
      }
    }
  }

  applyPose(pose = {}, groundMode = 'feet') {
    const p = pose;
    const pair = (v, def = 0) => (Array.isArray(v) ? [v[0] ?? def, v[1] ?? def] : [v ?? def, v ?? def]);

    const rp = p.rootPos || [0, 0, 0];
    this.root.position.set(rp[0] || 0, rp[1] || 0, rp[2] || 0);
    this.root.rotation.set(0, rad(p.bodyYaw || 0), 0);

    this.pelvis.position.set(0, 0.94, 0);
    this.pelvis.rotation.order = 'YXZ';
    this.pelvis.rotation.set(
      rad(p.bodyPitch || 0),
      0,
      rad(p.bodyRoll || 0),
    );

    const spineFlex = p.spineFlex || 0;
    const spineTwist = p.spineTwist || 0;
    const spineTilt = p.spineTilt || 0;
    this.spineLower.rotation.order = 'YXZ';
    this.spineLower.rotation.set(rad(spineFlex * 0.52), rad(spineTwist * 0.45), rad(spineTilt * 0.5));
    this.spineUpper.rotation.order = 'YXZ';
    this.spineUpper.rotation.set(rad(spineFlex * 0.48), rad(spineTwist * 0.55), rad(spineTilt * 0.5));
    this.chest.rotation.set(0, 0, 0);

    this.neck.rotation.order = 'YXZ';
    this.neck.rotation.set(rad((p.neckFlex || 0) * 0.5), rad((p.neckYaw || 0) * 0.4), 0);
    this.head.rotation.order = 'YXZ';
    this.head.rotation.set(rad((p.neckFlex || 0) * 0.5), rad((p.neckYaw || 0) * 0.6), 0);

    const sFlex = pair(p.shoulderFlex, 0);
    const sAbd = pair(p.shoulderAbd, 10);
    const sRot = pair(p.shoulderRot, 0);
    const eFlex = pair(p.elbowFlex, 10);
    const fTwist = pair(p.forearmTwist, 0);
    const wFlex = pair(p.wristFlex, 0);

    ['L', 'R'].forEach((side, idx) => {
      const sign = side === 'L' ? +1 : -1;
      const arm = this.joints[side];
      const elev = Array.isArray(p.shoulderElev) ? (p.shoulderElev[idx] || 0) : (p.shoulderElev || 0);
      arm.clavicle.position.y = 0.075 + elev;
      arm.upperArm.rotation.set(
        -rad(sFlex[idx]),
        sign * rad(sRot[idx]),
        sign * rad(sAbd[idx]),
      );
      arm.elbow.rotation.set(-rad(Math.max(0, Math.min(155, eFlex[idx]))), 0, 0);
      arm.forearm.rotation.set(0, sign * rad(fTwist[idx]), 0);
      arm.wrist.rotation.set(-rad(wFlex[idx]), 0, 0);
    });

    const hFlex = pair(p.hipFlex, 0);
    const hAbd = pair(p.hipAbd, 4);
    const hRot = pair(p.hipRot, 0);
    const kFlex = pair(p.kneeFlex, 4);
    const aFlex = pair(p.ankleFlex, 0);

    ['L', 'R'].forEach((side, idx) => {
      const sign = side === 'L' ? +1 : -1;
      const leg = this.legs[side];
      leg.hip.rotation.set(
        -rad(hFlex[idx]),
        sign * rad(hRot[idx]),
        sign * rad(hAbd[idx]),
      );
      leg.knee.rotation.set(rad(Math.max(0, Math.min(152, kFlex[idx]))), 0, 0);
      leg.ankle.rotation.set(-rad(aFlex[idx]), 0, 0);
    });

    this.root.updateMatrixWorld(true);

    if (groundMode === 'feet') {
      let minY = Infinity;
      for (const a of this.contactAnchors) {
        if (a.kind === 'foot') {
          a.obj.getWorldPosition(this._tmpVec);
          if (this._tmpVec.y < minY) minY = this._tmpVec.y;
        }
      }
      if (Number.isFinite(minY)) {
        this.root.position.y -= minY;
      }
    } else if (groundMode === 'treadmill') {
      let minY = Infinity;
      for (const a of this.contactAnchors) {
        if (a.kind === 'foot') {
          a.obj.getWorldPosition(this._tmpVec);
          if (this._tmpVec.y < minY) minY = this._tmpVec.y;
        }
      }
      if (Number.isFinite(minY)) {
        this.root.position.y += (0.135 - minY);
      }
    } else if (groundMode === 'floor') {
      let minY = Infinity;
      for (const a of this.contactAnchors) {
        a.obj.getWorldPosition(this._tmpVec);
        if (this._tmpVec.y < minY) minY = this._tmpVec.y;
      }
      if (Number.isFinite(minY)) {
        this.root.position.y -= (minY - 0.016);
      }
    } else if (groundMode === 'seated_floor') {
      this.pelvis.getWorldPosition(this._tmpVec);
      this.root.position.y += (0.15 - this._tmpVec.y);
    } else if (groundMode === 'bench_flat') {
      this.pelvis.getWorldPosition(this._tmpVec);
      this.root.position.y += (0.525 - this._tmpVec.y);
    } else if (groundMode === 'bench_seated') {
      this.pelvis.getWorldPosition(this._tmpVec);
      this.root.position.y += (0.505 - this._tmpVec.y);
    } else if (groundMode === 'bench_incline') {
      this.pelvis.getWorldPosition(this._tmpVec);
      this.root.position.y += (0.50 - this._tmpVec.y);
    } else if (groundMode === 'bench_decline') {
      this.pelvis.getWorldPosition(this._tmpVec);
      this.root.position.y += (0.56 - this._tmpVec.y);
    } else if (groundMode === 'bench_roman') {
      this.pelvis.getWorldPosition(this._tmpVec);
      this.root.position.y += (0.86 - this._tmpVec.y);
      this.root.position.z += (0.02 - this._tmpVec.z);
    } else if (groundMode === 'hanging') {
      const gL = this._tmpVec;
      this.joints.L.gripPoint.getWorldPosition(gL);
      this.root.position.y += (2.08 - gL.y);
    } else if (groundMode === 'dip_bars') {
      const gL = this._tmpVec;
      this.joints.L.gripPoint.getWorldPosition(gL);
      this.root.position.y += (1.19 - gL.y);
    }

    this.root.updateMatrixWorld(true);
  }

  getGripPositions(targetL, targetR) {
    this.joints.L.gripPoint.getWorldPosition(targetL);
    this.joints.R.gripPoint.getWorldPosition(targetR);
  }

  getGripWorldQuaternions(qL, qR) {
    this.joints.L.hand.getWorldQuaternion(qL);
    this.joints.R.hand.getWorldQuaternion(qR);
  }

  getBackBarAnchorPosition(target) {
    this.backBarAnchor.getWorldPosition(target);
  }

  getBoneWorldPosition(boneName, target) {
    switch (boneName) {
      case 'handL': this.joints.L.gripPoint.getWorldPosition(target); break;
      case 'handR': this.joints.R.gripPoint.getWorldPosition(target); break;
      case 'elbowR': this.joints.R.elbow.getWorldPosition(target); break;
      case 'pelvis': this.pelvis.getWorldPosition(target); break;
      case 'footL': this.legs.L.solePoint.getWorldPosition(target); break;
      case 'footR': this.legs.R.solePoint.getWorldPosition(target); break;
      case 'barMid': {
        const b = new THREE.Vector3();
        this.joints.L.gripPoint.getWorldPosition(target);
        this.joints.R.gripPoint.getWorldPosition(b);
        target.add(b).multiplyScalar(0.5);
        break;
      }
      default: this.pelvis.getWorldPosition(target); break;
    }
    return target;
  }

  dispose() {
    this.root.traverse((obj) => {
      if (obj.isMesh) {
        obj.geometry?.dispose();
      }
    });
    this.skinBaseMat.dispose();
    this.jointAccentMat.dispose();
    this.shortsMat.dispose();
    this.headMat.dispose();
    this.visorMat.dispose();
    this.shoeMat.dispose();
    this.shoeSoleMat.dispose();
    Object.values(this.muscleMaterials).forEach((m) => m.dispose());
  }
}

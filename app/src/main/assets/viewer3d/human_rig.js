import * as THREE from './vendor/three.module.js';
import { GLTFLoader } from './vendor/GLTFLoader.js';

const DEG2RAD = Math.PI / 180;
function rad(d) { return (d || 0) * DEG2RAD; }

export const MUSCLE_GROUPS = [
  'chest', 'back', 'shoulders', 'biceps', 'triceps',
  'forearms', 'core', 'posterior_glutes', 'quads', 'calves',
];

export class HumanRig {
  /**
   * Constructs a HumanRig from a parsed GLTF object (shared single continuous MakeHuman SkinnedMesh).
   */
  constructor(gltf) {
    this.root = new THREE.Group();
    this.root.name = 'humanRigRoot';
    this.modelScene = gltf.scene;
    this.root.add(this.modelScene);

    this.mesh = null;
    this.bones = {};
    this.modelScene.traverse((o) => {
      if (o.isSkinnedMesh && !this.mesh) {
        this.mesh = o;
      }
      if (o.isBone) {
        this.bones[o.name] = o;
      }
    });
    if (!this.mesh) {
      throw new Error('human_athletic.glb missing SkinnedMesh');
    }

    this.mesh.castShadow = true;
    this.mesh.receiveShadow = true;
    this.mesh.frustumCulled = false;

    // Ensure standard PBR material respects vertex colors smoothly
    this.bodyMaterial = new THREE.MeshStandardMaterial({
      color: 0xffffff,
      vertexColors: true,
      roughness: 0.56,
      metalness: 0.05,
      side: THREE.FrontSide,
    });
    this.mesh.material = this.bodyMaterial;

    // Reset skeleton to clean rest pose & capture rest transforms
    this.mesh.skeleton.pose();
    this.modelScene.updateMatrixWorld(true);

    this.restState = {};
    this.restWorldQuatInv = {};
    for (const b of this.mesh.skeleton.bones) {
      this.restState[b.name] = {
        pos: b.position.clone(),
        quat: b.quaternion.clone(),
      };
      this.restWorldQuatInv[b.name] = b.getWorldQuaternion(new THREE.Quaternion()).invert();
    }

    // Create anatomical grip & sole Object3D attachments inside wrist / foot bones
    this._attachEffectorAnchors();
    this._buildVertexTerritoryMasks();

    // Theme & highlight colors
    this.baseClayColor = new THREE.Color(0x92a194);
    this.shortsColor = new THREE.Color(0x262e28);
    this.shoeColor = new THREE.Color(0x242a25);
    this.soleColor = new THREE.Color(0xdce8cd);
    this.hairColor = new THREE.Color(0x4b574e);
    this.primaryHighlightColor = new THREE.Color(0xe5533d);
    this.secondaryHighlightColor = new THREE.Color(0xe5a91a);
    this.cardioColor = new THREE.Color(0x64b843);
    this.mobilityColor = new THREE.Color(0x3ba8d8);

    this.primaryMuscle = 'chest';
    this.secondaryMuscles = [];
    this.activeMuscleSide = 'both';
    this.updateMuscleIntensity(0.4);

    // Scratch vectors/quaternions for zero-GC queries
    this._v0 = new THREE.Vector3();
    this._v1 = new THREE.Vector3();
    this._q0 = new THREE.Quaternion();
  }

  static async loadFromUrl(url = './models/human_athletic.glb') {
    const loader = new GLTFLoader();
    const gltf = await loader.loadAsync(url);
    return new HumanRig(gltf);
  }

  static async loadFromArrayBuffer(arrayBuffer) {
    const loader = new GLTFLoader();
    const gltf = await new Promise((resolve, reject) => {
      loader.parse(arrayBuffer, '', resolve, reject);
    });
    return new HumanRig(gltf);
  }

  getBone(name) {
    return this.bones[name] || this.bones[name?.replace(/\./g, '')] || null;
  }

  resetToRestPose() {
    this.root.position.set(0, 0, 0);
    this.root.rotation.set(0, 0, 0);
    for (const [name, st] of Object.entries(this.restState)) {
      const b = this.bones[name];
      if (b) {
        b.position.copy(st.pos);
        b.quaternion.copy(st.quat);
      }
    }
    this.root.updateMatrixWorld(true);
  }

  _attachEffectorAnchors() {
    this.effectors = {};

    // Sole anchors aligned directly to floor y=0.000 in rest pose
    for (const side of ['L', 'R']) {
      const foot = this.getBone(`foot${side}`);
      const toe = this.getBone(`toe1-1${side}`);
      const wrist = this.getBone(`wrist${side}`);
      const fingerMid = this.getBone(`finger3-1${side}`) || this.getBone(`metacarpal2${side}`);

      if (foot) {
        const fw = new THREE.Vector3();
        foot.getWorldPosition(fw);
        const tw = toe ? toe.getWorldPosition(new THREE.Vector3()) : fw.clone().add(new THREE.Vector3(0, -0.04, 0.14));

        const solePoint = new THREE.Object3D();
        solePoint.name = `solePoint_${side}`;
        const worldSole = new THREE.Vector3(fw.x, 0.001, (fw.z + tw.z) * 0.5);
        foot.worldToLocal(worldSole);
        solePoint.position.copy(worldSole);
        foot.add(solePoint);

        const heelPoint = new THREE.Object3D();
        const worldHeel = new THREE.Vector3(fw.x, 0.001, fw.z - 0.04);
        foot.worldToLocal(worldHeel);
        heelPoint.position.copy(worldHeel);
        foot.add(heelPoint);

        const ballPoint = new THREE.Object3D();
        const worldBall = new THREE.Vector3(tw.x, 0.001, tw.z + 0.01);
        foot.worldToLocal(worldBall);
        ballPoint.position.copy(worldBall);
        foot.add(ballPoint);

        this.effectors[`foot${side}`] = { bone: foot, toe, solePoint, heelPoint, ballPoint };
      }

      if (wrist) {
        const ww = new THREE.Vector3();
        wrist.getWorldPosition(ww);
        const mw = fingerMid ? fingerMid.getWorldPosition(new THREE.Vector3()) : ww.clone().add(new THREE.Vector3(0, -0.05, 0.07));
        const palmWorld = ww.clone().lerp(mw, 0.62);
        const gripPoint = new THREE.Object3D();
        gripPoint.name = `gripPoint_${side}`;
        const localGrip = palmWorld.clone();
        wrist.worldToLocal(localGrip);
        gripPoint.position.copy(localGrip);
        wrist.add(gripPoint);

        this.effectors[`hand${side}`] = { bone: wrist, gripPoint };
      }
    }

    // Back barbell anchor sitting snugly directly on upper traps
    const spine01 = this.getBone('spine01');
    this.backBarAnchor = new THREE.Object3D();
    if (spine01) {
      const worldBack = new THREE.Vector3(0, 1.41, -0.065);
      spine01.worldToLocal(worldBack);
      this.backBarAnchor.position.copy(worldBack);
      spine01.add(this.backBarAnchor);
    }

    // Head forward/crown reference points
    const head = this.getBone('head');
    this.skullCenter = new THREE.Object3D();
    if (head) {
      const worldSkull = new THREE.Vector3(0, 1.62, 0.035);
      head.worldToLocal(worldSkull);
      this.skullCenter.position.copy(worldSkull);
      head.add(this.skullCenter);
    }
  }

  /**
   * Builds per-vertex muscle masks cleanly once from bone skin weights + rest-pose geometry.
   */
  _buildVertexTerritoryMasks() {
    const geom = this.mesh.geometry;
    const pos = geom.attributes.position;
    const si = geom.attributes.skinIndex;
    const sw = geom.attributes.skinWeight;
    const count = pos.count;
    const bones = this.mesh.skeleton.bones;

    this.vertCount = count;
    this.muscleMasks = {};
    for (const g of MUSCLE_GROUPS) {
      this.muscleMasks[g] = new Float32Array(count);
    }
    this.shortsMask = new Float32Array(count);
    this.shoeMask = new Float32Array(count);
    this.soleMask = new Float32Array(count);
    this.hairMask = new Float32Array(count);
    this.vertexSide = new Int8Array(count);
    this.restMeshPositions = new Float32Array(pos.array);
    this.restMeshNormals = geom.attributes.normal ? new Float32Array(geom.attributes.normal.array) : null;
    this.dorsalArchMask = new Float32Array(count);
    this._currentDorsalArch = 0;

    const smoothStep = (e0, e1, v) => {
      const t = Math.max(0, Math.min(1, (v - e0) / (e1 - e0 || 1e-5)));
      return t * t * (3 - 2 * t);
    };

    for (let i = 0; i < count; i++) {
      const x = pos.getX(i);
      const y = pos.getY(i);
      const z = pos.getZ(i);

      const ws = [sw.getX(i), sw.getY(i), sw.getZ(i), sw.getW(i)];
      const is = [si.getX(i), si.getY(i), si.getZ(i), si.getW(i)];
      let best = 0;
      for (let k = 1; k < 4; k++) if (ws[k] > ws[best]) best = k;
      const bn = bones[is[best]]?.name || '';

      if (bn.endsWith('L')) {
        this.vertexSide[i] = 1;
      } else if (bn.endsWith('R')) {
        this.vertexSide[i] = -1;
      } else if (x > 0.028) {
        this.vertexSide[i] = 1;
      } else if (x < -0.028) {
        this.vertexSide[i] = -1;
      } else {
        this.vertexSide[i] = 0;
      }

      // Smooth posterior dorsal arch mask (used opt-in by Cat-Cow 104)
      if (y >= 0.90 && y <= 1.44 && z <= 0.05) {
        const yArch = Math.sin(Math.PI * Math.max(0, Math.min(1, (y - 0.90) / 0.54)));
        const zArch = smoothStep(0.05, -0.03, z);
        const xArch = 1 - smoothStep(0.11, 0.22, Math.abs(x));
        this.dorsalArchMask[i] = yArch * zArch * xArch;
      }

      // Wardrobe / footwear / top-of-head / eye-socket matte clay classification
      if (y <= 0.010 && (bn.startsWith('foot') || bn.startsWith('toe'))) {
        this.soleMask[i] = 1.0;
      } else if (y <= 0.094 && (bn.startsWith('foot') || bn.startsWith('toe') || bn.startsWith('lowerleg02'))) {
        this.shoeMask[i] = 1.0;
      } else if (bn.startsWith('eye') || bn.startsWith('oculi') || bn.startsWith('orbicularis')) {
        this.hairMask[i] = 0.55;
      } else if (y >= 1.62 && (bn === 'head' || bn.startsWith('special0'))) {
        this.hairMask[i] = 0.35;
      }

      if ((bn.startsWith('pelvis') || bn === 'spine05' || bn.startsWith('upperleg01') || (bn.startsWith('upperleg02') && y >= 0.58)) && y >= 0.58 && y <= 0.96) {
        this.shortsMask[i] = 1.0;
      }

      // 1. Pectorals (chest)
      if (bn.startsWith('breast') || ((bn === 'spine01' || bn === 'spine02' || bn === 'clavicleL' || bn === 'clavicleR') && z > 0.032 && y >= 1.15 && y <= 1.385 && Math.abs(x) < 0.21)) {
        const chestBand = smoothStep(1.14, 1.21, y) * (1 - smoothStep(1.36, 1.40, y));
        this.muscleMasks.chest[i] = Math.max(bn.startsWith('breast') ? 1.0 : 0, chestBand * smoothStep(0.02, 0.06, z));
      }

      // 2. Back (lats, mid/upper traps, rhomboids)
      if ((bn === 'spine01' || bn === 'spine02' || bn === 'spine03' || bn === 'clavicleL' || bn === 'clavicleR') && z < 0.022 && y >= 1.05 && y <= 1.44) {
        const backFace = smoothStep(0.02, -0.03, z);
        const yFade = smoothStep(1.03, 1.10, y) * (1 - smoothStep(1.40, 1.46, y));
        this.muscleMasks.back[i] = backFace * yFade;
      }

      // 3. Shoulders (deltoid caps)
      if (bn.startsWith('shoulder01') || (bn.startsWith('upperarm01') && y >= 1.255)) {
        const deltW = bn.startsWith('shoulder01') ? 1.0 : smoothStep(1.24, 1.33, y);
        this.muscleMasks.shoulders[i] = deltW;
      }

      // 4 & 5. Biceps (+Z arm front) vs Triceps (-Z arm back)
      if ((bn.startsWith('upperarm01') && y < 1.29) || bn.startsWith('upperarm02')) {
        const armY = smoothStep(1.13, 1.19, y) * (1 - smoothStep(1.28, 1.33, y));
        this.muscleMasks.biceps[i] = armY * smoothStep(0.002, 0.026, z);
        this.muscleMasks.triceps[i] = armY * smoothStep(0.012, -0.015, z);
      }

      // 6. Forearms
      if (bn.startsWith('lowerarm01') || bn.startsWith('lowerarm02')) {
        this.muscleMasks.forearms[i] = 0.92;
      }

      // 7. Core / Abs / Obliques
      if ((bn === 'spine03' || bn === 'spine04' || bn === 'spine05') && z > 0.018 && y >= 0.88 && y <= 1.17) {
        const coreBand = smoothStep(0.87, 0.93, y) * (1 - smoothStep(1.14, 1.18, y));
        this.muscleMasks.core[i] = coreBand * smoothStep(0.015, 0.055, z);
      }

      // 8. Glutes & Hamstrings (posterior chain)
      if (((bn.startsWith('pelvis') || bn === 'spine05') && z <= 0.005 && y >= 0.74 && y <= 0.96) ||
          ((bn.startsWith('upperleg01') || bn.startsWith('upperleg02')) && z <= 0.012 && y >= 0.44 && y <= 0.90)) {
        const postFace = smoothStep(0.012, -0.025, z);
        this.muscleMasks.posterior_glutes[i] = postFace;
      }

      // 9. Quads (anterior thigh)
      if ((bn.startsWith('upperleg01') || bn.startsWith('upperleg02')) && z > 0.008 && y >= 0.46 && y <= 0.87) {
        const antFace = smoothStep(0.005, 0.038, z);
        const legBand = smoothStep(0.45, 0.50, y) * (1 - smoothStep(0.83, 0.88, y));
        this.muscleMasks.quads[i] = antFace * legBand;
      }

      // 10. Calves
      if ((bn.startsWith('lowerleg01') || bn.startsWith('lowerleg02')) && y >= 0.12 && y <= 0.43) {
        const postCalf = smoothStep(0.03, -0.015, z);
        const calfBand = smoothStep(0.11, 0.17, y) * (1 - smoothStep(0.39, 0.44, y));
        this.muscleMasks.calves[i] = postCalf * calfBand;
      }
    }

    if (!geom.attributes.color) {
      geom.setAttribute('color', new THREE.BufferAttribute(new Float32Array(count * 3), 3));
    }
  }

  setThemeColors({ isDark }) {
    if (isDark) {
      this.baseClayColor.setHex(0x98aa9b);
      this.shortsColor.setHex(0x1f2822);
      this.shoeColor.setHex(0x1d241f);
      this.soleColor.setHex(0xd4e2c2);
      this.hairColor.setHex(0x526155);
    } else {
      this.baseClayColor.setHex(0x8d9d8f);
      this.shortsColor.setHex(0x273129);
      this.shoeColor.setHex(0x252d27);
      this.soleColor.setHex(0xeaf4de);
      this.hairColor.setHex(0x47544a);
    }
    this.updateMuscleIntensity(0.4);
  }

  setActiveMuscles(primaryMuscle, secondaryMuscles = [], intensity = 0.5, activeSide = 'both', highlightMuscles = null, primaryHighlightMuscles = null) {
    this.primaryMuscle = primaryMuscle || 'chest';
    this.secondaryMuscles = Array.isArray(secondaryMuscles) ? secondaryMuscles : [];
    this.activeMuscleSide = activeSide === 'L' || activeSide === 'R' ? activeSide : 'both';
    this.highlightMusclesOverride = Array.isArray(highlightMuscles) && highlightMuscles.length > 0 ? highlightMuscles : null;
    this.primaryHighlightMuscles = Array.isArray(primaryHighlightMuscles) && primaryHighlightMuscles.length > 0 ? primaryHighlightMuscles : null;
    this.updateMuscleIntensity(intensity);
  }

  updateMuscleIntensity(activation = 0.5) {
    const pulse = Math.max(0, Math.min(1, activation));
    const col = this.mesh.geometry.attributes.color;
    const arr = col.array;
    const n = this.vertCount;

    const pMasks = this.primaryHighlightMuscles
      ? this.primaryHighlightMuscles.map((m) => this.muscleMasks[m]).filter(Boolean)
      : null;
    const pMask = this.highlightMusclesOverride
      ? null
      : (this.muscleMasks[this.primaryMuscle] || null);
    const sMasks = this.highlightMusclesOverride
      ? this.highlightMusclesOverride.map((m) => this.muscleMasks[m]).filter(Boolean)
      : this.secondaryMuscles.map((m) => this.muscleMasks[m]).filter(Boolean);
    const isCardio = !this.highlightMusclesOverride && !pMasks && this.primaryMuscle === 'cardio';
    const isMobility = !this.highlightMusclesOverride && !pMasks && this.primaryMuscle === 'mobility';

    // Boosted saturation cleanly synchronized with activation phase
    const pGain = 0.65 + pulse * 0.35;
    const sGain = 0.50 + pulse * 0.30;

    const br = this.baseClayColor.r, bg = this.baseClayColor.g, bb = this.baseClayColor.b;
    const sr = this.shortsColor.r, sg = this.shortsColor.g, sb = this.shortsColor.b;
    const shr = this.shoeColor.r, shg = this.shoeColor.g, shb = this.shoeColor.b;
    const slr = this.soleColor.r, slg = this.soleColor.g, slb = this.soleColor.b;

    const pr = this.primaryHighlightColor.r, pg = this.primaryHighlightColor.g, pb = this.primaryHighlightColor.b;
    const acr = this.secondaryHighlightColor.r, acg = this.secondaryHighlightColor.g, acb = this.secondaryHighlightColor.b;

    const cardioR = this.cardioColor.r, cardioG = this.cardioColor.g, cardioB = this.cardioColor.b;
    const mobR = this.mobilityColor.r, mobG = this.mobilityColor.g, mobB = this.mobilityColor.b;

    for (let i = 0; i < n; i++) {
      let r = br, g = bg, b = bb;
      if (this.soleMask[i] > 0) {
        r = slr; g = slg; b = slb;
      } else if (this.shoeMask[i] > 0) {
        r = shr; g = shg; b = shb;
      } else if (this.shortsMask[i] > 0) {
        r = sr; g = sg; b = sb;
      } else if (this.hairMask[i] > 0) {
        const hw = this.hairMask[i];
        r += (this.hairColor.r - r) * hw;
        g += (this.hairColor.g - g) * hw;
        b += (this.hairColor.b - b) * hw;
      }

      let pw = pMask ? pMask[i] : 0;
      if (pMasks) {
        for (let k = 0; k < pMasks.length; k++) {
          if (pMasks[k][i] > pw) pw = pMasks[k][i];
        }
      }
      let sw = 0;
      for (let k = 0; k < sMasks.length; k++) {
        if (sMasks[k][i] > sw) sw = sMasks[k][i];
      }

      const sideMismatch = (this.activeMuscleSide === 'L' && this.vertexSide[i] <= 0) ||
                           (this.activeMuscleSide === 'R' && this.vertexSide[i] >= 0);
      if (sideMismatch) {
        pw = 0;
        sw = 0;
      }

      if (pw > 0.02) {
        const w = Math.min(1, pw * pGain);
        r += (pr - r) * w;
        g += (pg - g) * w;
        b += (pb - b) * w;
      } else if (sw > 0.02) {
        const w = Math.min(1, sw * sGain);
        r += (acr - r) * w;
        g += (acg - g) * w;
        b += (acb - b) * w;
      } else if (isCardio) {
        const cw = Math.max(
          this.muscleMasks.quads[i],
          this.muscleMasks.calves[i],
          this.muscleMasks.posterior_glutes[i],
          this.muscleMasks.core[i] * 0.7,
        );
        if (cw > 0.05) {
          const w = cw * (0.45 + pulse * 0.35);
          r += (cardioR - r) * w; g += (cardioG - g) * w; b += (cardioB - b) * w;
        }
      } else if (isMobility && !sideMismatch) {
        let mw = Math.max(
          this.muscleMasks.core[i],
          this.muscleMasks.back[i],
          this.muscleMasks.shoulders[i] * 0.85,
          this.muscleMasks.posterior_glutes[i] * 0.85,
        );
        if (this.activeMuscleSide !== 'both') {
          mw = Math.max(mw, this.muscleMasks.quads[i], this.muscleMasks.forearms[i]);
        }
        if (mw > 0.05) {
          const w = mw * (0.45 + pulse * 0.35);
          r += (mobR - r) * w; g += (mobG - g) * w; b += (mobB - b) * w;
        }
      }

      const i3 = i * 3;
      arr[i3] = r;
      arr[i3 + 1] = g;
      arr[i3 + 2] = b;
    }
    col.needsUpdate = true;
  }

  /**
   * Applies slight ergonomic finger curl (close hand around bar/dumbbell vs flat palm on mat).
   */
  setFingerCurl(side, curlAmount = 0.0) {
    const c = Math.max(0, Math.min(1, curlAmount));
    for (let f = 2; f <= 5; f++) {
      for (const seg of [1, 2, 3]) {
        const bn = this.getBone(`finger${f}-${seg}${side}`);
        const rst = bn ? this.restState[bn.name] : null;
        if (bn && rst) {
          bn.quaternion.copy(rst.quat);
          if (c > 0.01) {
            const ang = c >= 0.85
              ? (seg === 1 ? 74 : (seg === 2 ? 88 : 72))
              : (seg === 1 ? 62 : (seg === 2 ? 72 : 55));
            this._q0.setFromAxisAngle(new THREE.Vector3(1, 0, 0), rad(c * ang));
            bn.quaternion.multiply(this._q0);
          }
        }
      }
    }
  }

  setDorsalArch(amountMeters = 0) {
    const clamped = Math.max(-0.10, Math.min(0.12, Number(amountMeters) || 0));
    if (Math.abs(clamped - this._currentDorsalArch) < 1e-5) return;
    this._currentDorsalArch = clamped;
    const geom = this.mesh.geometry;
    const pos = geom.attributes.position;
    const arr = pos.array;
    const rest = this.restMeshPositions;
    const mask = this.dorsalArchMask;
    if (Math.abs(clamped) < 1e-5) {
      arr.set(rest);
      pos.needsUpdate = true;
      if (this.restMeshNormals && geom.attributes.normal) {
        geom.attributes.normal.array.set(this.restMeshNormals);
        geom.attributes.normal.needsUpdate = true;
      }
      return;
    }
    for (let i = 0; i < this.vertCount; i++) {
      const m = mask[i];
      const zIdx = i * 3 + 2;
      arr[zIdx] = m > 0 ? (rest[zIdx] - m * clamped) : rest[zIdx];
    }
    pos.needsUpdate = true;
    geom.computeVertexNormals();
  }

  getGripPositions(targetL, targetR) {
    if (this.effectors.handL) this.effectors.handL.gripPoint.getWorldPosition(targetL);
    if (this.effectors.handR) this.effectors.handR.gripPoint.getWorldPosition(targetR);
  }

  getGripWorldQuaternions(qL, qR) {
    if (this.effectors.handL) this.effectors.handL.bone.getWorldQuaternion(qL);
    if (this.effectors.handR) this.effectors.handR.bone.getWorldQuaternion(qR);
  }

  getBackBarAnchorPosition(target) {
    this.backBarAnchor.getWorldPosition(target);
    return target;
  }

  getSkullCenterWorld(target) {
    this.skullCenter.getWorldPosition(target);
    return target;
  }

  getSolePositions(targetL, targetR) {
    if (this.effectors.footL) this.effectors.footL.solePoint.getWorldPosition(targetL);
    if (this.effectors.footR) this.effectors.footR.solePoint.getWorldPosition(targetR);
  }

  getBoneWorldPosition(boneName, target) {
    switch (boneName) {
      case 'handL':
      case 'gripL':
        this.effectors.handL.gripPoint.getWorldPosition(target);
        break;
      case 'handR':
      case 'gripR':
        this.effectors.handR.gripPoint.getWorldPosition(target);
        break;
      case 'elbowR':
        this.getBone('lowerarm01R').getWorldPosition(target);
        break;
      case 'kneeL':
        this.getBone('lowerleg01L').getWorldPosition(target);
        break;
      case 'dorsalSpine':
      case 'spine02': {
        const sp2 = this.getBone('spine02');
        sp2.getWorldPosition(target);
        if (Math.abs(this._currentDorsalArch) > 1e-4) {
          sp2.getWorldQuaternion(this._q0);
          this._v1.set(0, 0, -1).applyQuaternion(this._q0);
          target.addScaledVector(this._v1, 0.042 + this._currentDorsalArch);
        } else {
          target.y += 0.05;
        }
        break;
      }
      case 'pelvis':
        this.getBone('spine05').getWorldPosition(target);
        break;
      case 'footL':
        this.effectors.footL.solePoint.getWorldPosition(target);
        break;
      case 'footR':
        this.effectors.footR.solePoint.getWorldPosition(target);
        break;
      case 'barMid': {
        this.effectors.handL.gripPoint.getWorldPosition(target);
        this.effectors.handR.gripPoint.getWorldPosition(this._v1);
        target.add(this._v1).multiplyScalar(0.5);
        break;
      }
      case 'backBar':
        this.backBarAnchor.getWorldPosition(target);
        break;
      default:
        this.getBone('spine05').getWorldPosition(target);
        break;
    }
    return target;
  }

  /**
   * Returns anatomical world capsules [ { name, a: Vector3, b: Vector3, radius } ]
   * for automated collision/penetration QA against floor and equipment colliders.
   */
  getBodyCapsules() {
    const wp = (name, offY = 0) => {
      const b = this.getBone(name);
      const v = new THREE.Vector3();
      if (b) b.getWorldPosition(v);
      v.y += offY;
      return v;
    };
    const skull = this.getSkullCenterWorld(new THREE.Vector3());
    return [
      { name: 'head', a: wp('neck01'), b: skull, radius: 0.088 },
      { name: 'torsoUpper', a: wp('spine03'), b: wp('neck01'), radius: 0.11 },
      { name: 'torsoLower', a: wp('spine05'), b: wp('spine03'), radius: 0.105 },
      { name: 'upperArmL', a: wp('upperarm01L'), b: wp('lowerarm01L'), radius: 0.046 },
      { name: 'upperArmR', a: wp('upperarm01R'), b: wp('lowerarm01R'), radius: 0.046 },
      { name: 'forearmL', a: wp('lowerarm01L'), b: wp('wristL'), radius: 0.036 },
      { name: 'forearmR', a: wp('lowerarm01R'), b: wp('wristR'), radius: 0.036 },
      { name: 'thighL', a: wp('upperleg01L'), b: wp('lowerleg01L'), radius: 0.068 },
      { name: 'thighR', a: wp('upperleg01R'), b: wp('lowerleg01R'), radius: 0.068 },
      { name: 'shinL', a: wp('lowerleg01L'), b: wp('footL'), radius: 0.045 },
      { name: 'shinR', a: wp('lowerleg01R'), b: wp('footR'), radius: 0.045 },
    ];
  }

  dispose() {
    this.root.traverse((o) => {
      if (o.isMesh && o.geometry) o.geometry.dispose();
    });
    this.bodyMaterial?.dispose();
  }
}

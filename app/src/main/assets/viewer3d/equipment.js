import * as THREE from './vendor/three.module.js';

function addBox(group, w, h, d, mat, x = 0, y = 0, z = 0, rx = 0, ry = 0, rz = 0) {
  const m = new THREE.Mesh(new THREE.BoxGeometry(w, h, d), mat);
  m.position.set(x, y, z);
  m.rotation.set(rx, ry, rz);
  m.castShadow = true;
  m.receiveShadow = true;
  group.add(m);
  return m;
}

function addCyl(group, rt, rb, h, segs, mat, x = 0, y = 0, z = 0, rx = 0, ry = 0, rz = 0) {
  const m = new THREE.Mesh(new THREE.CylinderGeometry(rt, rb, h, segs), mat);
  m.position.set(x, y, z);
  m.rotation.set(rx, ry, rz);
  m.castShadow = true;
  m.receiveShadow = true;
  group.add(m);
  return m;
}

export class EquipmentManager {
  constructor() {
    this.root = new THREE.Group();
    this.root.name = 'equipmentRoot';

    this.steelMat = new THREE.MeshStandardMaterial({
      color: 0xb0bac2,
      roughness: 0.24,
      metalness: 0.86,
    });
    this.darkMetalMat = new THREE.MeshStandardMaterial({
      color: 0x2d352f,
      roughness: 0.42,
      metalness: 0.65,
    });
    this.padMat = new THREE.MeshStandardMaterial({
      color: 0x1d241f,
      roughness: 0.72,
      metalness: 0.08,
    });
    this.plateRubberMat = new THREE.MeshStandardMaterial({
      color: 0x1f2621,
      roughness: 0.78,
      metalness: 0.12,
    });
    this.accentTrimMat = new THREE.MeshStandardMaterial({
      color: 0x568f2d,
      roughness: 0.44,
      metalness: 0.22,
    });
    this.matFloorMat = new THREE.MeshStandardMaterial({
      color: 0x3b602b,
      roughness: 0.88,
      metalness: 0.04,
    });
    this.cableMat = new THREE.MeshStandardMaterial({
      color: 0x191d1b,
      roughness: 0.45,
      metalness: 0.55,
    });
    this.trailMat = new THREE.MeshStandardMaterial({
      color: 0x568f2d,
      roughness: 0.4,
      metalness: 0.1,
      transparent: true,
      opacity: 0.45,
      emissive: 0x3a661c,
      emissiveIntensity: 0.22,
    });

    this.dynamicProps = [];
    this.colliders = [];
    this.stationAnchors = {};
    this.trailMesh = null;
    this.currentConfig = {};

    this._vL = new THREE.Vector3();
    this._vR = new THREE.Vector3();
    this._vMid = new THREE.Vector3();
    this._vAxis = new THREE.Vector3();
    this._vAnchor = new THREE.Vector3();
    this._qL = new THREE.Quaternion();
    this._qR = new THREE.Quaternion();
    this._qGripOffset = new THREE.Quaternion();
    this._upY = new THREE.Vector3(0, 1, 0);
  }

  /**
   * Aligns dumbbell handle quaternion offset from wrist rest pose so bars sit cleanly across palm.
   */
  setRestHandGripAxis(localAxisL, localAxisR) {
    this._restBarAxisL = localAxisL ? localAxisL.clone().normalize() : new THREE.Vector3(0, 0, 1);
    this._restBarAxisR = localAxisR ? localAxisR.clone().normalize() : new THREE.Vector3(0, 0, 1);
  }

  setThemeAccent(hex) {
    if (hex) {
      this.accentTrimMat.color.set(hex);
      this.trailMat.color.set(hex);
    }
  }

  clear() {
    this.root.traverse((obj) => {
      if (obj.isMesh && obj.geometry) {
        obj.geometry.dispose();
      }
    });
    while (this.root.children.length > 0) {
      this.root.remove(this.root.children[0]);
    }
    this.dynamicProps = [];
    this.colliders = [];
    this.stationAnchors = {};
    this.trailMesh = null;
  }

  buildForSpec(equipmentConfig = {}, trailPoints = null) {
    this.clear();
    this.currentConfig = equipmentConfig || {};

    const kind = equipmentConfig.kind || 'none';
    const prop = equipmentConfig.handProp || 'none';

    this._buildStation(kind, equipmentConfig);
    this._buildHandProp(prop, equipmentConfig);
    this.stationAnchors.handProp = prop;

    if (trailPoints && trailPoints.length >= 3) {
      const curve = new THREE.CatmullRomCurve3(trailPoints, !!equipmentConfig.closedTrail);
      const geo = new THREE.TubeGeometry(curve, 44, 0.010, 8, !!equipmentConfig.closedTrail);
      this.trailMesh = new THREE.Mesh(geo, this.trailMat);
      this.root.add(this.trailMesh);
    }
  }

  /**
   * Returns shared contact anchors for IK & grounding, plus collider AABBs.
   */
  getAnchors() {
    return this.stationAnchors;
  }

  getColliders() {
    return this.colliders;
  }

  _addBoxCollider(minX, minY, minZ, maxX, maxY, maxZ, tag) {
    this.colliders.push({
      min: [Math.min(minX, maxX), Math.min(minY, maxY), Math.min(minZ, maxZ)],
      max: [Math.max(minX, maxX), Math.max(minY, maxY), Math.max(minZ, maxZ)],
      tag,
    });
  }

  _buildStation(kind, cfg) {
    const g = new THREE.Group();
    switch (kind) {
      case 'mat': {
        addBox(g, 0.78, 0.018, 1.88, this.matFloorMat, 0, 0.009, 0);
        addBox(g, 0.78, 0.020, 0.03, this.accentTrimMat, 0, 0.010, 0.92);
        addBox(g, 0.78, 0.020, 0.03, this.accentTrimMat, 0, 0.010, -0.92);
        this.stationAnchors = { floorY: 0.018 };
        break;
      }
      case 'wall': {
        if (cfg.wallSide === 'right') {
          addBox(g, 0.08, 2.05, 1.55, this.darkMetalMat, -0.46, 1.025, 0);
          addBox(g, 0.09, 0.04, 1.55, this.accentTrimMat, -0.46, 0.02, 0);
          this._addBoxCollider(-0.50, 0, -0.78, -0.42, 2.05, 0.78, 'wall_side');
          this.stationAnchors = { wallX: -0.42 };
        } else {
          const zWall = cfg.wallZ ?? -0.58;
          addBox(g, 1.6, 2.05, 0.08, this.darkMetalMat, 0, 1.025, zWall);
          addBox(g, 1.6, 0.04, 0.09, this.accentTrimMat, 0, 0.02, zWall);
          this._addBoxCollider(-0.80, 0, zWall - 0.04, 0.80, 2.05, zWall + 0.04, 'wall_back');
          this.stationAnchors = { wallZ: zWall + 0.04 };
        }
        break;
      }
      case 'bench_flat': {
        const isCross = !!cfg.crosswise;
        const bx = isCross ? 0 : (cfg.benchOffsetX ?? 0);
        const bz = isCross ? 0 : (cfg.benchOffsetZ ?? 0);
        const bg = isCross ? new THREE.Group() : g;
        addBox(bg, 0.30, 0.07, 1.18, this.padMat, bx, 0.415, -0.05 + bz);
        addBox(bg, 0.30, 0.02, 0.06, this.accentTrimMat, bx, 0.415, 0.50 + bz);
        addBox(bg, 0.07, 0.38, 0.07, this.darkMetalMat, bx, 0.19, 0.42 + bz);
        addBox(bg, 0.07, 0.38, 0.07, this.darkMetalMat, bx, 0.19, -0.46 + bz);
        addBox(bg, 0.48, 0.04, 0.08, this.darkMetalMat, bx, 0.02, 0.42 + bz);
        addBox(bg, 0.48, 0.04, 0.08, this.darkMetalMat, bx, 0.02, -0.46 + bz);
        addBox(bg, 0.06, 0.05, 0.92, this.darkMetalMat, bx, 0.35, -0.02 + bz);
        if (isCross) {
          const cz = cfg.benchOffsetZ ?? -0.44;
          bg.rotation.y = Math.PI / 2;
          bg.position.set(0, 0, cz);
          g.add(bg);
          this._addBoxCollider(-0.62, 0.0, cz - 0.16, 0.62, 0.45, cz + 0.16, 'bench_cross');
          this.stationAnchors = { benchTopY: 0.45, benchZ: cz };
        } else {
          this._addBoxCollider(-0.15 + bx, 0.0, -0.64 + bz, 0.15 + bx, 0.45, 0.54 + bz, 'bench_flat');
          this.stationAnchors = { benchTopY: 0.45 };
        }
        break;
      }
      case 'bench_incline': {
        addBox(g, 0.30, 0.07, 0.42, this.padMat, 0, 0.415, 0.14);
        addBox(g, 0.30, 0.07, 0.78, this.padMat, 0, 0.68, -0.34, 0.64, 0, 0);
        addBox(g, 0.07, 0.38, 0.07, this.darkMetalMat, 0, 0.19, 0.24);
        addBox(g, 0.07, 0.54, 0.07, this.darkMetalMat, 0, 0.27, -0.44);
        addBox(g, 0.46, 0.04, 0.08, this.darkMetalMat, 0, 0.02, 0.24);
        addBox(g, 0.46, 0.04, 0.08, this.darkMetalMat, 0, 0.02, -0.44);
        this._addBoxCollider(-0.15, 0.0, -0.07, 0.15, 0.45, 0.35, 'bench_incline_seat');
        this.stationAnchors = { benchTopY: 0.45 };
        break;
      }
      case 'bench_decline': {
        addBox(g, 0.30, 0.07, 1.05, this.padMat, 0, 0.46, -0.06, -0.30, 0, 0);
        addBox(g, 0.07, 0.56, 0.07, this.darkMetalMat, 0, 0.28, 0.34);
        addBox(g, 0.07, 0.28, 0.07, this.darkMetalMat, 0, 0.14, -0.42);
        addBox(g, 0.46, 0.04, 0.08, this.darkMetalMat, 0, 0.02, 0.34);
        addBox(g, 0.46, 0.04, 0.08, this.darkMetalMat, 0, 0.02, -0.42);
        // Ankle hook pad at high end (+Z)
        addCyl(g, 0.05, 0.05, 0.38, 12, this.padMat, 0, 0.72, 0.44, 0, 0, Math.PI / 2);
        this.stationAnchors = { benchTopY: 0.49 };
        break;
      }
      case 'bench_seated': {
        addBox(g, 0.36, 0.07, 0.42, this.padMat, 0, 0.425, 0.08);
        addBox(g, 0.32, 0.56, 0.07, this.padMat, 0, 0.74, -0.14, -0.08, 0, 0);
        addBox(g, 0.07, 0.39, 0.07, this.darkMetalMat, 0, 0.20, 0.08);
        addBox(g, 0.48, 0.04, 0.50, this.darkMetalMat, 0, 0.02, -0.02);
        this._addBoxCollider(-0.18, 0, -0.13, 0.18, 0.46, 0.29, 'bench_seated_pad');
        this.stationAnchors = { benchTopY: 0.46 };
        break;
      }
      case 'bench_preacher': {
        addBox(g, 0.34, 0.07, 0.36, this.padMat, 0, 0.42, -0.04);
        addBox(g, 0.48, 0.40, 0.06, this.padMat, 0, 0.80, 0.25, -0.66, 0, 0);
        addBox(g, 0.48, 0.02, 0.06, this.accentTrimMat, 0, 0.96, 0.13, -0.66, 0, 0);
        addBox(g, 0.06, 0.76, 0.06, this.darkMetalMat, 0, 0.38, 0.22);
        addBox(g, 0.06, 0.40, 0.06, this.darkMetalMat, 0, 0.20, -0.04);
        addBox(g, 0.52, 0.04, 0.65, this.darkMetalMat, 0, 0.02, 0.08);
        this.stationAnchors = { benchTopY: 0.455 };
        break;
      }
      case 'bench_roman': {
        addBox(g, 0.42, 0.20, 0.24, this.padMat, 0, 0.80, 0.03, -0.45, 0, 0);
        addCyl(g, 0.055, 0.055, 0.44, 12, this.padMat, 0, 0.34, -0.34, 0, 0, Math.PI / 2);
        addBox(g, 0.07, 0.88, 0.07, this.darkMetalMat, 0, 0.44, 0.05, 0.38, 0, 0);
        addBox(g, 0.52, 0.04, 0.78, this.darkMetalMat, 0, 0.02, -0.06);
        this.stationAnchors = { padY: 0.90 };
        break;
      }
      case 'pullup_bar': {
        addCyl(g, 0.028, 0.028, 2.28, 12, this.darkMetalMat, -0.58, 1.14, 0);
        addCyl(g, 0.028, 0.028, 2.28, 12, this.darkMetalMat, 0.58, 1.14, 0);
        addCyl(g, 0.020, 0.020, 1.24, 14, this.steelMat, 0, 2.08, 0, 0, 0, Math.PI / 2);
        addBox(g, 1.24, 0.04, 0.62, this.darkMetalMat, 0, 0.02, 0);
        this._addBoxCollider(-0.60, 0, -0.04, -0.55, 2.28, 0.04, 'pullup_postL');
        this._addBoxCollider(0.55, 0, -0.04, 0.60, 2.28, 0.04, 'pullup_postR');
        this.stationAnchors = { barY: 2.08 };
        break;
      }
      case 'dip_bars': {
        for (const s of [-1, 1]) {
          addCyl(g, 0.024, 0.024, 1.18, 12, this.darkMetalMat, s * 0.29, 0.59, -0.24);
          addCyl(g, 0.024, 0.024, 1.18, 12, this.darkMetalMat, s * 0.29, 0.59, 0.24);
          addCyl(g, 0.022, 0.022, 0.64, 12, this.steelMat, s * 0.29, 1.18, 0, Math.PI / 2, 0, 0);
          addBox(g, 0.14, 0.04, 0.68, this.darkMetalMat, s * 0.29, 0.02, 0);
          this._addBoxCollider(s * 0.29 - 0.03, 0, -0.32, s * 0.29 + 0.03, 1.18, 0.32, `dip_rail_${s}`);
        }
        this.stationAnchors = { railX: 0.29, railY: 1.19 };
        break;
      }
      case 'hack_squat': {
        // 45-degree Hack Squat frame + moving shoulder carriage + wide footplate
        addBox(g, 0.72, 0.05, 1.45, this.darkMetalMat, 0, 0.025, 0);
        addBox(g, 0.66, 0.06, 0.48, this.steelMat, 0, 0.18, 0.44, -0.42, 0, 0); // Angled footplate
        for (const s of [-1, 1]) {
          addCyl(g, 0.024, 0.024, 1.75, 10, this.steelMat, s * 0.30, 0.88, -0.18, 0.42, 0, 0);
        }
        const carriage = new THREE.Group();
        addBox(carriage, 0.44, 0.68, 0.07, this.padMat, 0, 0, -0.14, 0.42, 0, 0);
        for (const s of [-1, 1]) {
          addBox(carriage, 0.12, 0.08, 0.28, this.padMat, s * 0.17, 0.30, 0.02, 0.42, 0, 0);
        }
        g.add(carriage);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBackBarAnchorPosition(this._vMid);
            carriage.position.set(0, this._vMid.y - 0.20, this._vMid.z - 0.04);
          },
        });
        break;
      }
      case 'cable_high':
      case 'cable_mid':
      case 'cable_low': {
        const zTow = cfg.towerZ ?? 0.88;
        // Guide columns & top frame
        addBox(g, 0.16, 2.16, 0.18, this.darkMetalMat, 0, 1.08, zTow);
        addBox(g, 0.56, 0.04, 0.65, this.darkMetalMat, 0, 0.02, zTow);

        // Moving weight stack animated synchronously with hand/bar stroke!
        const weightStack = new THREE.Group();
        addBox(weightStack, 0.19, 0.44, 0.15, this.plateRubberMat, 0, 0, 0);
        addBox(weightStack, 0.20, 0.04, 0.16, this.accentTrimMat, 0, 0.10, 0);
        weightStack.position.set(0, 0.36, zTow + 0.14);
        g.add(weightStack);

        let anchorY = kind === 'cable_high' ? 2.04 : (kind === 'cable_low' ? 0.28 : 1.08);
        let anchorZ = zTow - 0.10;

        if (kind === 'cable_high' && cfg.includeSeat) {
          addBox(g, 0.08, 0.07, 0.78, this.darkMetalMat, 0, 2.10, zTow - 0.34);
          anchorY = 2.04;
          anchorZ = zTow - 0.64;
          addBox(g, 0.34, 0.07, 0.44, this.padMat, 0, 0.43, 0.02);
          addBox(g, 0.07, 0.40, 0.07, this.darkMetalMat, 0, 0.20, 0.02);
          addBox(g, 0.06, 0.04, 0.84, this.darkMetalMat, 0, 0.03, 0.38);
          addCyl(g, 0.055, 0.055, 0.38, 12, this.padMat, 0, 0.74, 0.26, 0, 0, Math.PI / 2);
          addBox(g, 0.05, 0.48, 0.05, this.darkMetalMat, 0, 0.50, 0.32);
        } else if (kind === 'cable_low' && cfg.includeSeat) {
          addBox(g, 0.32, 0.07, 0.72, this.padMat, 0, 0.43, -0.02);
          addBox(g, 0.07, 0.40, 0.07, this.darkMetalMat, 0, 0.20, -0.18);
          addBox(g, 0.06, 0.05, 1.08, this.darkMetalMat, 0, 0.03, 0.42);
          addBox(g, 0.42, 0.22, 0.05, this.steelMat, 0, 0.32, 0.72, -0.35, 0, 0);
        }

        // Pulley wheel sheave
        addCyl(g, 0.055, 0.055, 0.028, 14, this.steelMat, 0, anchorY, anchorZ, 0, 0, Math.PI / 2);

        const anchor = new THREE.Object3D();
        anchor.position.set(0, anchorY, anchorZ);
        g.add(anchor);
        this._attachDynamicCable(g, anchor, cfg.cableTarget || 'both', weightStack, anchorY, anchorZ);
        this._addBoxCollider(-0.10, 0, zTow - 0.10, 0.10, 2.16, zTow + 0.10, 'cable_tower');
        break;
      }
      case 'cable_dual': {
        const zTow = cfg.towerZ ?? -0.10;
        const pulleyY = cfg.pulleyY ?? 1.85;
        for (const s of [-1, 1]) {
          addBox(g, 0.16, 2.14, 0.16, this.darkMetalMat, s * 0.96, 1.07, zTow);
          addBox(g, 0.44, 0.04, 0.44, this.darkMetalMat, s * 0.96, 0.02, zTow);
          const stack = new THREE.Group();
          addBox(stack, 0.15, 0.38, 0.13, this.plateRubberMat, 0, 0, 0);
          addBox(stack, 0.16, 0.035, 0.14, this.accentTrimMat, 0, 0.08, 0);
          stack.position.set(s * 0.96, 0.36, zTow - 0.12);
          g.add(stack);
          addCyl(g, 0.05, 0.05, 0.025, 14, this.steelMat, s * 0.86, pulleyY, zTow, 0, 0, Math.PI / 2);
          const a = new THREE.Object3D();
          a.position.set(s * 0.86, pulleyY, zTow);
          g.add(a);
          this._attachDynamicCable(g, a, s > 0 ? 'L' : 'R', stack, pulleyY, zTow);
        }
        break;
      }
      case 'leg_press': {
        addBox(g, 0.44, 0.07, 0.72, this.padMat, 0, 0.56, -0.28, -0.58, 0, 0);
        addBox(g, 0.56, 0.06, 0.95, this.darkMetalMat, 0, 0.22, 0);
        for (const s of [-1, 1]) {
          addCyl(g, 0.022, 0.022, 1.35, 10, this.steelMat, s * 0.26, 0.98, 0.42, 0.98, 0, 0);
        }
        const sled = new THREE.Group();
        addBox(sled, 0.56, 0.44, 0.06, this.steelMat, 0, 0, 0, 0.35, 0, 0);
        addBox(sled, 0.56, 0.04, 0.07, this.accentTrimMat, 0, 0.19, -0.06, 0.35, 0, 0);
        for (const s of [-1, 1]) {
          addCyl(sled, 0.16, 0.16, 0.05, 16, this.plateRubberMat, s * 0.34, 0.05, 0.10, 0, 0, Math.PI / 2);
        }
        g.add(sled);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBoneWorldPosition('footL', this._vL);
            mannequin.getBoneWorldPosition('footR', this._vR);
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            sled.position.set(0, this._vMid.y + 0.04, this._vMid.z + 0.09);
          },
        });
        break;
      }
      case 'machine_seat': {
        addBox(g, 0.42, 0.07, 0.44, this.padMat, 0, 0.43, 0.02);
        addBox(g, 0.36, 0.56, 0.07, this.padMat, 0, 0.74, -0.20, -0.08, 0, 0);
        addBox(g, 0.22, 1.55, 0.22, this.darkMetalMat, 0, 0.775, -0.52);
        addBox(g, 0.23, 0.04, 0.23, this.accentTrimMat, 0, 1.32, -0.52);

        if (cfg.rollerAtAnkles) {
          // Pivoting lever arm + shin/ankle foam pad rotating cleanly with knee flexion
          const pivotGroup = new THREE.Group();
          pivotGroup.position.set(0, 0.45, 0.24);
          g.add(pivotGroup);
          const leverBar = addBox(pivotGroup, 0.05, 0.44, 0.05, this.steelMat, 0, -0.22, 0);
          const roller = addCyl(pivotGroup, 0.055, 0.055, 0.44, 12, this.padMat, 0, -0.40, 0.03, 0, 0, Math.PI / 2);
          this.dynamicProps.push({
            update: (mannequin) => {
              mannequin.getBoneWorldPosition('footL', this._vL);
              mannequin.getBoneWorldPosition('footR', this._vR);
              this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
              const dy = this._vMid.y - 0.45;
              const dz = this._vMid.z - 0.24;
              const len = Math.max(0.22, Math.hypot(dy, dz));
              pivotGroup.rotation.x = Math.atan2(dz, -dy);
              leverBar.scale.y = len / 0.44;
              leverBar.position.y = -len * 0.5;
              roller.position.set(0, -len + 0.06, 0.03);
            },
          });
        } else if (cfg.calfStep) {
          addBox(g, 0.44, 0.06, 0.22, this.steelMat, 0, 0.03, 0.22);
          const lapPad = addCyl(g, 0.06, 0.06, 0.44, 12, this.padMat, 0, 0.56, 0.24, 0, 0, Math.PI / 2);
          addBox(g, 0.05, 0.35, 0.05, this.steelMat, 0, 0.74, 0.26);
          this.dynamicProps.push({
            update: (mannequin) => {
              mannequin.getBone('lowerleg01L')?.getWorldPosition(this._vL);
              lapPad.position.set(0, (this._vL.y || 0.46) + 0.08, (this._vL.z || 0.30) - 0.04);
            },
          });
        } else if (cfg.abductorPads) {
          const padL = addBox(g, 0.06, 0.20, 0.22, this.padMat, 0.22, 0.52, 0.26);
          const padR = addBox(g, 0.06, 0.20, 0.22, this.padMat, -0.22, 0.52, 0.26);
          this.dynamicProps.push({
            update: (mannequin) => {
              mannequin.getBone('lowerleg01L')?.getWorldPosition(this._vL);
              mannequin.getBone('lowerleg01R')?.getWorldPosition(this._vR);
              padL.position.set(this._vL.x + 0.065, this._vL.y + 0.04, this._vL.z - 0.08);
              padR.position.set(this._vR.x - 0.065, this._vR.y + 0.04, this._vR.z - 0.08);
            },
          });
        } else if (cfg.chestHandles) {
          const armL = addCyl(g, 0.02, 0.02, 0.42, 10, this.steelMat, 0.34, 1.08, 0.28);
          const armR = addCyl(g, 0.02, 0.02, 0.42, 10, this.steelMat, -0.34, 1.08, 0.28);
          this.dynamicProps.push({
            update: (mannequin) => {
              mannequin.getGripPositions(this._vL, this._vR);
              armL.position.set(this._vL.x, this._vL.y, this._vL.z);
              armR.position.set(this._vR.x, this._vR.y, this._vR.z);
            },
          });
        }
        break;
      }
      case 'machine_lying_curl': {
        addBox(g, 0.42, 0.08, 1.25, this.padMat, 0, 0.46, 0.08);
        addBox(g, 0.08, 0.42, 0.08, this.darkMetalMat, 0, 0.21, 0.50);
        addBox(g, 0.08, 0.42, 0.08, this.darkMetalMat, 0, 0.21, -0.40);
        const roller = addCyl(g, 0.055, 0.055, 0.44, 12, this.padMat, 0, 0.55, -0.55, 0, 0, Math.PI / 2);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBoneWorldPosition('footL', this._vL);
            mannequin.getBoneWorldPosition('footR', this._vR);
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            roller.position.set(0, this._vMid.y + 0.06, this._vMid.z - 0.04);
          },
        });
        break;
      }
      case 'treadmill': {
        addBox(g, 0.72, 0.12, 1.56, this.darkMetalMat, 0, 0.06, 0);
        addBox(g, 0.58, 0.02, 1.38, this.padMat, 0, 0.125, 0);
        addCyl(g, 0.032, 0.032, 1.05, 10, this.darkMetalMat, -0.34, 0.56, 0.62, -0.18, 0, 0);
        addCyl(g, 0.032, 0.032, 1.05, 10, this.darkMetalMat, 0.34, 0.56, 0.62, -0.18, 0, 0);
        addBox(g, 0.74, 0.07, 0.22, this.darkMetalMat, 0, 1.08, 0.52, -0.45, 0, 0);
        addBox(g, 0.52, 0.03, 0.12, this.accentTrimMat, 0, 1.11, 0.50, -0.45, 0, 0);
        break;
      }
      case 'bike': {
        addBox(g, 0.46, 0.06, 1.05, this.darkMetalMat, 0, 0.03, 0);
        addCyl(g, 0.19, 0.19, 0.08, 20, this.plateRubberMat, 0, 0.24, 0.30, 0, 0, Math.PI / 2);
        addCyl(g, 0.03, 0.03, 0.78, 10, this.darkMetalMat, 0, 0.46, -0.22, -0.18, 0, 0);
        addBox(g, 0.20, 0.06, 0.24, this.padMat, 0, 0.82, -0.28);
        addCyl(g, 0.03, 0.03, 0.84, 10, this.darkMetalMat, 0, 0.50, 0.30, 0.18, 0, 0);
        addCyl(g, 0.02, 0.02, 0.46, 10, this.steelMat, 0, 0.92, 0.34, 0, 0, Math.PI / 2);
        break;
      }
      case 'elliptical': {
        addBox(g, 0.52, 0.07, 1.25, this.darkMetalMat, 0, 0.035, 0);
        addCyl(g, 0.21, 0.21, 0.10, 20, this.plateRubberMat, 0, 0.26, 0.34, 0, 0, Math.PI / 2);
        const hL = addCyl(g, 0.025, 0.025, 1.15, 10, this.steelMat, 0.26, 0.78, 0.36, 0.12, 0, 0);
        const hR = addCyl(g, 0.025, 0.025, 1.15, 10, this.steelMat, -0.26, 0.78, 0.36, 0.12, 0, 0);
        const pL = addBox(g, 0.14, 0.03, 0.28, this.padMat, 0.18, 0.25, 0);
        const pR = addBox(g, 0.14, 0.03, 0.28, this.padMat, -0.18, 0.25, 0);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            hL.position.set(this._vL.x, this._vL.y - 0.24, this._vL.z);
            hR.position.set(this._vR.x, this._vR.y - 0.24, this._vR.z);
            mannequin.getBoneWorldPosition('footL', this._vL);
            mannequin.getBoneWorldPosition('footR', this._vR);
            pL.position.set(this._vL.x, Math.max(0.08, this._vL.y - 0.02), this._vL.z);
            pR.position.set(this._vR.x, Math.max(0.08, this._vR.y - 0.02), this._vR.z);
          },
        });
        break;
      }
      case 'stair_climber': {
        addBox(g, 0.76, 0.06, 1.16, this.darkMetalMat, 0, 0.03, 0);
        for (const side of [-1, 1]) {
          addBox(g, 0.05, 0.14, 0.96, this.darkMetalMat, side * 0.33, 0.42, -0.02, -0.62, 0, 0);
          addCyl(g, 0.024, 0.024, 1.38, 10, this.darkMetalMat, side * 0.33, 0.72, 0.46, 0.10, 0, 0);
          addCyl(g, 0.020, 0.020, 0.76, 10, this.steelMat, side * 0.33, 1.24, 0.16, 1.18, 0, 0);
        }
        addBox(g, 0.72, 0.10, 0.20, this.darkMetalMat, 0, 1.42, 0.52, -0.50, 0, 0);
        addBox(g, 0.46, 0.03, 0.10, this.accentTrimMat, 0, 1.46, 0.50, -0.50, 0, 0);
        for (let s = 0; s < 4; s++) {
          const stepY = 0.22 + s * 0.17;
          const stepZ = -0.34 + s * 0.21;
          addBox(g, 0.56, 0.055, 0.23, this.padMat, 0, stepY, stepZ);
          addBox(g, 0.56, 0.02, 0.02, this.accentTrimMat, 0, stepY + 0.03, stepZ - 0.10);
        }
        break;
      }
      case 'rower': {
        addBox(g, 0.20, 0.10, 1.75, this.darkMetalMat, 0, 0.14, 0);
        const rowerSeat = addBox(g, 0.28, 0.06, 0.28, this.padMat, 0, 0.24, -0.15);
        addBox(g, 0.40, 0.24, 0.05, this.padMat, 0, 0.24, 0.52, -0.45, 0, 0);
        addCyl(g, 0.20, 0.20, 0.14, 20, this.darkMetalMat, 0, 0.32, 0.74, 0, 0, Math.PI / 2);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBoneWorldPosition('pelvis', this._vMid);
            rowerSeat.position.set(0, Math.max(0.22, this._vMid.y - 0.09), this._vMid.z);
          },
        });
        const anchor = new THREE.Object3D();
        anchor.position.set(0, 0.44, 0.64);
        g.add(anchor);
        this._attachDynamicCable(g, anchor, 'both', null, 0.44, 0.64);
        break;
      }
      default:
        break;
    }
    this.root.add(g);
  }

  _attachDynamicCable(parent, anchorObj, targetMode, weightStack = null, baseY = 1.8, baseZ = 0) {
    const restDistRef = { val: null };
    const updateStack = (curDist) => {
      if (!weightStack) return;
      if (restDistRef.val == null) restDistRef.val = curDist;
      const pullDelta = Math.max(0, Math.min(0.65, curDist - restDistRef.val));
      weightStack.position.y = 0.36 + pullDelta * 0.75;
    };

    if (targetMode === 'split') {
      const cylGeo = new THREE.CylinderGeometry(0.008, 0.008, 1.0, 8);
      const mainCable = new THREE.Mesh(cylGeo, this.cableMat);
      const branchL = new THREE.Mesh(cylGeo, this.cableMat);
      const branchR = new THREE.Mesh(cylGeo, this.cableMat);
      const knot = new THREE.Mesh(new THREE.SphereGeometry(0.022, 10, 8), this.accentTrimMat);
      parent.add(mainCable, branchL, branchR, knot);
      const aWorld = new THREE.Vector3();
      const splitNode = new THREE.Vector3();
      const alignSeg = (mesh, from, to) => {
        this._vAxis.copy(to).sub(from);
        const len = Math.max(0.02, this._vAxis.length());
        mesh.position.copy(from).addScaledVector(this._vAxis, 0.5);
        mesh.scale.set(1, len, 1);
        this._vAxis.normalize();
        mesh.quaternion.setFromUnitVectors(this._upY, this._vAxis);
      };
      this.dynamicProps.push({
        update: (mannequin) => {
          anchorObj.getWorldPosition(aWorld);
          mannequin.getGripPositions(this._vL, this._vR);
          this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
          splitNode.copy(this._vMid).lerp(aWorld, 0.42);
          knot.position.copy(splitNode);
          alignSeg(mainCable, aWorld, splitNode);
          alignSeg(branchL, splitNode, this._vL);
          alignSeg(branchR, splitNode, this._vR);
          updateStack(aWorld.distanceTo(this._vMid));
        },
      });
      return;
    }

    const geo = new THREE.CylinderGeometry(0.008, 0.008, 1.0, 8);
    const cable = new THREE.Mesh(geo, this.cableMat);
    parent.add(cable);
    const aWorld = new THREE.Vector3();
    this.dynamicProps.push({
      update: (mannequin) => {
        anchorObj.getWorldPosition(aWorld);
        if (targetMode === 'L') {
          mannequin.getGripPositions(this._vL, this._vR);
          this._vMid.copy(this._vL);
        } else if (targetMode === 'R') {
          mannequin.getGripPositions(this._vL, this._vR);
          this._vMid.copy(this._vR);
        } else if (targetMode === 'footR') {
          mannequin.getBoneWorldPosition('footR', this._vMid);
          this._vMid.y += 0.06;
        } else {
          mannequin.getGripPositions(this._vL, this._vR);
          this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
        }
        this._vAxis.copy(this._vMid).sub(aWorld);
        const len = Math.max(0.02, this._vAxis.length());
        cable.position.copy(aWorld).addScaledVector(this._vAxis, 0.5);
        cable.scale.set(1, len, 1);
        this._vAxis.normalize();
        cable.quaternion.setFromUnitVectors(this._upY, this._vAxis);
        updateStack(len);
      },
    });
  }

  _buildHandProp(prop) {
    if (prop === 'none') return;

    if (prop === 'barbell' || prop === 'ez_bar' || prop === 'stick' || prop === 'cable_bar' || prop === 'cable_vbar' || prop === 'barbell_back' || prop === 'barbell_front' || prop === 'barbell_hip') {
      const barGroup = new THREE.Group();
      const length = prop === 'cable_vbar' ? 0.36 : (prop === 'cable_bar' ? 1.08 : (prop === 'stick' ? 1.35 : 1.72));
      addCyl(barGroup, 0.015, 0.015, length, 14, this.steelMat, 0, 0, 0);

      if (prop === 'barbell' || prop === 'ez_bar' || prop === 'barbell_back' || prop === 'barbell_front' || prop === 'barbell_hip') {
        for (const s of [-1, 1]) {
          addCyl(barGroup, 0.165, 0.165, 0.042, 20, this.plateRubberMat, 0, s * 0.66, 0);
          addCyl(barGroup, 0.168, 0.168, 0.012, 20, this.accentTrimMat, 0, s * 0.66, 0);
          addCyl(barGroup, 0.135, 0.135, 0.032, 18, this.plateRubberMat, 0, s * 0.71, 0);
        }
      } else if (prop === 'cable_bar' || prop === 'cable_vbar') {
        const capOff = length * 0.49;
        for (const s of [-1, 1]) {
          addCyl(barGroup, 0.022, 0.022, 0.05, 12, this.padMat, 0, s * capOff, 0);
        }
      }

      this.root.add(barGroup);
      this.dynamicProps.push({
        update: (mannequin) => {
          mannequin.getGripPositions(this._vL, this._vR);
          this._vAxis.copy(this._vL).sub(this._vR);
          if (this._vAxis.lengthSq() < 0.0004) this._vAxis.set(1, 0, 0);
          this._vAxis.normalize();

          if (prop === 'barbell_back') {
            mannequin.getBackBarAnchorPosition(this._vMid);
            barGroup.position.copy(this._vMid);
          } else if (prop === 'barbell_hip') {
            mannequin.getBoneWorldPosition('pelvis', this._vMid);
            barGroup.position.set(this._vMid.x, this._vMid.y + 0.13, this._vMid.z + 0.08);
            this._vAxis.set(1, 0, 0);
          } else {
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            barGroup.position.copy(this._vMid);
          }
          barGroup.quaternion.setFromUnitVectors(this._upY, this._vAxis);
        },
      });
    } else if (prop === 'dumbbells' || prop === 'dumbbell_R' || prop === 'dumbbell_mid' || prop === 'kettlebell') {
      const makeDb = () => {
        const db = new THREE.Group();
        addCyl(db, 0.014, 0.014, 0.16, 10, this.steelMat, 0, 0, 0, Math.PI / 2, 0, 0);
        for (const s of [-1, 1]) {
          addCyl(db, 0.068, 0.068, 0.052, 6, this.plateRubberMat, 0, 0, s * 0.10, Math.PI / 2, 0, 0);
        }
        return db;
      };
      const dbL = prop === 'dumbbells' ? makeDb() : null;
      const dbR = makeDb();
      if (dbL) this.root.add(dbL);
      this.root.add(dbR);

      const qLocalAlignL = new THREE.Quaternion();
      const qLocalAlignR = new THREE.Quaternion();
      const dbRefAxis = new THREE.Vector3(0, 0, 1);

      this.dynamicProps.push({
        update: (mannequin) => {
          mannequin.getGripPositions(this._vL, this._vR);
          mannequin.getGripWorldQuaternions(this._qL, this._qR);
          const axL = this._restBarAxisL || dbRefAxis;
          const axR = this._restBarAxisR || dbRefAxis;
          qLocalAlignL.setFromUnitVectors(dbRefAxis, axL);
          qLocalAlignR.setFromUnitVectors(dbRefAxis, axR);

          if (prop === 'dumbbell_mid') {
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            dbR.position.copy(this._vMid);
            dbR.quaternion.copy(this._qR).multiply(qLocalAlignR);
          } else {
            if (dbL) {
              dbL.position.copy(this._vL);
              dbL.quaternion.copy(this._qL).multiply(qLocalAlignL);
            }
            dbR.position.copy(this._vR);
            dbR.quaternion.copy(this._qR).multiply(qLocalAlignR);
          }
        },
      });
    } else if (prop === 'ab_wheel') {
      const wheel = new THREE.Group();
      addCyl(wheel, 0.095, 0.095, 0.055, 22, this.plateRubberMat, 0, 0, 0);
      addCyl(wheel, 0.055, 0.055, 0.060, 16, this.accentTrimMat, 0, 0, 0);
      addCyl(wheel, 0.014, 0.014, 0.34, 12, this.steelMat, 0, 0, 0);
      this.root.add(wheel);
      this.dynamicProps.push({
        update: (mannequin) => {
          mannequin.getGripPositions(this._vL, this._vR);
          this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
          this._vAxis.copy(this._vL).sub(this._vR);
          if (this._vAxis.lengthSq() < 0.0004) this._vAxis.set(1, 0, 0);
          this._vAxis.normalize();
          wheel.position.set(this._vMid.x, 0.095, this._vMid.z);
          wheel.quaternion.setFromUnitVectors(this._upY, this._vAxis);
        },
      });
    } else if (prop === 'jump_rope') {
      const pts = [new THREE.Vector3(), new THREE.Vector3(), new THREE.Vector3(), new THREE.Vector3(), new THREE.Vector3()];
      const mat = this.cableMat;
      let mesh = null;
      this.dynamicProps.push({
        update: (mannequin, t) => {
          mannequin.getGripPositions(this._vL, this._vR);
          const ang = t * Math.PI * 2;
          const arcY = 0.04 + (0.5 - 0.5 * Math.cos(ang)) * 1.9;
          const arcZ = Math.sin(ang) * 0.85;
          pts[0].copy(this._vL);
          pts[1].set(this._vL.x * 0.65, (this._vL.y + arcY) * 0.5, arcZ * 0.7);
          pts[2].set(0, arcY, arcZ);
          pts[3].set(this._vR.x * 0.65, (this._vR.y + arcY) * 0.5, arcZ * 0.7);
          pts[4].copy(this._vR);
          const curve = new THREE.CatmullRomCurve3(pts);
          const geo = new THREE.TubeGeometry(curve, 24, 0.007, 6, false);
          if (mesh) {
            mesh.geometry.dispose();
            mesh.geometry = geo;
          } else {
            mesh = new THREE.Mesh(geo, mat);
            this.root.add(mesh);
          }
        },
      });
    }
  }

  update(mannequin, phase) {
    for (const dp of this.dynamicProps) {
      dp.update(mannequin, phase);
    }
  }

  dispose() {
    this.clear();
    this.steelMat.dispose();
    this.darkMetalMat.dispose();
    this.padMat.dispose();
    this.plateRubberMat.dispose();
    this.accentTrimMat.dispose();
    this.matFloorMat.dispose();
    this.cableMat.dispose();
    this.trailMat.dispose();
  }
}

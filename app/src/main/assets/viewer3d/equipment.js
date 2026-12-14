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
      color: 0xa6b0ac,
      roughness: 0.25,
      metalness: 0.85,
    });
    this.darkMetalMat = new THREE.MeshStandardMaterial({
      color: 0x333c36,
      roughness: 0.42,
      metalness: 0.65,
    });
    this.padMat = new THREE.MeshStandardMaterial({
      color: 0x202822,
      roughness: 0.72,
      metalness: 0.08,
    });
    this.plateRubberMat = new THREE.MeshStandardMaterial({
      color: 0x222924,
      roughness: 0.78,
      metalness: 0.12,
    });
    this.accentTrimMat = new THREE.MeshStandardMaterial({
      color: 0x568f2d,
      roughness: 0.45,
      metalness: 0.20,
    });
    this.matFloorMat = new THREE.MeshStandardMaterial({
      color: 0x3e622d,
      roughness: 0.88,
      metalness: 0.04,
    });
    this.cableMat = new THREE.MeshStandardMaterial({
      color: 0x1b1e1c,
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
    this.trailMesh = null;

    this._vL = new THREE.Vector3();
    this._vR = new THREE.Vector3();
    this._vMid = new THREE.Vector3();
    this._vAxis = new THREE.Vector3();
    this._vAnchor = new THREE.Vector3();
    this._qL = new THREE.Quaternion();
    this._qR = new THREE.Quaternion();
    this._upY = new THREE.Vector3(0, 1, 0);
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
    this.trailMesh = null;
  }

  buildForSpec(equipmentConfig = {}, trailPoints = null) {
    this.clear();

    const kind = equipmentConfig.kind || 'none';
    const prop = equipmentConfig.handProp || 'none';

    this._buildStation(kind, equipmentConfig);
    this._buildHandProp(prop, equipmentConfig);

    if (trailPoints && trailPoints.length >= 3) {
      const curve = new THREE.CatmullRomCurve3(trailPoints, !!equipmentConfig.closedTrail);
      const geo = new THREE.TubeGeometry(curve, 44, 0.010, 8, !!equipmentConfig.closedTrail);
      this.trailMesh = new THREE.Mesh(geo, this.trailMat);
      this.root.add(this.trailMesh);
    }
  }

  _buildStation(kind, cfg) {
    const g = new THREE.Group();
    switch (kind) {
      case 'mat': {
        addBox(g, 0.72, 0.018, 1.82, this.matFloorMat, 0, 0.009, 0);
        addBox(g, 0.72, 0.020, 0.03, this.accentTrimMat, 0, 0.010, 0.89);
        break;
      }
      case 'wall': {
        if (cfg.wallSide === 'right') {
          addBox(g, 0.08, 2.0, 1.5, this.darkMetalMat, -0.44, 1.0, 0);
          addBox(g, 0.09, 0.04, 1.5, this.accentTrimMat, -0.44, 0.02, 0);
        } else {
          const zWall = cfg.wallZ ?? -0.58;
          addBox(g, 1.6, 2.0, 0.08, this.darkMetalMat, 0, 1.0, zWall);
          addBox(g, 1.6, 0.04, 0.09, this.accentTrimMat, 0, 0.02, zWall);
        }
        break;
      }
      case 'bench_flat': {
        const isCross = !!cfg.crosswise;
        const bz = isCross ? 0 : (cfg.benchOffsetZ ?? 0);
        const bg = isCross ? new THREE.Group() : g;
        addBox(bg, 0.30, 0.07, 1.18, this.padMat, 0, 0.415, -0.05 + bz);
        addBox(bg, 0.30, 0.02, 0.06, this.accentTrimMat, 0, 0.415, 0.50 + bz);
        addBox(bg, 0.07, 0.38, 0.07, this.darkMetalMat, 0, 0.19, 0.42 + bz);
        addBox(bg, 0.07, 0.38, 0.07, this.darkMetalMat, 0, 0.19, -0.46 + bz);
        addBox(bg, 0.48, 0.04, 0.08, this.darkMetalMat, 0, 0.02, 0.42 + bz);
        addBox(bg, 0.48, 0.04, 0.08, this.darkMetalMat, 0, 0.02, -0.46 + bz);
        addBox(bg, 0.06, 0.05, 0.92, this.darkMetalMat, 0, 0.35, -0.02 + bz);
        if (isCross) {
          bg.rotation.y = Math.PI / 2;
          bg.position.set(0, 0, cfg.benchOffsetZ ?? -0.44);
          g.add(bg);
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
        break;
      }
      case 'bench_decline': {
        addBox(g, 0.30, 0.07, 1.05, this.padMat, 0, 0.46, -0.06, -0.30, 0, 0);
        addBox(g, 0.07, 0.56, 0.07, this.darkMetalMat, 0, 0.28, 0.34);
        addBox(g, 0.07, 0.28, 0.07, this.darkMetalMat, 0, 0.14, -0.42);
        addBox(g, 0.46, 0.04, 0.08, this.darkMetalMat, 0, 0.02, 0.34);
        addBox(g, 0.46, 0.04, 0.08, this.darkMetalMat, 0, 0.02, -0.42);
        break;
      }
      case 'bench_seated': {
        addBox(g, 0.36, 0.07, 0.42, this.padMat, 0, 0.425, 0.08);
        addBox(g, 0.32, 0.56, 0.07, this.padMat, 0, 0.74, -0.14, -0.08, 0, 0);
        addBox(g, 0.07, 0.39, 0.07, this.darkMetalMat, 0, 0.20, 0.08);
        addBox(g, 0.48, 0.04, 0.50, this.darkMetalMat, 0, 0.02, -0.02);
        break;
      }
      case 'bench_preacher': {
        addBox(g, 0.34, 0.07, 0.36, this.padMat, 0, 0.42, -0.04);
        addBox(g, 0.44, 0.42, 0.06, this.padMat, 0, 0.78, 0.24, -0.68, 0, 0);
        addBox(g, 0.06, 0.76, 0.06, this.darkMetalMat, 0, 0.38, 0.20);
        addBox(g, 0.06, 0.40, 0.06, this.darkMetalMat, 0, 0.20, -0.04);
        addBox(g, 0.52, 0.04, 0.65, this.darkMetalMat, 0, 0.02, 0.08);
        break;
      }
      case 'bench_roman': {
        addBox(g, 0.40, 0.22, 0.24, this.padMat, 0, 0.82, 0.02, -0.45, 0, 0);
        addBox(g, 0.07, 0.88, 0.07, this.darkMetalMat, 0, 0.44, 0.05, 0.38, 0, 0);
        addBox(g, 0.52, 0.04, 0.74, this.darkMetalMat, 0, 0.02, -0.04);
        break;
      }
      case 'pullup_bar': {
        addCyl(g, 0.028, 0.028, 2.28, 12, this.darkMetalMat, -0.58, 1.14, 0);
        addCyl(g, 0.028, 0.028, 2.28, 12, this.darkMetalMat, 0.58, 1.14, 0);
        addCyl(g, 0.022, 0.022, 1.24, 14, this.steelMat, 0, 2.08, 0, 0, 0, Math.PI / 2);
        addBox(g, 1.24, 0.04, 0.62, this.darkMetalMat, 0, 0.02, 0);
        break;
      }
      case 'dip_bars': {
        for (const s of [-1, 1]) {
          addCyl(g, 0.024, 0.024, 1.18, 12, this.darkMetalMat, s * 0.29, 0.59, -0.24);
          addCyl(g, 0.024, 0.024, 1.18, 12, this.darkMetalMat, s * 0.29, 0.59, 0.24);
          addCyl(g, 0.022, 0.022, 0.62, 12, this.steelMat, s * 0.29, 1.18, 0, Math.PI / 2, 0, 0);
          addBox(g, 0.14, 0.04, 0.68, this.darkMetalMat, s * 0.29, 0.02, 0);
        }
        break;
      }
      case 'cable_high':
      case 'cable_low':
      case 'cable_mid': {
        const zTow = cfg.towerZ ?? 0.88;
        // Slim cable tower upright so it never hides the mannequin
        addBox(g, 0.16, 2.14, 0.18, this.darkMetalMat, 0, 1.07, zTow);
        addBox(g, 0.18, 0.88, 0.14, this.plateRubberMat, 0, 0.56, zTow + 0.14);
        addBox(g, 0.19, 0.035, 0.15, this.accentTrimMat, 0, 0.78, zTow + 0.14);
        addBox(g, 0.56, 0.04, 0.65, this.darkMetalMat, 0, 0.02, zTow);

        let anchorY = kind === 'cable_high' ? 2.04 : (kind === 'cable_low' ? 0.28 : 1.08);
        let anchorZ = zTow - 0.10;

        if (kind === 'cable_high' && cfg.includeSeat) {
          // Overhead boom arm reaching over the lat pulldown seat
          addBox(g, 0.08, 0.07, 0.76, this.darkMetalMat, 0, 2.10, zTow - 0.34);
          anchorY = 2.04;
          anchorZ = zTow - 0.64;
          // Lat pulldown seat + thigh pad
          addBox(g, 0.34, 0.07, 0.44, this.padMat, 0, 0.43, 0.02);
          addBox(g, 0.07, 0.40, 0.07, this.darkMetalMat, 0, 0.20, 0.02);
          addBox(g, 0.06, 0.04, 0.84, this.darkMetalMat, 0, 0.03, 0.38);
          addCyl(g, 0.055, 0.055, 0.38, 12, this.padMat, 0, 0.74, 0.26, 0, 0, Math.PI / 2);
          addBox(g, 0.05, 0.48, 0.05, this.darkMetalMat, 0, 0.50, 0.32);
        } else if (kind === 'cable_low' && cfg.includeSeat) {
          // Seated cable row bench + footplates
          addBox(g, 0.32, 0.07, 0.72, this.padMat, 0, 0.43, -0.02);
          addBox(g, 0.07, 0.40, 0.07, this.darkMetalMat, 0, 0.20, -0.18);
          addBox(g, 0.06, 0.05, 1.08, this.darkMetalMat, 0, 0.03, 0.42);
          addBox(g, 0.42, 0.22, 0.05, this.steelMat, 0, 0.32, 0.72, -0.35, 0, 0);
        }

        const anchor = new THREE.Object3D();
        anchor.position.set(0, anchorY, anchorZ);
        g.add(anchor);
        this._attachDynamicCable(g, anchor, cfg.cableTarget || 'both');
        break;
      }
      case 'cable_dual': {
        const zTow = cfg.towerZ ?? -0.10;
        for (const s of [-1, 1]) {
          addBox(g, 0.18, 2.12, 0.18, this.darkMetalMat, s * 0.96, 1.06, zTow);
          const a = new THREE.Object3D();
          a.position.set(s * 0.85, cfg.pulleyY ?? 1.85, zTow);
          g.add(a);
          this._attachDynamicCable(g, a, s > 0 ? 'L' : 'R');
        }
        break;
      }
      case 'leg_press': {
        addBox(g, 0.42, 0.07, 0.72, this.padMat, 0, 0.56, -0.28, -0.58, 0, 0);
        addBox(g, 0.56, 0.06, 0.95, this.darkMetalMat, 0, 0.22, 0);
        const sled = new THREE.Group();
        addBox(sled, 0.54, 0.42, 0.06, this.steelMat, 0, 0, 0, 0.35, 0, 0);
        addBox(sled, 0.54, 0.04, 0.07, this.accentTrimMat, 0, 0.18, -0.06, 0.35, 0, 0);
        g.add(sled);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBoneWorldPosition('footL', this._vL);
            mannequin.getBoneWorldPosition('footR', this._vR);
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            sled.position.set(0, this._vMid.y + 0.05, this._vMid.z + 0.09);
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
          const roller = addCyl(g, 0.055, 0.055, 0.44, 12, this.padMat, 0, 0.28, 0.32, 0, 0, Math.PI / 2);
          this.dynamicProps.push({
            update: (mannequin) => {
              mannequin.getBoneWorldPosition('footL', this._vL);
              mannequin.getBoneWorldPosition('footR', this._vR);
              this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
              roller.position.set(0, this._vMid.y + 0.06, this._vMid.z - 0.05);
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
        addCyl(g, 0.032, 0.032, 1.15, 10, this.darkMetalMat, -0.22, 0.68, 0.36, 0.12, 0, 0);
        addCyl(g, 0.032, 0.032, 1.15, 10, this.darkMetalMat, 0.22, 0.68, 0.36, 0.12, 0, 0);
        break;
      }
      case 'stair_climber': {
        // Base frame + angled side chassis rails (open steps, zero solid box swallowing legs!)
        addBox(g, 0.76, 0.06, 1.16, this.darkMetalMat, 0, 0.03, 0);
        for (const side of [-1, 1]) {
          addBox(g, 0.05, 0.14, 0.96, this.darkMetalMat, side * 0.33, 0.42, -0.02, -0.62, 0, 0);
          // Front upright support & angled side handrail
          addCyl(g, 0.024, 0.024, 1.38, 10, this.darkMetalMat, side * 0.33, 0.72, 0.46, 0.10, 0, 0);
          addCyl(g, 0.020, 0.020, 0.76, 10, this.steelMat, side * 0.33, 1.24, 0.16, 1.18, 0, 0);
        }
        // Console bridge at front
        addBox(g, 0.72, 0.10, 0.20, this.darkMetalMat, 0, 1.42, 0.52, -0.50, 0, 0);
        addBox(g, 0.46, 0.03, 0.10, this.accentTrimMat, 0, 1.46, 0.50, -0.50, 0, 0);
        // 4 open stepped treads
        for (let s = 0; s < 4; s++) {
          const stepY = 0.22 + s * 0.17;
          const stepZ = -0.34 + s * 0.21;
          addBox(g, 0.56, 0.055, 0.23, this.padMat, 0, stepY, stepZ);
          addBox(g, 0.56, 0.02, 0.02, this.accentTrimMat, 0, stepY + 0.03, stepZ - 0.10);
        }
        break;
      }
      case 'rower': {
        addBox(g, 0.24, 0.12, 1.75, this.darkMetalMat, 0, 0.14, 0);
        addBox(g, 0.28, 0.06, 0.28, this.padMat, 0, 0.24, -0.15);
        addBox(g, 0.40, 0.24, 0.05, this.padMat, 0, 0.22, 0.54, -0.45, 0, 0);
        addCyl(g, 0.20, 0.20, 0.14, 20, this.darkMetalMat, 0, 0.32, 0.74, 0, 0, Math.PI / 2);
        const anchor = new THREE.Object3D();
        anchor.position.set(0, 0.44, 0.64);
        g.add(anchor);
        this._attachDynamicCable(g, anchor, 'both');
        break;
      }
      default:
        break;
    }
    this.root.add(g);
  }

  _attachDynamicCable(parent, anchorObj, targetMode) {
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
          // Knot sits forward of the face toward the tower pulley
          splitNode.copy(this._vMid).lerp(aWorld, 0.42);
          knot.position.copy(splitNode);
          alignSeg(mainCable, aWorld, splitNode);
          alignSeg(branchL, splitNode, this._vL);
          alignSeg(branchR, splitNode, this._vR);
        },
      });
      return;
    }

    const cylGeo = new THREE.CylinderGeometry(0.008, 0.008, 1.0, 8);
    const cable = new THREE.Mesh(cylGeo, this.cableMat);
    parent.add(cable);
    const aWorld = new THREE.Vector3();

    this.dynamicProps.push({
      update: (mannequin) => {
        anchorObj.getWorldPosition(aWorld);
        if (targetMode === 'L') {
          mannequin.getBoneWorldPosition('handL', this._vMid);
        } else if (targetMode === 'R') {
          mannequin.getBoneWorldPosition('handR', this._vMid);
        } else if (targetMode === 'footR') {
          mannequin.getBoneWorldPosition('footR', this._vMid);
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

          if (prop === 'barbell_hip') {
            // Bar sits directly over hip crease with horizontal axis across X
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
        addCyl(db, 0.014, 0.014, 0.15, 10, this.steelMat, 0, 0, 0, Math.PI / 2, 0, 0);
        for (const s of [-1, 1]) {
          addCyl(db, 0.068, 0.068, 0.052, 6, this.plateRubberMat, 0, 0, s * 0.095, Math.PI / 2, 0, 0);
        }
        return db;
      };
      const dbL = prop === 'dumbbells' ? makeDb() : null;
      const dbR = makeDb();
      if (dbL) this.root.add(dbL);
      this.root.add(dbR);

      this.dynamicProps.push({
        update: (mannequin) => {
          mannequin.getGripPositions(this._vL, this._vR);
          mannequin.getGripWorldQuaternions(this._qL, this._qR);
          if (prop === 'dumbbell_mid') {
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            dbR.position.copy(this._vMid);
            dbR.quaternion.copy(this._qR);
          } else {
            if (dbL) {
              dbL.position.copy(this._vL);
              dbL.quaternion.copy(this._qL);
            }
            dbR.position.copy(this._vR);
            dbR.quaternion.copy(this._qR);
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
          wheel.position.set(this._vMid.x, 0.11, this._vMid.z);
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

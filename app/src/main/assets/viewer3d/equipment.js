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
    this.wallGlassMat = new THREE.MeshStandardMaterial({
      color: 0x263326,
      roughness: 0.55,
      metalness: 0.05,
      transparent: true,
      opacity: 0.28,
      depthWrite: false,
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

    if (trailPoints && trailPoints.length > 0) {
      if (Array.isArray(trailPoints[0])) {
        const grp = new THREE.Group();
        for (const pts of trailPoints) {
          if (Array.isArray(pts) && pts.length >= 2) {
            const curve = new THREE.CatmullRomCurve3(pts, !!equipmentConfig.closedTrail);
            const geo = new THREE.TubeGeometry(curve, 44, 0.010, 8, !!equipmentConfig.closedTrail);
            grp.add(new THREE.Mesh(geo, this.trailMat));
          }
        }
        if (grp.children.length > 0) {
          this.trailMesh = grp;
          this.root.add(this.trailMesh);
        }
      } else if (trailPoints.length >= 2) {
        const curve = new THREE.CatmullRomCurve3(trailPoints, !!equipmentConfig.closedTrail);
        const geo = new THREE.TubeGeometry(curve, 44, 0.010, 8, !!equipmentConfig.closedTrail);
        this.trailMesh = new THREE.Mesh(geo, this.trailMat);
        this.root.add(this.trailMesh);
      }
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
        if (cfg.rotateMat90) {
          addBox(g, 1.88, 0.018, 0.78, this.matFloorMat, 0, 0.009, 0);
          addBox(g, 0.03, 0.020, 0.78, this.accentTrimMat, 0.92, 0.010, 0);
          addBox(g, 0.03, 0.020, 0.78, this.accentTrimMat, -0.92, 0.010, 0);
        } else {
          addBox(g, 0.78, 0.018, 1.88, this.matFloorMat, 0, 0.009, 0);
          addBox(g, 0.78, 0.020, 0.03, this.accentTrimMat, 0, 0.010, 0.92);
          addBox(g, 0.78, 0.020, 0.03, this.accentTrimMat, 0, 0.010, -0.92);
        }
        this.stationAnchors = { floorY: 0.018 };
        break;
      }
      case 'wall': {
        if (cfg.wallSide === 'right') {
          addBox(g, 0.06, 2.05, 1.55, this.wallGlassMat, -0.46, 1.025, 0);
          addBox(g, 0.08, 0.04, 1.55, this.accentTrimMat, -0.46, 0.02, 0);
          addBox(g, 0.08, 2.05, 0.05, this.darkMetalMat, -0.46, 1.025, 0.76);
          addBox(g, 0.08, 2.05, 0.05, this.darkMetalMat, -0.46, 1.025, -0.76);
          this._addBoxCollider(-0.50, 0, -0.78, -0.42, 2.05, 0.78, 'wall_side');
          this.stationAnchors = { wallX: -0.42 };
        } else {
          const zWall = cfg.wallZ ?? -0.58;
          addBox(g, 1.6, 2.05, 0.06, this.wallGlassMat, 0, 1.025, zWall);
          addBox(g, 1.6, 0.04, 0.09, this.accentTrimMat, 0, 0.02, zWall);
          addBox(g, 0.05, 2.05, 0.08, this.darkMetalMat, -0.78, 1.025, zWall);
          addBox(g, 0.05, 2.05, 0.08, this.darkMetalMat, 0.78, 1.025, zWall);
          addBox(g, 1.6, 0.04, 0.08, this.darkMetalMat, 0, 2.04, zWall);
          this._addBoxCollider(-0.80, 0, zWall - 0.04, 0.80, 2.05, zWall + 0.04, 'wall_back');
          this.stationAnchors = { wallZ: zWall + 0.04 };
        }
        break;
      }
      case 'bench_flat': {
        const isCross = !!cfg.crosswise;
        const bx = isCross ? 0 : (cfg.benchOffsetX ?? 0);
        const bz = isCross ? 0 : (cfg.benchOffsetZ ?? 0);
        const ext = !isCross && cfg.extendHead;
        const padLen = ext ? 1.40 : 1.18;
        const padZ = ext ? (-0.16 + bz) : (-0.05 + bz);
        const rearLegZ = ext ? (-0.60 + bz) : (-0.46 + bz);
        const bg = isCross ? new THREE.Group() : g;
        addBox(bg, 0.30, 0.07, padLen, this.padMat, bx, 0.415, padZ);
        addBox(bg, 0.30, 0.02, 0.06, this.accentTrimMat, bx, 0.415, 0.50 + bz);
        addBox(bg, 0.07, 0.38, 0.07, this.darkMetalMat, bx, 0.19, 0.42 + bz);
        addBox(bg, 0.07, 0.38, 0.07, this.darkMetalMat, bx, 0.19, rearLegZ);
        addBox(bg, 0.48, 0.04, 0.08, this.darkMetalMat, bx, 0.02, 0.42 + bz);
        addBox(bg, 0.48, 0.04, 0.08, this.darkMetalMat, bx, 0.02, rearLegZ);
        addBox(bg, 0.06, 0.05, ext ? 1.10 : 0.92, this.darkMetalMat, bx, 0.35, ext ? (-0.09 + bz) : (-0.02 + bz));
        if (isCross) {
          const cz = cfg.benchOffsetZ ?? -0.44;
          bg.rotation.y = Math.PI / 2;
          bg.position.set(0, 0, cz);
          g.add(bg);
          this._addBoxCollider(-0.62, 0.0, cz - 0.16, 0.62, 0.45, cz + 0.16, 'bench_cross');
          this.stationAnchors = { benchTopY: 0.45, benchZ: cz };
        } else {
          this._addBoxCollider(-0.15 + bx, 0.0, (ext ? -0.86 : -0.64) + bz, 0.15 + bx, 0.45, 0.54 + bz, 'bench_flat');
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
        addBox(g, 0.30, 0.07, 1.32, this.padMat, 0, 0.42, -0.18, -0.28, 0, 0);
        addBox(g, 0.07, 0.56, 0.07, this.darkMetalMat, 0, 0.28, 0.34);
        addBox(g, 0.07, 0.24, 0.07, this.darkMetalMat, 0, 0.12, -0.58);
        addBox(g, 0.46, 0.04, 0.08, this.darkMetalMat, 0, 0.02, 0.34);
        addBox(g, 0.46, 0.04, 0.08, this.darkMetalMat, 0, 0.02, -0.58);
        addBox(g, 0.06, 0.04, 1.00, this.darkMetalMat, 0, 0.02, -0.12);
        // Knee + ankle hook pad assembly at high end (+Z) contacting anterior shins & posterior calves
        addBox(g, 0.06, 0.34, 0.06, this.darkMetalMat, 0, 0.48, 0.34, 0.15, 0, 0);
        addCyl(g, 0.052, 0.052, 0.40, 12, this.padMat, 0, 0.62, 0.41, 0, 0, Math.PI / 2);
        addCyl(g, 0.052, 0.052, 0.42, 12, this.padMat, 0, 0.56, 0.26, 0, 0, Math.PI / 2);
        this.stationAnchors = { benchTopY: 0.47 };
        break;
      }
      case 'bench_seated': {
        addBox(g, 0.36, 0.07, 0.42, this.padMat, 0, 0.425, 0.08);
        if (!cfg.noBackrest) {
          addBox(g, 0.32, 0.56, 0.07, this.padMat, 0, 0.74, -0.14, -0.08, 0, 0);
        }
        addBox(g, 0.07, 0.39, 0.07, this.darkMetalMat, 0, 0.20, 0.08);
        addBox(g, 0.48, 0.04, 0.50, this.darkMetalMat, 0, 0.02, -0.02);
        this._addBoxCollider(-0.18, 0, -0.13, 0.18, 0.46, 0.29, 'bench_seated_pad');
        this.stationAnchors = { benchTopY: 0.46 };
        break;
      }
      case 'bench_preacher': {
        addBox(g, 0.34, 0.07, 0.36, this.padMat, 0, 0.42, -0.06);
        // 45-deg sloped arm pad positioned flush behind/beneath FK triceps & elbows (zero clipping)
        addBox(g, 0.46, 0.38, 0.055, this.padMat, 0, 0.74, 0.125, -0.74, 0, 0);
        addBox(g, 0.46, 0.025, 0.055, this.accentTrimMat, 0, 0.87, 0.025, -0.74, 0, 0);
        addBox(g, 0.06, 0.71, 0.06, this.darkMetalMat, 0, 0.355, 0.15);
        addBox(g, 0.06, 0.40, 0.06, this.darkMetalMat, 0, 0.20, -0.06);
        addBox(g, 0.52, 0.04, 0.62, this.darkMetalMat, 0, 0.02, 0.04);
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
        // Exact 45-deg inclined Hack Squat: rails strictly BEHIND/OUTSIDE carriage, unified sliding carriage
        const railTilt = -Math.PI / 4;
        addBox(g, 0.80, 0.05, 1.56, this.darkMetalMat, 0, 0.025, 0.02);
        // Perpendicular 45-deg steel footplate aligned flush under feet
        addBox(g, 0.68, 0.06, 0.52, this.steelMat, 0, 0.19, 0.43, railTilt, 0, 0);
        addBox(g, 0.68, 0.025, 0.05, this.accentTrimMat, 0, 0.06, 0.58, railTilt, 0, 0);
        // Fixed rear support uprights & outer 45-deg rails anchored from floor to upper bridge
        const rCx = 0.36;
        const rCy = 0.98;
        const rCz = -0.44;
        const rHalfLen = 0.90;
        for (const s of [-1, 1]) {
          addCyl(g, 0.024, 0.024, rHalfLen * 2, 12, this.steelMat, s * rCx, rCy, rCz, railTilt, 0, 0);
          addBox(g, 0.06, 0.35, 0.06, this.darkMetalMat, s * rCx, 0.175, 0.20);
          addBox(g, 0.06, 1.62, 0.06, this.darkMetalMat, s * rCx, 0.81, -1.07);
        }
        addBox(g, 0.80, 0.06, 0.08, this.darkMetalMat, 0, 1.61, -1.07);

        // Unified rigid sliding carriage: guide bushings + back pad + wide shoulder pads (>=6cm clear of neck) + grab handles
        const carriage = new THREE.Group();
        addBox(carriage, 0.44, 0.74, 0.07, this.padMat, 0, 0.0, 0.11, railTilt, 0, 0);
        addBox(carriage, 0.74, 0.07, 0.07, this.darkMetalMat, 0, 0.0, 0.05, railTilt, 0, 0);
        for (const s of [-1, 1]) {
          // Lateral rail sleeve bushings wrapping rails at X=±0.36, Z=0 in carriage space
          addCyl(carriage, 0.036, 0.036, 0.18, 12, this.accentTrimMat, s * rCx, 0.0, 0.0, railTilt, 0, 0);
          // Wide, slightly lowered shoulder pads clear of neck/chin (>= 6cm)
          addBox(carriage, 0.13, 0.09, 0.25, this.padMat, s * 0.245, 0.28, -0.04, railTilt, 0, 0);
          // Rigid front grab handles mounted directly onto outer front of shoulder pads matching ikHands
          addCyl(carriage, 0.016, 0.016, 0.16, 10, this.steelMat, s * 0.27, 0.26, 0.23, railTilt, 0, 0);
          addBox(carriage, 0.045, 0.04, 0.20, this.darkMetalMat, s * 0.26, 0.26, 0.13, railTilt, 0, 0);
        }
        g.add(carriage);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBackBarAnchorPosition(this._vMid);
            // Project shoulder-back anchor strictly onto the 45-deg rail axis (dir = (0, +0.7071, -0.7071))
            const s = (this._vMid.y - rCy) * 0.7071068 - (this._vMid.z - rCz) * 0.7071068;
            carriage.position.set(0, rCy + (s - 0.14) * 0.7071068, rCz - (s - 0.14) * 0.7071068);
          },
        });
        break;
      }
      case 'cable_high':
      case 'cable_mid':
      case 'cable_low': {
        const xTow = cfg.towerX ?? 0;
        const zTow = cfg.towerZ ?? 0.88;
        // Guide columns & top frame
        addBox(g, 0.16, 2.16, 0.18, this.darkMetalMat, xTow, 1.08, zTow);
        addBox(g, 0.56, 0.04, 0.65, this.darkMetalMat, xTow, 0.02, zTow);

        // Moving weight stack animated synchronously with hand/bar stroke!
        const weightStack = new THREE.Group();
        addBox(weightStack, 0.19, 0.44, 0.15, this.plateRubberMat, 0, 0, 0);
        addBox(weightStack, 0.20, 0.04, 0.16, this.accentTrimMat, 0, 0.10, 0);
        weightStack.position.set(xTow, 0.36, zTow + (zTow >= 0 ? 0.14 : -0.14));
        g.add(weightStack);

        let anchorY = cfg.anchorY ?? (kind === 'cable_high' ? 2.04 : (kind === 'cable_low' ? 0.28 : 1.12));
        let anchorX = cfg.anchorX ?? (xTow === 0 ? 0 : xTow - Math.sign(xTow) * 0.08);
        let anchorZ = zTow + (zTow >= 0 ? -0.10 : 0.10);

        if (kind === 'cable_high' && cfg.includeSeat) {
          addBox(g, 0.08, 0.07, 0.78, this.darkMetalMat, 0, 2.10, zTow - 0.34);
          anchorY = 2.04;
          anchorZ = zTow - 0.64;
          addBox(g, 0.34, 0.07, 0.44, this.padMat, 0, 0.43, 0.02);
          addBox(g, 0.07, 0.40, 0.07, this.darkMetalMat, 0, 0.20, 0.02);
          addBox(g, 0.06, 0.04, 0.84, this.darkMetalMat, 0, 0.03, 0.38);
          addCyl(g, 0.055, 0.055, 0.38, 12, this.padMat, 0, 0.63, 0.22, 0, 0, Math.PI / 2);
          addBox(g, 0.05, 0.46, 0.05, this.darkMetalMat, 0, 0.39, 0.28);
        } else if (kind === 'cable_low' && cfg.includeSeat) {
          addBox(g, 0.32, 0.07, 0.72, this.padMat, 0, 0.43, -0.02);
          addBox(g, 0.07, 0.40, 0.07, this.darkMetalMat, 0, 0.20, -0.18);
          addBox(g, 0.06, 0.05, 1.12, this.darkMetalMat, 0, 0.03, 0.44);
          // Twin angled footplates positioned cleanly IN FRONT (+Z) of whole soles (zero foot clipping)
          for (const s of [-1, 1]) {
            addBox(g, 0.16, 0.30, 0.04, this.steelMat, s * 0.145, 0.33, 0.805, 0.36, 0, 0);
            addBox(g, 0.05, 0.28, 0.05, this.darkMetalMat, s * 0.145, 0.14, 0.86);
          }
          anchorY = cfg.anchorY ?? 0.74;
        }

        // Pulley wheel sheave
        addCyl(g, 0.055, 0.055, 0.028, 14, this.steelMat, anchorX, anchorY, anchorZ, 0, 0, Math.PI / 2);

        const anchor = new THREE.Object3D();
        anchor.position.set(anchorX, anchorY, anchorZ);
        g.add(anchor);
        this._attachDynamicCable(g, anchor, cfg.cableTarget || 'both', weightStack, anchorY, anchorZ);
        this._addBoxCollider(xTow - 0.10, 0, zTow - 0.10, xTow + 0.10, 2.16, zTow + 0.10, 'cable_tower');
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
        const hL = addCyl(g, 0.013, 0.013, 0.13, 10, this.steelMat, 0.4, 1.2, 0.2, Math.PI / 2, 0, 0);
        const hR = addCyl(g, 0.013, 0.013, 0.13, 10, this.steelMat, -0.4, 1.2, 0.2, Math.PI / 2, 0, 0);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            hL.position.copy(this._vL);
            hR.position.copy(this._vR);
          },
        });
        break;
      }
      case 'leg_press': {
        // Floor frame & rear seat pedestal + extended backrest supporting head/occiput
        addBox(g, 0.76, 0.05, 1.84, this.darkMetalMat, 0, 0.025, 0.14);
        addBox(g, 0.44, 0.07, 0.34, this.padMat, 0, 0.35, -0.10);
        addBox(g, 0.44, 0.07, 1.04, this.padMat, 0, 0.67, -0.55, 0.628, 0, 0);
        addBox(g, 0.30, 0.08, 0.24, this.padMat, 0, 0.96, -0.94, 0.628, 0, 0);
        addBox(g, 0.12, 0.56, 0.12, this.darkMetalMat, 0, 0.28, -0.50);
        addBox(g, 0.12, 0.32, 0.12, this.darkMetalMat, 0, 0.16, -0.12);
        // Lateral seat grab handles for IK hands
        for (const s of [-1, 1]) {
          addCyl(g, 0.016, 0.016, 0.28, 10, this.steelMat, s * 0.28, 0.44, -0.12, Math.PI / 2, 0, 0);
          addBox(g, 0.04, 0.12, 0.04, this.darkMetalMat, s * 0.28, 0.38, -0.12);
        }
        // Twin 45-deg rails passing directly through sled bushings (y_rail - z_rail = 0.58)
        const railY0 = 0.88;
        const railZ0 = 0.30;
        const railHalf = 0.78;
        const c45 = Math.SQRT1_2;
        const lowEndY = railY0 - railHalf * c45;
        const lowEndZ = railZ0 - railHalf * c45;
        const highEndY = railY0 + railHalf * c45;
        const highEndZ = railZ0 + railHalf * c45;
        for (const s of [-1, 1]) {
          addCyl(g, 0.022, 0.022, railHalf * 2, 12, this.steelMat, s * 0.35, railY0, railZ0, Math.PI / 4, 0, 0);
          // Rear-mid lower rail support brackets to floor base
          addBox(g, 0.06, lowEndY, 0.06, this.darkMetalMat, s * 0.35, lowEndY * 0.5, lowEndZ);
          addCyl(g, 0.032, 0.032, 0.06, 10, this.accentTrimMat, s * 0.35, lowEndY, lowEndZ, Math.PI / 4, 0, 0);
          // Front portal columns anchoring upper ends of 45-deg rails to floor
          addBox(g, 0.06, highEndY, 0.06, this.darkMetalMat, s * 0.35, highEndY * 0.5, highEndZ);
        }
        addBox(g, 0.76, 0.06, 0.08, this.darkMetalMat, 0, highEndY, highEndZ);

        // Coupled sled with lateral guide bushings (at X=±0.35, Y=0, Z=0 local) + perpendicular footplate + weights
        const sled = new THREE.Group();
        const plateUpOff = cfg.calfMode ? 0.38 : 0.04;
        const pLocalY = 0.04 + plateUpOff * c45;
        const pLocalZ = 0.04 - plateUpOff * c45;
        addBox(sled, 0.56, 0.46, 0.05, this.steelMat, 0, pLocalY, pLocalZ, -Math.PI / 4, 0, 0);
        addBox(sled, 0.56, 0.04, 0.06, this.accentTrimMat, 0, pLocalY - 0.145, pLocalZ + 0.145, -Math.PI / 4, 0, 0);
        addBox(sled, 0.72, 0.05, 0.06, this.darkMetalMat, 0, 0, 0);
        for (const s of [-1, 1]) {
          // Physical guide bushings wrapping the 45-deg rails at X=±0.35 with 0mm air gap
          addCyl(sled, 0.036, 0.036, 0.22, 12, this.accentTrimMat, s * 0.35, 0, 0, Math.PI / 4, 0, 0);
          addBox(sled, 0.06, 0.05, 0.08, this.darkMetalMat, s * 0.29, 0.02, -0.02, -Math.PI / 4, 0, 0);
          addCyl(sled, 0.16, 0.16, 0.045, 16, this.plateRubberMat, s * 0.44, 0.02, -0.02, 0, 0, Math.PI / 2);
          addCyl(sled, 0.022, 0.022, 0.18, 10, this.steelMat, s * 0.41, 0.02, -0.02, 0, 0, Math.PI / 2);
        }
        g.add(sled);
        let calfFootVerts = null;
        const _tmpV = new THREE.Vector3();
        this.dynamicProps.push({
          update: (mannequin) => {
            if (cfg.calfMode && mannequin.mesh?.geometry?.attributes?.position) {
              const posAttr = mannequin.mesh.geometry.attributes.position;
              if (!calfFootVerts) {
                calfFootVerts = [];
                const sw = mannequin.mesh.geometry.attributes.skinWeight;
                const si = mannequin.mesh.geometry.attributes.skinIndex;
                const bones = mannequin.mesh.skeleton.bones;
                for (let i = 0; i < posAttr.count; i++) {
                  if (mannequin.soleMask[i] > 0 || mannequin.shoeMask[i] > 0) {
                    const ws = [sw.getX(i), sw.getY(i), sw.getZ(i), sw.getW(i)];
                    const is = [si.getX(i), si.getY(i), si.getZ(i), si.getW(i)];
                    let best = 0;
                    for (let k = 1; k < 4; k++) if (ws[k] > ws[best]) best = k;
                    const bn = bones[is[best]]?.name || '';
                    if (bn.startsWith('foot') || bn.startsWith('toe')) calfFootVerts.push(i);
                  }
                }
              }
              mannequin.root.updateMatrixWorld(true);
              mannequin.mesh.skeleton.update();
              // Find exact max rail-normal coordinate across all forefoot/toe vertices (0mm penetration, 0mm gap)
              let maxS = -99;
              for (let k = 0; k < calfFootVerts.length; k++) {
                const idx = calfFootVerts[k];
                _tmpV.fromBufferAttribute(posAttr, idx);
                mannequin.mesh.applyBoneTransform(idx, _tmpV);
                _tmpV.applyMatrix4(mannequin.mesh.matrixWorld);
                // Ignore heel vertices hanging far below the footplate lip (approx along < -0.23)
                const sv = (_tmpV.y - railY0) * c45 + (_tmpV.z - railZ0) * c45;
                if (sv > maxS) maxS = sv;
              }
              // plateFace (-0.025) sits at s + (0.04+0.04)*c45 - 0.025 = s + 0.0316
              const s = (maxS > -50 ? maxS : 0) - 0.0316;
              const clampedS = Math.max(-0.56, Math.min(0.56, s));
              sled.position.set(0, railY0 + clampedS * c45, railZ0 + clampedS * c45);
            } else {
              mannequin.getBoneWorldPosition('footL', this._vL);
              mannequin.getBoneWorldPosition('footR', this._vR);
              this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
              const s = (this._vMid.y - railY0) * c45 + (this._vMid.z - railZ0) * c45 + 0.02;
              const clampedS = Math.max(-0.56, Math.min(0.56, s));
              sled.position.set(0, railY0 + clampedS * c45, railZ0 + clampedS * c45);
            }
          },
        });
        break;
      }
      case 'leg_extension': {
        // Raised pedestal seat (topY=0.60m, clearance >=0.12m even at 100deg flex), 78deg backrest, lateral handles, knee-axis pivot
        addBox(g, 0.54, 0.05, 1.02, this.darkMetalMat, 0, 0.025, -0.10);
        addBox(g, 0.14, 0.54, 0.18, this.darkMetalMat, 0, 0.27, 0.00);
        addBox(g, 0.44, 0.07, 0.44, this.padMat, 0, 0.565, 0.02);
        addBox(g, 0.38, 0.58, 0.07, this.padMat, 0, 0.88, -0.22, -0.18, 0, 0);
        addBox(g, 0.24, 1.52, 0.22, this.darkMetalMat, 0, 0.76, -0.52);
        addBox(g, 0.25, 0.04, 0.23, this.accentTrimMat, 0, 1.30, -0.52);
        for (const s of [-1, 1]) {
          addCyl(g, 0.016, 0.016, 0.24, 10, this.steelMat, s * 0.28, 0.58, 0.02, Math.PI / 2, 0, 0);
          addBox(g, 0.04, 0.10, 0.04, this.darkMetalMat, s * 0.28, 0.53, 0.02);
        }
        // Knee-aligned pivot at front seat edge (y=0.58, z=0.25) with lever + anterior shin roller
        const pivotGroup = new THREE.Group();
        pivotGroup.position.set(0, 0.58, 0.25);
        g.add(pivotGroup);
        addCyl(pivotGroup, 0.05, 0.05, 0.48, 14, this.darkMetalMat, 0, 0, 0, 0, 0, Math.PI / 2);
        const leverArm = addBox(pivotGroup, 0.05, 0.40, 0.05, this.steelMat, 0.23, -0.20, 0);
        const roller = addCyl(pivotGroup, 0.055, 0.055, 0.46, 14, this.padMat, 0, -0.36, 0.06, 0, 0, Math.PI / 2);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBone('lowerleg01L')?.getWorldPosition(this._vL);
            mannequin.getBoneWorldPosition('footL', this._vR);
            const kneeY = this._vL.y || 0.58;
            const kneeZ = this._vL.z || 0.25;
            pivotGroup.position.set(0, kneeY, kneeZ);
            const dy = this._vR.y - kneeY;
            const dz = this._vR.z - kneeZ;
            const len = Math.max(0.24, Math.hypot(dy, dz) - 0.03);
            pivotGroup.rotation.x = Math.atan2(-dz, -dy);
            leverArm.scale.y = len / 0.40;
            leverArm.position.y = -len * 0.5;
            roller.position.set(0, -len + 0.03, 0.06);
          },
        });
        this.stationAnchors = { seatPelvisY: 0.67 };
        break;
      }
      case 'seated_leg_curl': {
        // Raised pedestal seat (topY=0.64m), upper thigh hold-down pad with front IK handles, knee pivot + posterior ankle roller
        addBox(g, 0.54, 0.05, 1.06, this.darkMetalMat, 0, 0.025, -0.10);
        addBox(g, 0.14, 0.58, 0.18, this.darkMetalMat, 0, 0.29, 0.00);
        addBox(g, 0.44, 0.07, 0.44, this.padMat, 0, 0.605, 0.02);
        addBox(g, 0.38, 0.58, 0.07, this.padMat, 0, 0.92, -0.22, -0.18, 0, 0);
        addBox(g, 0.24, 1.56, 0.22, this.darkMetalMat, 0, 0.78, -0.52);
        addBox(g, 0.25, 0.04, 0.23, this.accentTrimMat, 0, 1.32, -0.52);
        // Top thigh retention roller & connected front grip handles
        addBox(g, 0.05, 0.32, 0.05, this.steelMat, 0.23, 0.72, 0.14);
        addCyl(g, 0.055, 0.055, 0.44, 14, this.padMat, 0, 0.80, 0.14, 0, 0, Math.PI / 2);
        for (const s of [-1, 1]) {
          addBox(g, 0.036, 0.036, 0.14, this.darkMetalMat, s * 0.22, 0.82, 0.19);
          addCyl(g, 0.018, 0.018, 0.22, 10, this.steelMat, s * 0.22, 0.82, 0.23, Math.PI / 2, 0, 0);
        }
        // Knee pivot + posterior ankle roller moving under seat during flexion
        const pivotGroup = new THREE.Group();
        pivotGroup.position.set(0, 0.62, 0.25);
        g.add(pivotGroup);
        addCyl(pivotGroup, 0.048, 0.048, 0.48, 14, this.darkMetalMat, 0, 0, 0, 0, 0, Math.PI / 2);
        const leverArm = addBox(pivotGroup, 0.05, 0.40, 0.05, this.steelMat, 0.23, -0.20, 0);
        const postRoller = addCyl(pivotGroup, 0.052, 0.052, 0.46, 14, this.padMat, 0, -0.36, -0.06, 0, 0, Math.PI / 2);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBone('lowerleg01L')?.getWorldPosition(this._vL);
            mannequin.getBoneWorldPosition('footL', this._vR);
            const kneeY = this._vL.y || 0.62;
            const kneeZ = this._vL.z || 0.25;
            pivotGroup.position.set(0, kneeY, kneeZ);
            const dy = this._vR.y - kneeY;
            const dz = this._vR.z - kneeZ;
            const len = Math.max(0.24, Math.hypot(dy, dz) - 0.03);
            pivotGroup.rotation.x = Math.atan2(-dz, -dy);
            leverArm.scale.y = len / 0.40;
            leverArm.position.y = -len * 0.5;
            postRoller.position.set(0, -len + 0.03, -0.065);
          },
        });
        this.stationAnchors = { seatPelvisY: 0.71 };
        break;
      }
      case 'hip_abduction':
      case 'hip_adduction': {
        const isAdduct = kind === 'hip_adduction';
        addBox(g, 0.54, 0.05, 1.04, this.darkMetalMat, 0, 0.025, -0.08);
        addBox(g, 0.14, 0.52, 0.18, this.darkMetalMat, 0, 0.26, -0.02);
        addBox(g, 0.44, 0.07, 0.42, this.padMat, 0, 0.545, 0.00);
        addBox(g, 0.38, 0.56, 0.07, this.padMat, 0, 0.86, -0.22, -0.14, 0, 0);
        addBox(g, 0.24, 1.50, 0.22, this.darkMetalMat, 0, 0.75, -0.52);
        addBox(g, 0.25, 0.04, 0.23, this.accentTrimMat, 0, 1.28, -0.52);
        for (const s of [-1, 1]) {
          addCyl(g, 0.016, 0.016, 0.24, 10, this.steelMat, s * 0.28, 0.58, 0.00, Math.PI / 2, 0, 0);
        }
        // Rotating under-hip swing arms carrying lateral/medial thigh pads + foot pegs
        const armL = new THREE.Group();
        const armR = new THREE.Group();
        g.add(armL, armR);
        const padXOff = isAdduct ? -0.095 : 0.075;
        const padW = isAdduct ? 0.038 : 0.05;
        const padH = isAdduct ? 0.14 : 0.18;
        const padD = isAdduct ? 0.18 : 0.20;
        addBox(armL, padW, padH, padD, this.padMat, padXOff, 0.62, 0.34);
        addBox(armR, padW, padH, padD, this.padMat, -padXOff, 0.62, 0.34);
        const pegL = addBox(armL, 0.14, 0.03, 0.22, this.steelMat, 0, 0.20, 0.42);
        const pegR = addBox(armR, 0.14, 0.03, 0.22, this.steelMat, 0, 0.20, 0.42);
        addBox(armL, 0.04, 0.42, 0.04, this.darkMetalMat, padXOff, 0.41, 0.34);
        addBox(armR, 0.04, 0.42, 0.04, this.darkMetalMat, -padXOff, 0.41, 0.34);

        const kL = new THREE.Vector3(), kR = new THREE.Vector3();
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBone('lowerleg01L')?.getWorldPosition(kL);
            mannequin.getBone('lowerleg01R')?.getWorldPosition(kR);
            mannequin.getBoneWorldPosition('footL', this._vL);
            mannequin.getBoneWorldPosition('footR', this._vR);
            const hL = armL.children[0], hR = armR.children[0];
            const strutL = armL.children[2], strutR = armR.children[2];
            const xOff = isAdduct ? -0.095 : 0.075;
            const yOff = isAdduct ? -0.035 : -0.02;
            hL.position.set(kL.x + xOff, kL.y + yOff, kL.z - 0.10);
            hR.position.set(kR.x - xOff, kR.y + yOff, kR.z - 0.10);
            pegL.position.set(this._vL.x, Math.max(0.14, this._vL.y - 0.02), this._vL.z);
            pegR.position.set(this._vR.x, Math.max(0.14, this._vR.y - 0.02), this._vR.z);
            strutL.position.set(hL.position.x, (hL.position.y + pegL.position.y) * 0.5, hL.position.z);
            strutR.position.set(hR.position.x, (hR.position.y + pegR.position.y) * 0.5, hR.position.z);
          },
        });
        this.stationAnchors = { seatPelvisY: 0.65 };
        break;
      }
      case 'seated_calf_raise': {
        // Stable low bench (no tall backrest), forefoot step block DIRECTLY under balls of feet (Z=0.49m), rear-pivoted thigh-pad lever + integrated front handles
        addBox(g, 0.56, 0.05, 1.12, this.darkMetalMat, 0, 0.025, 0.10);
        addBox(g, 0.36, 0.07, 0.36, this.padMat, 0, 0.445, -0.04);
        addBox(g, 0.10, 0.40, 0.10, this.darkMetalMat, 0, 0.21, -0.04);
        // Raised forefoot block (Y=0.13m, Z=0.49m) directly under metatarsals so heels hang free behind
        addBox(g, 0.46, 0.13, 0.12, this.steelMat, 0, 0.065, 0.49);
        addBox(g, 0.46, 0.02, 0.05, this.accentTrimMat, 0, 0.135, 0.49);
        // Rear lever pivot + articulated vertical bracket joining post cleanly to lever bar
        addBox(g, 0.08, 0.42, 0.08, this.darkMetalMat, 0, 0.21, -0.34);
        const leverPivot = new THREE.Group();
        leverPivot.position.set(0, 0.40, -0.34);
        g.add(leverPivot);
        addCyl(leverPivot, 0.04, 0.04, 0.12, 10, this.steelMat, 0, 0, 0, 0, 0, Math.PI / 2);
        addBox(leverPivot, 0.05, 0.14, 0.06, this.darkMetalMat, 0, 0.07, 0.02);
        addBox(leverPivot, 0.05, 0.05, 0.68, this.steelMat, 0, 0.12, 0.34);
        addCyl(leverPivot, 0.055, 0.055, 0.44, 14, this.padMat, 0, 0.12, 0.62, 0, 0, Math.PI / 2);
        addCyl(leverPivot, 0.016, 0.016, 0.52, 10, this.steelMat, 0, 0.18, 0.64, 0, 0, Math.PI / 2);
        addCyl(leverPivot, 0.14, 0.14, 0.04, 16, this.plateRubberMat, 0, 0.22, 0.42);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBone('lowerleg01L')?.getWorldPosition(this._vL);
            const targetPadY = (this._vL.y || 0.48) + 0.065;
            const dy = targetPadY - 0.52;
            leverPivot.rotation.x = Math.atan2(-dy, 0.62);
          },
        });
        this.stationAnchors = { seatPelvisY: 0.55 };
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
        } else if (cfg.adductorPads) {
          const padL = addBox(g, 0.06, 0.20, 0.22, this.padMat, 0.10, 0.52, 0.26);
          const padR = addBox(g, 0.06, 0.20, 0.22, this.padMat, -0.10, 0.52, 0.26);
          this.dynamicProps.push({
            update: (mannequin) => {
              mannequin.getBone('lowerleg01L')?.getWorldPosition(this._vL);
              mannequin.getBone('lowerleg01R')?.getWorldPosition(this._vR);
              padL.position.set(this._vL.x - 0.065, this._vL.y + 0.04, this._vL.z - 0.08);
              padR.position.set(this._vR.x + 0.065, this._vR.y + 0.04, this._vR.z - 0.08);
            },
          });
        } else if (cfg.chestHandles) {
          // Ground base, seat pedestal, tall backrest/headrest, plus horizontal 15-deg-V grips & wide lateral press arms (clear of shoulders/biceps)
          addBox(g, 0.56, 0.04, 0.86, this.darkMetalMat, 0, 0.02, -0.18);
          addBox(g, 0.09, 0.40, 0.09, this.darkMetalMat, 0, 0.22, 0.02);
          addBox(g, 0.36, 0.24, 0.07, this.padMat, 0, 1.14, -0.22, -0.05, 0, 0);
          addBox(g, 0.08, 0.08, 0.34, this.darkMetalMat, 0, 0.84, -0.36);
          addBox(g, 1.04, 0.05, 0.06, this.darkMetalMat, 0, 1.54, -0.50);
          const armL = addCyl(g, 0.017, 0.017, 0.14, 10, this.steelMat, 0.28, 0.96, 0.28, 0, -0.22, Math.PI / 2);
          const armR = addCyl(g, 0.017, 0.017, 0.14, 10, this.steelMat, -0.28, 0.96, 0.28, 0, 0.22, Math.PI / 2);
          const stubL = addBox(g, 0.20, 0.032, 0.032, this.darkMetalMat, 0.40, 0.96, 0.28);
          const stubR = addBox(g, 0.20, 0.032, 0.032, this.darkMetalMat, -0.40, 0.96, 0.28);
          const barL = addBox(g, 0.036, 0.036, 0.44, this.darkMetalMat, 0.48, 0.96, 0.06);
          const barR = addBox(g, 0.036, 0.036, 0.44, this.darkMetalMat, -0.48, 0.96, 0.06);
          const vertL = addBox(g, 0.04, 0.58, 0.04, this.darkMetalMat, 0.48, 1.25, -0.46);
          const vertR = addBox(g, 0.04, 0.58, 0.04, this.darkMetalMat, -0.48, 1.25, -0.46);
          const pvtL = new THREE.Vector3(0.48, 1.54, -0.48);
          const pvtR = new THREE.Vector3(-0.48, 1.54, -0.48);
          this.dynamicProps.push({
            update: (mannequin) => {
              mannequin.getGripPositions(this._vL, this._vR);
              for (const [hand, grip, stub, hBar, vArm, pvt, outerX] of [
                [this._vL, armL, stubL, barL, vertL, pvtL, 0.48],
                [this._vR, armR, stubR, barR, vertR, pvtR, -0.48],
              ]) {
                const outerGripX = hand.x + Math.sign(outerX) * 0.06;
                const stubSpan = Math.max(0.06, Math.abs(outerX - outerGripX));
                grip.position.copy(hand);
                stub.scale.x = stubSpan / 0.20;
                stub.position.set((outerGripX + outerX) * 0.5, hand.y, hand.z);
                const rearNode = this._vAnchor.set(outerX, hand.y, hand.z - 0.44);
                hBar.position.set(outerX, hand.y, hand.z - 0.22);
                this._vAxis.copy(rearNode).sub(pvt);
                const len = Math.max(0.25, this._vAxis.length());
                vArm.position.copy(pvt).addScaledVector(this._vAxis, 0.5);
                vArm.scale.set(1, len / 0.58, 1);
                vArm.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
              }
            },
          });
        }
        break;
      }
      case 'standing_curl_machine': {
        addBox(g, 0.58, 0.04, 0.92, this.darkMetalMat, 0, 0.02, 0.10);
        addBox(g, 0.08, 1.18, 0.08, this.darkMetalMat, 0, 0.59, 0.34);
        addBox(g, 0.42, 0.36, 0.07, this.padMat, 0, 0.88, 0.24, -0.10, 0, 0);
        addBox(g, 0.06, 0.05, 0.12, this.darkMetalMat, 0, 1.14, 0.31);
        // Top front handles for IK hands connected to upright column
        addCyl(g, 0.018, 0.018, 0.52, 10, this.steelMat, 0, 1.14, 0.28, 0, 0, Math.PI / 2);
        // Knee-aligned lateral pivot on Right side + rigid L-bracket connecting column to knee hub + lever arm
        const lateralCol = addBox(g, 0.25, 0.04, 0.04, this.darkMetalMat, -0.115, 0.48, 0.34);
        const sideBoom = addBox(g, 0.04, 0.04, 0.36, this.darkMetalMat, -0.23, 0.48, 0.17);
        const curlPivot = new THREE.Group();
        curlPivot.position.set(-0.14, 0.48, 0.0);
        g.add(curlPivot);
        addCyl(curlPivot, 0.032, 0.032, 0.05, 10, this.accentTrimMat, -0.09, 0, 0, 0, 0, Math.PI / 2);
        const cArm = addBox(curlPivot, 0.04, 0.38, 0.04, this.steelMat, -0.09, -0.19, 0);
        addBox(curlPivot, 0.04, 0.04, 0.07, this.darkMetalMat, -0.09, -0.34, -0.035);
        const rollerR = addCyl(curlPivot, 0.048, 0.048, 0.24, 12, this.padMat, 0.0, -0.34, -0.068, 0, 0, Math.PI / 2);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBone('lowerleg01R')?.getWorldPosition(this._vL);
            mannequin.getBoneWorldPosition('footR', this._vR);
            const kY = this._vL.y || 0.48;
            const kZ = this._vL.z || 0.0;
            lateralCol.position.set(-0.115, kY, 0.34);
            const boomLen = Math.max(0.10, Math.abs(0.34 - kZ));
            sideBoom.scale.z = boomLen / 0.36;
            sideBoom.position.set(-0.23, kY, (0.34 + kZ) * 0.5);
            curlPivot.position.set(-0.14, kY, kZ);
            const dy = this._vR.y - kY;
            const dz = this._vR.z - kZ;
            const len = Math.max(0.24, Math.hypot(dy, dz) - 0.02);
            curlPivot.rotation.x = Math.atan2(-dz, -dy);
            cArm.scale.y = len / 0.38;
            cArm.position.y = -len * 0.5;
            curlPivot.children[2].position.set(-0.09, -len + 0.035, -0.035);
            rollerR.position.set(0, -len + 0.035, -0.068);
          },
        });
        break;
      }
      case 'peck_deck': {
        const rev = !!cfg.reverseFacing;
        addBox(g, 0.54, 0.04, rev ? 1.14 : 0.96, this.darkMetalMat, 0, 0.02, rev ? 0.24 : -0.12);
        addBox(g, 0.09, 0.40, 0.09, this.darkMetalMat, 0, 0.22, 0.00);
        addBox(g, 0.42, 0.07, 0.44, this.padMat, 0, 0.43, 0.00);
        const backPadZ = rev ? 0.21 : -0.22;
        const backPadY = rev ? 0.79 : 0.92;
        const frameZ = rev ? 0.72 : -0.50;
        addBox(g, 0.32, rev ? 0.40 : 0.58, 0.07, this.padMat, 0, backPadY, backPadZ);
        addBox(g, 0.08, 0.08, Math.abs(frameZ - backPadZ) + 0.04, this.darkMetalMat, 0, backPadY, (frameZ + backPadZ) * 0.5);
        addBox(g, 0.24, 1.62, 0.24, this.darkMetalMat, 0, 0.81, frameZ);
        addBox(g, 0.25, 0.04, 0.25, this.accentTrimMat, 0, 1.38, frameZ);
        const pvtY = 1.60;
        const pvtZ = rev ? 0.12 : -0.10;
        addBox(g, 0.16, 0.06, Math.abs(frameZ - pvtZ) + 0.10, this.darkMetalMat, 0, pvtY, (frameZ + pvtZ) * 0.5);
        addBox(g, 0.58, 0.05, 0.06, this.darkMetalMat, 0, pvtY, pvtZ);

        // Twin rigid inverted-L arms rotating as solid blocks around vertical +Y pivots (zero V-tilt, zero clipping)
        const buildL = () => {
          const grp = new THREE.Group();
          addCyl(grp, 0.032, 0.032, 0.07, 12, this.accentTrimMat, 0, 0, 0);
          const boom = addBox(grp, 0.042, 0.042, 1.0, this.darkMetalMat, 0, 0, 0.5);
          const vRod = addBox(grp, 0.036, 1.0, 0.036, this.darkMetalMat, 0, -0.3, 0.5);
          const grip = addCyl(grp, 0.017, 0.017, 0.16, 10, this.steelMat, 0, -0.5, 0.5);
          return { grp, boom, vRod, grip };
        };
        const armL = buildL();
        const armR = buildL();
        armL.grp.position.set(0.22, pvtY, pvtZ);
        armR.grp.position.set(-0.22, pvtY, pvtZ);
        g.add(armL.grp, armR.grp);
        const pvtL = new THREE.Vector3(0.22, pvtY, pvtZ);
        const pvtR = new THREE.Vector3(-0.22, pvtY, pvtZ);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            for (const [arm, pvt, hand] of [[armL, pvtL, this._vL], [armR, pvtR, this._vR]]) {
              const dx = hand.x - pvt.x;
              const dz = hand.z - pvt.z;
              const r = Math.max(0.18, Math.hypot(dx, dz));
              arm.grp.rotation.y = Math.atan2(dx, dz);
              arm.boom.scale.z = r;
              arm.boom.position.set(0, 0, r * 0.5);
              const drop = Math.max(0.20, pvt.y - hand.y);
              arm.vRod.scale.y = drop;
              arm.vRod.position.set(0, -drop * 0.5, r);
              arm.grip.position.set(0, -drop, r);
            }
          },
        });
        break;
      }
      case 'smith_machine': {
        for (const s of [-1, 1]) {
          addBox(g, 0.07, 2.18, 0.07, this.darkMetalMat, s * 0.78, 1.09, 0.04);
          addCyl(g, 0.018, 0.018, 2.12, 10, this.steelMat, s * 0.74, 1.08, 0.04);
          addBox(g, 0.14, 0.04, 0.78, this.darkMetalMat, s * 0.78, 0.02, 0.04);
          addBox(g, 0.08, 0.04, 0.08, this.accentTrimMat, s * 0.74, 0.68, 0.04);
        }
        addBox(g, 1.62, 0.07, 0.09, this.darkMetalMat, 0, 2.15, 0.04);
        const sleeveL = addCyl(g, 0.032, 0.032, 0.14, 12, this.accentTrimMat, 0.74, 1.40, 0.04);
        const sleeveR = addCyl(g, 0.032, 0.032, 0.14, 12, this.accentTrimMat, -0.74, 1.40, 0.04);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBackBarAnchorPosition(this._vMid);
            sleeveL.position.set(0.74, this._vMid.y, this._vMid.z);
            sleeveR.position.set(-0.74, this._vMid.y, this._vMid.z);
          },
        });
        break;
      }
      case 'leg_press_horizontal': {
        // Horizontal rail frame + fixed elevated front vertical footplate + horizontal sliding seat/backrest/handles
        addBox(g, 0.60, 0.06, 1.72, this.darkMetalMat, 0, 0.03, 0.06);
        addBox(g, 0.22, 0.20, 1.20, this.darkMetalMat, 0, 0.16, -0.14);
        // Fixed front vertical footplate centered at hip/knee height (Y=0.60m, Z=0.74m)
        addBox(g, 0.56, 0.52, 0.06, this.steelMat, 0, 0.60, 0.74);
        addBox(g, 0.56, 0.04, 0.07, this.accentTrimMat, 0, 0.84, 0.74);
        addBox(g, 0.14, 0.66, 0.12, this.darkMetalMat, 0, 0.34, 0.80);
        addBox(g, 0.24, 1.38, 0.22, this.darkMetalMat, 0, 0.69, -0.78);
        addBox(g, 0.25, 0.04, 0.23, this.accentTrimMat, 0, 1.18, -0.78);
        // Sliding seat carriage translating strictly in Z with pelvis (ΔY = 0)
        const carriage = new THREE.Group();
        addBox(carriage, 0.44, 0.07, 0.42, this.padMat, 0, 0.42, 0.02);
        addBox(carriage, 0.40, 0.58, 0.07, this.padMat, 0, 0.72, -0.20, -0.20, 0, 0);
        for (const s of [-1, 1]) {
          addCyl(carriage, 0.016, 0.016, 0.24, 10, this.steelMat, s * 0.28, 0.50, 0.02, Math.PI / 2, 0, 0);
          addBox(carriage, 0.04, 0.10, 0.04, this.darkMetalMat, s * 0.28, 0.45, 0.02);
        }
        g.add(carriage);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBoneWorldPosition('pelvis', this._vMid);
            carriage.position.set(0, 0, this._vMid.z);
          },
        });
        break;
      }
      case 't_bar_row': {
        // Inverted Landmine T-Bar Row: pivot BEHIND feet (-Z), bar between legs, weight plate at FRONT (+Z)
        addBox(g, 0.74, 0.04, 1.48, this.darkMetalMat, 0, 0.02, -0.18);
        addBox(g, 0.24, 0.05, 0.54, this.padMat, 0.24, 0.045, 0.00);
        addBox(g, 0.24, 0.05, 0.54, this.padMat, -0.24, 0.045, 0.00);
        const pivotPos = new THREE.Vector3(0, 0.11, -0.86);
        addBox(g, 0.14, 0.14, 0.14, this.darkMetalMat, pivotPos.x, 0.07, pivotPos.z);
        const barShaft = new THREE.Mesh(new THREE.CylinderGeometry(0.018, 0.018, 1.0, 12), this.steelMat);
        const plate1 = addCyl(g, 0.16, 0.16, 0.045, 18, this.plateRubberMat, 0, 0.65, 0.45);
        const plateTrim = addCyl(g, 0.162, 0.162, 0.012, 18, this.accentTrimMat, 0, 0.65, 0.45);
        const vBar = addCyl(g, 0.014, 0.014, 0.18, 10, this.steelMat, 0, 0.65, 0.25);
        g.add(barShaft);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            this._vAxis.copy(this._vMid).sub(pivotPos);
            const dist = Math.max(0.5, this._vAxis.length());
            this._vAxis.normalize();
            const totalLen = dist + 0.48; // Sleeve + weight plate cleanly AHEAD (+Z) of chest/hands
            const endPt = pivotPos.clone().addScaledVector(this._vAxis, totalLen);
            barShaft.position.copy(pivotPos).add(endPt).multiplyScalar(0.5);
            barShaft.scale.set(1, totalLen, 1);
            barShaft.quaternion.setFromUnitVectors(this._upY, this._vAxis);
            const pPt = pivotPos.clone().addScaledVector(this._vAxis, dist + 0.34);
            plate1.position.copy(pPt);
            plate1.quaternion.setFromUnitVectors(this._upY, this._vAxis);
            plateTrim.position.copy(pPt);
            plateTrim.quaternion.setFromUnitVectors(this._upY, this._vAxis);
            vBar.position.copy(this._vMid);
            this._vAxis.copy(this._vL).sub(this._vR);
            if (this._vAxis.lengthSq() < 0.0004) this._vAxis.set(1, 0, 0);
            vBar.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
          },
        });
        break;
      }
      case 'chest_supported_row': {
        addBox(g, 0.38, 0.07, 0.42, this.padMat, 0, 0.44, -0.08);
        addBox(g, 0.08, 0.42, 0.08, this.darkMetalMat, 0, 0.21, -0.08);
        addBox(g, 0.30, 0.34, 0.07, this.padMat, 0, 0.79, 0.09, 0.28, 0, 0);
        addBox(g, 0.07, 0.94, 0.07, this.darkMetalMat, 0, 0.47, 0.36);
        addBox(g, 0.58, 0.04, 1.04, this.darkMetalMat, 0, 0.02, 0.12);
        // Front vertical uprights & crossbar anchoring horizontal sliding rails in +Z
        addBox(g, 0.56, 0.06, 0.06, this.darkMetalMat, 0, 0.83, 0.56);
        addBox(g, 0.06, 0.83, 0.06, this.darkMetalMat, 0.26, 0.415, 0.56);
        addBox(g, 0.06, 0.83, 0.06, this.darkMetalMat, -0.26, 0.415, 0.56);
        const hL = addCyl(g, 0.017, 0.017, 0.14, 10, this.steelMat, 0.26, 0.83, 0.46);
        const hR = addCyl(g, 0.017, 0.017, 0.14, 10, this.steelMat, -0.26, 0.83, 0.46);
        const rodL = addBox(g, 0.032, 0.032, 0.40, this.darkMetalMat, 0.26, 0.83, 0.36);
        const rodR = addBox(g, 0.032, 0.032, 0.40, this.darkMetalMat, -0.26, 0.83, 0.36);
        const collarL = addBox(g, 0.045, 0.045, 0.05, this.accentTrimMat, 0.26, 0.83, 0.54);
        const collarR = addBox(g, 0.045, 0.045, 0.05, this.accentTrimMat, -0.26, 0.83, 0.54);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            hL.position.copy(this._vL);
            hR.position.copy(this._vR);
            for (const [rod, col, hand, sideX] of [[rodL, collarL, this._vL, 0.26], [rodR, collarR, this._vR, -0.26]]) {
              const railFrontZ = 0.56;
              const startZ = hand.z + 0.03;
              const len = Math.max(0.06, railFrontZ - startZ);
              rod.scale.z = len / 0.40;
              rod.position.set(hand.x + Math.sign(sideX) * 0.02, hand.y, (startZ + railFrontZ) * 0.5);
              col.position.set(hand.x + Math.sign(sideX) * 0.02, hand.y, railFrontZ - 0.02);
            }
          },
        });
        break;
      }
      case 'shoulder_press_machine': {
        addBox(g, 0.56, 0.04, 0.96, this.darkMetalMat, 0, 0.02, -0.14);
        addBox(g, 0.09, 0.40, 0.09, this.darkMetalMat, 0, 0.22, 0.04);
        addBox(g, 0.42, 0.07, 0.44, this.padMat, 0, 0.43, 0.04);
        // Extended backrest + headrest pad supporting neck and occiput
        addBox(g, 0.36, 0.98, 0.07, this.padMat, 0, 0.97, -0.19, -0.06, 0, 0);
        addBox(g, 0.08, 0.08, 0.28, this.darkMetalMat, 0, 0.80, -0.32);
        addBox(g, 0.24, 1.68, 0.24, this.darkMetalMat, 0, 0.84, -0.46);
        addBox(g, 0.25, 0.04, 0.25, this.accentTrimMat, 0, 1.38, -0.46);
        addBox(g, 0.72, 0.05, 0.06, this.darkMetalMat, 0, 1.64, -0.26);
        addBox(g, 0.14, 0.05, 0.24, this.darkMetalMat, 0, 1.64, -0.36);
        const gripL = addCyl(g, 0.02, 0.02, 0.16, 10, this.steelMat, 0.34, 1.20, 0.12, 0, 0, Math.PI / 2);
        const gripR = addCyl(g, 0.02, 0.02, 0.16, 10, this.steelMat, -0.34, 1.20, 0.12, 0, 0, Math.PI / 2);
        const armL = addBox(g, 0.04, 0.56, 0.04, this.darkMetalMat, 0.36, 1.48, -0.10);
        const armR = addBox(g, 0.04, 0.56, 0.04, this.darkMetalMat, -0.36, 1.48, -0.10);
        const pvtL = new THREE.Vector3(0.36, 1.64, -0.26);
        const pvtR = new THREE.Vector3(-0.36, 1.64, -0.26);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            gripL.position.copy(this._vL);
            gripR.position.copy(this._vR);
            for (const [arm, pvt, hand, sx] of [[armL, pvtL, this._vL, 1], [armR, pvtR, this._vR, -1]]) {
              const outerEnd = this._vAnchor.set(hand.x + sx * 0.08, hand.y, hand.z);
              this._vAxis.copy(outerEnd).sub(pvt);
              const len = Math.max(0.18, this._vAxis.length());
              arm.position.copy(pvt).addScaledVector(this._vAxis, 0.5);
              arm.scale.set(1, len / 0.56, 1);
              arm.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
            }
          },
        });
        break;
      }
      case 'lateral_raise_machine': {
        addBox(g, 0.56, 0.04, 0.96, this.darkMetalMat, 0, 0.02, -0.14);
        addBox(g, 0.09, 0.40, 0.09, this.darkMetalMat, 0, 0.22, 0.04);
        addBox(g, 0.42, 0.07, 0.44, this.padMat, 0, 0.43, 0.04);
        addBox(g, 0.36, 0.58, 0.07, this.padMat, 0, 0.78, -0.18, -0.06, 0, 0);
        addBox(g, 0.08, 0.08, 0.28, this.darkMetalMat, 0, 0.78, -0.32);
        addBox(g, 0.22, 1.48, 0.22, this.darkMetalMat, 0, 0.74, -0.46);
        addBox(g, 0.56, 0.05, 0.06, this.darkMetalMat, 0, 1.18, -0.04);
        const padL = addBox(g, 0.06, 0.16, 0.20, this.padMat, 0.36, 1.05, 0.05);
        const padR = addBox(g, 0.06, 0.16, 0.20, this.padMat, -0.36, 1.05, 0.05);
        const lArmL = addBox(g, 0.04, 0.36, 0.04, this.steelMat, 0.30, 1.10, 0.0);
        const lArmR = addBox(g, 0.04, 0.36, 0.04, this.steelMat, -0.30, 1.10, 0.0);
        const sPvtL = new THREE.Vector3(0.25, 1.18, -0.04);
        const sPvtR = new THREE.Vector3(-0.25, 1.18, -0.04);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            const el = mannequin.getBone('lowerarm01L')?.getWorldPosition(this._vAnchor);
            padL.position.set((this._vL.x + (el?.x || this._vL.x)) * 0.5 + 0.04, (this._vL.y + (el?.y || this._vL.y)) * 0.5, this._vL.z);
            const er = mannequin.getBone('lowerarm01R')?.getWorldPosition(this._vAnchor);
            padR.position.set((this._vR.x + (er?.x || this._vR.x)) * 0.5 - 0.04, (this._vR.y + (er?.y || this._vR.y)) * 0.5, this._vR.z);
            for (const [arm, pvt, pad] of [[lArmL, sPvtL, padL.position], [lArmR, sPvtR, padR.position]]) {
              this._vAxis.copy(pad).sub(pvt);
              const len = Math.max(0.15, this._vAxis.length());
              arm.position.copy(pvt).addScaledVector(this._vAxis, 0.5);
              arm.scale.set(1, len / 0.36, 1);
              arm.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
            }
          },
        });
        break;
      }
      case 'ab_machine': {
        addBox(g, 0.56, 0.04, 1.04, this.darkMetalMat, 0, 0.02, -0.04);
        addBox(g, 0.09, 0.40, 0.09, this.darkMetalMat, 0, 0.22, 0.02);
        addBox(g, 0.06, 0.18, 0.06, this.darkMetalMat, 0, 0.09, 0.36);
        addBox(g, 0.42, 0.07, 0.44, this.padMat, 0, 0.43, 0.02);
        addBox(g, 0.36, 0.56, 0.07, this.padMat, 0, 0.74, -0.20, -0.08, 0, 0);
        addBox(g, 0.08, 0.08, 0.30, this.darkMetalMat, 0, 0.74, -0.35);
        addCyl(g, 0.055, 0.055, 0.42, 12, this.padMat, 0, 0.18, 0.36, 0, 0, Math.PI / 2);
        addBox(g, 0.22, 1.50, 0.22, this.darkMetalMat, 0, 0.75, -0.50);
        addBox(g, 0.54, 0.05, 0.05, this.darkMetalMat, 0, 1.46, -0.46);
        // Split twin outer shoulder/arm pads (X = +/-0.21) + twin outer cam linkage arms clearing forehead & cheeks
        const yoke = new THREE.Group();
        addBox(yoke, 0.10, 0.10, 0.14, this.padMat, 0.21, 0, 0);
        addBox(yoke, 0.10, 0.10, 0.14, this.padMat, -0.21, 0, 0);
        addCyl(yoke, 0.016, 0.016, 0.18, 10, this.steelMat, 0.22, 0.06, 0.08, 0, 0, Math.PI / 2);
        addCyl(yoke, 0.016, 0.016, 0.18, 10, this.steelMat, -0.22, 0.06, 0.08, 0, 0, Math.PI / 2);
        addBox(yoke, 0.04, 0.04, 0.10, this.darkMetalMat, 0.22, 0, -0.05);
        addBox(yoke, 0.04, 0.04, 0.10, this.darkMetalMat, -0.22, 0, -0.05);
        g.add(yoke);
        const camArmL = addBox(g, 0.04, 0.56, 0.04, this.steelMat, 0.22, 1.38, -0.22);
        const camArmR = addBox(g, 0.04, 0.56, 0.04, this.steelMat, -0.22, 1.38, -0.22);
        const camPvtL = new THREE.Vector3(0.23, 1.46, -0.46);
        const camPvtR = new THREE.Vector3(-0.23, 1.46, -0.46);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            yoke.position.set(0, this._vMid.y - 0.10, this._vMid.z - 0.05);
            for (const [arm, pvt, sx] of [[camArmL, camPvtL, 0.22], [camArmR, camPvtR, -0.22]]) {
              const tgt = this._vAnchor.set(sx, yoke.position.y, yoke.position.z - 0.06);
              this._vAxis.copy(tgt).sub(pvt);
              const len = Math.max(0.20, this._vAxis.length());
              arm.position.copy(pvt).addScaledVector(this._vAxis, 0.5);
              arm.scale.set(1, len / 0.56, 1);
              arm.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
            }
          },
        });
        break;
      }
      case 'hip_thrust_machine': {
        addBox(g, 0.62, 0.04, 1.18, this.darkMetalMat, 0, 0.02, 0.12);
        addBox(g, 0.54, 0.06, 0.44, this.steelMat, 0, 0.10, 0.50, -0.25, 0, 0);
        addBox(g, 0.48, 0.28, 0.12, this.padMat, 0, 0.46, -0.36, 0.35, 0, 0);
        addBox(g, 0.10, 0.46, 0.10, this.darkMetalMat, 0, 0.23, -0.40);
        // Raised side grab handles on base uprights beside hips + twin rear linkage bars attached to pelvic belt pad
        for (const s of [-1, 1]) {
          addBox(g, 0.04, 0.52, 0.04, this.darkMetalMat, s * 0.32, 0.28, 0.02);
          addCyl(g, 0.016, 0.016, 0.26, 10, this.steelMat, s * 0.32, 0.54, 0.02, Math.PI / 2, 0, 0);
        }
        const beltPad = addCyl(g, 0.062, 0.062, 0.52, 14, this.padMat, 0, 0.50, 0.09, 0, 0, Math.PI / 2);
        const bArmL = addBox(g, 0.035, 0.48, 0.035, this.darkMetalMat, 0.27, 0.38, -0.14);
        const bArmR = addBox(g, 0.035, 0.48, 0.035, this.darkMetalMat, -0.27, 0.38, -0.14);
        const bPvtL = new THREE.Vector3(0.27, 0.26, -0.36);
        const bPvtR = new THREE.Vector3(-0.27, 0.26, -0.36);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBoneWorldPosition('pelvis', this._vMid);
            const pY = this._vMid.y + 0.14;
            const pZ = this._vMid.z + 0.09;
            beltPad.position.set(0, pY, pZ);
            for (const [arm, pvt, sx] of [[bArmL, bPvtL, 0.27], [bArmR, bPvtR, -0.27]]) {
              const tgt = this._vAnchor.set(sx, pY, pZ);
              this._vAxis.copy(tgt).sub(pvt);
              const len = Math.max(0.20, this._vAxis.length());
              arm.position.copy(pvt).addScaledVector(this._vAxis, 0.5);
              arm.scale.set(1, len / 0.48, 1);
              arm.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
            }
          },
        });
        break;
      }
      case 'calf_standing_machine': {
        // Raised step block (0.13m tall) with green edge directly at z=0.00 under forefeet + clearance behind yoke
        addBox(g, 0.68, 0.04, 0.96, this.darkMetalMat, 0, 0.02, 0.14);
        addBox(g, 0.50, 0.13, 0.18, this.steelMat, 0, 0.065, 0.09);
        addBox(g, 0.50, 0.025, 0.045, this.accentTrimMat, 0, 0.135, 0.02);
        addBox(g, 0.22, 1.78, 0.22, this.darkMetalMat, 0, 0.89, 0.44);
        const yoke = new THREE.Group();
        addBox(yoke, 0.11, 0.08, 0.22, this.padMat, 0.17, 0, 0.02);
        addBox(yoke, 0.11, 0.08, 0.22, this.padMat, -0.17, 0, 0.02);
        addBox(yoke, 0.44, 0.05, 0.08, this.darkMetalMat, 0, 0.05, 0.14);
        addBox(yoke, 0.10, 0.08, 0.36, this.darkMetalMat, 0, 0.05, 0.30);
        addBox(yoke, 0.26, 0.16, 0.26, this.darkMetalMat, 0, 0.05, 0.44);
        addCyl(yoke, 0.016, 0.016, 0.44, 10, this.steelMat, 0, -0.06, 0.24, 0, 0, Math.PI / 2);
        g.add(yoke);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBackBarAnchorPosition(this._vMid);
            yoke.position.set(0, this._vMid.y + 0.06, 0.0);
          },
        });
        break;
      }
      case 'step_box': {
        addBox(g, 0.56, 0.10, 0.34, this.padMat, 0, 0.05, 0.06);
        addBox(g, 0.56, 0.02, 0.34, this.accentTrimMat, 0, 0.105, 0.06);
        if (cfg.supportPost) {
          addCyl(g, 0.022, 0.022, 1.25, 10, this.steelMat, 0.34, 0.625, 0.12);
          addBox(g, 0.18, 0.03, 0.18, this.darkMetalMat, 0.34, 0.015, 0.12);
        }
        this.stationAnchors = { stepTopY: 0.115 };
        break;
      }
      case 'sissy_squat_bench': {
        addBox(g, 0.56, 0.04, 0.88, this.darkMetalMat, 0, 0.02, 0.02);
        addCyl(g, 0.055, 0.055, 0.46, 12, this.padMat, 0, 0.36, -0.055, 0, 0, Math.PI / 2);
        addCyl(g, 0.040, 0.040, 0.44, 12, this.accentTrimMat, 0, 0.125, 0.075, 0, 0, Math.PI / 2);
        addBox(g, 0.06, 0.36, 0.06, this.darkMetalMat, 0, 0.18, -0.105);
        for (const s of [-1, 1]) {
          addBox(g, 0.04, 0.12, 0.04, this.darkMetalMat, s * 0.21, 0.07, 0.075);
        }
        break;
      }
      case 'air_bike': {
        addBox(g, 0.50, 0.06, 1.15, this.darkMetalMat, 0, 0.03, 0);
        addBox(g, 0.08, 0.36, 0.12, this.darkMetalMat, 0, 0.22, 0.22, 0.42, 0, 0);
        addBox(g, 0.10, 0.32, 0.08, this.darkMetalMat, 0, 0.20, 0.04);
        addCyl(g, 0.28, 0.28, 0.12, 22, this.plateRubberMat, 0, 0.58, 0.36, 0, 0, Math.PI / 2);
        addCyl(g, 0.29, 0.29, 0.03, 22, this.accentTrimMat, 0, 0.58, 0.36, 0, 0, Math.PI / 2);
        addCyl(g, 0.03, 0.03, 0.88, 10, this.darkMetalMat, 0, 0.51, -0.22, -0.18, 0, 0);
        addBox(g, 0.20, 0.06, 0.24, this.padMat, 0, 0.94, -0.28);
        const armL = addCyl(g, 0.02, 0.02, 0.96, 10, this.steelMat, 0.28, 0.88, 0.28);
        const armR = addCyl(g, 0.02, 0.02, 0.96, 10, this.steelMat, -0.28, 0.88, 0.28);
        const crankL = addBox(g, 0.03, 0.20, 0.03, this.steelMat, 0.14, 0.36, 0.06);
        const crankR = addBox(g, 0.03, 0.20, 0.03, this.steelMat, -0.14, 0.36, 0.06);
        const pedL = addBox(g, 0.11, 0.025, 0.14, this.padMat, 0.14, 0.36, 0.06);
        const pedR = addBox(g, 0.11, 0.025, 0.14, this.padMat, -0.14, 0.36, 0.06);
        const pivotL = new THREE.Vector3(0.24, 0.58, 0.36);
        const pivotR = new THREE.Vector3(-0.24, 0.58, 0.36);
        const bbL = new THREE.Vector3(0.14, 0.40, 0.10);
        const bbR = new THREE.Vector3(-0.14, 0.40, 0.10);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            for (const [arm, pvt, tgt] of [[armL, pivotL, this._vL], [armR, pivotR, this._vR]]) {
              this._vAxis.copy(tgt).sub(pvt);
              const len = Math.max(0.3, this._vAxis.length() + 0.08);
              arm.position.copy(pvt).addScaledVector(this._vAxis.clone().normalize(), len * 0.48);
              arm.scale.set(1, len / 0.96, 1);
              arm.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
            }
            mannequin.getBoneWorldPosition('footL', this._vL);
            mannequin.getBoneWorldPosition('footR', this._vR);
            for (const [cr, pd, hub, fPos] of [[crankL, pedL, bbL, this._vL], [crankR, pedR, bbR, this._vR]]) {
              pd.position.set(hub.x, fPos.y - 0.015, fPos.z);
              this._vAxis.copy(pd.position).sub(hub);
              const len = Math.max(0.05, this._vAxis.length());
              cr.position.copy(hub).addScaledVector(this._vAxis, 0.5);
              cr.scale.set(1, len / 0.20, 1);
              cr.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
            }
          },
        });
        break;
      }
      case 'machine_lying_curl': {
        addBox(g, 0.52, 0.04, 1.38, this.darkMetalMat, 0, 0.02, 0.08);
        addBox(g, 0.42, 0.08, 1.25, this.padMat, 0, 0.46, 0.08);
        addBox(g, 0.08, 0.42, 0.08, this.darkMetalMat, 0, 0.21, 0.50);
        addBox(g, 0.08, 0.42, 0.08, this.darkMetalMat, 0, 0.21, -0.40);
        for (const s of [-1, 1]) {
          addBox(g, 0.04, 0.12, 0.04, this.darkMetalMat, s * 0.22, 0.40, 0.66);
          addCyl(g, 0.015, 0.015, 0.20, 10, this.steelMat, s * 0.24, 0.36, 0.68, Math.PI / 2, 0, 0);
        }
        const pivotGroup = new THREE.Group();
        pivotGroup.position.set(0, 0.45, -0.58);
        g.add(pivotGroup);
        addCyl(pivotGroup, 0.032, 0.032, 0.52, 12, this.darkMetalMat, 0, 0, 0, 0, 0, Math.PI / 2);
        const leverArm = addBox(pivotGroup, 0.045, 0.42, 0.045, this.steelMat, -0.24, 0, -0.21, Math.PI / 2, 0, 0);
        const roller = addCyl(pivotGroup, 0.052, 0.052, 0.44, 12, this.padMat, 0, 0.07, -0.38, 0, 0, Math.PI / 2);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBone('lowerleg01L')?.getWorldPosition(this._vAnchor);
            mannequin.getBoneWorldPosition('footL', this._vL);
            mannequin.getBoneWorldPosition('footR', this._vR);
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            const kY = this._vAnchor.y || 0.45;
            const kZ = this._vAnchor.z || -0.58;
            pivotGroup.position.set(0, kY, kZ);
            const dy = this._vMid.y - kY;
            const dz = this._vMid.z - kZ;
            const len = Math.max(0.24, Math.hypot(dy, dz) - 0.02);
            pivotGroup.rotation.x = Math.atan2(dy, -dz);
            leverArm.scale.y = len / 0.42;
            leverArm.position.set(-0.24, 0, -len * 0.5);
            roller.position.set(0, 0.07, -len + 0.04);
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
        addBox(g, 0.48, 0.06, 1.08, this.darkMetalMat, 0, 0.03, 0);
        addBox(g, 0.08, 0.38, 0.10, this.darkMetalMat, 0, 0.22, 0.14);
        addCyl(g, 0.19, 0.19, 0.08, 20, this.plateRubberMat, 0, 0.40, 0.24, 0, 0, Math.PI / 2);
        addCyl(g, 0.03, 0.03, 0.90, 10, this.darkMetalMat, 0, 0.50, -0.24, -0.16, 0, 0);
        addBox(g, 0.20, 0.06, 0.24, this.padMat, 0, 0.94, -0.30);
        addCyl(g, 0.03, 0.03, 0.92, 10, this.darkMetalMat, 0, 0.60, 0.28, 0.16, 0, 0);
        addCyl(g, 0.02, 0.02, 0.46, 10, this.steelMat, 0, 1.04, 0.34, 0, 0, Math.PI / 2);
        const crankL = addBox(g, 0.03, 0.20, 0.03, this.steelMat, 0.14, 0.40, 0.14);
        const crankR = addBox(g, 0.03, 0.20, 0.03, this.steelMat, -0.14, 0.40, 0.14);
        const pedL = addBox(g, 0.11, 0.025, 0.14, this.padMat, 0.14, 0.40, 0.14);
        const pedR = addBox(g, 0.11, 0.025, 0.14, this.padMat, -0.14, 0.40, 0.14);
        const hubL = new THREE.Vector3(0.14, 0.40, 0.14);
        const hubR = new THREE.Vector3(-0.14, 0.40, 0.14);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getBoneWorldPosition('footL', this._vL);
            mannequin.getBoneWorldPosition('footR', this._vR);
            for (const [cr, pd, hub, fPos] of [[crankL, pedL, hubL, this._vL], [crankR, pedR, hubR, this._vR]]) {
              pd.position.set(hub.x, Math.max(0.11, fPos.y - 0.015), fPos.z);
              this._vAxis.copy(pd.position).sub(hub);
              const len = Math.max(0.05, this._vAxis.length());
              cr.position.copy(hub).addScaledVector(this._vAxis, 0.5);
              cr.scale.set(1, len / 0.20, 1);
              cr.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
            }
          },
        });
        break;
      }
      case 'elliptical': {
        addBox(g, 0.54, 0.07, 1.28, this.darkMetalMat, 0, 0.035, 0);
        addBox(g, 0.09, 1.28, 0.09, this.darkMetalMat, 0, 0.68, 0.34);
        addCyl(g, 0.026, 0.026, 0.58, 12, this.darkMetalMat, 0, 1.32, 0.34, 0, 0, Math.PI / 2);
        addCyl(g, 0.21, 0.21, 0.10, 20, this.plateRubberMat, 0, 0.26, 0.34, 0, 0, Math.PI / 2);
        const hL = addCyl(g, 0.022, 0.022, 1.15, 10, this.steelMat, 0.26, 0.85, 0.34);
        const hR = addCyl(g, 0.022, 0.022, 1.15, 10, this.steelMat, -0.26, 0.85, 0.34);
        const pL = addBox(g, 0.14, 0.03, 0.28, this.padMat, 0.18, 0.25, 0);
        const pR = addBox(g, 0.14, 0.03, 0.28, this.padMat, -0.18, 0.25, 0);
        const linkL = addBox(g, 0.03, 0.45, 0.03, this.darkMetalMat, 0.22, 0.25, 0.20);
        const linkR = addBox(g, 0.03, 0.45, 0.03, this.darkMetalMat, -0.22, 0.25, 0.20);
        const pvtTopL = new THREE.Vector3(0.26, 1.32, 0.34);
        const pvtTopR = new THREE.Vector3(-0.26, 1.32, 0.34);
        this.dynamicProps.push({
          update: (mannequin) => {
            mannequin.getGripPositions(this._vL, this._vR);
            for (const [bar, pvt, hand, link, fBone] of [
              [hL, pvtTopL, this._vL, linkL, 'footL'],
              [hR, pvtTopR, this._vR, linkR, 'footR'],
            ]) {
              const botY = 0.26;
              this._vAxis.copy(hand).sub(pvt);
              const tDir = this._vAxis.clone().normalize();
              const topEnd = hand.clone().addScaledVector(tDir, -0.14);
              const s = Math.max(0.25, pvt.y - botY) / Math.max(0.15, Math.abs(pvt.y - hand.y));
              const botEnd = pvt.clone().addScaledVector(this._vAxis, Math.min(2.2, s));
              const totalVec = botEnd.clone().sub(topEnd);
              const len = Math.max(0.4, totalVec.length());
              bar.position.copy(topEnd).addScaledVector(totalVec, 0.5);
              bar.scale.set(1, len / 1.15, 1);
              bar.quaternion.setFromUnitVectors(this._upY, totalVec.normalize());

              mannequin.getBoneWorldPosition(fBone, this._vAnchor);
              const pedalPos = new THREE.Vector3(pvt.x * 0.72, Math.max(0.09, this._vAnchor.y - 0.02), this._vAnchor.z);
              if (fBone === 'footL') pL.position.copy(pedalPos);
              else pR.position.copy(pedalPos);
              this._vAxis.copy(pedalPos).sub(botEnd);
              const lLen = Math.max(0.1, this._vAxis.length());
              link.position.copy(botEnd).addScaledVector(this._vAxis, 0.5);
              link.scale.set(1, lLen / 0.45, 1);
              link.quaternion.setFromUnitVectors(this._upY, this._vAxis.normalize());
            }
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
          splitNode.copy(this._vMid).lerp(aWorld, 0.65);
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

    if (prop === 'v_bar_triangle') {
      const vt = new THREE.Group();
      addBox(vt, 0.18, 0.02, 0.025, this.darkMetalMat, 0, 0.09, 0);
      addCyl(vt, 0.015, 0.015, 0.14, 10, this.steelMat, 0.08, 0, 0, Math.PI / 2, 0, 0);
      addCyl(vt, 0.015, 0.015, 0.14, 10, this.steelMat, -0.08, 0, 0, Math.PI / 2, 0, 0);
      addCyl(vt, 0.012, 0.012, 0.11, 8, this.darkMetalMat, 0.045, 0.045, 0.05, 0, 0, 0.65);
      addCyl(vt, 0.012, 0.012, 0.11, 8, this.darkMetalMat, -0.045, 0.045, 0.05, 0, 0, -0.65);
      this.root.add(vt);
      this.dynamicProps.push({
        update: (mannequin) => {
          mannequin.getGripPositions(this._vL, this._vR);
          this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
          vt.position.copy(this._vMid);
          mannequin.getGripWorldQuaternions(this._qL, this._qR);
          vt.quaternion.copy(this._qR);
        },
      });
      return;
    }

    if (prop === 'ez_bar') {
      const ez = new THREE.Group();
      addCyl(ez, 0.015, 0.015, 0.66, 12, this.steelMat, 0, -0.50, 0);
      addCyl(ez, 0.015, 0.015, 0.66, 12, this.steelMat, 0, 0.50, 0);
      addCyl(ez, 0.016, 0.016, 0.22, 12, this.steelMat, 0.024, -0.14, 0, 0, 0, -0.28);
      addCyl(ez, 0.016, 0.016, 0.22, 12, this.steelMat, 0.024, 0.14, 0, 0, 0, 0.28);
      addCyl(ez, 0.016, 0.016, 0.12, 12, this.steelMat, 0.048, 0, 0);
      for (const s of [-1, 1]) {
        addCyl(ez, 0.145, 0.145, 0.038, 18, this.plateRubberMat, 0, s * 0.56, 0);
        addCyl(ez, 0.148, 0.148, 0.010, 18, this.accentTrimMat, 0, s * 0.56, 0);
        addCyl(ez, 0.115, 0.115, 0.028, 16, this.plateRubberMat, 0, s * 0.61, 0);
      }
      this.root.add(ez);
      this.dynamicProps.push({
        update: (mannequin) => {
          mannequin.getGripPositions(this._vL, this._vR);
          this._vAxis.copy(this._vL).sub(this._vR);
          if (this._vAxis.lengthSq() < 0.0004) this._vAxis.set(1, 0, 0);
          this._vAxis.normalize();
          this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
          ez.position.copy(this._vMid);
          ez.quaternion.setFromUnitVectors(this._upY, this._vAxis);
        },
      });
      return;
    }

    if (prop === 'barbell' || prop === 'stick' || prop === 'cable_bar' || prop === 'cable_vbar' || prop === 'barbell_back' || prop === 'barbell_front' || prop === 'barbell_hip') {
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
    } else if (prop === 'kettlebell') {
      const kb = new THREE.Group();
      const sphere = new THREE.Mesh(new THREE.SphereGeometry(0.105, 18, 14), this.plateRubberMat);
      sphere.position.set(0, -0.095, 0);
      sphere.castShadow = true;
      kb.add(sphere);
      addCyl(kb, 0.075, 0.075, 0.015, 14, this.accentTrimMat, 0, -0.01, 0);
      const handle = new THREE.Mesh(new THREE.TorusGeometry(0.068, 0.014, 10, 18, Math.PI), this.steelMat);
      handle.position.set(0, 0.01, 0);
      kb.add(handle);
      this.root.add(kb);
      this.dynamicProps.push({
        update: (mannequin) => {
          mannequin.getGripPositions(this._vL, this._vR);
          this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
          kb.position.copy(this._vMid);
        },
      });
    } else if (prop === 'cable_rope') {
      const makeEnd = () => {
        const rg = new THREE.Group();
        addCyl(rg, 0.016, 0.016, 0.18, 10, this.cableMat, 0, -0.04, 0);
        addCyl(rg, 0.028, 0.026, 0.05, 12, this.plateRubberMat, 0, -0.14, 0);
        return rg;
      };
      const rL = makeEnd(), rR = makeEnd();
      this.root.add(rL, rR);
      this.dynamicProps.push({
        update: (mannequin) => {
          mannequin.getGripPositions(this._vL, this._vR);
          rL.position.copy(this._vL);
          rR.position.copy(this._vR);
        },
      });
    } else if (prop === 'cable_handle_R' || prop === 'ankle_strap_R' || prop === 'cable_d_handle') {
      const dH = new THREE.Group();
      if (prop === 'cable_d_handle') {
        addCyl(dH, 0.013, 0.013, 0.14, 10, this.steelMat, 0, 0, 0, 0, 0, 0);
        addBox(dH, 0.02, 0.14, 0.06, this.darkMetalMat, 0, 0, 0.04);
      } else {
        addCyl(dH, 0.012, 0.012, 0.14, 10, prop === 'ankle_strap_R' ? this.accentTrimMat : this.steelMat, 0, 0, 0, Math.PI / 2, 0, 0);
      }
      this.root.add(dH);
      this.dynamicProps.push({
        update: (mannequin) => {
          if (prop === 'ankle_strap_R') {
            mannequin.getBoneWorldPosition('footR', this._vR);
            dH.position.set(this._vR.x, this._vR.y + 0.06, this._vR.z);
          } else if (prop === 'cable_d_handle') {
            mannequin.getGripPositions(this._vL, this._vR);
            this._vMid.copy(this._vL).add(this._vR).multiplyScalar(0.5);
            dH.position.copy(this._vMid);
          } else {
            mannequin.getGripPositions(this._vL, this._vR);
            dH.position.copy(this._vR);
          }
        },
      });
    } else if (prop === 'dumbbells' || prop === 'dumbbell_R' || prop === 'dumbbell_mid') {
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
      const jhL = addCyl(this.root, 0.014, 0.014, 0.15, 10, this.darkMetalMat, 0.3, 1.0, 0.1);
      const jhR = addCyl(this.root, 0.014, 0.014, 0.15, 10, this.darkMetalMat, -0.3, 1.0, 0.1);
      addCyl(jhL, 0.018, 0.018, 0.03, 10, this.accentTrimMat, 0, 0.08, 0);
      addCyl(jhR, 0.018, 0.018, 0.03, 10, this.accentTrimMat, 0, -0.08, 0);
      let mesh = null;
      this.dynamicProps.push({
        update: (mannequin, t) => {
          mannequin.getGripPositions(this._vL, this._vR);
          mannequin.getGripWorldQuaternions(this._qL, this._qR);
          jhL.position.copy(this._vL);
          jhR.position.copy(this._vR);
          jhL.quaternion.copy(this._qL);
          jhR.quaternion.copy(this._qR);
          const ang = t * Math.PI * 2;
          const arcY = 0.012 + (0.5 - 0.5 * Math.cos(ang)) * 2.12;
          const arcZ = Math.sin(ang) * 0.96;
          const tipL = this._vL.clone().add(new THREE.Vector3(0.08, 0, 0));
          const tipR = this._vR.clone().add(new THREE.Vector3(-0.08, 0, 0));
          pts[0].copy(tipL);
          pts[1].set(tipL.x * 0.72, (tipL.y + arcY) * 0.5, arcZ * 0.75);
          pts[2].set(0, arcY, arcZ);
          pts[3].set(tipR.x * 0.72, (tipR.y + arcY) * 0.5, arcZ * 0.75);
          pts[4].copy(tipR);
          const curve = new THREE.CatmullRomCurve3(pts);
          const geo = new THREE.TubeGeometry(curve, 26, 0.007, 6, false);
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
    this.wallGlassMat.dispose();
  }
}

import * as THREE from './vendor/three.module.js';
import { AnatomicalMannequin } from './mannequin.js';
import { EquipmentManager } from './equipment.js';
import { resolveExerciseAnimationSpec, sampleSpecAtPhase } from './animations.js';

const PRESETS = {
  iso:   { theta: 0.95, phi: 1.14, dist: 2.75, targetY: 0.88 },
  side:  { theta: Math.PI / 2, phi: 1.28, dist: 2.65, targetY: 0.88 },
  front: { theta: 0.0, phi: 1.28, dist: 2.65, targetY: 0.88 },
  top:   { theta: 0.01, phi: 0.22, dist: 3.10, targetY: 0.72 },
};

const bridge = window.AndroidBridge || null;

class Fit3DViewerApp {
  constructor() {
    this.canvas = document.getElementById('stage');
    this.disposed = false;
    this.isPlaying = true;
    this.pausedByLifecycle = false;
    this.speed = 1.0;
    this.phase = 0.0;
    this.lastEmitMs = 0;

    try {
      this.renderer = new THREE.WebGLRenderer({
        canvas: this.canvas,
        antialias: true,
        alpha: false,
        powerPreference: 'high-performance',
        preserveDrawingBuffer: true,
      });
    } catch (err) {
      bridge?.onWebGlError?.(String(err?.message || err));
      return;
    }

    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    this.renderer.setSize(window.innerWidth, window.innerHeight, false);
    this.renderer.outputColorSpace = THREE.SRGBColorSpace;
    this.renderer.toneMapping = THREE.ACESFilmicToneMapping;
    this.renderer.toneMappingExposure = 1.08;
    this.renderer.shadowMap.enabled = true;
    this.renderer.shadowMap.type = THREE.PCFSoftShadowMap;

    this.scene = new THREE.Scene();
    this.scene.background = new THREE.Color(0xf0f7e2);

    this.camera = new THREE.PerspectiveCamera(
      42,
      Math.max(1, window.innerWidth) / Math.max(1, window.innerHeight),
      0.1,
      40,
    );

    // Orbit camera state
    this.orbit = {
      theta: PRESETS.iso.theta,
      phi: PRESETS.iso.phi,
      dist: PRESETS.iso.dist,
      targetY: PRESETS.iso.targetY,
      goalTheta: PRESETS.iso.theta,
      goalPhi: PRESETS.iso.phi,
      goalDist: PRESETS.iso.dist,
      goalTargetY: PRESETS.iso.targetY,
    };

    this._setupLightsAndFloor();

    this.mannequin = new AnatomicalMannequin();
    this.scene.add(this.mannequin.root);

    this.equipment = new EquipmentManager();
    this.scene.add(this.equipment.root);

    this.activeSpec = null;
    this.activeResolvedKey = 'squat';
    this.primaryMuscle = 'quads';
    this.secondaryMuscles = ['posterior_glutes'];
    this.timer = new THREE.Timer();
    this.timer.connect(document);

    this._setupInput();
    window.addEventListener('resize', () => this._onResize());

    this._loadInitialFromQueryOrDefault();
    this.renderer.setAnimationLoop(() => this._tick());

    bridge?.onReady?.();
  }

  _setupLightsAndFloor() {
    this.hemiLight = new THREE.HemisphereLight(0xf6fbe9, 0x3b483b, 0.85);
    this.scene.add(this.hemiLight);

    this.keyLight = new THREE.DirectionalLight(0xffffff, 1.85);
    this.keyLight.position.set(2.8, 4.8, 3.4);
    this.keyLight.castShadow = true;
    this.keyLight.shadow.mapSize.width = 1024;
    this.keyLight.shadow.mapSize.height = 1024;
    this.keyLight.shadow.camera.near = 0.5;
    this.keyLight.shadow.camera.far = 14;
    this.keyLight.shadow.camera.left = -2.2;
    this.keyLight.shadow.camera.right = 2.2;
    this.keyLight.shadow.camera.top = 2.6;
    this.keyLight.shadow.camera.bottom = -1.6;
    this.keyLight.shadow.bias = -0.0005;
    this.keyLight.shadow.normalBias = 0.03;
    this.scene.add(this.keyLight);

    this.fillLight = new THREE.DirectionalLight(0xd9f2c8, 0.62);
    this.fillLight.position.set(-3.2, 2.5, -1.8);
    this.scene.add(this.fillLight);

    this.rimLight = new THREE.DirectionalLight(0xeef6ff, 0.55);
    this.rimLight.position.set(0.0, 3.2, -3.5);
    this.scene.add(this.rimLight);

    // Circular studio pedestal + subtle grid
    const floorGeo = new THREE.CircleGeometry(2.35, 48);
    this.floorMat = new THREE.MeshStandardMaterial({
      color: 0xe3efcf,
      roughness: 0.90,
      metalness: 0.02,
    });
    this.floorMesh = new THREE.Mesh(floorGeo, this.floorMat);
    this.floorMesh.rotation.x = -Math.PI / 2;
    this.floorMesh.receiveShadow = true;
    this.scene.add(this.floorMesh);

    this.ringMat = new THREE.MeshBasicMaterial({
      color: 0x568f2d,
      transparent: true,
      opacity: 0.25,
      side: THREE.DoubleSide,
    });
    this.ringMesh = new THREE.Mesh(new THREE.RingGeometry(1.52, 1.55, 48), this.ringMat);
    this.ringMesh.rotation.x = -Math.PI / 2;
    this.ringMesh.position.y = 0.002;
    this.scene.add(this.ringMesh);

    this.gridHelper = new THREE.GridHelper(3.4, 10, 0x8fb86e, 0xc9deb0);
    this.gridHelper.position.y = 0.001;
    this.gridHelper.material.transparent = true;
    this.gridHelper.material.opacity = 0.28;
    this.scene.add(this.gridHelper);
  }

  _setupInput() {
    const pointers = new Map();
    let prevDist = 0;

    const getPinchDist = () => {
      const vals = Array.from(pointers.values());
      if (vals.length < 2) return 0;
      return Math.hypot(vals[0].x - vals[1].x, vals[0].y - vals[1].y);
    };

    this.canvas.addEventListener('pointerdown', (e) => {
      pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
      this.canvas.setPointerCapture?.(e.pointerId);
      if (pointers.size === 2) {
        prevDist = getPinchDist();
      }
    });

    this.canvas.addEventListener('pointermove', (e) => {
      if (!pointers.has(e.pointerId)) return;
      const prev = pointers.get(e.pointerId);
      const dx = e.clientX - prev.x;
      const dy = e.clientY - prev.y;
      pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

      if (pointers.size === 1) {
        this.orbit.goalTheta -= dx * 0.011;
        this.orbit.goalPhi = Math.max(0.14, Math.min(1.50, this.orbit.goalPhi - dy * 0.009));
      } else if (pointers.size === 2) {
        const d = getPinchDist();
        if (prevDist > 0) {
          const factor = prevDist / Math.max(10, d);
          this.orbit.goalDist = Math.max(1.55, Math.min(4.8, this.orbit.goalDist * factor));
        }
        prevDist = d;
      }
    });

    const release = (e) => {
      pointers.delete(e.pointerId);
      if (pointers.size < 2) prevDist = 0;
    };
    this.canvas.addEventListener('pointerup', release);
    this.canvas.addEventListener('pointercancel', release);

    this.canvas.addEventListener('wheel', (e) => {
      e.preventDefault();
      this.orbit.goalDist = Math.max(1.55, Math.min(4.8, this.orbit.goalDist + e.deltaY * 0.002));
    }, { passive: false });
  }

  _onResize() {
    if (this.disposed || !this.renderer) return;
    const w = Math.max(1, window.innerWidth);
    const h = Math.max(1, window.innerHeight);
    this.camera.aspect = w / h;
    this.camera.updateProjectionMatrix();
    this.renderer.setSize(w, h, false);
    this.renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
  }

  _loadInitialFromQueryOrDefault() {
    const q = new URLSearchParams(window.location.search);
    const key = q.get('key') || 'bench_press_flat';
    const primary = q.get('primary') || 'chest';
    const secRaw = q.get('secondary') || '';
    const secondary = secRaw ? secRaw.split(',').map((s) => s.trim()).filter(Boolean) : [];
    const name = q.get('name') || '';
    const equip = q.get('equipment') || '';
    const theme = q.get('theme') || 'light';

    this.setTheme({ isDark: theme === 'dark' });
    this.setExercise({
      illustrationKey: key,
      primaryMuscle: primary,
      secondaryMuscles: secondary,
      exerciseName: name,
      equipmentText: equip,
    });

    if (q.has('preset')) {
      this.setCameraPreset(q.get('preset'), true);
    }
    if (q.has('phase')) {
      const p = parseFloat(q.get('phase'));
      if (Number.isFinite(p)) this.setPhase(p);
    }
    if (q.has('playing')) {
      this.setPlaying(q.get('playing') !== '0' && q.get('playing') !== 'false');
    }
  }

  setExercise(payloadJsonOrObj) {
    const payload = typeof payloadJsonOrObj === 'string' ? JSON.parse(payloadJsonOrObj) : payloadJsonOrObj;
    const { resolvedKey, spec } = resolveExerciseAnimationSpec(payload);
    this.activeResolvedKey = resolvedKey;
    this.activeSpec = spec;
    this.primaryMuscle = payload.primaryMuscle || 'chest';
    this.secondaryMuscles = payload.secondaryMuscles || [];
    this.phase = 0.0;

    // Sample trail points along the movement if trailBone is set
    let trailPts = null;
    if (spec.trailBone) {
      trailPts = [];
      const steps = 18;
      const v = new THREE.Vector3();
      for (let i = 0; i <= steps; i++) {
        const s = sampleSpecAtPhase(spec, i / steps);
        this.mannequin.applyPose(s.pose, spec.groundMode);
        this.mannequin.getBoneWorldPosition(spec.trailBone, v);
        trailPts.push(v.clone());
      }
    }

    this.equipment.buildForSpec(spec.equipment, trailPts);
    this.mannequin.setActiveMuscles(this.primaryMuscle, this.secondaryMuscles, 0.35);

    this.setCameraPreset(spec.defaultPreset || 'iso', false);
    this._applyCurrentPhase(true);
  }

  setTheme(themeJsonOrObj) {
    const t = typeof themeJsonOrObj === 'string' ? JSON.parse(themeJsonOrObj) : themeJsonOrObj;
    const isDark = !!t.isDark;
    const bgHex = t.backgroundHex || (isDark ? '#1A2617' : '#F0F7E2');
    const floorHex = t.floorHex || (isDark ? '#22321E' : '#E2EFCF');
    const accentHex = t.accentHex || (isDark ? '#A7D96C' : '#568F2D');

    this.scene.background.set(bgHex);
    this.floorMat.color.set(floorHex);
    this.ringMat.color.set(accentHex);
    this.mannequin.setThemeColors({ isDark, accentHex });
    this.equipment.setThemeAccent(accentHex);
    this.hemiLight.intensity = isDark ? 0.95 : 0.85;
  }

  setPlaying(playing) {
    this.isPlaying = !!playing;
  }

  setPausedByLifecycle(paused) {
    this.pausedByLifecycle = !!paused;
  }

  setSpeed(speed) {
    const s = Number(speed);
    this.speed = Number.isFinite(s) && s > 0 ? Math.max(0.25, Math.min(2.0, s)) : 1.0;
  }

  setPhase(phase) {
    const p = Number(phase);
    if (!Number.isFinite(p)) return;
    this.phase = ((p % 1) + 1) % 1;
    this._applyCurrentPhase(true);
  }

  setCameraPreset(presetName, immediate = false) {
    const p = PRESETS[presetName] || PRESETS.iso;
    const dist = (presetName !== 'top' && this.activeSpec?.cameraDist) ? this.activeSpec.cameraDist : p.dist;
    const targetY = (presetName !== 'top' && this.activeSpec?.cameraTargetY != null) ? this.activeSpec.cameraTargetY : p.targetY;
    this.orbit.goalTheta = p.theta;
    this.orbit.goalPhi = p.phi;
    this.orbit.goalDist = dist;
    this.orbit.goalTargetY = targetY;
    if (immediate) {
      this.orbit.theta = p.theta;
      this.orbit.phi = p.phi;
      this.orbit.dist = dist;
      this.orbit.targetY = targetY;
    }
  }

  _applyCurrentPhase(forceEmit = false) {
    if (!this.activeSpec) return;
    const sample = sampleSpecAtPhase(this.activeSpec, this.phase);
    this.mannequin.applyPose(sample.pose, this.activeSpec.groundMode);
    this.mannequin.updateMuscleIntensity(sample.activation);
    this.equipment.update(this.mannequin, this.phase);

    const now = performance.now();
    if (forceEmit || now - this.lastEmitMs >= 60) {
      this.lastEmitMs = now;
      bridge?.onPhaseUpdate?.(this.phase, sample.label, sample.cue);
    }
  }

  _tick() {
    if (this.disposed || !this.renderer) return;
    this.timer.update();
    const rawDelta = this.timer.getDelta();
    const delta = Math.min(rawDelta, 0.05);

    if (this.isPlaying && !this.pausedByLifecycle && this.activeSpec) {
      const dur = Math.max(0.5, this.activeSpec.durationSec || 2.8);
      this.phase = (this.phase + (delta * this.speed) / dur) % 1.0;
      this._applyCurrentPhase(false);
    }

    // Smoothly interpolate orbital camera
    const damp = 1 - Math.exp(-10 * Math.max(delta, 0.016));
    this.orbit.theta += (this.orbit.goalTheta - this.orbit.theta) * damp;
    this.orbit.phi += (this.orbit.goalPhi - this.orbit.phi) * damp;
    this.orbit.dist += (this.orbit.goalDist - this.orbit.dist) * damp;
    this.orbit.targetY += (this.orbit.goalTargetY - this.orbit.targetY) * damp;

    const sinPhi = Math.sin(this.orbit.phi);
    const cx = this.orbit.dist * sinPhi * Math.sin(this.orbit.theta);
    const cy = this.orbit.targetY + this.orbit.dist * Math.cos(this.orbit.phi);
    const cz = this.orbit.dist * sinPhi * Math.cos(this.orbit.theta);

    this.camera.position.set(cx, Math.max(0.18, cy), cz);
    this.camera.lookAt(0, this.orbit.targetY, 0);

    this.renderer.render(this.scene, this.camera);
  }

  dispose() {
    if (this.disposed) return;
    this.disposed = true;
    this.renderer?.setAnimationLoop(null);
    this.timer?.dispose?.();
    this.mannequin?.dispose();
    this.equipment?.dispose();
    this.floorMesh?.geometry?.dispose();
    this.floorMat?.dispose();
    this.ringMesh?.geometry?.dispose();
    this.ringMat?.dispose();
    this.gridHelper?.dispose?.();
    this.renderer?.dispose();
  }
}

window.fit3d = new Fit3DViewerApp();

/// <reference lib="dom" />
/**
 * three.js gimbal that runs inside the overlay WebView (not in React Native).
 * Bundled into a single HTML string by scripts/build-gimbal.mjs.
 *
 * Rings are nested like a real gimbal, with Euler order YXZ:
 *   yaw ring (green, about Y) → pitch ring (red, about X) → roll ring (blue, about Z) → phone
 */
import {
  AmbientLight,
  BoxGeometry,
  CylinderGeometry,
  DirectionalLight,
  Euler,
  Group,
  Mesh,
  MeshStandardMaterial,
  PerspectiveCamera,
  Quaternion,
  Scene,
  SphereGeometry,
  TorusGeometry,
  WebGLRenderer,
} from 'three';

type Pose = { qx: number; qy: number; qz: number; qw: number };

declare global {
  interface Window {
    setPose: (pose: Pose) => void;
    setStatus: (text: string | null) => void;
  }
}

const YAW = 0x22c55e;
const PITCH = 0xef4444;
const ROLL = 0x3b82f6;
const TUBE = 0.045;

function ring(radius: number, color: number, axis: 'x' | 'y' | 'z'): Mesh {
  const geometry = new TorusGeometry(radius, TUBE, 12, 96);
  // Torus starts in the XY plane; turn it so its plane contains its rotation axis.
  if (axis === 'x') geometry.rotateX(Math.PI / 2); // XZ plane
  if (axis === 'z') geometry.rotateY(Math.PI / 2); // YZ plane
  const material = new MeshStandardMaterial({ color, metalness: 0.3, roughness: 0.4 });
  const mesh = new Mesh(geometry, material);

  // Pivot knobs where this ring is hinged to its parent.
  const knobGeometry = new SphereGeometry(TUBE * 2.2, 16, 12);
  for (const sign of [1, -1]) {
    const knob = new Mesh(knobGeometry, material);
    knob.position[axis] = sign * radius;
    mesh.add(knob);
  }
  return mesh;
}

function phone(): Group {
  const group = new Group();
  const body = new Mesh(
    new BoxGeometry(0.5, 0.95, 0.07),
    new MeshStandardMaterial({ color: 0x1f2937, metalness: 0.5, roughness: 0.35 }),
  );
  const screen = new Mesh(
    new BoxGeometry(0.44, 0.86, 0.01),
    new MeshStandardMaterial({ color: 0x93c5fd, emissive: 0x1e3a8a, roughness: 0.2 }),
  );
  screen.position.z = 0.04; // screen faces +Z, toward the viewer
  // Camera bump on the back (-Z), which is the direction the camera looks.
  const lens = new Mesh(
    new CylinderGeometry(0.06, 0.06, 0.05, 24),
    new MeshStandardMaterial({ color: 0xfacc15 }),
  );
  lens.rotation.x = Math.PI / 2;
  lens.position.set(-0.12, 0.33, -0.05);
  group.add(body, screen, lens);
  return group;
}

const renderer = new WebGLRenderer({ antialias: true, alpha: true });
renderer.setClearColor(0x000000, 0);
renderer.setPixelRatio(window.devicePixelRatio);
document.body.appendChild(renderer.domElement);

const scene = new Scene();
scene.add(new AmbientLight(0xffffff, 1.4));
const sun = new DirectionalLight(0xffffff, 2.2);
sun.position.set(2, 3, 4);
scene.add(sun);

const camera = new PerspectiveCamera(38, 1, 0.1, 50);
camera.position.set(2.3, 1.7, 4.2);
camera.lookAt(0, 0, 0);

const yawRing = ring(1.45, YAW, 'y');
const pitchRing = ring(1.2, PITCH, 'x');
const rollRing = ring(0.95, ROLL, 'z');
const device = phone();
scene.add(yawRing);
yawRing.add(pitchRing);
pitchRing.add(rollRing);
rollRing.add(device);

const label = document.getElementById('label') as HTMLDivElement;
const status = document.getElementById('status') as HTMLDivElement;
const quaternion = new Quaternion();
const euler = new Euler(0, 0, 0, 'YXZ');
const deg = (r: number) => `${Math.round((r * 180) / Math.PI)}°`.padStart(5, ' ');
let dirty = true;

window.setPose = ({ qx, qy, qz, qw }) => {
  quaternion.set(qx, qy, qz, qw);
  euler.setFromQuaternion(quaternion, 'YXZ');
  yawRing.rotation.y = euler.y;
  pitchRing.rotation.x = euler.x;
  rollRing.rotation.z = euler.z;
  label.innerHTML =
    `<b style="color:#4ade80">Y</b>${deg(euler.y)} ` +
    `<b style="color:#f87171">P</b>${deg(euler.x)} ` +
    `<b style="color:#60a5fa">R</b>${deg(euler.z)}`;
  dirty = true;
};

window.setStatus = text => {
  status.textContent = text ?? '';
  status.style.display = text ? 'block' : 'none';
};

function resize() {
  const width = window.innerWidth;
  const height = window.innerHeight;
  renderer.setSize(width, height);
  camera.aspect = width / height;
  camera.updateProjectionMatrix();
  dirty = true;
}
window.addEventListener('resize', resize);
resize();

function loop() {
  if (dirty) {
    renderer.render(scene, camera);
    dirty = false;
  }
  requestAnimationFrame(loop);
}
loop();

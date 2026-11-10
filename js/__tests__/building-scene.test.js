import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  RadialField,
  RADIAL_LIMITS,
  toMercator,
  fromMercator,
  cameraFrame,
  radialWindow,
  invertMatrix,
  NativePresence,
  modelInView
} from '../radial-scene.js';
import { patchNativeShader, createRadialRenderer } from '../render/native-radial.js';
import { spreadShadowFrames } from '../render/building-shadows.js';
import { attachBuildingScene } from '../render/building-scene.js';
const small = { ...RADIAL_LIMITS, shadowRadius: 30, modelRadius: 60, fieldSize: 32 };
const camera = (x = 0, y = 0) => ({ xy: [x, y], meters: 1, point: fromMercator([x, y]) });
const read = (field, x, y, channel) =>
  field.read(field.index(Math.floor(x / 10), Math.floor(y / 10)), channel);
const view = (x = 0) => ({
  ...camera(x),
  local: [x, 0],
  matrix: [0.01, 0, 0, 0, 0, 0.01, 0, 0, 0, 0, 0.01, 0, -x * 0.01, 0, 0, 1]
});

describe('unified actual model presence', () => {
  it('uses the latest visibility entry when hide and show arrive in one observer batch', () => {
    vi.useFakeTimers();
    vi.stubGlobal('requestAnimationFrame', fn => setTimeout(fn, 0));
    let observe;
    vi.stubGlobal(
      'IntersectionObserver',
      class {
        constructor(fn) {
          observe = fn;
        }
        observe() {}
      }
    );
    const scene = attachBuildingScene(
      {
        getZoom: () => 17,
        getPitch: () => 48,
        getCenter: () => ({ getLng: () => 116.4665, getLat: () => 39.915 }),
        getContainer: () => ({}),
        on() {},
        add() {}
      },
      {
        Buildings: class {
          show() {}
          hide() {}
        }
      }
    );
    observe([
      { isIntersecting: false, intersectionRect: { width: 0, height: 0 } },
      { isIntersecting: true, intersectionRect: { width: 800, height: 900 } }
    ]);
    vi.runAllTimers();
    expect(scene.getState().viewVisible).toBe(true);
    expect(scene.getState().active).toBe(true);
  });
  const setup = () => {
    const f = new RadialField(small);
    f.nativeDriven = true;
    f.update(camera(), 0);
    return { f, p: new NativePresence(f, [0, 0]) };
  };
  it('shows the model immediately before exposing shadows for reduced motion', () => {
    const { f, p } = setup();
    expect(p.observe([0, 0, 10, 10, 10], view(), 0, true)).toBe(65535);
    p.finish(view(), 0);
    expect(p.pending).toBe(false);
    expect(read(f, 5, 5, 0)).toBe(65535);
  });
  it('keeps a region without actual models shadowless even when cached data and radius are ready', () => {
    const { f, p } = setup();
    f.settle(5000);
    p.refresh(view());
    p.rebuild(5000, true);
    expect(read(f, 5, 5, 0)).toBe(0);
    expect(p.records.size).toBe(0);
  });
  it('starts late-arriving native geometry from its real appearance, then delays shadows', () => {
    const { f, p } = setup();
    f.settle(5000);
    const born = p.observe([0, 0, 10, 10, 10], view(), 5000);
    expect((born - 1) * 16).toBeGreaterThanOrEqual(4992);
    p.finish(view(), 5000);
    expect((read(f, 5, 5, 0) - 1) * 16).toBeGreaterThanOrEqual(6272);
  });
  it('does not replay an already displayed model when the GPU buffer is rebuilt', () => {
    const { p } = setup(),
      box = [0, 0, 10, 10, 10];
    const first = p.observe(box, view(), 100);
    p.finish(view(), 100);
    const rebuilt = p.observe(
      box.map(v => v + 0.01),
      view(),
      600
    );
    p.finish(view(), 600);
    expect(rebuilt).toBe(first);
    expect(p.appearances).toBe(1);
  });
  it('replays a cached model after it leaves the picture and returns', () => {
    const { p } = setup(),
      box = [0, 0, 10, 10, 10];
    p.observe(box, view(), 100);
    p.finish(view(), 100);
    p.settle(2200);
    p.refresh(view(400));
    p.finish(view(400), 2300);
    expect(p.records.size).toBe(0);
    const born = p.observe(box, view(), 3000);
    p.finish(view(), 3000);
    expect((born - 1) * 16).toBeGreaterThanOrEqual(2992);
    expect(p.appearances).toBe(2);
  });
  it('recognizes an actual missing native draw, including resource release at the same view', () => {
    const { p } = setup(),
      box = [0, 0, 10, 10, 10];
    p.observe(box, view(), 100);
    p.finish(view(), 100);
    p.finish(view(), 200);
    expect(p.records.size).toBe(0);
    expect(p.observe(box, view(), 500)).not.toBe(65535);
    expect(p.appearances).toBe(2);
  });
  it('keeps a mature model fixed when middle becomes near and adds only shadow eligibility', () => {
    const { f, p } = setup(),
      box = [35, 0, 45, 10, 10];
    p.observe(box, view(), 0);
    p.finish(view(), 0);
    p.settle(2100);
    f.update(camera(20), 2200);
    p.refresh(view(20));
    expect(p.observe(box, view(20), 2200)).toBe(65535);
    p.finish(view(20), 2200);
    expect(read(f, 35, 5, 0)).toBe(65535);
    expect(read(f, 35, 5, 2)).not.toBe(0);
    expect(p.appearances).toBe(1);
  });
  it('applies both viewport and radius, rather than treating the full cached circle as displayed', () => {
    expect(modelInView([110, 0, 120, 10, 10], view(), 500)).toBe(false);
    expect(modelInView([35, 0, 45, 10, 10], view(), 30)).toBe(false);
    expect(modelInView([35, 0, 45, 10, 10], view(), 60)).toBe(true);
  });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('camera-centered three rings', () => {
  it('uses the camera horizontal position instead of the viewport center', () => {
    const origin = toMercator([116.4665, 39.915]);
    const map = {
      customCoords: {
        getCameraParams: () => ({ position: [1000, -500, 800] }),
        getMVPMatrix: () => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]
      }
    };
    const frame = cameraFrame(map, origin);
    expect(frame.xy).toEqual([origin[0] + 1000, origin[1] - 500]);
    expect(frame.point).not.toEqual([116.4665, 39.915]);
    expect(frame.local).toEqual([1000, -500]);
  });
  it('creates a near model-shadow disk, a model-only annulus, and empty exterior', () => {
    const f = new RadialField(small);
    f.update(camera(), 0);
    expect(read(f, 5, 5, 0)).toBeGreaterThan(0);
    expect(read(f, 5, 5, 2)).toBeGreaterThan(0);
    expect(read(f, 45, 5, 0)).toBeGreaterThan(0);
    expect(read(f, 45, 5, 2)).toBe(0);
    expect(read(f, 75, 5, 0)).toBe(0);
    expect(read(f, 75, 5, 2)).toBe(0);
    expect(f.getState().middleCells).toBeGreaterThan(0);
  });
  it('grows only models when exterior enters the middle ring', () => {
    const f = new RadialField(small);
    f.update(camera(), 0);
    f.settle(2000);
    f.update(camera(10), 2000);
    expect(read(f, 65, 5, 0)).toBeGreaterThan(0);
    expect(read(f, 65, 5, 0)).toBeLessThan(65535);
    expect(read(f, 65, 5, 2)).toBe(0);
  });
  it('keeps a ready model fixed and starts only its shadow when middle enters near', () => {
    const f = new RadialField(small);
    f.update(camera(), 0);
    f.settle(2000);
    expect(read(f, 35, 5, 0)).toBe(65535);
    expect(read(f, 35, 5, 2)).toBe(0);
    f.update(camera(20), 2000);
    expect(read(f, 35, 5, 0)).toBe(65535);
    expect(read(f, 35, 5, 2)).toBeGreaterThan(0);
    expect(read(f, 35, 5, 2)).toBeLessThan(65535);
  });
  it('removes only shadows when near becomes middle, then removes models in the exterior', () => {
    const f = new RadialField(small);
    f.update(camera(), 0);
    f.settle(2000);
    f.update(camera(-30), 2000);
    expect(read(f, 5, 5, 0)).toBe(65535);
    expect(read(f, 5, 5, 2)).toBe(0);
    f.update(camera(-70), 2100);
    expect(read(f, 5, 5, 0)).toBe(0);
    expect(read(f, 5, 5, 2)).toBe(0);
  });
  it('settles a shadow-only entry without restarting model growth or keeping a loop alive', () => {
    const f = new RadialField(small);
    f.update(camera(), 0);
    f.settle(2000);
    f.update(camera(10), 2000);
    const model = read(f, 35, 5, 0);
    f.settle(2700);
    expect(read(f, 35, 5, 0)).toBe(model);
    expect(read(f, 35, 5, 2)).toBe(65535);
    f.settle(4000);
    expect(f.pending).toHaveLength(0);
  });
  it('defers near shadows until newly entered models have grown', () => {
    const f = new RadialField(small);
    f.update(camera(), 0);
    expect(read(f, 5, 5, 2)).toBeGreaterThan(read(f, 5, 5, 0));
    f.settle(1320);
    expect(read(f, 5, 5, 0)).toBe(65535);
    expect(read(f, 5, 5, 2)).not.toBe(65535);
    f.settle(1980);
    expect(read(f, 5, 5, 2)).toBe(65535);
    expect(f.pending).toHaveLength(0);
  });
  it('does not spend the entrance animation while native geometry is still loading', () => {
    let now = 0;
    vi.stubGlobal('performance', { now: () => now });
    vi.stubGlobal(
      'requestAnimationFrame',
      vi.fn(() => 1)
    );
    vi.stubGlobal('cancelAnimationFrame', vi.fn());
    const gl = { getParameter: () => 16 };
    const map = {
      getContext: () => ({ gl }),
      getCenter: () => ({ toArray: () => [116.4665, 39.915] }),
      customCoords: {
        setCenter() {},
        getCameraParams: () => ({ position: [0, 0, 800] }),
        getMVPMatrix: () => [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]
      }
    };
    const renderer = createRadialRenderer(map, small);
    renderer.setActive(true);
    now = 5000;
    renderer.update();
    expect(renderer.getState()).toMatchObject({
      nativeReady: false,
      modelCells: 0,
      animating: false
    });
    renderer.beginNative();
    expect(renderer.getState()).toMatchObject({
      nativeReady: true,
      startedAt: 5000,
      animating: true
    });
    renderer.models.observe([0, 0, 0.5, 0.5, 0.2], renderer.frame(), now);
    expect(renderer.getState().growingModels).toBeGreaterThan(0);
    now = 5600;
    renderer.beginNative();
    expect(renderer.getState().startedAt).toBe(5000);
    renderer.setActive(false);
    expect(renderer.getState()).toMatchObject({
      nativeReady: false,
      modelCells: 0,
      animating: false
    });
  });
  it('keeps a visible pause between finished model height and the shadow start', () => {
    const f = new RadialField(small);
    f.update(camera(), 0);
    const shadowAt = (read(f, 5, 5, 2) - 1) * 16;
    expect(shadowAt).toBeGreaterThanOrEqual(1264);
    f.settle(1200);
    expect(read(f, 5, 5, 2)).not.toBe(65535);
    // Late-arriving cached PNG must retain the pause, rather than starting at 1200ms.
    f.shadowDataReady([-0.001, -0.001, 0.001, 0.001], 1200);
    expect((read(f, 5, 5, 2) - 1) * 16).toBeGreaterThanOrEqual(1264);
  });
  it('updates at ten-meter displacement and preserves ready data across a grid rebase', () => {
    const f = new RadialField(small);
    f.update(camera(), 0);
    f.settle(2000);
    expect(f.update(camera(9), 2000)).toBe(false);
    expect(f.update(camera(10), 2000)).toBe(true);
    const min = f.minX;
    f.settle(4000);
    f.update(camera(100), 4000);
    expect(f.minX).not.toBe(min);
    expect(read(f, 55, 5, 0)).toBe(65535);
  });
  it('handles timestamp wrap without replaying stable models', () => {
    const f = new RadialField(small),
      time = 65534 * 16 - 200;
    f.update(camera(), time);
    f.settle(time + 2000);
    expect(read(f, 5, 5, 0)).toBe(65535);
    expect(read(f, 5, 5, 2)).toBe(65535);
  });
  it('precomputes out to the model radius but only attaches near-shadow texture candidates', () => {
    const point = [116.4665, 39.915],
      c = { point, xy: toMercator(point), meters: Math.cos((point[1] * Math.PI) / 180) };
    const w = radialWindow(c, RADIAL_LIMITS);
    expect(w.near.length).toBeGreaterThan(0);
    expect(w.generate.some(t => !t.visible)).toBe(true);
    expect(w.generate.every(t => t.distance <= RADIAL_LIMITS.modelRadius)).toBe(true);
    expect(w.resident.every(t => t.distance <= RADIAL_LIMITS.shadowRadius + 100)).toBe(true);
  });
  it('inverts the clip transform for independent interior points', () => {
    const m = [2, 0, 0, 0, 0, 3, 0, 0, 0, 0, 4, 0, 100, -50, 20, 1],
      inv = invertMatrix(m);
    const mul = (a, v) =>
      Array.from({ length: 4 }, (_, r) => v.reduce((n, x, c) => n + a[c * 4 + r] * x, 0));
    for (const p of [
      [0, 0, 0, 1],
      [17, -9, 3, 1],
      [-123, 99, -8, 1]
    ]) {
      const restored = mul(inv, mul(m, p));
      restored.forEach((v, i) => expect(v).toBeCloseTo(p[i], 4));
    }
  });
  it('patches only the identified native building program and retains the original height factor', () => {
    const source =
      'attribute vec4 a_pos; uniform float u_heightFactor; varying float v_fullHeight; void main() {vec3 pos=vec3(a_pos.xy,a_pos.z*u_heightFactor);gl_Position = u_matrix * vec4(pos.xyz, 1);}';
    const patched = patchNativeShader(source);
    expect(patched).toContain('u_sceneInverse');
    expect(patched).toContain('uniform highp float u_sceneEnabled');
    expect(patched).toContain('pos.z *= v_sceneGrow');
    expect(patched).toContain('a_pos.z*u_heightFactor');
    const fragment =
      'varying float v_fullHeight; varying float v_fragHeight; void main() {gl_FragColor=vec4(1.);}';
    expect(patchNativeShader(fragment)).toContain('discard');
    expect(patchNativeShader(fragment)).toContain('uniform highp float u_sceneEnabled');
    expect(patchNativeShader('void main(){gl_Position=vec4(1.);}')).toBe(
      'void main(){gl_Position=vec4(1.);}'
    );
  });
});
it('spreads shadow alpha out from the actual base seed while leaving final pixels unchanged', async () => {
  const size = 12;
  const makeCanvas = (data = new Uint8ClampedArray(size * size * 4)) => {
    let pixels = data;
    return {
      width: size,
      height: size,
      getContext: () => ({
        getImageData: () => ({ data: pixels }),
        createImageData: () => ({ data: new Uint8ClampedArray(size * size * 4) }),
        putImageData: image => {
          pixels = image.data;
        }
      })
    };
  };
  vi.stubGlobal('document', { createElement: () => makeCanvas() });
  const full = new Uint8ClampedArray(size * size * 4).fill(255),
    seeds = new Uint8ClampedArray(full.length);
  const center = (6 * size + 6) * 4 + 3;
  seeds[center] = 255;
  const shadow = makeCanvas(full),
    frames = await spreadShadowFrames(shadow, makeCanvas(seeds), () => true);
  const alpha = frames.map(c => c.getContext('2d').getImageData().data);
  expect(alpha[0][center]).toBe(255);
  expect(alpha[0][3]).toBe(0);
  for (let i = 1; i < alpha.length; i++)
    for (let k = 3; k < full.length; k += 4)
      expect(alpha[i][k]).toBeGreaterThanOrEqual(alpha[i - 1][k]);
  expect(frames.at(-1)).toBe(shadow);
});

import { afterEach, describe, expect, it, vi } from 'vitest';
import { attachBuildingShadows, paintShadow } from '../render/building-shadows.js';
import { homography, project, shadowWindow, shadowTile } from '../shadow-projection.js';

function fixture(zoom = 17, disk = new Map(), modelScene) {
  const center = { value: [116.4665, 39.9125] },
    handlers = new Map();
  const ll = (lng, lat) => ({ getLng: () => lng, getLat: () => lat });
  const map = {
    getZoom: () => zoom,
    getCenter: () => ll(...center.value),
    getBounds: () => ({
      getSouthWest: () => ll(center.value[0] - 0.0001, center.value[1] - 0.0001),
      getNorthEast: () => ll(center.value[0] + 0.0001, center.value[1] + 0.0001)
    }),
    on: (name, fn) => handlers.set(name, fn),
    add: vi.fn(),
    remove: vi.fn(),
    setFeatures: vi.fn()
  };
  const pixels = new Uint8ClampedArray(128 * 128 * 4).fill(21);
  for (let i = 3; i < pixels.length; i += 4) pixels[i] = 255;
  const image = {
    width: 128,
    height: 128,
    getContext: () => ({ getImageData: () => ({ data: pixels }) })
  };
  const capture = vi.fn().mockResolvedValue(image),
    sources = [],
    layers = [],
    buildings = [];
  class SourceMap {
    constructor(element, options) {
      this.options = options;
      this.center = options.center;
      sources.push(this);
    }
    on(name, fn) {
      if (name === 'complete') Promise.resolve().then(fn);
    }
    off() {}
    destroy = vi.fn();
    getSize() {
      return { width: 2048, height: 2048 };
    }
    setZoomAndCenter(zoom, center) {
      this.center = center;
    }
    lngLatToContainer([lng, lat]) {
      return { x: 1024 + (lng - this.center[0]) * 50000, y: 1024 - (lat - this.center[1]) * 50000 };
    }
  }
  class Buildings {
    constructor(options) {
      buildings.push(options);
    }
    setStyle() {}
    hide() {}
    show() {}
  }
  class ImageLayer {
    setImageUrl = vi.fn();
    constructor(options) {
      this.options = options;
      layers.push(this);
    }
    show() {
      this.hidden = false;
    }
    hide() {
      this.hidden = true;
    }
  }
  const AMap = {
    Map: SourceMap,
    Buildings,
    ImageLayer,
    CanvasLayer: vi.fn(() => {
      throw new Error('No live canvas shadows');
    })
  };
  const createElement = tag =>
    tag === 'canvas'
      ? (() => {
          let data = new Uint8ClampedArray(512 * 512 * 4);
          return {
            toBlob: fn => fn(new Blob(['shadow'])),
            getContext: () => ({
              createImageData: (w, h) => ({ data: new Uint8ClampedArray(w * h * 4) }),
              putImageData(pixels) {
                data = pixels.data;
              },
              getImageData: () => ({ data }),
              drawImage() {}
            })
          };
        })()
      : { setAttribute() {}, remove() {} };
  vi.stubGlobal('document', { createElement, body: { append() {} } });
  vi.stubGlobal('requestAnimationFrame', fn => setTimeout(fn, 16));
  let urls = 0;
  vi.spyOn(URL, 'createObjectURL').mockImplementation(() => `blob:shadow-${++urls}`);
  vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {});
  const tileCache = {
    read: vi.fn(async keys =>
      keys
        .map(key => disk.get(key))
        .filter(Boolean)
        .map(record => ({ ...record }))
    ),
    write: vi.fn(async entries =>
      entries.forEach(({ key, x, y, bounds, blob }) => disk.set(key, { key, x, y, bounds, blob }))
    )
  };
  const onStateChange = vi.fn();
  const controller = attachBuildingShadows(map, AMap, {
    enabled: true,
    captureMap: capture,
    tileCache,
    onStateChange,
    modelScene
  });
  return {
    controller,
    map,
    center,
    handlers,
    AMap,
    capture,
    sources,
    layers,
    buildings,
    image,
    tileCache,
    disk
  };
}

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
  vi.restoreAllMocks();
});

describe('resident native shadow tiles', () => {
  it('does not show orphan shadows below the native Buildings minimum zoom', async () => {
    vi.useFakeTimers();
    const f = fixture(16.5);
    await vi.advanceTimersByTimeAsync(1500);
    expect(f.sources).toHaveLength(0);
    expect(f.layers).toHaveLength(0);
    expect(f.controller.getState().stats.targetTiles).toBe(0);
  });
  it('restores middle-ring precomputed data from disk without capturing it again', async () => {
    vi.useFakeTimers();
    const near = { ...shadowTile(53970, 24830), visible: true, priority: 0 };
    const middle = { ...shadowTile(53971, 24830), visible: false, priority: 1 };
    const disk = new Map([near, middle].map(t => [t.key, { ...t, blob: new Blob(['cached']) }]));
    const scene = {
      radialRenderer: {},
      getWindow: () => ({ generate: [near, middle], resident: [near] }),
      getTileState: () => ({ ready: true, readyAt: 0 }),
      getState: () => ({ limits: {} }),
      onChange() {}
    };
    const f = fixture(17, disk, scene);
    await vi.advanceTimersByTimeAsync(1000);
    expect(f.tileCache.read).toHaveBeenCalledWith([near.key, middle.key]);
    expect(f.capture).not.toHaveBeenCalled();
    expect(f.controller.getState().stats.readyTiles).toBe(2);
    expect(f.controller.getState().stats.attachedTiles).toBe(1);
  });
  it('fits perspective coordinates at independent interior points', () => {
    const h = [800, 100, 200, -60, 700, 90, 0.08, -0.12];
    const fitted = homography(
      [
        [0, 0],
        [1, 0],
        [1, 1],
        [0, 1]
      ].map(([u, v]) => project(h, u, v))
    );
    for (let x = 0; x <= 10; x++)
      for (let y = 0; y <= 10; y++) {
        const a = project(h, x / 10, y / 10),
          b = project(fitted, x / 10, y / 10);
        expect(Math.hypot(a[0] - b[0], a[1] - b[1])).toBeLessThan(1e-8);
      }
  });
  it('uses adjoining world-grid cells and adds an offscreen ring after visible cells', () => {
    const a = shadowTile(53970, 24830),
      b = shadowTile(53971, 24830),
      c = shadowTile(53970, 24831);
    expect(a.bounds[2]).toBe(b.bounds[0]);
    expect(a.bounds[1]).toBe(c.bounds[3]);
    const window = shadowWindow([116.4664, 39.9124, 116.4666, 39.9126]);
    expect(window.some(t => !t.visible)).toBe(true);
    expect(window[0].visible).toBe(true);
    expect(new Set(window.map(t => t.key)).size).toBe(window.length);
  });
  it('prefetches static cells with one auxiliary map per burst and releases it when done', async () => {
    vi.useFakeTimers();
    const f = fixture();
    await vi.advanceTimersByTimeAsync(10000);
    const state = f.controller.getState();
    expect(state.message).toBe('');
    expect(state.stats.visibleReady).toBe(state.stats.visibleTiles);
    expect(state.stats.readyTiles).toBe(state.stats.targetTiles);
    expect(state.stats.pendingBatches).toBe(0);
    expect(state.stats.cachedTiles).toBeGreaterThan(state.stats.visibleTiles);
    expect(f.sources).toHaveLength(1);
    expect(f.sources[0].destroy).toHaveBeenCalledTimes(1);
    expect(f.buildings[0].heightFactor).toBe(1);
    expect(f.AMap.CanvasLayer).not.toHaveBeenCalled();
    expect(f.tileCache.write).toHaveBeenCalled();
    expect(f.map.setFeatures).not.toHaveBeenCalled();
  });
  it('keeps generated shadows visible during a pan and hits the prefetched neighboring cell', async () => {
    vi.useFakeTimers();
    const f = fixture();
    await vi.advanceTimersByTimeAsync(10000);
    const before = f.capture.mock.calls.length;
    f.handlers.get('movestart')();
    expect(f.layers.every(l => l.hidden === false)).toBe(true);
    f.center.value[0] += 0.0054931640625;
    f.handlers.get('mapmove')();
    await vi.advanceTimersByTimeAsync(17);
    expect(f.controller.getState().stats.visibleReady).toBe(
      f.controller.getState().stats.visibleTiles
    );
    f.handlers.get('moveend')();
    await vi.advanceTimersByTimeAsync(201);
    const state = f.controller.getState();
    expect(state.stats.visibleReady).toBe(state.stats.visibleTiles);
    expect(state.message).toBe('');
    expect(f.capture.mock.calls.length).toBe(before);
    await vi.advanceTimersByTimeAsync(10000);
  });
  it('updates cached coverage on rotation and preloads the new window after resize', async () => {
    vi.useFakeTimers();
    const f = fixture();
    await vi.advanceTimersByTimeAsync(10000);
    const before = f.capture.mock.calls.length;
    f.handlers.get('rotatestart')();
    f.center.value[0] += 0.0054931640625;
    f.handlers.get('rotatechange')();
    await vi.advanceTimersByTimeAsync(17);
    expect(f.controller.getState().stats.visibleReady).toBe(
      f.controller.getState().stats.visibleTiles
    );
    f.handlers.get('rotateend')();
    await vi.advanceTimersByTimeAsync(201);
    expect(f.capture.mock.calls.length).toBe(before);
    await vi.advanceTimersByTimeAsync(10000);
    f.center.value[0] += 0.1;
    f.handlers.get('resize')();
    await vi.advanceTimersByTimeAsync(10000);
    expect(f.capture.mock.calls.length).toBeGreaterThan(before);
    expect(f.controller.getState().stats.readyTiles).toBe(
      f.controller.getState().stats.targetTiles
    );
  });
  it('reuses locally stored cells after a fresh controller without rendering another native map', async () => {
    vi.useFakeTimers();
    const disk = new Map();
    const first = fixture(17, disk);
    await vi.advanceTimersByTimeAsync(10000);
    const second = fixture(17, disk);
    await vi.advanceTimersByTimeAsync(1000);
    expect(second.sources).toHaveLength(0);
    expect(second.capture).not.toHaveBeenCalled();
    const stats = second.controller.getState().stats;
    expect(stats.diskHits).toBeGreaterThanOrEqual(stats.targetTiles);
    expect(stats.visibleReady).toBe(stats.visibleTiles);
    expect(first.disk.size).toBeGreaterThan(0);
  });
  it('only hides the cached cells on toggle and does not recapture on zoom', async () => {
    vi.useFakeTimers();
    const f = fixture();
    await vi.advanceTimersByTimeAsync(10000);
    const count = f.capture.mock.calls.length;
    f.controller.setEnabled(false);
    expect(f.layers.every(l => l.hidden)).toBe(true);
    f.controller.setEnabled(true);
    await vi.advanceTimersByTimeAsync(1000);
    expect(f.layers.every(l => !l.hidden)).toBe(true);
    f.handlers.get('zoomend')();
    await vi.advanceTimersByTimeAsync(1000);
    expect(f.capture.mock.calls.length).toBe(count);
  });
  it('releases an in-flight native map on drag and ignores its late capture', async () => {
    vi.useFakeTimers();
    const f = fixture();
    let finish;
    f.capture.mockImplementation(
      () =>
        new Promise(resolve => {
          finish = resolve;
        })
    );
    await vi.advanceTimersByTimeAsync(200);
    f.handlers.get('movestart')();
    expect(f.sources[0].destroy).toHaveBeenCalledTimes(1);
    finish(f.image);
    await vi.advanceTimersByTimeAsync(1000);
    expect(f.layers).toHaveLength(0);
  });
  it('retains distant compressed cells but detaches their textures, then returns without computing', async () => {
    vi.useFakeTimers();
    const f = fixture();
    await vi.advanceTimersByTimeAsync(10000);
    f.center.value = [121.47, 31.23];
    f.handlers.get('moveend')();
    await vi.advanceTimersByTimeAsync(10000);
    expect(f.map.remove).toHaveBeenCalled();
    expect(URL.revokeObjectURL).toHaveBeenCalled();
    const count = f.capture.mock.calls.length;
    f.center.value = [116.4665, 39.9125];
    f.handlers.get('moveend')();
    await vi.advanceTimersByTimeAsync(1000);
    expect(f.capture.mock.calls.length).toBe(count);
  });
  it('keeps wide-area maps unloaded and yields pixel work to cancellation', async () => {
    vi.useFakeTimers();
    const f = fixture(12);
    expect(f.capture).not.toHaveBeenCalled();
    let cancelled = false;
    const painting = paintShadow(f.image, [128, 0, 0, 0, 128, 0, 0, 0], () => !cancelled);
    setTimeout(() => {
      cancelled = true;
    }, 0);
    await vi.advanceTimersByTimeAsync(10);
    expect(await painting).toBeNull();
    const unavailable = attachBuildingShadows({}, {}, { enabled: true, onStateChange: vi.fn() });
    expect(unavailable.getState()).toMatchObject({ available: false, enabled: false });
  });
  it('drops a queued view update when the user zooms out before its frame runs', async () => {
    vi.useFakeTimers();
    const f = fixture();
    await vi.advanceTimersByTimeAsync(10000);
    const bounds = vi.spyOn(f.map, 'getBounds');
    bounds.mockClear();
    f.handlers.get('mapmove')();
    f.map.getZoom = () => 12;
    await vi.advanceTimersByTimeAsync(17);
    expect(bounds).not.toHaveBeenCalled();
  });
  it('bounds session cache and live textures while visiting many distinct neighborhoods', async () => {
    vi.useFakeTimers();
    const f = fixture();
    for (let n = 0; n < 30; n++) {
      f.center.value = [116.4665 + n * 0.1, 39.9125];
      f.handlers.get('moveend')();
      await vi.advanceTimersByTimeAsync(10000);
      const stats = f.controller.getState().stats;
      expect(stats.cachedTiles).toBeLessThanOrEqual(256);
      expect(stats.attachedTiles).toBeLessThanOrEqual(128);
    }
    expect(f.controller.getState().stats.generatedTiles).toBeGreaterThan(256);
  });
  it('waits for model completion, spreads static frames once, and stops all reveal work', async () => {
    vi.useFakeTimers();
    let ready = false,
      changed;
    const modelScene = {
      getTileState: () => (ready ? { ready: true, readyAt: 100 } : null),
      onChange: fn => {
        changed = fn;
      }
    };
    const f = fixture(17, new Map(), modelScene);
    await vi.advanceTimersByTimeAsync(15000);
    expect(f.layers).toHaveLength(0);
    ready = true;
    changed();
    expect(f.controller.getState().stats.revealingTiles).toBeGreaterThan(0);
    await vi.advanceTimersByTimeAsync(500);
    expect(f.layers.every(l => l.setImageUrl.mock.calls.length === 4)).toBe(true);
    expect(f.controller.getState().stats.revealingTiles).toBe(0);
    expect(vi.getTimerCount()).toBe(0);
  });
});

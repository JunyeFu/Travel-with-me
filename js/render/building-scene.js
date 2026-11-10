import { BUILDING_MIN_ZOOM, RADIAL_LIMITS, radialWindow, toMercator } from '../radial-scene.js';
import { createRadialRenderer } from './native-radial.js';
import { createRadialShadows } from './radial-shadows.js';

export function attachBuildingScene(map, AMap) {
  const available = Boolean(AMap.Buildings);
  let renderer, presenceLayer;
  const listeners = new Set();
  let layer,
    active = false,
    viewVisible = true,
    frame,
    epoch = performance.now();
  let window = { display: [], generate: [], resident: [], near: [] };
  let camera,
    limits = { ...RADIAL_LIMITS };
  const notify = () => listeners.forEach(fn => fn());
  const empty = () => {
    window = { display: [], generate: [], resident: [], near: [] };
  };
  function refresh() {
    frame = null;
    if (!available) return;
    const enabled = viewVisible && map.getZoom() >= BUILDING_MIN_ZOOM && map.getPitch() > 0;
    if (!enabled) {
      if (active) {
        layer.hide();
        renderer?.setActive(false);
        renderer?.shadows?.hide();
        presenceLayer?.hide();
      }
      active = false;
      empty();
      notify();
      return;
    }
    if (!renderer) {
      renderer = createRadialRenderer(map, limits);
      if (renderer) {
        renderer.shadows = createRadialShadows(map, AMap, renderer);
        renderer.onCamera(schedule);
        presenceLayer = new AMap.GLCustomLayer({
          zIndex: 12,
          zooms: [BUILDING_MIN_ZOOM, 20],
          render: () => renderer.finishNativeFrame()
        });
        map.add(presenceLayer);
      }
    }
    if (!layer) {
      layer = new AMap.Buildings({
        heightFactor: 1,
        zIndex: 11,
        zooms: [BUILDING_MIN_ZOOM, 20],
        roofColor: '#e6e9e6',
        wallColor: '#c2cbce'
      });
      map.add(layer);
    }
    if (!active) {
      epoch = performance.now();
      renderer?.setActive(true);
    }
    active = true;
    layer.show();
    if (renderer) camera = renderer.update();
    else {
      const ll = map.getCenter();
      const point = [ll.getLng(), ll.getLat()];
      camera = { point, xy: toMercator(point), meters: Math.cos((point[1] * Math.PI) / 180) };
    }
    limits = renderer ? renderer.field.limits : limits;
    window = radialWindow(camera, limits);
    renderer?.shadows?.show();
    presenceLayer?.show();
    notify();
  }
  const schedule = () => {
    if (!frame) frame = requestAnimationFrame(refresh);
  };
  const container = map.getContainer?.();
  if (container && globalThis.IntersectionObserver) {
    const visibility = new globalThis.IntersectionObserver(entries => {
      const entry = entries.at(-1);
      const next =
        entry.isIntersecting &&
        entry.intersectionRect.width > 0 &&
        entry.intersectionRect.height > 0;
      if (next !== viewVisible) {
        viewVisible = next;
        schedule();
      }
    });
    visibility.observe(container);
  }
  if (available)
    [
      'mapmove',
      'zoomchange',
      'rotatechange',
      'pitchchange',
      'resize',
      'moveend',
      'zoomend',
      'rotateend'
    ].forEach(name => map.on(name, schedule));
  refresh();
  return {
    get radialRenderer() {
      return renderer;
    },
    getWindow: () => window,
    getTileState: key =>
      active && window.display.some(t => t.key === key) ? { ready: true, readyAt: epoch } : null,
    onChange: fn => {
      listeners.add(fn);
      return () => listeners.delete(fn);
    },
    setRadii: (radius1, radius2) => {
      limits = {
        ...limits,
        shadowRadius: Math.round(radius1 / 10) * 10,
        modelRadius: Math.round(radius2 / 10) * 10
      };
      renderer?.setLimits(limits);
      refresh();
    },
    getState: () => ({
      available,
      active,
      viewVisible,
      limits: {
        ...limits,
        displayRadius: limits.modelRadius,
        generateRadius: limits.modelRadius,
        maintainRadius: limits.modelRadius,
        displayTiles: 128,
        generateTiles: 128,
        residentTiles: 128,
        cacheTiles: 256
      },
      camera: camera?.point,
      cameraBasis: renderer ? 'camera-ground-projection' : 'map-center-without-WebGL',
      displayTiles: window.display.length,
      generateTiles: window.generate.length,
      residentTiles: window.resident.length,
      nativeLayers: layer ? 1 : 0,
      pooledNativeLayers: layer ? 1 : 0,
      maintainedModels: window.display.length,
      phase: -1,
      animationMode:
        renderer?.field.pending.length || renderer?.models.pending ? 'gpu-growth' : null,
      growingTiles: renderer?.getState().growingModels || 0,
      animating: renderer?.getState().animating || false,
      radial: renderer?.getState(),
      shadowGpu: renderer?.shadows?.getState()
    })
  };
}
